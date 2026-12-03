import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const BASE = Deno.env.get("SUPABASE_URL")!;
const ANON = Deno.env.get("SUPABASE_ANON_KEY")!;

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") {
    return new Response(JSON.stringify({ error: "Method not allowed" }), { status: 405, headers: cors });
  }

  try {
    const authorization = req.headers.get("Authorization") ?? "";
    if (!authorization.startsWith("Bearer ")) {
      return new Response(JSON.stringify({ error: "يلزم تسجيل الدخول للبحث." }), { status: 401, headers: cors });
    }

    // Validate the signed-in user; profile visibility is controlled by the
    // existing "Profiles are viewable by authenticated users" RLS policy.
    const verified = await fetch(BASE + "/auth/v1/user", {
      headers: { apikey: ANON, Authorization: authorization },
    });
    if (!verified.ok) {
      return new Response(JSON.stringify({ error: "انتهت جلسة الدخول. سجّل الدخول مجدداً." }), { status: 401, headers: cors });
    }

    const body = await req.json();
    const query = String(body.query ?? "").trim().toLowerCase();
    const safeQuery = query.replace(/[%,*()]/g, "").trim();
    if (safeQuery.length < 2) {
      return new Response(JSON.stringify({ users: [] }), { status: 200, headers: cors });
    }
    if (safeQuery.length > 40) {
      return new Response(JSON.stringify({ error: "عبارة البحث طويلة جداً." }), { status: 400, headers: cors });
    }

    const url = new URL(BASE + "/rest/v1/profiles");
    url.searchParams.set("select", "id,username,full_name,avatar_url");
    url.searchParams.set("or", `(username.ilike.*${safeQuery}*,full_name.ilike.*${safeQuery}*)`);
    url.searchParams.set("order", "username.asc");
    url.searchParams.set("limit", "20");

    // Use the caller's authenticated JWT, not a secret API key as a bearer
    // token. This keeps the request within the authenticated RLS policy.
    const response = await fetch(url, {
      headers: { apikey: ANON, Authorization: authorization },
    });
    const raw = await response.text();
    if (!response.ok) {
      console.error("profiles search failed", response.status, raw);
      return new Response(JSON.stringify({ error: "تعذر قراءة ملفات المستخدمين من قاعدة البيانات." }), { status: response.status, headers: cors });
    }
    return new Response(JSON.stringify({ users: JSON.parse(raw) }), { status: 200, headers: cors });
  } catch (error) {
    console.error("user-search", error);
    return new Response(JSON.stringify({ error: "حدث خطأ أثناء البحث. حاول مرة أخرى." }), { status: 500, headers: cors });
  }
});
