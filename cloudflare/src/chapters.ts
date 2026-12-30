const reply = (b: unknown, status = 200) => Response.json(b, { status });
const fail = (error: string, status = 400) => reply({ error }, status);
// Digital literacy is one shared unit across all courses
const KEY = "CASE WHEN m.title LIKE '%Digital literacy' THEN 'DL' ELSE CAST(m.id AS TEXT) END";

export async function chapters(req: Request, env: any, me: any): Promise<Response | null> {
  const url = new URL(req.url), p = url.pathname.split("/").slice(2);
  const unitList = p[0] === "units" && p[2] === "chapters";
  const file = p[0] === "chapters" && p[2] === "file";
  const upload = p[0] === "trainer" && p[1] === "units" && p[3] === "chapters";
  const manage = p[0] === "trainer" && p[1] === "chapters";
  if (!unitList && !file && !upload && !manage) return null;
  if (!me) return fail("Please sign in again.", 401);
  const trainer = me.role_id === 2;
  if ((upload || manage) && !trainer) return fail("Trainers only.", 403);
  const q = (sql: string, ...v: any[]) => env.DB.prepare(sql).bind(...v);
  const registered = (key: string) => q(`SELECT 1 FROM course_modules m JOIN module_registrations r ON r.course_id=m.course_id AND r.module_no=CAST(substr(m.title,8) AS INTEGER) WHERE r.user_id=? AND ${KEY}=?`, me.user_id, key).first();

  if (unitList || upload) {
    const u = await q(`SELECT ${KEY} AS k FROM course_modules m WHERE m.id=?`, Number(unitList ? p[1] : p[2])).first();
    if (!u) return fail("Unit not found.", 404);
    if (req.method === "GET") {
      if (!trainer && !(await registered(u.k))) return fail("Register this module first.", 403);
      const r = await q("SELECT id, title, locked FROM chapters WHERE unit_key=? AND (locked=0 OR ?=1) ORDER BY id", u.k, trainer ? 1 : 0).all();
      return reply(r.results);
    }
    const data = await req.text(); // the PDF as base64 text, kept in D1 (free, no R2 needed)
    if (data.length > 6_700_000 || !data.startsWith("JVBER")) return fail("Choose a PDF of 5 MB or less.");
    const key = crypto.randomUUID();
    const parts = [];
    for (let i = 0; i * 900_000 < data.length; i++)
      parts.push(q("INSERT INTO file_chunks VALUES (?,?,?)", key, i, data.slice(i * 900_000, (i + 1) * 900_000)));
    await env.DB.batch(parts);
    await q("INSERT INTO chapters (unit_key,title,file_key) VALUES (?,?,?)", u.k, (url.searchParams.get("title") || "Chapter").slice(0, 100), key).run();
    return reply({ ok: true });
  }

  const c = await q("SELECT * FROM chapters WHERE id=?", Number(file ? p[1] : p[2])).first();
  if (!c) return fail("Chapter not found.", 404);
  if (file) {
    if (!trainer && (c.locked || !(await registered(c.unit_key)))) return fail("This chapter is locked.", 403);
    const r = await q("SELECT data FROM file_chunks WHERE file_key=? ORDER BY part", c.file_key).all();
    if (!r.results.length) return fail("File not found.", 404);
    return new Response(r.results.map((x: any) => x.data).join(""), { headers: { "Content-Type": "text/plain", "Cache-Control": "no-store" } });
  }
  if (req.method === "DELETE") {
    await q("DELETE FROM file_chunks WHERE file_key=?", c.file_key).run();
    await q("DELETE FROM chapters WHERE id=?", c.id).run();
  } else await q("UPDATE chapters SET locked=1-locked WHERE id=?", c.id).run();
  return reply({ ok: true });
}
