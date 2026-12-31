const reply = (b: unknown, status = 200) => Response.json(b, { status });
const fail = (error: string, status = 400) => reply({ error }, status);

export async function assess(req: Request, env: any, me: any): Promise<Response | null> {
  const p = new URL(req.url).pathname.split("/").slice(2);
  if (p[0] !== "units" && p[0] !== "trainer") return null;
  if (!me) return fail("Please sign in again.", 401);
  const q = (sql: string, ...v: any[]) => env.DB.prepare(sql).bind(...v);
  const all = async (sql: string, ...v: any[]) => (await q(sql, ...v).all()).results;
  const body: any = req.method === "POST" ? await req.json().catch(() => ({})) : {};

  // marks the saved answers once; used on submit and when time has run out
  const finish = async (user: number, unit: number, saved: string) => {
    const rows = await all("SELECT id, correct FROM questions WHERE unit_id=?", unit), ans = JSON.parse(saved);
    const score = rows.filter((x: any) => ans[x.id] === x.correct).length;
    await q("INSERT OR IGNORE INTO attempts (user_id,unit_id,score,total) VALUES (?,?,?,?)", user, unit, score, rows.length).run();
  };
  if (p[0] === "units") {
    const id = Number(p[1]);
    const unit = await q("SELECT m.notes, m.minutes, m.class_link FROM course_modules m JOIN module_registrations r ON r.course_id=m.course_id AND r.module_no=CAST(substr(m.title,8) AS INTEGER) WHERE m.id=? AND r.user_id=?", id, me.user_id).first();
    if (!unit) return fail("Register this module first.", 403);
    const rows = await all("SELECT * FROM questions WHERE unit_id=?", id);
    const attempt = () => q("SELECT score, total FROM attempts WHERE user_id=? AND unit_id=?", me.user_id, id).first();
    const start = () => q("SELECT ends_at, answers FROM exam_starts WHERE user_id=? AND unit_id=?", me.user_id, id).first();
    let done = await attempt(), run = await start();
    if (!done && run && Date.now() > run.ends_at) { await finish(me.user_id, id, run.answers); done = await attempt(); }
    if (req.method === "POST" && p[2] === "retry") {
      await env.DB.batch([q("DELETE FROM attempts WHERE user_id=? AND unit_id=?", me.user_id, id), q("DELETE FROM exam_starts WHERE user_id=? AND unit_id=?", me.user_id, id)]);
      return reply({ ok: true });
    }
    if (req.method === "POST") {
      if (done) return fail("This assessment is already submitted.", 409);
      if (p[2] === "start") {
        if (!rows.length) return fail("No questions yet.");
        await q("INSERT OR IGNORE INTO exam_starts (user_id,unit_id,ends_at) VALUES (?,?,?)", me.user_id, id, Date.now() + unit.minutes * 60000).run();
        return reply({ ok: true });
      }
      if (!run) return fail("Start the assessment first.");
      const answers = JSON.stringify(body.answers ?? {}).slice(0, 5000);
      await q("UPDATE exam_starts SET answers=? WHERE user_id=? AND unit_id=?", answers, me.user_id, id).run();
      if (p[2] !== "save") await finish(me.user_id, id, answers);
      return reply({ ok: true });
    }
    // same order for one student on reload, different between students
    const mix = (n: number) => Math.imul(n * 7919 + me.user_id * 104729 + 17, 2654435761) >>> 0;
    const running = !done && !!run;
    return reply({
      notes: running ? "" : unit.notes, link: unit.class_link, result: done, minutes: unit.minutes, count: rows.length,
      seconds: running ? Math.ceil((run.ends_at - Date.now()) / 1000) : 0, saved: running ? JSON.parse(run.answers) : {},
      questions: !running ? [] : rows.sort((x: any, y: any) => mix(x.id) - mix(y.id)).map((x: any) => ({
        id: x.id, text: x.text,
        options: [x.a, x.b, x.c, x.d].map((text, i) => ({ i, text })).filter((o) => o.text).sort((m, n) => mix(x.id * 10 + m.i) - mix(x.id * 10 + n.i)),
      })),
    });
  }

  if (me.role_id !== 2) return fail("Trainers only.", 403);
  if (p[1] === "questions" && req.method === "DELETE") {
    await q("DELETE FROM questions WHERE id=?", Number(p[2])).run();
    return reply({ ok: true });
  }
  const id = Number(p[2]);
  if (!p[2]) return reply(await all("SELECT m.id, c.title AS course, m.title FROM course_modules m JOIN courses c ON c.id=m.course_id ORDER BY c.title, m.position"));
  if (p[3] === "settings") {
    const link = String(body.link ?? "").trim(), minutes = Math.min(Math.max(Math.round(Number(body.minutes)) || 60, 1), 300);
    if (link && !link.startsWith("https://")) return fail("The class link must start with https://");
    await q("UPDATE course_modules SET minutes=?, class_link=? WHERE id=?", minutes, link, id).run();
    return reply({ ok: true });
  }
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
  for (const r of await all("SELECT user_id, answers FROM exam_starts WHERE unit_id=? AND ends_at<?", id, Date.now()))
    await finish(r.user_id, id, r.answers);
  return reply({
    absent: await all("SELECT p.full_name AS name FROM course_modules m JOIN module_registrations r ON r.course_id=m.course_id AND r.module_no=CAST(substr(m.title,8) AS INTEGER) JOIN student_profiles p ON p.user_id=r.user_id WHERE m.id=? AND r.user_id NOT IN (SELECT user_id FROM attempts WHERE unit_id=m.id)", id),
    ...(await q("SELECT notes, minutes, class_link FROM course_modules WHERE id=?", id).first()),
    questions: await all("SELECT id, text FROM questions WHERE unit_id=? ORDER BY id", id),
    results: await all("SELECT p.full_name AS name, t.score, t.total FROM attempts t JOIN student_profiles p ON p.user_id=t.user_id WHERE t.unit_id=? ORDER BY p.full_name", id),
  });
}

export const page = `<!doctype html><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>SmartLearn Trainer</title>
<style>body{font-family:system-ui;background:#F5F7FA;color:#172B4D;max-width:700px;margin:auto;padding:16px}header{background:linear-gradient(120deg,#123B70,#00BCD4);color:#fff;padding:20px;border-radius:16px}input,select,textarea,button{font:inherit;width:100%;box-sizing:border-box;padding:10px;margin:4px 0;border-radius:8px;border:1px solid #bbc}button{background:#123B70;color:#fff}section{background:#fff;padding:14px;border-radius:14px;margin-top:12px}</style>
<header><h2>🎓 SmartLearn Trainer</h2></header>
<section id="in"><input id="email" placeholder="Email"><input id="pw" type="password" placeholder="Password"><button onclick="login()">Sign in</button></section>
<div id="app" hidden>
<section><select id="unit" onchange="pick()"></select></section>
<section><h3>⏱️ Time and online class</h3>Minutes allowed<input id="mins" type="number" min="1" max="300"><input id="link" placeholder="Online class link (https://...)"></section>
<section><h3>📢 Announcement to all students</h3><textarea id="ann" rows="2"></textarea><button onclick="announce()">Send announcement</button></section>
<section><h3>📘 Notes</h3><textarea id="notes" rows="8"></textarea></section>
<section><h3>📕 PDF chapters</h3><input id="ct" placeholder="Title, e.g. Chapter 1"><input id="pdf" type="file" accept="application/pdf"><button onclick="upload()">Upload (starts locked)</button><div id="chs"></div></section>
<section><h3>✂️ Split a full document into chapters</h3><input id="big" type="file" accept=".pdf,.docx"><button onclick="detect()">Find chapters</button><p id="info">One PDF or Word (.docx) file, up to 20 MB. Chapters upload locked.</p><textarea id="plan" rows="8" placeholder="1 Chapter one"></textarea><button id="go" onclick="split()">Split and upload</button></section>
<section><h3>📝 New question</h3><textarea id="text" placeholder="Question"></textarea><input class="o" placeholder="Option A (e.g. True)"><input class="o" placeholder="Option B (e.g. False)"><input class="o" placeholder="Option C (optional)"><input class="o" placeholder="Option D (optional)">Correct answer<select id="correct"><option value="0">A<option value="1">B<option value="2">C<option value="3">D</select><button onclick="saveAll()">Add question and save</button></section>
<section><h3>Questions</h3><div id="qs"></div></section><section><h3>📊 Results</h3><div id="res"></div></section>
<section><h3>🎓 Students</h3><button onclick="students()">Show students</button><div id="studs"></div></section>
<section><h3>🛡️ Roles (administrator)</h3><input id="who" placeholder="User email"><select id="role"><option value="1">Student<option value="2">Trainer<option value="3">Administrator</select><button onclick="setRole()">Set role</button></section>
<div style="position:sticky;bottom:0;background:#F5F7FA;padding:8px 0"><p id="msg"></p><button id="save" onclick="saveAll()">💾 Save all changes</button></div></div>
<script src="https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.min.js"></script><script src="https://cdnjs.cloudflare.com/ajax/libs/pdf-lib/1.17.1/pdf-lib.min.js"></script>
<script src="https://cdnjs.cloudflare.com/ajax/libs/mammoth/1.6.0/mammoth.browser.min.js"></script><script src="https://cdnjs.cloudflare.com/ajax/libs/jspdf/2.5.1/jspdf.umd.min.js"></script>
<script>
let token='';const $=id=>document.getElementById(id);
async function api(path,method='GET',body){const r=await fetch('/api/'+path,{method,headers:{Authorization:'Bearer '+token},body:body&&JSON.stringify(body)});const j=await r.json();if(!r.ok){alert(j.error);throw j}return j}
async function login(){token=(await api('auth/login','POST',{identifier:$('email').value,password:$('pw').value})).token;
for(const u of await api('trainer/units'))$('unit').add(new Option(u.course+' - '+u.title,u.id));$('in').hidden=true;$('app').hidden=false;load()}
function line(box,t){const d=document.createElement('p');d.textContent=t;$(box).append(d);return d}
async function load(){current=$('unit').value;const u=await api('trainer/units/'+$('unit').value);$('notes').value=u.notes;$('mins').value=u.minutes;$('link').value=u.class_link;chapters();$('qs').textContent='';$('res').textContent='';
for(const q of u.questions){const b=document.createElement('button');b.textContent='Delete';b.onclick=async()=>{await api('trainer/questions/'+q.id,'DELETE');load()};line('qs',q.text).append(b)}
for(const r of u.absent)line('res','❌ Not yet done: '+r.name);
for(const r of u.results)line('res',r.name+': '+r.score+'/'+r.total+' ('+Math.round(100*r.score/r.total)+'%)')}
async function chapters(){const list=await api('trainer/units/'+$('unit').value+'/chapters');$('chs').textContent='';
for(const c of list){const row=line('chs',(c.locked?'🔒 ':'🔓 ')+c.title);for(const [label,m] of [[c.locked?'Unlock':'Lock','POST'],['Delete','DELETE']]){const b=document.createElement('button');b.textContent=label;b.onclick=async()=>{if(m==='DELETE'&&b.textContent!=='Tap again to delete'){b.textContent='Tap again to delete';return}await api('trainer/chapters/'+c.id,m);chapters()};row.append(b)}}}
async function upload(){const f=$('pdf').files[0];if(!f)return alert('Choose a PDF');if(f.size>5e6)return alert('Choose a PDF of 5 MB or less');const data=await new Promise(ok=>{const rd=new FileReader();rd.onload=()=>ok(rd.result.split(',')[1]);rd.readAsDataURL(f)});const r=await fetch('/api/trainer/units/'+$('unit').value+'/chapters?title='+encodeURIComponent($('ct').value),{method:'POST',headers:{Authorization:'Bearer '+token},body:data});const j=await r.json();alert(r.ok?'Uploaded':j.error);$('pdf').value='';$('ct').value='';chapters()}
function chapterNo(text){const re=/(learning outcome|chapter) *[:#-]? *([0-9]+|one|two|three|four|five|six|seven|eight|nine|ten|eleven|twelve|[ivx]+)(?![a-z0-9])/ig;const hits=[...text.matchAll(re)];
return hits.length&&hits.length<3&&hits[0].index<80?hits[0][2].toLowerCase():null}
let full=null;
async function detect(){const f=$('big').files[0];if(!f)return alert('Choose a PDF');if(f.size>2e7)return alert('The file must be 20 MB or less');
$('info').textContent='Reading...';word=null;full=null;const name=f.name.toLowerCase();
if(name.endsWith('.docx'))return readWord(f).catch(()=>{$('info').textContent='Could not read this Word file.'});
if(!name.endsWith('.pdf'))return $('info').textContent='Use a PDF or .docx file. Save old .doc files as .docx first.';
full=await f.arrayBuffer();
pdfjsLib.GlobalWorkerOptions.workerSrc='https://cdnjs.cloudflare.com/ajax/libs/pdf.js/3.11.174/pdf.worker.min.js';
const doc=await pdfjsLib.getDocument({data:full.slice(0),isEvalSupported:false}).promise,seen=new Set(),out=[];
for(let n=1;n<=doc.numPages;n++){$('info').textContent='Reading page '+n+' of '+doc.numPages;const t=await(await doc.getPage(n)).getTextContent();const no=chapterNo(t.items.map(i=>i.str).join(' ').trim());
if(no&&!seen.has(no)){seen.add(no);out.push((out.length?n:1)+(t.items.map(i=>i.str).join(' ').toLowerCase().includes('learning outcome')?' Learning Outcome ':' Chapter ')+no)}}
$('plan').value=out.join(String.fromCharCode(10));$('info').textContent=doc.numPages+' pages, '+out.length+' chapters found. Check the list: first page number, a space, then the title.'}
async function split(){if(word&&word.length)return uploadWord();if(!full)return alert('Find the chapters first');
const src=await PDFLib.PDFDocument.load(full),total=src.getPageCount();
const plan=$('plan').value.split(String.fromCharCode(10)).filter(l=>l.trim()).map(l=>({from:parseInt(l),title:l.trim().split(' ').slice(1).join(' ')||'Chapter'}));
if(!plan.length||plan.some((p,i)=>!(p.from>=1&&p.from<=total)||(i&&p.from<=plan[i-1].from)))return alert('Page numbers must be in rising order and within the document');
$('go').disabled=true;const unit=$('unit').value;
try{for(let i=0;i<plan.length;i++){$('info').textContent='Uploading '+(i+1)+' of '+plan.length;
const end=i+1<plan.length?plan[i+1].from-1:total,part=await PDFLib.PDFDocument.create();
const pages=await part.copyPages(src,Array.from({length:end-plan[i].from+1},(_,k)=>plan[i].from-1+k));pages.forEach(p=>part.addPage(p));
const blob=new Blob([await part.save()]);
const data=await new Promise(ok=>{const rd=new FileReader();rd.onload=()=>ok(rd.result.split(',')[1]);rd.readAsDataURL(blob)});
const r=await fetch('/api/trainer/units/'+unit+'/chapters?title='+encodeURIComponent(plan[i].title),{method:'POST',headers:{Authorization:'Bearer '+token},body:data});
if(!r.ok){alert(plan[i].title+': '+(await r.json()).error+' Earlier chapters were saved.');break}}
$('info').textContent='Finished';chapters()}finally{$('go').disabled=false}}
let word=null;
const NL=String.fromCharCode(10);
async function send(unit,title,blob){const data=await new Promise(ok=>{const rd=new FileReader();rd.onload=()=>ok(rd.result.split(',')[1]);rd.readAsDataURL(blob)});
const r=await fetch('/api/trainer/units/'+unit+'/chapters?title='+encodeURIComponent(title),{method:'POST',headers:{Authorization:'Bearer '+token},body:data});
if(!r.ok){alert(title+': '+(await r.json()).error+' Earlier chapters were saved.');return false}return true}
function group(lines){const found=[];let cur=null;for(const l of lines){const m=l.text.length<200&&l.text.match(/^[0-9. ]*(learning outcome|chapter) *[:#-]? *([0-9]+|one|two|three|four|five|six|seven|eight|nine|ten)/i);
if(m){cur={title:l.text.slice(0,100),lines:[]};found.push(cur)}if(cur)cur.lines.push(l)}
return found.filter(c=>c.lines.length>3)}
async function readWord(f){const res=await mammoth.convertToHtml({arrayBuffer:await f.arrayBuffer()},{convertImage:mammoth.images.imgElement(()=>Promise.resolve({src:''}))});
const lines=[];for(const e of new DOMParser().parseFromString(res.value,'text/html').querySelectorAll('h1,h2,h3,h4,h5,h6,p,li,tr')){
if(e.tagName!=='TR'&&e.closest('table'))continue;if(e.tagName==='P'&&e.closest('li'))continue;
const text=(e.tagName==='TR'?[...e.cells].map(c=>c.textContent.trim()).join(' | '):e.textContent).trim();if(!text)continue;
const sub=/^[0-9]+[.][0-9]+[.][0-9]+/.test(text),topic=!sub&&(e.tagName[0]==='H'||/^[0-9]+[.][0-9]+ /.test(text));
lines.push({text:(e.tagName==='LI'?'- ':'')+text,topic,bold:topic||sub})}
word=group(lines);$('plan').value=word.map(c=>c.title).join(NL);
$('info').textContent=word.length?word.length+' chapters found. You may edit the titles, one per line.':'No line starting with Learning Outcome or Chapter was found.'}
function wordPdf(c){const doc=new jspdf.jsPDF();let y=20;
const put=(t,size,bold)=>{doc.setFontSize(size);doc.setFont('helvetica',bold?'bold':'normal');
const clean=t.replace(/[‘’]/g,"'").replace(/[“”]/g,'"').replace(/[–—]/g,'-').replace(/[•▪]/g,'-');
for(const row of doc.splitTextToSize(clean,180)){if(y>282){doc.addPage();y=20}doc.text(row,15,y);y+=size/2}y+=2};
const topics=c.lines.slice(1).filter(l=>l.topic);put(c.lines[0].text,16,true);
if(topics.length){put('Topics in this chapter',13,true);for(const t of topics)put('- '+t.text,11,false);y+=6}
for(const l of c.lines.slice(1))put(l.text,l.topic?13:11,l.bold);return doc.output('blob')}
async function uploadWord(){const titles=$('plan').value.split(NL).filter(t=>t.trim()),unit=$('unit').value;$('go').disabled=true;
try{for(let i=0;i<word.length;i++){$('info').textContent='Uploading '+(i+1)+' of '+word.length;if(!await send(unit,(titles[i]||word[i].title).trim(),wordPdf(word[i])))break}
$('info').textContent='Finished';chapters()}finally{$('go').disabled=false}}
let current='',dirty=false;
async function saveAll(){const base='trainer/units/'+current+'/',o=[...document.querySelectorAll('.o')];$('save').disabled=true;$('msg').textContent='Saving...';
try{await api(base+'settings','POST',{minutes:$('mins').value,link:$('link').value});await api(base+'notes','POST',{notes:$('notes').value});
if($('text').value.trim()||o.some(i=>i.value.trim())){await api(base+'questions','POST',{text:$('text').value,options:o.map(i=>i.value),correct:+$('correct').value});$('text').value='';o.forEach(i=>i.value='')}
dirty=false;await load();$('msg').textContent='Saved. Students see the changes when they open the unit again.'}
catch(e){$('msg').textContent='Not everything was saved. Fix the problem and press Save again.'}finally{$('save').disabled=false}}
function pick(){if(dirty&&!confirm('You have unsaved changes. Discard them?')){$('unit').value=current;return}
dirty=false;$('text').value='';document.querySelectorAll('.o').forEach(i=>i.value='');$('msg').textContent='';load()}
addEventListener('input',e=>{if(['notes','mins','link','text','correct'].includes(e.target.id)||e.target.className==='o')dirty=true});
addEventListener('beforeunload',e=>{if(dirty){e.preventDefault();e.returnValue=''}});
async function announce(){await api('trainer/alerts','POST',{message:$('ann').value});$('ann').value='';alert('Sent')}
async function students(){$('studs').textContent='';for(const s of await api('trainer/students'))line('studs',[s.name,s.reg,s.course,s.module&&'Module '+s.module,s.intake,s.gender,s.phone,s.emergency&&'Emergency: '+s.emergency].filter(Boolean).join(' | '))}
async function setRole(){await api('admin/role','POST',{email:$('who').value,role:+$('role').value});alert('Role updated')}
async function act(what,body){await api('trainer/units/'+$('unit').value+'/'+what,'POST',body);alert('Saved');load()}
async function add(){const o=[...document.querySelectorAll('.o')];await act('questions',{text:$('text').value,options:o.map(i=>i.value),correct:+$('correct').value});$('text').value='';o.forEach(i=>i.value='')}
</script>`;
