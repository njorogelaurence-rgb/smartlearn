interface Env { DB: any }
const enc = new TextEncoder();
const hex = (b: ArrayBuffer | Uint8Array) =>
  [...new Uint8Array(b as ArrayBuffer)].map((x) => x.toString(16).padStart(2, "0")).join("");
const random = () => hex(crypto.getRandomValues(new Uint8Array(32)));
const sha = async (s: string) => hex(await crypto.subtle.digest("SHA-256", enc.encode(s)));
async function hash(password: string, salt: string) {
  const key = await crypto.subtle.importKey("raw", enc.encode(password), "PBKDF2", false, ["deriveBits"]);
  return hex(await crypto.subtle.deriveBits(
    { name: "PBKDF2", hash: "SHA-256", salt: enc.encode(salt), iterations: 100000 }, key, 256));
}
const reply = (body: unknown, status = 200) => Response.json(body, { status });
const fail = (error: string, status = 400) => reply({ error }, status);

async function session(env: Env, userId: number, fullName: string) {
  const token = random();
  await env.DB.prepare("INSERT INTO sessions VALUES (?,?,?)")
    .bind(await sha(token), userId, Date.now() + 7 * 86400000).run();
  return reply({ token, fullName });
}

async function handle(req: Request, env: Env): Promise<Response> {
  const route = req.method + " " + new URL(req.url).pathname;
  if (route === "GET /api/health") return reply({ status: "ok" });

  if (route === "POST /api/auth/register" || route === "POST /api/auth/login") {
    const ip = req.headers.get("CF-Connecting-IP") ?? "local";
    const since = Date.now() - 15 * 60000;
    const tries = await env.DB.prepare("SELECT COUNT(*) AS n FROM auth_attempts WHERE ip=? AND at>?")
      .bind(ip, since).first();
    if (tries.n >= 20) return fail("Too many attempts. Try again in 15 minutes.", 429);
    await env.DB.prepare("INSERT INTO auth_attempts VALUES (?,?)").bind(ip, Date.now()).run();

    const b: any = await req.json().catch(() => null);
    const text = (v: unknown) => (typeof v === "string" ? v.trim() : "");
    const password = typeof b?.password === "string" ? b.password : "";

    if (route.endsWith("login")) {
      const id = text(b?.identifier);
      const u = await env.DB.prepare(
        "SELECT u.id, u.password_hash, u.salt, p.full_name FROM users u JOIN student_profiles p ON p.user_id=u.id WHERE u.email=? OR p.reg_number=?")
        .bind(id.toLowerCase(), id).first();
      if (!u || (await hash(password, u.salt)) !== u.password_hash)
        return fail("Wrong login details.", 401);
      return session(env, u.id, u.full_name);
    }

    const name = text(b?.fullName), email = text(b?.email).toLowerCase();
    const phone = text(b?.phone), reg = text(b?.regNumber) || null;
    if (name.length < 3 || name.length > 100 || !/^[^@\s]+@[^@\s]+\.[^@\s]+$/.test(email) ||
        !/^\+?\d{9,15}$/.test(phone) || password.length < 8 || password.length > 128)
      return fail("Check your details and try again.");
    const taken = await env.DB.prepare(
      "SELECT 1 FROM users WHERE email=? UNION SELECT 1 FROM student_profiles WHERE reg_number=?")
      .bind(email, reg).first();
    if (taken) return fail("That email or registration number is already registered.", 409);
    const salt = random();
    await env.DB.batch([
      env.DB.prepare("INSERT INTO users (email,password_hash,salt) VALUES (?,?,?)")
        .bind(email, await hash(password, salt), salt),
      env.DB.prepare("INSERT INTO student_profiles (user_id,full_name,phone,reg_number) VALUES (last_insert_rowid(),?,?,?)")
        .bind(name, phone, reg),
    ]);
    const u = await env.DB.prepare("SELECT id FROM users WHERE email=?").bind(email).first();
    return session(env, u.id, name);
  }

  const token = req.headers.get("Authorization")?.replace("Bearer ", "") ?? "";
  const tokenHash = await sha(token);
  const me = await env.DB.prepare(
    "SELECT s.user_id, p.full_name FROM sessions s JOIN student_profiles p ON p.user_id=s.user_id WHERE s.token_hash=? AND s.expires_at>?")
    .bind(tokenHash, Date.now()).first();
  if (route === "GET /api/students/profile")
    return me ? reply({ fullName: me.full_name }) : fail("Please sign in again.", 401);
  if (route === "POST /api/auth/logout") {
    await env.DB.prepare("DELETE FROM sessions WHERE token_hash=?").bind(tokenHash).run();
    return reply({ ok: true });
  }
  if (new URL(req.url).pathname.startsWith("/api/courses")) {
    if (!me) return fail("Please sign in again.", 401);
    const [, , , id, action] = new URL(req.url).pathname.split("/");
    const list = "SELECT c.*, EXISTS(SELECT 1 FROM course_enrolments e WHERE e.course_id=c.id AND e.user_id=?) AS enrolled FROM courses c";
    if (req.method === "GET" && !id)
      return reply((await env.DB.prepare(list + " ORDER BY c.title").bind(me.user_id).all()).results);
    const course = await env.DB.prepare(list + " WHERE c.id=?").bind(me.user_id, Number(id)).first();
    if (!course) return fail("Course not found.", 404);
    if (req.method === "GET" && !action) {
      const m = await env.DB.prepare("SELECT title FROM course_modules WHERE course_id=? ORDER BY position").bind(course.id).all();
      return reply({ ...course, modules: m.results.map((x: any) => x.title) });
    }
    if (req.method === "POST" && action === "enrol") {
      await env.DB.prepare("INSERT OR IGNORE INTO course_enrolments (user_id,course_id) VALUES (?,?)").bind(me.user_id, course.id).run();
      return reply({ ok: true });
    }
  }
  return fail("Not found", 404);
}

export default {
  fetch: (req: Request, env: Env) => handle(req, env).catch((e) => {
    console.error(e);
    return fail("Something went wrong.", 500);
  }),
};
