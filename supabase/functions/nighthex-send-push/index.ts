import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";

const json = (data: unknown, status = 200) =>
  new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json" },
  });

Deno.serve(async (req: Request) => {
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const pushToken = req.headers.get("x-nighthex-push-token");

  if (!supabaseUrl || !serviceRoleKey || !pushToken) {
    return json({ error: "Push dispatch is not configured" }, 503);
  }

  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });

  const { data: validToken, error: verifyError } = await admin.rpc(
    "verify_nighthex_push_dispatch_token",
    { p_token: pushToken },
  );
  if (verifyError || validToken !== true) {
    return json({ error: "Unauthorized" }, 401);
  }

  let postId: string;
  try {
    const body = await req.json();
    postId = String(body.post_id ?? "");
    if (!/^[0-9a-f-]{36}$/i.test(postId)) throw new Error("invalid id");
  } catch {
    return json({ error: "Invalid post id" }, 400);
  }

  const { data: post, error: postError } = await admin
    .from("channel_posts")
    .select("id,author_id,channel_id,channels(name)")
    .eq("id", postId)
    .is("deleted_at", null)
    .maybeSingle();

  if (postError) return json({ error: "Could not load message" }, 502);
  if (!post || String((post.channels as { name?: string } | null)?.name ?? "").toLowerCase() !== "nighthex") {
    return json({ ok: true, sent: 0, skipped: true });
  }

  const { data: members, error: membersError } = await admin
    .from("channel_members")
    .select("user_id")
    .eq("channel_id", post.channel_id)
    .neq("user_id", post.author_id);
  if (membersError) return json({ error: "Could not load channel members" }, 502);

  const recipientIds = [...new Set((members ?? []).map((row) => row.user_id))];
  if (recipientIds.length === 0) return json({ ok: true, sent: 0 });

  const { data: devices, error: deviceError } = await admin
    .from("nighthex_push_tokens")
    .select("ntfy_topic")
    .in("user_id", recipientIds);
  if (deviceError) return json({ error: "Could not load notification devices" }, 502);
  if (!devices?.length) return json({ ok: true, sent: 0, recipients: recipientIds.length });

  // ntfy.sh topics are public. Each device gets a 256-bit random topic, and
  // notifications deliberately contain no message body, sender, or account data.
  const topics = [...new Set(devices.map((device) => device.ntfy_topic).filter(Boolean))];
  const results = await Promise.allSettled(topics.map(async (topic) => {
    if (!/^nhx_[a-f0-9]{64}$/.test(topic)) throw new Error("Invalid ntfy topic");
    const response = await fetch(`https://ntfy.sh/${topic}`, {
      method: "POST",
      headers: {
        "Title": "NIGHTHEX",
        "Priority": "high",
        "Tags": "speech_balloon",
        "Content-Type": "text/plain; charset=utf-8",
      },
      body: "پیام جدید در کانال NIGHTHEX",
    });
    if (!response.ok) throw new Error(`ntfy publish failed: ${response.status}`);
  }));

  const sent = results.filter((result) => result.status === "fulfilled").length;
  const failed = results.length - sent;
  return json({ ok: true, sent, failed, recipients: recipientIds.length });
});
