const reply = (b: unknown, status = 200) => Response.json(b, { status });

export async function alerts(req: Request, env: any, me: any): Promise<Response | null> {
  const path = new URL(req.url).pathname;
  if (!["/api/alerts", "/api/alerts/read", "/api/trainer/alerts"].includes(path)) return null;
  if (!me) return reply({ error: "Please sign in again." }, 401);
  const q = (sql: string, ...v: any[]) => env.DB.prepare(sql).bind(...v);
  if (path === "/api/trainer/alerts") {
    if (me.role_id !== 2) return reply({ error: "Trainers only." }, 403);
    const b: any = await req.json().catch(() => ({}));
    const text = String(b.message ?? "").trim().slice(0, 500);
    if (!text) return reply({ error: "Type a message first." }, 400);
    await q("INSERT INTO alerts (message) VALUES (?)", "📢 " + text).run();
    return reply({ ok: true });
  }
  if (path === "/api/alerts/read") {
    await q("INSERT OR REPLACE INTO alert_seen (user_id,last_id) SELECT ?, COALESCE(MAX(id),0) FROM alerts", me.user_id).run();
    return reply({ ok: true });
  }
  // announcements go to everyone; unit alerts only to students registered for that unit
  const r = await q(`SELECT a.id, a.message, datetime(a.created_at,'+3 hours') AS time, u.unit_id AS unitId,
    a.id > COALESCE((SELECT last_id FROM alert_seen WHERE user_id=?1),0) AS fresh FROM alerts a
    LEFT JOIN (SELECT iif(m.title LIKE '%Digital literacy','DL',CAST(m.id AS TEXT)) AS k, MIN(m.id) AS unit_id FROM course_modules m
      JOIN module_registrations r ON r.course_id=m.course_id AND r.module_no=CAST(substr(m.title,8) AS INTEGER)
      WHERE r.user_id=?1 GROUP BY k) u ON u.k=a.unit_key
    WHERE a.unit_key IS NULL OR u.unit_id IS NOT NULL ORDER BY a.id DESC LIMIT 30`, me.user_id).all();
  return reply(r.results);
}
