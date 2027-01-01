const reply = (b: unknown, status = 200) => Response.json(b, { status });
const fail = (error: string, status = 400) => reply({ error }, status);

export async function profile(req: Request, env: any, me: any): Promise<Response | null> {
  const path = new URL(req.url).pathname, unit = path.match(/^\/api\/units\/(\d+)(\/done)?$/);
  if (!unit && !["/api/me", "/api/progress", "/api/trainer/students", "/api/admin/role", "/api/admin/pending"].includes(path)) return null;
  if (!me) return fail("Please sign in again.", 401);
  const q = (sql: string, ...v: any[]) => env.DB.prepare(sql).bind(...v);
  const body: any = req.method === "POST" ? await req.clone().json().catch(() => ({})) : {};
  if (unit) {
    if (unit[2]) await q("INSERT INTO unit_progress (user_id,unit_id,done) SELECT ?,id,1 FROM course_modules WHERE id=? ON CONFLICT(user_id,unit_id) DO UPDATE SET done=1", me.user_id, Number(unit[1])).run();
    else if (req.method === "GET") await q("INSERT OR IGNORE INTO unit_progress (user_id,unit_id) SELECT ?,id FROM course_modules WHERE id=?", me.user_id, Number(unit[1])).run();
    return unit[2] ? reply({ ok: true }) : null;
  }
  if (path === "/api/progress") {
    const r = await q(`SELECT m.id, COALESCE(p.done,0) AS done,
      iif(p.done=1, iif(EXISTS(SELECT 1 FROM questions x WHERE x.unit_id=m.id),60,100), iif(p.user_id IS NULL,0,10))
      + iif(a.user_id IS NULL,0,40) AS percent FROM module_registrations r
      JOIN course_modules m ON m.course_id=r.course_id AND r.module_no=CAST(substr(m.title,8) AS INTEGER)
      LEFT JOIN unit_progress p ON p.unit_id=m.id AND p.user_id=r.user_id
      LEFT JOIN attempts a ON a.unit_id=m.id AND a.user_id=r.user_id WHERE r.user_id=?`, me.user_id).all();
    return reply(r.results.map((x: any) => ({ ...x, percent: Math.min(x.percent, 100) })));
  }
  if (path === "/api/trainer/students") {
    if (me.role_id !== 2) return fail("Trainers only.", 403);
    const r = await q("SELECT p.full_name AS name, p.reg_number AS reg, p.phone, c.title AS course, p.module_no AS module, p.intake, p.gender, p.emergency FROM student_profiles p JOIN users u ON u.id=p.user_id LEFT JOIN courses c ON c.id=p.course_id WHERE u.role_id=1 ORDER BY c.title, p.full_name").all();
    return reply(r.results);
  }
  if (path === "/api/admin/pending") {
    if (!me.admin) return fail("Administrators only.", 403);
    return reply((await q("SELECT u.email, p.full_name AS name FROM users u JOIN student_profiles p ON p.user_id=u.id WHERE u.wants_trainer=1").all()).results);
  }
  if (path === "/api/admin/role") {
    if (!me.admin) return fail("Administrators only.", 403);
    const role = Number(body.role);
    if (![1, 2, 3].includes(role)) return fail("Choose a role.");
    const r = await q("UPDATE users SET role_id=?, wants_trainer=0 WHERE email=? AND id<>?", role, String(body.email ?? "").trim().toLowerCase(), me.user_id).run();
    return r.meta?.changes === 0 ? fail("No other account has that email.", 404) : reply({ ok: true });
  }
  if (req.method === "POST") {
    const t = (v: unknown) => String(v ?? "").trim().slice(0, 60);
    const course = Number(body.courseId), module = Number(body.module), reg = t(body.regNumber);
    const found = await q("SELECT 1 FROM course_modules WHERE course_id=? AND title LIKE ?", course, `Module ${module}:%`).first();
    if (!reg || !t(body.intake) || !found) return fail("Enter the admission number, course, a module that the course has, and intake.");
    if (await q("SELECT 1 FROM student_profiles WHERE reg_number=? AND user_id<>?", reg, me.user_id).first()) return fail("That admission number is already used.", 409);
    await env.DB.batch([
      q("UPDATE student_profiles SET reg_number=?, course_id=?, module_no=?, intake=?, gender=?, emergency=? WHERE user_id=?", reg, course, module, t(body.intake), t(body.gender), t(body.emergency), me.user_id),
      q("INSERT OR IGNORE INTO course_enrolments (user_id,course_id) VALUES (?,?)", me.user_id, course),
      q("INSERT OR IGNORE INTO module_registrations (user_id,course_id,module_no) VALUES (?,?,?)", me.user_id, course, module),
    ]);
    return reply({ ok: true });
  }
  return reply(await q(`SELECT p.full_name AS fullName, u.email, p.phone, COALESCE(p.reg_number,'') AS regNumber, COALESCE(p.course_id,0) AS courseId,
    COALESCE(c.title,'') AS course, COALESCE(p.module_no,0) AS module, p.intake, p.gender, p.emergency, u.role_id AS role
    FROM student_profiles p JOIN users u ON u.id=p.user_id LEFT JOIN courses c ON c.id=p.course_id WHERE u.id=?`, me.user_id).first());
}
