import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

function reply(status: number, body: Record<string, unknown>) {
  return new Response(JSON.stringify(body), { status, headers: cors });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return reply(405, { error: "Method not allowed." });

  const token = (req.headers.get("Authorization") ?? "").replace(/^Bearer\\s+/i, "").trim();
  if (!token) return reply(401, { error: "Authentication required." });

  const url = Deno.env.get("SUPABASE_URL");
  const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!url || !anonKey || !serviceKey) return reply(500, { error: "Server configuration is incomplete." });

  const authClient = createClient(url, anonKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const { data: authData, error: authError } = await authClient.auth.getUser(token);
  if (authError || !authData.user) return reply(401, { error: "Invalid session." });

  let body: { itemType?: string; messageId?: string };
  try { body = await req.json(); } catch { return reply(400, { error: "Invalid request body." }); }

  const messageId = (body.messageId ?? "").trim();
  const itemType = (body.itemType ?? "").trim();
  if (!/^[0-9a-fA-F-]{36}$/.test(messageId)) return reply(400, { error: "Invalid message ID." });

  const isChannel = itemType === "channel" || itemType === "main";
  if (!isChannel && itemType !== "conversation" && itemType !== "private") {
    return reply(400, { error: "Invalid message type." });
  }

  const admin = createClient(url, serviceKey, {
    auth: { persistSession: false, autoRefreshToken: false },
  });
  const table = isChannel ? "channel_posts" : "messages";
  const ownerColumn = isChannel ? "author_id" : "sender_id";
  const userId = authData.user.id;

  const { data: row, error: readError } = await admin
    .from(table)
    .select("id, attachment_path, " + ownerColumn + ", deleted_at")
    .eq("id", messageId)
    .is("deleted_at", null)
    .maybeSingle();

  if (readError) return reply(500, { error: "Could not read the message." });
  if (!row) return reply(404, { error: "Message not found or already deleted." });

  const ownerId = String((row as Record<string, unknown>)[ownerColumn] ?? "");
  if (!ownerId) return reply(409, { error: "Message ownership could not be verified." });

  // Authorization is derived from the protected app_admins table, never from client flags.
  if (ownerId !== userId) {
    const { data: adminRecord, error: adminError } = await admin
      .from("app_admins")
      .select("user_id")
      .eq("user_id", userId)
      .maybeSingle();
    if (adminError) return reply(500, { error: "Administrator status could not be verified." });
    if (!adminRecord) return reply(403, { error: "Administrator permission required to delete another user's message." });
  }

  const path = typeof row.attachment_path === "string" ? row.attachment_path : "";
  if (path) {
    if (!path.startsWith(ownerId + "_") || !/^[0-9a-fA-F-]{36}_[A-Za-z0-9._-]{1,200}$/.test(path)) {
      return reply(409, { error: "Attachment ownership could not be verified; message was not deleted." });
    }
    const { error: storageError } = await admin.storage.from("nighthex-chat-media").remove([path]);
    if (storageError) return reply(502, { error: "Attachment deletion failed; message was not deleted." });
  }

  const { data: updated, error: updateError } = await admin
    .from(table)
    .update({ deleted_at: new Date().toISOString() })
    .eq("id", messageId)
    .eq(ownerColumn, ownerId)
    .is("deleted_at", null)
    .select("id")
    .maybeSingle();

  if (updateError || !updated) {
    return reply(500, { error: "Message could not be marked deleted." });
  }

  return reply(200, { ok: true, attachmentDeleted: Boolean(path) });
});
