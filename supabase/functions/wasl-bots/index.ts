import { createClient } from "npm:@supabase/supabase-js@2";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL")!;
const ANON_KEY = Deno.env.get("SUPABASE_ANON_KEY")!;
const SERVICE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const admin = createClient(SUPABASE_URL, SERVICE_KEY, { auth: { persistSession: false } });
const authClient = createClient(SUPABASE_URL, ANON_KEY, { auth: { persistSession: false } });
const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};
function reply(data: unknown, status = 200) { return new Response(JSON.stringify(data), { status, headers: cors }); }
function fail(message: string, status = 400) { return reply({ error: message }, status); }
function cleanBot(row: Record<string, unknown>) {
  return { id: row.id, name: row.name, username: row.username, description: row.description,
    avatar_url: row.avatar_url, public_link: row.public_link, is_verified: row.is_verified,
    enabled: row.enabled, created_at: row.created_at };
}
function randomHex(bytes = 32) {
  const value = new Uint8Array(bytes); crypto.getRandomValues(value);
  return Array.from(value, b => b.toString(16).padStart(2, "0")).join("");
}
async function sha256(value: string) {
  const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return Array.from(new Uint8Array(digest), b => b.toString(16).padStart(2, "0")).join("");
}
function newToken(botId: string) { return `wasl_${botId.replaceAll("-", "")}_${randomHex(32)}`; }
async function signedInUser(req: Request) {
  const header = req.headers.get("Authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7) : "";
  if (!token || token.startsWith("wasl_")) return null;
  const { data, error } = await authClient.auth.getUser(token);
  if (error || !data.user) return null;
  return data.user;
}
async function botFromToken(req: Request) {
  const header = req.headers.get("Authorization") ?? "";
  const token = header.startsWith("Bearer ") ? header.slice(7) : "";
  if (!token.startsWith("wasl_")) return null;
  const { data } = await admin.from("wasl_bot_registry").select("id,owner_id,name,username,description,avatar_url,public_link,is_verified,enabled,created_at")
    .eq("token_hash", await sha256(token)).eq("enabled", true).maybeSingle();
  return data ?? null;
}
function validUsername(value: string) { return /^[a-z0-9_]{3,29}bot$/.test(value); }
function safeUrl(value: unknown) {
  if (typeof value !== "string" || !value.trim()) return null;
  try { const u = new URL(value.trim()); return u.protocol === "https:" ? u.toString() : null; }
  catch { return null; }
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return fail("استخدم POST فقط.", 405);
  try {
    const body = await req.json();
    const action = String(body.action ?? "");
    if (["getMe", "getUpdates", "sendMessage"].includes(action)) {
      const bot = await botFromToken(req);
      if (!bot) return fail("رمز البوت غير صالح أو تم تغييره أو تعطيله.", 401);
      if (action === "getMe") return reply({ ok: true, result: cleanBot(bot) });
      if (action === "getUpdates") {
        const { data, error } = await admin.from("wasl_bot_messages").select("id,user_id,body,created_at")
          .eq("bot_id", bot.id).eq("sender_type", "user").is("delivered_at", null)
          .order("created_at", { ascending: true }).limit(100);
        if (error) throw error;
        const rows = data ?? [];
        if (rows.length) {
          const { error: updateError } = await admin.from("wasl_bot_messages")
            .update({ delivered_at: new Date().toISOString() }).in("id", rows.map(x => x.id));
          if (updateError) throw updateError;
        }
        return reply({ ok: true, result: rows.map(x => ({ update_id: x.id,
          message: { chat: { id: x.user_id }, text: x.body, date: x.created_at } })) });
      }
      const chatId = String(body.chat_id ?? "");
      const text = String(body.text ?? "").trim();
      if (!chatId || !text || text.length > 10000) return fail("chat_id و text مطلوبان.");
      const { data: initiated, error: initiatedError } = await admin.from("wasl_bot_messages")
        .select("id").eq("bot_id", bot.id).eq("user_id", chatId).eq("sender_type", "user").limit(1).maybeSingle();
      if (initiatedError) throw initiatedError;
      if (!initiated) return fail("لا يمكن للبوت مراسلة هذا المستخدم قبل أن يبدأ المستخدم المحادثة.", 403);
      const { data, error } = await admin.from("wasl_bot_messages").insert({
        bot_id: bot.id, user_id: chatId, sender_type: "bot", body: text
      }).select("id,bot_id,user_id,sender_type,body,created_at").single();
      if (error) throw error;
      return reply({ ok: true, result: data });
    }

    const user = await signedInUser(req);
    if (!user) return fail("يجب تسجيل الدخول إلى WASL أولاً.", 401);

    if (action === "search") {
      const q = String(body.query ?? "").trim().replace(/^@/, "").toLowerCase();
      if (q.length < 2) return reply({ bots: [] });
      const { data, error } = await admin.from("wasl_bot_registry")
        .select("id,name,username,description,avatar_url,public_link,is_verified,enabled,created_at")
        .eq("enabled", true).ilike("username", `%${q}%`).order("created_at", { ascending: false }).limit(30);
      if (error) throw error;
      return reply({ bots: (data ?? []).map(cleanBot) });
    }
    if (action === "list") {
      const { data, error } = await admin.from("wasl_bot_registry")
        .select("id,name,username,description,avatar_url,public_link,is_verified,enabled,created_at,token_last4")
        .eq("owner_id", user.id).order("created_at", { ascending: false });
      if (error) throw error;
      return reply({ bots: data ?? [] });
    }
    if (action === "create") {
      const name = String(body.name ?? "").trim();
      const username = String(body.username ?? "").trim().replace(/^@/, "").toLowerCase();
      const description = String(body.description ?? "").trim().slice(0, 300);
      if (name.length < 1 || name.length > 100) return fail("اسم البوت يجب أن يكون بين حرف و100 حرف.");
      if (!validUsername(username)) return fail("اسم المستخدم يجب أن ينتهي بـ bot ويحتوي أحرفاً إنجليزية صغيرة أو أرقاماً أو _ فقط.");
      const id = crypto.randomUUID(); const token = newToken(id);
      const { data, error } = await admin.from("wasl_bot_registry").insert({
        id, owner_id: user.id, name, username, description, enabled: true,
        token_hash: await sha256(token), token_last4: token.slice(-4), token_rotated_at: new Date().toISOString()
      }).select("id,name,username,description,avatar_url,public_link,is_verified,enabled,created_at").single();
      if (error) {
        if (error.code === "23505") return fail("اسم المستخدم مستخدم بالفعل. اختر اسماً آخر.", 409);
        throw error;
      }
      return reply({ bot: cleanBot(data), token, warning: "احفظ الرمز الآن؛ لن يظهر كاملاً مرة أخرى." });
    }
    if (action === "update") {
      const id = String(body.bot_id ?? ""); const patch: Record<string, unknown> = { updated_at: new Date().toISOString() };
      if (body.name !== undefined) {
        const value = String(body.name).trim(); if (!value || value.length > 100) return fail("اسم البوت غير صالح."); patch.name = value;
      }
      if (body.username !== undefined) {
        const value = String(body.username).trim().replace(/^@/, "").toLowerCase();
        if (!validUsername(value)) return fail("اسم المستخدم يجب أن ينتهي بـ bot."); patch.username = value;
      }
      if (body.description !== undefined) patch.description = String(body.description).trim().slice(0, 300);
      if (body.avatar_url !== undefined) {
        const value = safeUrl(body.avatar_url); if (body.avatar_url && !value) return fail("رابط الصورة يجب أن يكون HTTPS."); patch.avatar_url = value;
      }
      if (body.public_link !== undefined) {
        const value = safeUrl(body.public_link); if (body.public_link && !value) return fail("الرابط يجب أن يبدأ بـ https://"); patch.public_link = value;
      }
      const { data, error } = await admin.from("wasl_bot_registry").update(patch).eq("id", id).eq("owner_id", user.id)
        .select("id,name,username,description,avatar_url,public_link,is_verified,enabled,created_at").single();
      if (error) {
        if (error.code === "23505") return fail("اسم المستخدم مستخدم بالفعل.", 409);
        if (error.code === "PGRST116") return fail("لم يتم العثور على البوت أو لا تملك صلاحية تعديله.", 404);
        throw error;
      }
      return reply({ bot: cleanBot(data) });
    }
    if (action === "delete") {
      const id = String(body.bot_id ?? "");
      const { data, error } = await admin.from("wasl_bot_registry").delete().eq("id", id).eq("owner_id", user.id).select("id").maybeSingle();
      if (error) throw error; if (!data) return fail("لم يتم العثور على البوت أو لا تملك صلاحية حذفه.", 404);
      return reply({ ok: true });
    }
    if (action === "rotate_token") {
      const id = String(body.bot_id ?? ""); const token = newToken(id);
      const { data, error } = await admin.from("wasl_bot_registry").update({
        token_hash: await sha256(token), token_last4: token.slice(-4),
        token_rotated_at: new Date().toISOString(), updated_at: new Date().toISOString()
      }).eq("id", id).eq("owner_id", user.id).select("id").maybeSingle();
      if (error) throw error; if (!data) return fail("لم يتم العثور على البوت أو لا تملك صلاحية تدوير الرمز.", 404);
      return reply({ token, warning: "تم إبطال الرمز السابق. احفظ الرمز الجديد الآن." });
    }
    if (action === "chat_send" || action === "chat_history") {
      const botId = String(body.bot_id ?? "");
      const { data: bot, error: botError } = await admin.from("wasl_bot_registry").select("id,enabled")
        .eq("id", botId).eq("enabled", true).maybeSingle();
      if (botError) throw botError; if (!bot) return fail("هذا البوت غير متاح.", 404);
      if (action === "chat_send") {
        const message = String(body.text ?? "").trim(); if (!message || message.length > 10000) return fail("اكتب رسالة صحيحة.");
        const { data, error } = await admin.from("wasl_bot_messages").insert({
          bot_id: botId, user_id: user.id, sender_type: "user", body: message
        }).select("id,bot_id,user_id,sender_type,body,created_at").single();
        if (error) throw error; return reply({ message: data });
      }
      const { data, error } = await admin.from("wasl_bot_messages").select("id,bot_id,user_id,sender_type,body,created_at")
        .eq("bot_id", botId).eq("user_id", user.id).order("created_at", { ascending: false }).limit(200);
      if (error) throw error; return reply({ messages: (data ?? []).reverse() });
    }
    return fail("أمر غير معروف.");
  } catch (error) {
    console.error("wasl-bots error", error);
    return fail(error instanceof Error ? error.message : "حدث خطأ غير متوقع.", 500);
  }
});
