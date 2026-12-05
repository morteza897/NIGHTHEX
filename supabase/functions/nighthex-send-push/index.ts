import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";
import { importPKCS8, SignJWT } from "npm:jose@5.9.6";

const json = (data: unknown, status = 200) =>
  new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json" },
  });

async function firebaseAccessToken(serviceAccount: {
  client_email: string;
  private_key: string;
  token_uri?: string;
}) {
  const now = Math.floor(Date.now() / 1000);
  const key = await importPKCS8(
    serviceAccount.private_key.replace(/\\n/g, "\n"),
    "RS256",
  );
  const assertion = await new SignJWT({
    scope: "https://www.googleapis.com/auth/firebase.messaging",
  })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(serviceAccount.client_email)
    .setSubject(serviceAccount.client_email)
    .setAudience(serviceAccount.token_uri ?? "https://oauth2.googleapis.com/token")
    .setIssuedAt(now)
    .setExpirationTime(now + 3600)
    .sign(key);

  const response = await fetch(
    serviceAccount.token_uri ?? "https://oauth2.googleapis.com/token",
    {
      method: "POST",
      headers: { "Content-Type": "application/x-www-form-urlencoded" },
      body: new URLSearchParams({
        grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
        assertion,
      }),
    },
  );
  if (!response.ok) throw new Error("Firebase OAuth exchange failed");
  const data = await response.json();
  return data.access_token as string;
}

Deno.serve(async (req: Request) => {
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  const serviceAccountRaw = Deno.env.get("FIREBASE_SERVICE_ACCOUNT_JSON");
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

  if (!serviceAccountRaw) {
    return json({ error: "Firebase service account is not configured yet" }, 503);
  }

  let postId: string;
  try {
    const body = await req.json();
    postId = String(body.post_id ?? "");
    if (!/^[0-9a-f-]{36}$/i.test(postId)) throw new Error("invalid id");
  } catch {
    return json({ error: "Invalid post id" }, 400);
  }

  let serviceAccount: {
    project_id: string;
    client_email: string;
    private_key: string;
    token_uri?: string;
  };
  try {
    serviceAccount = JSON.parse(serviceAccountRaw);
    if (
      !serviceAccount.project_id ||
      !serviceAccount.client_email ||
      !serviceAccount.private_key
    ) throw new Error("incomplete service account");
  } catch {
    return json({ error: "Firebase service account secret is invalid" }, 503);
  }

  const { data: post, error: postError } = await admin
    .from("channel_posts")
    .select("id,author_id,body,attachment_name,channel_id,channels(name)")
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

  const { data: tokens, error: tokenError } = await admin
    .from("nighthex_push_tokens")
    .select("user_id,fcm_token")
    .in("user_id", recipientIds);
  if (tokenError) return json({ error: "Could not load device tokens" }, 502);
  if (!tokens?.length) return json({ ok: true, sent: 0, recipients: recipientIds.length });

  const { data: sender } = await admin
    .from("user_profiles")
    .select("display_name,username")
    .eq("id", post.author_id)
    .maybeSingle();

  const title = String(sender?.display_name || sender?.username || "NIGHTHEX").slice(0, 80);
  const messageBody = String(post.body || "").trim();
  const body = (messageBody || (post.attachment_name ? "پیوست جدید" : "پیام جدید")).slice(0, 180);

  let accessToken: string;
  try {
    accessToken = await firebaseAccessToken(serviceAccount);
  } catch {
    return json({ error: "Could not authenticate with Firebase" }, 502);
  }

  const results = await Promise.allSettled(tokens.map(async (device) => {
    const response = await fetch(
      `https://fcm.googleapis.com/v1/projects/${serviceAccount.project_id}/messages:send`,
      {
        method: "POST",
        headers: {
          Authorization: `Bearer ${accessToken}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          message: {
            token: device.fcm_token,
            data: {
              title,
              body,
              post_id: String(post.id),
              channel: "NIGHTHEX",
            },
            android: {
              priority: "HIGH",
              ttl: "86400s",
            },
          },
        }),
      },
    );
    if (!response.ok) {
      const errorText = await response.text();
      throw new Error(`FCM send failed: ${response.status} ${errorText.slice(0, 300)}`);
    }
  }));

  const sent = results.filter((result) => result.status === "fulfilled").length;
  const failed = results.length - sent;
  return json({ ok: true, sent, failed, recipients: recipientIds.length });
});
