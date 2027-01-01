const script = `<script>
(function(){
const app=document.getElementById('app'),mk=(t,txt)=>{const e=document.createElement(t);if(txt)e.textContent=txt;return e};
const css=mk('style','body{max-width:1100px}nav{display:flex;gap:6px;overflow-x:auto;padding:10px 0}nav button{width:auto;white-space:nowrap;background:#fff;color:#123B70}nav button.on{background:#123B70;color:#fff}@media(min-width:800px){#app{display:grid;grid-template-columns:220px 1fr;gap:16px;align-items:start}#app>*{grid-column:2}#app>nav{grid-column:1;grid-row:1/20;flex-direction:column;position:sticky;top:0}#app>nav button{text-align:left}}.cards{display:grid;grid-template-columns:repeat(auto-fit,minmax(130px,1fr));gap:10px}.card{background:linear-gradient(135deg,#123B70,#1976D2);color:#fff;border-radius:14px;padding:14px}.card b{display:block;font-size:28px}');
document.head.append(css);
const nav=mk('nav'),dash=mk('section'),search=mk('input');
const tabs=[['🏠 Dashboard',[]],['📚 Materials',['Notes','PDF chapters','Split']],['📝 Assessments',['Time and online','New question','Questions','Results']],['👥 My Students',['Students']],['📢 Announcements',['Announcement']],['🛡️ Roles',['Roles']]];
const sections=[...app.querySelectorAll('section')],picker=sections[0],bar=app.lastElementChild;
search.placeholder='Search by name, admission number or course';
search.oninput=()=>document.querySelectorAll('#studs p').forEach(p=>p.hidden=!p.textContent.toLowerCase().includes(search.value.toLowerCase()));
document.getElementById('studs').before(search);
async function dashboard(){dash.textContent='Loading...';try{const d=await api('trainer/dashboard');dash.textContent='';dash.append(mk('h3','Welcome, '+d.name));
const cards=mk('div');cards.className='cards';for(const [label,value] of d.stats){const c=mk('div',label);c.className='card';c.prepend(mk('b',String(value)));cards.append(c)}dash.append(cards);
for(const [title,list] of [['Recent submissions',d.recent],['Recent announcements',d.news]]){dash.append(mk('h3',title));if(!list.length)dash.append(mk('p','Nothing yet.'));for(const t of list)dash.append(mk('p',t))}}catch(e){dash.textContent='Could not load the dashboard.'}}
function show(i){[...nav.children].forEach((b,n)=>b.className=n===i?'on':'');const keys=tabs[i][1];
for(const s of sections){const h=s.querySelector('h3');s.hidden=!(h&&keys.some(k=>h.textContent.includes(k)))}
picker.hidden=i!==1&&i!==2;bar.hidden=picker.hidden;dash.hidden=i!==0;if(i===0)dashboard();if(i===3)students()}
tabs.forEach(([label],i)=>{const b=mk('button',label);b.onclick=()=>show(i);nav.append(b)});
const req=mk('div'),btn=mk('button','Show trainer requests');sections[sections.length-1].append(btn,req);
async function pending(){req.textContent='';const list=await api('admin/pending');if(!list.length)req.append(mk('p','No requests.'));
for(const u of list){const row=mk('p',u.name+' ('+u.email+') '),ok=mk('button','Approve as trainer');ok.onclick=async()=>{await api('admin/role','POST',{email:u.email,role:2});pending()};row.append(ok);req.append(row)}}
btn.onclick=pending;
app.prepend(nav);nav.after(dash);
new MutationObserver(()=>{if(!app.hidden)show(0)}).observe(app,{attributes:true,attributeFilter:['hidden']});
if(location.hash.startsWith('#t=')){const parts=location.hash.slice(3).split('&');token=parts[0];if(parts[1]==='view=trainer')nav.lastElementChild.hidden=true;history.replaceState(null,'',location.pathname);
api('trainer/units').then(list=>{for(const u of list)$('unit').add(new Option(u.course+' - '+u.title,u.id));$('in').hidden=true;app.hidden=false;load()})}
})();
</script>`;
export const portal = (page: string) => page + script;

export async function dashboard(env: any, me: any): Promise<Response> {
  if (!me || me.role_id !== 2) return Response.json({ error: "Trainers only." }, { status: 403 });
  const all = async (sql: string) => (await env.DB.prepare(sql).all()).results;
  const [s] = await all(`SELECT (SELECT COUNT(*) FROM users WHERE role_id=1) AS students,
    (SELECT COUNT(DISTINCT course_id) FROM module_registrations) AS courses,
    (SELECT COUNT(*) FROM (SELECT DISTINCT course_id, module_no FROM module_registrations)) AS modules,
    (SELECT COUNT(*) FROM questions) AS questions, (SELECT COUNT(*) FROM attempts) AS done,
    (SELECT ROUND(AVG(100.0*score/total)) FROM attempts WHERE total>0) AS average`);
  const recent = await all("SELECT p.full_name || ': ' || t.score || '/' || t.total || ' in ' || m.title AS line FROM attempts t JOIN student_profiles p ON p.user_id=t.user_id JOIN course_modules m ON m.id=t.unit_id ORDER BY t.created_at DESC LIMIT 8");
  const news = await all("SELECT message AS line FROM alerts WHERE unit_key IS NULL ORDER BY id DESC LIMIT 5");
  return Response.json({
    name: me.full_name,
    stats: [["Students", s.students], ["Courses in use", s.courses], ["Modules in use", s.modules], ["Questions", s.questions], ["Submissions", s.done], ["Average score", s.average === null ? "-" : s.average + "%"]],
    recent: recent.map((x: any) => x.line), news: news.map((x: any) => x.line),
  });
}
