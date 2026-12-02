import { serve } from "https://deno.land/std@0.224.0/http/server.ts";

const projectUrl = Deno.env.get("SUPABASE_URL")!;
const anonKey = Deno.env.get("SUPABASE_ANON_KEY")!;
const serviceRoleKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;

const headers = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, x-client-info, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

serve(async (req) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers });
  if (req.method !== "POST") return new Response(JSON.stringify({ error: "Method not allowed" }), { status: 405, headers });

  try {
    const { username, password } = await req.json();
    const normalized = String(username ?? "").trim().toLowerCase();
    if (!/^[a-z0-9_.]{3,24}$/.test(normalized) || typeof password !== "string" || !password) {
      return new Response(JSON.stringify({ error: "Invalid username or password" }), { status: 400, headers });
    }

    const profileResponse = await fetch(
      `${projectUrl}/rest/v1/profiles?username=eq.${encodeURIComponent(normalized)}&select=id&limit=1`,
      { headers: { apikey: serviceRoleKey, Authorization: `Bearer ${serviceRoleKey}` } },
    );
    if (!profileResponse.ok) throw new Error("Profile lookup failed");
    const profiles = await profileResponse.json();
    if (!profiles.length) {
      return new Response(JSON.stringify({ error: "Invalid username or password" }), { status: 401, headers });
    }

    const userResponse = await fetch(`${projectUrl}/auth/v1/admin/users/${profiles[0].id}`, {
      headers: { apikey: serviceRoleKey, Authorization: `Bearer ${serviceRoleKey}` },
    });
    if (!userResponse.ok) throw new Error("User lookup failed");
    const user = await userResponse.json();

    const tokenResponse = await fetch(`${projectUrl}/auth/v1/token?grant_type=password`, {
      method: "POST",
      headers: { apikey: anonKey, "Content-Type": "application/json" },
      body: JSON.stringify({ email: user.email, password }),
    });
    const tokenBody = await tokenResponse.json();
    if (!tokenResponse.ok) {
      return new Response(JSON.stringify({ error: "Invalid username or password" }), { status: 401, headers });
    }
    return new Response(JSON.stringify(tokenBody), { status: 200, headers });
  } catch (_error) {
    return new Response(JSON.stringify({ error: "Authentication service error" }), { status: 500, headers });
  }
});
