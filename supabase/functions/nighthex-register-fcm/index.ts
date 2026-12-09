import "jsr:@supabase/functions-js/edge-runtime.d.ts";
import { createClient } from "npm:@supabase/supabase-js@2";

const json = (data: unknown, status = 200) =>
  new Response(JSON.stringify(data), {
    status,
    headers: { "Content-Type": "application/json" },
  });

Deno.serve(async (req: Request) => {
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);
  const authorization = req.headers.get("Authorization") ?? "";
  const accessToken = authorization.replace(/^Bearer\s+/i, "").trim();
  const apiKey = req.headers.get("apikey") ?? "";
  const supabaseUrl = Deno.env.get("SUPABASE_URL");
  const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!accessToken || !apiKey || !supabaseUrl || !serviceRoleKey) {
    return json({ error: "Authentication required" }, 401);
  }

  const userClient = createClient(supabaseUrl, apiKey, {
    global: { headers: { Authorization: `Bearer ${accessToken}` } },
    auth: { autoRefreshToken: false, persistSession: false },
  });
  const { data: userData, error: userError } = await userClient.auth.getUser(accessToken);
  if (userError || !userData.user) return json({ error: "Invalid session" }, 401);

  let deviceId = "";
  let fcmToken = "";
  try {
    const body = await req.json();
    deviceId = String(body.device_id ?? "").trim();
    fcmToken = String(body.fcm_token ?? "").trim();
  } catch {
    return json({ error: "Invalid request body" }, 400);
  }
  if (deviceId.length < 8 || deviceId.length > 128 ||
      fcmToken.length < 20 || fcmToken.length > 4096) {
    return json({ error: "Invalid device or FCM token" }, 400);
  }

  const admin = createClient(supabaseUrl, serviceRoleKey, {
    auth: { autoRefreshToken: false, persistSession: false },
  });
  const { data: canRegister, error: eligibilityError } = await admin.rpc(
    "can_register_nighthex_fcm",
    { p_user_id: userData.user.id },
  );
  if (eligibilityError || canRegister !== true) {
    return json({ error: "NIGHTHEX channel access is not currently available" }, 403);
  }
  // A token belongs to one account/device only. Remove any stale ownership first.
  const { error: removeError } = await admin.from("nighthex_fcm_tokens")
    .delete().eq("fcm_token", fcmToken).neq("user_id", userData.user.id);
  if (removeError) return json({ error: "Could not rotate device token" }, 502);

  const { error: upsertError } = await admin.from("nighthex_fcm_tokens").upsert({
    user_id: userData.user.id,
    device_id: deviceId,
    fcm_token: fcmToken,
    updated_at: new Date().toISOString(),
  }, { onConflict: "user_id,device_id" });
  if (upsertError) return json({ error: "Could not register device token" }, 502);
  return json({ ok: true });
});
