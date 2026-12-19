const weekDays=['Lunes','Martes','Miércoles','Jueves','Viernes','Sábado','Domingo'];
let weekPlans=[],scheduleSelection=null;
function planFor(site,mode){
 const raw=weekPlans.find(x=>x.site===site&&x.name==='WEEK:'+mode)?.value;
 const pre=mode==='Preuniversitario';
 const plan=raw?raw.split(','):[pre?'7':'8',pre?'13':'12','01234',pre||mode==='Dirimencia'?'01234':'024'];
 if(pre)plan[3]='01234';
 return plan;
}
function recessFor(program){
 const early=['Primaria','Secundaria','COAR'].includes(program);
 return {start:early?'10:00':'11:00',end:early?'10:20':'11:20',hour:early?10:11};
}
function templateBlocks(program,shift,site){
 const [start,end,am,pm]=planFor(site,program);
 const blocks=[];
 function add(hour,minutes,days,type){
  const at=h=>String(h).padStart(2,'0')+':'+minutes;
  blocks.push({start:at(hour),end:at(hour+1),days:[...days].map(Number),type});
 }
 if(shift!=='TARDE'){
  const pause=recessFor(program).hour;
  for(let h=+start;h<pause;h++)add(h,'00',am,'Clase');
  for(let h=pause;h<+end;h++)add(h,'20',am,'Clase');
 }
 if(shift!=='MAÑANA'&&program!=='Primaria'){
  const special=program==='Dirimencia';
  for(let h=15;h<(special?18:17);h++)add(h,special?'00':'30',pm,program==='Preuniversitario'?'Seminario':special?'Tarde':'Taller');
 }
 return blocks;
}
function weekSettings(){
 const panel=document.createElement('details');
 panel.className='week-admin';
 panel.innerHTML='<summary>Configurar horario</summary><form><div class="plan-fields"></div><div class="plan-days"></div><p role="status"></p><button class="primary">Guardar horario</button></form>';
 const form=panel.querySelector('form');
 function field(title,values,format=x=>x){
  const label=lineText('label',title),el=document.createElement('select');
  for(const v of values)el.append(new Option(format(v),v));
  label.append(el);form.firstChild.append(label);return el;
 }
 const site=field('Sede',['PUNO','JULIACA']),mode=field('Modalidad',Object.keys(brochures));
 const start=field('Inicio · mañana',[7,8,9,10],v=>clock12(v+':00')),end=field('Salida',[12,13],v=>clock12(v+':20'));
 const days=['Mañana','Tarde'].map(title=>{
  const wrap=document.createElement('fieldset');wrap.append(lineText('legend',title));
  weekDays.slice(0,5).forEach((day,i)=>{
   const l=document.createElement('label'),c=document.createElement('input');c.type='checkbox';c.value=i;l.append(c,day.slice(0,3));wrap.append(l);
  });
  form.querySelector('.plan-days').append(wrap);return wrap;
 });
 function refresh(){
  const [a,b,m,t]=planFor(site.value,mode.value);
  start.value=a;end.value=b;
  days.forEach((d,i)=>d.querySelectorAll('input').forEach(c=>{c.checked=(i?t:m).includes(c.value);c.disabled=i===1&&mode.value==='Preuniversitario';}));
  days[1].hidden=mode.value==='Primaria';
  days[1].firstChild.textContent=mode.value==='Preuniversitario'?'Seminario · lunes a viernes · 3:30 – 5:30 p. m.':mode.value==='Dirimencia'?'Tarde · 3:00 – 6:00 p. m.':'Taller · 3:30 – 5:30 p. m.';
  form.querySelector('p').textContent='Receso · '+period12(recessFor(mode.value).start,recessFor(mode.value).end)+' · Se conservan las clases confirmadas.';
 }
 site.onchange=mode.onchange=refresh;refresh();
 form.onsubmit=async e=>{
  e.preventDefault();
  const [am,pm]=days.map(d=>Array.from(d.querySelectorAll(':checked'),c=>c.value).join(''));
  if(!am||(!pm&&mode.value!=='Primaria'))return msg('Elige días para cada turno.',true);
  if(document.querySelector('.course-cell[data-dirty]'))return msg('Guarda primero los cursos pendientes.',true);
  try{
   await formAPI('week-config','PUT')({site:site.value,mode:mode.value,start:start.value,end:end.value,am,pm:pm||'024'});
   if(active==='Horarios'){weekPlans=(await api('public/presentation')).templates;document.querySelector('.schedule-tools select')?.dispatchEvent(new Event('change'))}
   msg('Horario actualizado.');
  }catch(err){msg(err.message,true)}
 };
 return panel;
}
function programDetails(name,card){
 const dialog=document.createElement('dialog');
 dialog.className='program-dialog';dialog.setAttribute('aria-labelledby','program-name');
 dialog.innerHTML=`<header><h2 id="program-name"></h2><button type="button" aria-label="Cerrar información">×</button></header>
 <div class="program-body"><p></p><div class="course-filters">
 <label>Sede<select><option value="PUNO">Puno</option><option value="JULIACA">Juliaca</option></select></label>
 <label><span></span><select></select></label></div>
 <h3>Inversión referencial</h3><div class="price-strip" aria-live="polite"></div>
 <small>Importes por programa. Confirma la tarifa para tu ciclo en Secretaría.</small>
 <h3 class="plan-caption">Cursos</h3><div class="subjects"></div>
 <h3 class="extra-title"></h3><div class="subjects extras"></div>
 <h3>Horario por sede</h3><div class="published-hours" aria-live="polite"></div>
 <a href="#orientacion" class="portal-button">Consultar por este programa</a></div>`;
 const info=brochures[name],plans=coursePlans[name];
 dialog.querySelector('h2').textContent=name==='Primaria'?'Primaria · Prekids':name;
 dialog.querySelector('p').textContent=info.intro;
 dialog.querySelector('.extra-title').textContent=info.extra;
 dialog.querySelector('.extras').append(...info.activities.map(v=>lineText('span',v)));
 const [site,level]=dialog.querySelectorAll('select');
 site.value=sitePicker.value;
 level.closest('label').hidden=plans.length===1;
 dialog.querySelector('span').textContent=name==='Preuniversitario'?'Área':'Grado';
 for(const [label] of plans)level.append(new Option(label,label));
 if(programPicker.value===name)level.value=$('#course-level').value;
 const hours=dialog.querySelector('.published-hours');
 let published=null;
 function display(){
  const courses=plans[level.selectedIndex][1].split(', ');
  dialog.querySelector('.plan-caption').textContent='Cursos · '+courses.length;
  dialog.querySelector('.subjects').replaceChildren(...courses.map(course=>lineText('span',course)));
  priceStrip(dialog.querySelector('.price-strip'),site.value,name);
  const blocks=templateBlocks(name,'COMPLETO',site.value);
  hours.replaceChildren();
  for(const type of new Set(blocks.map(b=>b.type))){
   const group=blocks.filter(b=>b.type===type);
   const line=lineText('div','');line.className='hours-row';
   const days=group[0].days;
   line.append(lineText('strong',type==='Clase'?'Mañana':type),lineText('span',days.join('')==='01234'?'Lunes a viernes':days.map(i=>weekDays[i]).join(' · ')),lineText('b',period12(group[0].start,group.at(-1).end)));
   hours.append(line);
  }
  hours.append(lineText('small','Horario orientativo · Receso de '+period12(recessFor(name).start,recessFor(name).end)));
  const matching=(published||[]).filter(row=>row.site===site.value&&row.modality===name&&(!row.audience||row.audience===level.value));
  if(matching.length)hours.append(lineText('h3','Clases publicadas'));
  for(const r of matching)hours.append(lineText('p',weekDays[r.weekday]+' · '+period12(r.start_time,r.end_time)+' · '+r.course+' · '+(r.audience||'General')+' · '+formatAcademicDate(r.start_date)+' al '+formatAcademicDate(r.end_date)));
 }
 site.onchange=level.onchange=display;
 display();
 Promise.all([api('public/timetable'),api('public/presentation')]).then(([rows,config])=>{
  if(!dialog.open)return;
  weekPlans=config.templates;feeSettings=config.fees;published=rows;display();
 }).catch(()=>hours.append(lineText('p','Consulta los horarios vigentes en tu sede.')));
 dialog.querySelector('button').onclick=()=>dialog.close();
 dialog.querySelector('a').onclick=()=>{
  programPicker.value=name;sitePicker.value=site.value;updateGuide();
  $('#course-level').value=level.value;updateGuide();dialog.close();
 };
 dialog.onclose=()=>{dialog.remove();if(location.hash!=='#orientacion')card.focus({preventScroll:true})};
 document.body.append(dialog);dialog.showModal();
}

function cycleForm(){
 const sheet=formSheet('Crear ciclo académico','Comparte fechas y sede entre las modalidades seleccionadas.',[
  ['site','Sede',sitesForUser()],['name','Nombre del ciclo'],['start_date','Inicio','date'],
  ['end_date','Fin','date'],['payment_due','Primer vencimiento','date']
 ],data=>{
  data.modalities=checks.filter(input=>input.checked).map(input=>input.value);
  if(!data.modalities.length)throw Error('Elige por lo menos una modalidad.');
  return formAPI('cycles')(data);
 });
 const form=sheet.querySelector('form');
 const box=document.createElement('fieldset');
 box.className='modes';
 box.innerHTML='<legend>Modalidades del ciclo</legend>';
 const checks=Object.keys(brochures).map(name=>{
  const label=document.createElement('label');
  const input=document.createElement('input');
  input.type='checkbox';input.value=name;
  label.append(input,t(name));box.append(label);return input;
 });
 const all=btn('Seleccionar todas',()=>{
  const select=!checks.every(input=>input.checked);
  checks.forEach(input=>input.checked=select);
  update();
 });
 function update(){all.textContent=checks.every(input=>input.checked)?'Quitar selección':'Seleccionar todas'}
 box.onchange=update;
 box.append(all);
 form.insertBefore(box,form.querySelector('button'));
 return sheet;
}

function groupCycles(cycles){
 const groups=new Map();
 for(const c of cycles){
  const key=c.cycle_group||c.id;
  if(!groups.has(key))groups.set(key,{Sede:c.site,Ciclo:c.name,Modalidades:[],Inicio:formatAcademicDate(c.start_date),Fin:formatAcademicDate(c.end_date),Estado:c.status});
  groups.get(key).Modalidades.push(c.modality+' (#'+c.id+')');
 }
 return [...groups.values()].map(row=>({...row,Modalidades:row.Modalidades.join(' · ')}));
}

function weeklyEditor(cycles,rooms,teachers){
 const root=document.createElement('div');
 root.innerHTML=`<div class="grid-form">
  <label>Ciclo y modalidad<select id="week-cycle"></select></label>
  <label>Salón y turno<select id="week-room"></select></label>
  <label>Docente de referencia (opcional)<select id="week-teacher"></select></label>
  <label>Grado o área<select id="week-audience"></select></label>
 </div><p class="week-help"></p><div class="plan-toolbar" hidden>
  <div class="day-slot"></div>
  <div class="plan-key" aria-label="Estados del horario">
   <span class="key-assigned">Asignado</span><span class="key-draft">Borrador</span><span class="key-dirty">Sin guardar</span><span class="key-pause">Receso</span>
  </div>
 </div><div class="data-scroll week-grid"></div>
 <div class="week-actions"><label><input type="checkbox" disabled> Publicar clases con docente en portada</label>
 <button class="primary" type="button">Guardar borrador</button></div><p role="status"></p>`;
 const [cycle,room,teacher,audience]=root.querySelectorAll('select');
 const help=root.querySelector('.week-help'),grid=root.querySelector('.week-grid');
 const tools=root.querySelector('.plan-toolbar');
 const publish=root.querySelector('input'),save=root.querySelector('button'),status=root.querySelector('[role=status]');
 const activeCycles=cycles.filter(c=>c.status==='ACTIVO');
 for(const c of activeCycles)cycle.append(new Option(c.name+' · '+c.modality+' · '+c.site+' #'+c.id,c.id));
 let version=0,entries=[];
 function update(){
  publish.disabled=!entries.some(e=>e.check.checked&&e.faculty.value&&e.input.value.trim());
  audience.disabled=false;
  if(publish.disabled)publish.checked=false;
  const count=entries.filter(entry=>entry.check.checked).length;
  save.disabled=!count;
  save.textContent='Guardar horario ('+count+')';
 }
 const refreshFaculty=teacherPanel(root,teacher,audience,teachers,()=>activeCycles[cycle.selectedIndex]);
 teacher.onchange=()=>{refreshFaculty();update()};
 audience.onchange=refreshFaculty;
 async function load(){
  const request=++version;
  const previousDay=tools.querySelector('[aria-pressed=true]')?.getAttribute('aria-label');
  const keepPosition=grid.dataset.room===room.value&&grid.dataset.cycle===cycle.value;
  const scrollY=keepPosition?grid.scrollTop:0,scrollX=keepPosition?grid.scrollLeft:0;
  grid.dataset.room=room.value;grid.dataset.cycle=cycle.value;
  tools.hidden=true;
  entries=[];grid.replaceChildren();update();refreshFaculty();
  const selected=rooms.find(r=>String(r.id)===room.value);
  if(!selected){help.textContent='Crea un salón activo para la sede y modalidad del ciclo.';return}
  help.textContent='Cargando horario…';
  try{
   const rows=await api('timetable?cycle='+cycle.value+'&room='+room.value);
   if(request!==version)return;
   const blocks=templateBlocks(selected.modality,selected.shift,selected.site);
   help.textContent='Horario de '+selected.modality+' · '+shiftLabel(selected.shift)+' · Selecciona un curso y un docente en cada bloque. Sin docente se guarda como borrador.';
   if(!blocks.length)help.textContent='Primaria tiene horario de mañana. Para otra franja usa el formulario inferior.';
   const choices=document.createElement('datalist');
   choices.id='weekly-courses';
   grid.append(choices);refreshFaculty();
   const tab=document.createElement('table');
   const header=tab.createTHead().insertRow();
   for(const text of ['Hora',...weekDays.slice(0,5)]){
    const th=document.createElement('th');th.textContent=text;header.append(th);
   }
   const body=tab.createTBody();
   tab.className='planner';
   let period='';
   for(const block of blocks){
    const tr=body.insertRow();
    const part=block.start<'13:30'?'Mañana':'Tarde';
    if(period!==part){
     const band=body.insertRow(tr.sectionRowIndex);
     band.className='period-band';
     const label=band.insertCell();
     const last=blocks.filter(b=>b.type===block.type&&(b.start<'13:30')===(block.start<'13:30')).at(-1);
     label.colSpan=6;
     label.append(lineText('span',part+' · '+block.type),lineText('span',period12(block.start,last.end)));
     period=part;
    }
    if(block.start===recessFor(selected.modality).end){
     const pause=body.insertRow(tr.sectionRowIndex);
     pause.className='pause';
     breakRow(pause,6,selected.modality);
    }
    tr.insertCell().append(hourBand(block.start,block.end));
    for(let day=0;day<5;day++){
     const cell=tr.insertCell();
     const match=rows.find(r=>r.weekday===day&&(r.id?r.start_time<block.end&&r.end_time>block.start:r.start_time===block.start&&r.end_time===block.end));
     if(match?.id){
      cell.className='assigned';
      const badge=lineText('span','✓ Asignado');
      badge.className='assigned-label';
      cell.append(badge,lineText('strong',match.course),lineText('small',match.teacher));
      if(match.audience)cell.append(lineText('small',match.audience));
      if(match.start_time!==block.start||match.end_time!==block.end)cell.append(lineText('small',period12(match.start_time,match.end_time)));
      const visibility=btn(match.published?'Retirar de portada':'Publicar en portada',async()=>{
       try{
        await formAPI('schedules/'+match.id+'/visibility')({published:!match.published});
        match.published=!match.published;
        visibility.textContent=match.published?'Retirar de portada':'Publicar en portada';
       }catch(error){msg(error.message,true)}
      },'micro-btn');
      cell.append(visibility);continue;
     }
     if(!block.days.includes(day)){cell.textContent='—';continue}
     const input=document.createElement('input'),check=document.createElement('input'),faculty=document.createElement('select');
     const label=weekDays[day]+' '+clock12(block.start);
     input.setAttribute('aria-label','Curso '+label);
     input.setAttribute('list','weekly-courses');input.placeholder='Curso';input.maxLength=120;input.value=match?.course||'';
     check.type='checkbox';check.setAttribute('aria-label','Seleccionar '+label);
     faculty.setAttribute('aria-label','Docente '+label);
     faculty.append(new Option('Sin docente · borrador',''));
     for(const t of teachers.filter(t=>String(t.sites).includes(selected.site)))faculty.append(new Option(t.name,t.id));
     const slot=document.createElement('div'),statusText=lineText('span',match?'Borrador':'');
     slot.className='slot-top';
     slot.append(check,statusText);
     check.onchange=update;
     cell.className='course-cell';
     cell.classList.toggle('draft',Boolean(match));
     const changed=()=>{
      check.checked=input.value.trim()!==(match?.course||'')||Boolean(faculty.value);
      cell.toggleAttribute('data-dirty',check.checked);
      statusText.textContent=check.checked?'Sin guardar':match?'Borrador':'';
      update();
     };
     input.oninput=changed;faculty.onchange=changed;
     cell.append(slot,input,faculty);
     entries.push({check,input,faculty,day,start:block.start,end:block.end,previous:match?.course||''});
    }
   }
   const picker=dayControls(tab,5);
   tools.querySelector('.day-slot').replaceChildren(picker);
   if(previousDay)picker.querySelector('[aria-label="'+previousDay+'"]')?.click();
   tools.hidden=!blocks.length;
   grid.append(tab);
   grid.scrollTop=scrollY;grid.scrollLeft=scrollX;
   for(const prior of rows.filter(r=>!r.id&&!blocks.some(b=>b.start===r.start_time&&b.end===r.end_time&&b.days.includes(r.weekday)))){
    const line=lineText('p','Borrador anterior · '+weekDays[prior.weekday]+' · '+period12(prior.start_time,prior.end_time)+' · '+prior.course+' ');
    line.append(btn('Quitar borrador',async()=>{
     if(dirty()){msg('Guarda los cambios pendientes.',true);return}
     if(!confirm('¿Quitar este borrador anterior?'))return;
     try{
      await formAPI('timetable')({cycle:Number(cycle.value),room:Number(room.value),teacher:null,publish:false,audience:'',slots:[{day:prior.weekday,start:prior.start_time,end:prior.end_time,previous:prior.course,course:''}]});
      await load();
     }catch(error){msg(error.message,true)}
    },'micro-btn'));
    grid.append(line);
   }
  }catch(error){help.textContent=error.message}
 }
 function choose(){
  const c=activeCycles[cycle.selectedIndex];
  audience.replaceChildren(new Option('Todo el programa',''));
  const plans=coursePlans[c?.modality]||[];
  audience.closest('label').hidden=plans.length<2;
  if(plans.length>1)for(const [label] of plans)audience.append(new Option(label,label));
  room.replaceChildren();teacher.replaceChildren(new Option('Borrador sin docente',''));
  if(c){
   for(const r of rooms.filter(r=>r.site===c.site&&r.modality===c.modality&&Number(r.active)))room.append(new Option(r.name+' · '+shiftLabel(r.shift),r.id));
   for(const item of teachers.filter(item=>String(item.sites).includes(c.site)))teacher.append(new Option([item.name,item.area,item.courses].filter(Boolean).join(' · '),item.id));
  }
  load();
 }
 function dirty(){return entries.some(e=>e.previous!==e.input.value.trim()||e.faculty.value)}
 function guard(select,change){
  if(dirty()&&!confirm('Hay cursos sin guardar. ¿Descartar los cambios?')){select.value=select.dataset.saved;return}
  status.textContent='';change();cycle.dataset.saved=cycle.value;room.dataset.saved=room.value;
 }
 cycle.onchange=()=>guard(cycle,choose);
 room.onchange=()=>guard(room,load);
 save.onclick=async()=>{
  const slots=entries.filter(e=>e.check.checked).map(e=>({day:e.day,start:e.start,end:e.end,previous:e.previous,course:e.input.value.trim(),teacher:e.faculty.value?Number(e.faculty.value):null}));
  if(entries.some(e=>!e.check.checked&&(e.input.value.trim()!==e.previous||e.faculty.value))){msg('Marca todos los cursos modificados para guardar los cambios.',true);return}
  if(slots.some(slot=>!slot.course&&!slot.previous)){msg('Escribe el curso de cada bloque marcado.',true);return}
  const assigned=slots.some(slot=>slot.teacher&&slot.course);
  root.inert=true;
  try{
   await formAPI('timetable')({cycle:Number(cycle.value),room:Number(room.value),teacher:null,publish:publish.checked,audience:audience.value,slots});
   status.textContent=assigned?'Horario guardado. Los bloques sin docente quedan como borrador.':'Borrador guardado.';
   publish.checked=false;
   await load();

  }catch(error){status.textContent=error.message;msg(error.message,true)}
  finally{root.inert=false}
 };
 if(scheduleSelection&&activeCycles.some(c=>String(c.id)===scheduleSelection[0]))cycle.value=scheduleSelection[0];
 choose();
 if(scheduleSelection&&Array.from(room.options).some(o=>o.value===scheduleSelection[1])){
  room.value=scheduleSelection[1];load();
 }
 scheduleSelection=null;
 cycle.dataset.saved=cycle.value;room.dataset.saved=room.value;
 return panel('Plan semanal',root);
}

// Vista de referencia independiente de los ciclos y salones registrados.
function levelTemplatePreview(){
 const root=document.createElement('div'), fields=document.createElement('div'), output=document.createElement('div');
 fields.className='grid-form';output.className='data-scroll';
 function select(label,options){const l=lineText('label',label),s=document.createElement('select');for(const [v,t] of options)s.append(new Option(t,v));l.append(s);fields.append(l);return s;}
 const site=select('Sede',sitesForUser()),program=select('Nivel o programa',Object.keys(coursePlans).map(p=>[p,p])),level=select('Grado o área',[]),shift=select('Turno',[['COMPLETO','Completo'],['MAÑANA','Mañana'],['TARDE','Tarde']]);
 function draw(){
  const blocks=templateBlocks(program.value,shift.value,site.value),plan=coursePlans[program.value].find(p=>p[0]===level.value);
  const table=document.createElement('table');table.className='confirmed-week';
  const header=table.createTHead().insertRow();for(const name of ['Hora',...weekDays.slice(0,5)])header.append(lineText('th',name));
  const body=table.createTBody();for(const b of blocks){if(b.start===recessFor(program.value).end)breakRow(body.insertRow(),6,program.value);const row=body.insertRow();row.append(lineText('th',period12(b.start,b.end)));for(let d=0;d<5;d++)row.insertCell().textContent=b.days.includes(d)?b.type+' · Por asignar':'—';}
  output.replaceChildren(lineText('h3','Cursos de '+level.value),lineText('p',plan?.[1]||''),table);
  if(!blocks.length)output.append(lineText('p','No hay bloques preestablecidos para este turno.'));
 }
 function changeProgram(){level.replaceChildren(...coursePlans[program.value].map(([name])=>new Option(name,name)));draw();}
 program.onchange=changeProgram;site.onchange=level.onchange=shift.onchange=draw;changeProgram();root.append(fields,output);
 const details=document.createElement('details');details.className='week-admin';details.open=true;details.append(lineText('summary','Horarios de referencia por nivel, grado y área'),root);return details;
}
