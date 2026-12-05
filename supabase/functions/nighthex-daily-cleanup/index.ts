import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-nighthex-cleanup-token",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};

function json(data: unknown, status = 200) {
  return new Response(JSON.stringify(data), {
    status,
    headers: { ...corsHeaders, "Content-Type": "application/json" },
  });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const cleanupToken = req.headers.get("x-nighthex-cleanup-token");

  if (!supabaseUrl || !anonKey || !serviceRoleKey || !cleanupToken) {
    return json({ error: "Cleanup service is not configured" }, 503);
  }

  const verification = await fetch(
    `${supabaseUrl}/rest/v1/rpc/verify_nighthex_cleanup_token`,
    {
      method: "POST",
      headers: {
        apikey: serviceRoleKey,
        Authorization: `Bearer ${serviceRoleKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ p_token: cleanupToken }),
    },
  );

  if (!verification.ok || (await verification.text()).trim() !== "true") {
    return json({ error: "Unauthorized" }, 401);
  }

  // Tehran has a fixed UTC+03:30 offset. The database schedule invokes this
  // function at 20:30 UTC, the start of the new Tehran calendar day.
  const tehranNow = new Date(Date.now() + 3.5 * 60 * 60 * 1000);
  tehranNow.setUTCHours(0, 0, 0, 0);
  const cutoffIso = new Date(
    tehranNow.getTime() - 3.5 * 60 * 60 * 1000,
  ).toISOString();

  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });

  const bucket = "nighthex-chat-media";
  const expiredPaths: string[] = [];
  const pageSize = 1000;
  let offset = 0;
  let scanned = 0;

  // Chat-media object names are flat and begin with the owner's UUID plus "_".
  // Unknown timestamps are retained rather than risking deletion of new files.
  while (true) {
    const { data, error } = await admin.storage.from(bucket).list("", {
      limit: pageSize,
      offset,
      sortBy: { column: "created_at", order: "asc" },
    });

    if (error) return json({ error: "Storage listing failed", detail: error.message }, 502);
    const entries = data ?? [];
    scanned += entries.length;

    for (const entry of entries) {
      if (!entry.name || entry.id == null) continue;
      const createdAt = entry.created_at ?? entry.updated_at;
      if (!createdAt) continue;
      const createdMillis = Date.parse(createdAt);
      if (Number.isFinite(createdMillis) && createdMillis < Date.parse(cutoffIso)) {
        expiredPaths.push(entry.name);
      }
    }

    if (entries.length < pageSize) break;
    offset += entries.length;
  }

  let deleted = 0;
  for (let i = 0; i < expiredPaths.length; i += 100) {
    const batch = expiredPaths.slice(i, i + 100);
    const { data, error } = await admin.storage.from(bucket).remove(batch);
    if (error) {
      return json({
        error: "Storage deletion partially failed",
        deleted,
        detail: error.message,
      }, 502);
    }
    deleted += data?.length ?? batch.length;
  }

  return json({ ok: true, bucket, cutoff: cutoffIso, scanned, deleted, timezone: "Asia/Tehran" });
});
