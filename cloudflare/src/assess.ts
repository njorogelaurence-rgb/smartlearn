const reply = (b: unknown, status = 200) => Response.json(b, { status });
const fail = (error: string, status = 400) => reply({ error }, status);

export async function assess(req: Request, env: any, me: any): Promise<Response | null> {
  const p = new URL(req.url).pathname.split("/").slice(2);
  if (p[0] !== "units" && p[0] !== "trainer") return null;
  if (!me) return fail("Please sign in again.", 401);
  const q = (sql: string, ...v: any[]) => env.DB.prepare(sql).bind(...v);
  const all = async (sql: string, ...v: any[]) => (await q(sql, ...v).all()).results;
  const body: any = req.method === "POST" ? await req.json().catch(() => ({})) : {};

  if (p[0] === "units") {
    const id = Number(p[1]);
    const unit = await q("SELECT m.notes FROM course_modules m JOIN module_registrations r ON r.course_id=m.course_id AND r.module_no=CAST(substr(m.title,8) AS INTEGER) WHERE m.id=? AND r.user_id=?", id, me.user_id).first();
    if (!unit) return fail("Register this module first.", 403);
    const rows = await all("SELECT * FROM questions WHERE unit_id=? ORDER BY id", id);
    const done = await q("SELECT score, total FROM attempts WHERE user_id=? AND unit_id=?", me.user_id, id).first();
    if (req.method === "GET")
      return reply({ notes: unit.notes, result: done, questions: rows.map((x: any) => ({ id: x.id, text: x.text, options: [x.a, x.b, x.c, x.d] })) });
    if (done) return fail("You have already done this assessment.", 409);
    if (!rows.length) return fail("No questions yet.");
    const score = rows.filter((x: any) => body.answers?.[x.id] === x.correct).length;
    await q("INSERT INTO attempts (user_id,unit_id,score,total) VALUES (?,?,?,?)", me.user_id, id, score, rows.length).run();
    return reply({ score, total: rows.length });
  }

  if (me.role_id !== 2) return fail("Trainers only.", 403);
  if (p[1] === "questions" && req.method === "DELETE") {
    await q("DELETE FROM questions WHERE id=?", Number(p[2])).run();
    return reply({ ok: true });
  }
  const id = Number(p[2]);
  if (!p[2]) return reply(await all("SELECT m.id, c.title AS course, m.title FROM course_modules m JOIN courses c ON c.id=m.course_id ORDER BY c.title, m.position"));
  if (p[3] === "notes") {
    await q("UPDATE course_modules SET notes=? WHERE id=? OR (title LIKE '%Digital literacy' AND (SELECT title FROM course_modules WHERE id=?) LIKE '%Digital literacy')", String(body.notes ?? "").slice(0, 20000), id, id).run();
    return reply({ ok: true });
  }
  if (p[3] === "questions") {
    const o = [0, 1, 2, 3].map((i) => String(body.options?.[i] ?? "").trim());
    const text = String(body.text ?? "").trim(), c = Number(body.correct);
    if (!text || !o[0] || !o[1] || !o[c]) return fail("Enter the question, options A and B, and a filled correct answer.");
    await q("INSERT INTO questions (unit_id,text,a,b,c,d,correct) VALUES (?,?,?,?,?,?,?)", id, text, ...o, c).run();
    return reply({ ok: true });
  }
  return reply({
    ...(await q("SELECT notes FROM course_modules WHERE id=?", id).first()),
    questions: await all("SELECT id, text FROM questions WHERE unit_id=? ORDER BY id", id),
    results: await all("SELECT p.full_name AS name, t.score, t.total FROM attempts t JOIN student_profiles p ON p.user_id=t.user_id WHERE t.unit_id=? ORDER BY p.full_name", id),
  });
}

export const page = `<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>SmartLearn Trainer</title>
<style>body{font-family:system-ui;background:#F5F7FA;color:#172B4D;max-width:700px;margin:auto;padding:16px}header{background:linear-gradient(120deg,#123B70,#00BCD4);color:#fff;padding:20px;border-radius:16px}input,select,textarea,button{font:inherit;width:100%;box-sizing:border-box;padding:10px;margin:4px 0;border-radius:8px;border:1px solid #bbc}button{background:#123B70;color:#fff}section{background:#fff;padding:14px;border-radius:14px;margin-top:12px}</style>
<header><h2>🎓 SmartLearn Trainer</h2></header>
<section id="in"><input id="email" placeholder="Email"><input id="pw" type="password" placeholder="Password"><button onclick="login()">Sign in</button></section>
<div id="app" hidden>
<section><select id="unit" onchange="load()"></select></section>
<section><h3>📘 Notes</h3><textarea id="notes" rows="8"></textarea><button onclick="act('notes',{notes:notes.value})">Save notes</button></section>
<section><h3>📕 PDF chapters</h3><input id="ct" placeholder="Title, e.g. Chapter 1"><input id="pdf" type="file" accept="application/pdf"><button onclick="upload()">Upload (starts locked)</button><div id="chs"></div></section>
<section><h3>📝 New question</h3><textarea id="text" placeholder="Question"></textarea><input class="o" placeholder="Option A (e.g. True)"><input class="o" placeholder="Option B (e.g. False)"><input class="o" placeholder="Option C (optional)"><input class="o" placeholder="Option D (optional)">Correct answer<select id="correct"><option value="0">A<option value="1">B<option value="2">C<option value="3">D</select><button onclick="add()">Add question</button></section>
<section><h3>Questions</h3><div id="qs"></div></section><section><h3>📊 Results</h3><div id="res"></div></section></div>
<script>
let token='';const $=id=>document.getElementById(id);
async function api(path,method='GET',body){const r=await fetch('/api/'+path,{method,headers:{Authorization:'Bearer '+token},body:body&&JSON.stringify(body)});const j=await r.json();if(!r.ok){alert(j.error);throw j}return j}
async function login(){token=(await api('auth/login','POST',{identifier:$('email').value,password:$('pw').value})).token;
for(const u of await api('trainer/units'))$('unit').add(new Option(u.course+' - '+u.title,u.id));$('in').hidden=true;$('app').hidden=false;load()}
function line(box,t){const d=document.createElement('p');d.textContent=t;$(box).append(d);return d}
async function load(){const u=await api('trainer/units/'+$('unit').value);$('notes').value=u.notes;chapters();$('qs').textContent='';$('res').textContent='';
for(const q of u.questions){const b=document.createElement('button');b.textContent='Delete';b.onclick=async()=>{await api('trainer/questions/'+q.id,'DELETE');load()};line('qs',q.text).append(b)}
for(const r of u.results)line('res',r.name+': '+r.score+'/'+r.total+' ('+Math.round(100*r.score/r.total)+'%)')}
async function chapters(){const list=await api('trainer/units/'+$('unit').value+'/chapters');$('chs').textContent='';
for(const c of list){const row=line('chs',(c.locked?'🔒 ':'🔓 ')+c.title);for(const [label,m] of [[c.locked?'Unlock':'Lock','POST'],['Delete','DELETE']]){const b=document.createElement('button');b.textContent=label;b.onclick=async()=>{if(m==='DELETE'&&b.textContent!=='Tap again to delete'){b.textContent='Tap again to delete';return}await api('trainer/chapters/'+c.id,m);chapters()};row.append(b)}}}
async function upload(){const f=$('pdf').files[0];if(!f)return alert('Choose a PDF');if(f.size>5e6)return alert('Choose a PDF of 5 MB or less');const data=await new Promise(ok=>{const rd=new FileReader();rd.onload=()=>ok(rd.result.split(',')[1]);rd.readAsDataURL(f)});const r=await fetch('/api/trainer/units/'+$('unit').value+'/chapters?title='+encodeURIComponent($('ct').value),{method:'POST',headers:{Authorization:'Bearer '+token},body:data});const j=await r.json();alert(r.ok?'Uploaded':j.error);$('pdf').value='';$('ct').value='';chapters()}
async function act(what,body){await api('trainer/units/'+$('unit').value+'/'+what,'POST',body);alert('Saved');load()}
async function add(){const o=[...document.querySelectorAll('.o')];await act('questions',{text:$('text').value,options:o.map(i=>i.value),correct:+$('correct').value});$('text').value='';o.forEach(i=>i.value='')}
</script>`;
