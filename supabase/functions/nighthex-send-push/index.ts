import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";
import { importPKCS8, SignJWT } from "npm:jose@5.9.6";

const json = (data: unknown, status = 200) =>
  new Response(JSON.stringify(data), { status, headers: { "Content-Type": "application/json" } });

let cachedAccessToken = "";
let cachedAccessTokenUntil = 0;

async function getGoogleAccessToken(sa: Record<string, string>): Promise<string> {
  if (cachedAccessToken && Date.now() < cachedAccessTokenUntil - 60_000) return cachedAccessToken;
  const key = await importPKCS8(sa.private_key.replace(/\\n/g, "\n"), "RS256");
  const assertion = await new SignJWT({ scope: "https://www.googleapis.com/auth/firebase.messaging" })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(sa.client_email).setSubject(sa.client_email)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt().setExpirationTime("1h").sign(key);
  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  if (!response.ok) throw new Error(`Google OAuth failed (${response.status})`);
  const result = await response.json();
  cachedAccessToken = String(result.access_token ?? "");
  cachedAccessTokenUntil = Date.now() + Number(result.expires_in ?? 3600) * 1000;
  if (!cachedAccessToken) throw new Error("Google OAuth returned no access token");
  return cachedAccessToken;
}

Deno.serve(async (req: Request) => {
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);
  const url = Deno.env.get("SUPABASE_URL");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const dispatchToken = req.headers.get("x-nighthex-push-token");
  if (!url || !serviceKey || !dispatchToken) return json({ error: "Push dispatch is not configured" }, 503);

  const admin = createClient(url, serviceKey, { auth: { autoRefreshToken: false, persistSession: false } });
  const { data: valid, error: authError } = await admin.rpc("verify_nighthex_push_dispatch_token", { p_token: dispatchToken });
  if (authError || valid !== true) return json({ error: "Unauthorized" }, 401);

  let postId = "";
  try {
    postId = String((await req.json()).post_id ?? "");
    if (!/^[0-9a-f-]{36}$/i.test(postId)) throw new Error("bad id");
  } catch {
    return json({ error: "Invalid post id" }, 400);
  }

  const { data: post, error: postError } = await admin.from("channel_posts")
    .select("id,author_id,channel_id,channels(name)")
    .eq("id", postId).is("deleted_at", null).maybeSingle();
  if (postError) return json({ error: "Could not load message" }, 502);
  if (!post || String((post.channels as { name?: string } | null)?.name ?? "").toLowerCase() !== "nighthex") {
    return json({ ok: true, sent: 0, skipped: true });
  }

  const { data: recipients, error: recipientsError } = await admin.rpc(
    "get_unsuspended_nighthex_recipients",
    { p_channel_id: post.channel_id, p_excluded_user_id: post.author_id },
  );
  if (recipientsError) return json({ error: "Could not load eligible channel members" }, 502);
  const recipientIds = [...new Set((recipients ?? []).map((r) => r.user_id))];
  if (!recipientIds.length) return json({ ok: true, sent: 0 });

  const [{ data: fcmDevices, error: fcmError }, { data: oldDevices, error: oldError }] = await Promise.all([
    admin.from("nighthex_fcm_tokens").select("user_id,device_id,fcm_token").in("user_id", recipientIds),
    admin.from("nighthex_push_tokens").select("user_id,device_id,ntfy_topic").in("user_id", recipientIds),
  ]);
  if (fcmError) return json({ error: "Could not load FCM devices" }, 502);
  if (oldError) return json({ error: "Could not load fallback devices" }, 502);

  const rawServiceAccount = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON");
  let serviceAccount: Record<string, string> | null = null;
  if (rawServiceAccount) {
    try {
      serviceAccount = JSON.parse(rawServiceAccount);
      if (serviceAccount.project_id !== "nighthex-95daa" || !serviceAccount.client_email || !serviceAccount.private_key) {
        throw new Error("Wrong Firebase service account");
      }
    } catch {
      return json({ error: "Firebase service account secret is invalid" }, 503);
    }
  }

  const delivered = new Set<string>();
  let fcmSent = 0;
  let fcmFailed = 0;
  if (serviceAccount && fcmDevices?.length) {
    try {
      const accessToken = await getGoogleAccessToken(serviceAccount);
      const outcomes = await Promise.allSettled(fcmDevices.map(async (device) => {
        const response = await fetch("https://fcm.googleapis.com/v1/projects/nighthex-95daa/messages:send", {
          method: "POST",
          headers: { Authorization: `Bearer ${accessToken}`, "Content-Type": "application/json" },
          body: JSON.stringify({
            message: {
              token: device.fcm_token,
              data: { event: "nighthex_new_message", post_id: postId },
              android: { priority: "HIGH", ttl: "3600s" },
            },
          }),
        });
        if (!response.ok) {
          const detail = await response.text();
          if (detail.includes("UNREGISTERED") || detail.includes("INVALID_ARGUMENT")) {
            await admin.from("nighthex_fcm_tokens").delete().eq("fcm_token", device.fcm_token);
          }
          throw new Error(`FCM send failed: ${response.status}`);
        }
        delivered.add(`${device.user_id}:${device.device_id}`);
      }));
      fcmSent = outcomes.filter((x) => x.status === "fulfilled").length;
      fcmFailed = outcomes.length - fcmSent;
    } catch {
      fcmFailed = fcmDevices.length;
    }
  }

  // Keep the existing ntfy route only for devices not successfully reached by FCM.
  const fallback = (oldDevices ?? []).filter((d) => !delivered.has(`${d.user_id}:${d.device_id}`));
  const topics = [...new Set(fallback.map((d) => d.ntfy_topic).filter(Boolean))];
  const ntfyOutcomes = await Promise.allSettled(topics.map(async (topic) => {
    if (!/^nhx_[a-f0-9]{64}$/.test(topic)) throw new Error("Invalid ntfy topic");
    const response = await fetch(`https://ntfy.sh/${topic}`, {
      method: "POST",
      headers: {
        "Title": "NIGHTHEX", "Priority": "high", "Tags": "speech_balloon",
        "Content-Type": "text/plain; charset=utf-8",
      },
      body: "پیام جدید از NIGHTHEX",
    });
    if (!response.ok) throw new Error(`ntfy failed: ${response.status}`);
  }));
  return json({
    ok: true, fcmConfigured: Boolean(serviceAccount), fcmSent, fcmFailed,
    ntfyFallbackSent: ntfyOutcomes.filter((x) => x.status === "fulfilled").length,
    recipients: recipientIds.length,
  });
});
