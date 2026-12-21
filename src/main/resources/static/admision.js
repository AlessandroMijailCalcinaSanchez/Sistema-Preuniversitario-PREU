'use strict';

// API pública. La vista previa descargable aporta las mismas estructuras sin iniciar Java.
function getPublic(name) {
 if (window.preuPreview) return Promise.resolve(window.preuPreview[name]);
 return api('public/'+name, {signal:typeof AbortSignal.timeout==='function'?AbortSignal.timeout(12000):undefined});
}

(() => {
 const root=$('#public-portal');
 const all=selector=>Array.from(root.querySelectorAll(selector));
 const el=(tag,text)=>{const node=document.createElement(tag);node.textContent=text;return node};
 const replace=(select,pairs)=>select.replaceChildren(...pairs.map(([value,label])=>new Option(label,value)));
 const cityName={PUNO:'Puno',JULIACA:'Juliaca'};
 const names=all('[data-open]').map(button=>button.dataset.open);
 const program=$('#program-modal'), contact=$('#contact-modal');
 const state={city:'PUNO',program:'Preuniversitario',levels:{},career:null,reason:'all'};
 const level=()=>state.levels[state.program]||coursePlans[state.program][0][0];
 const undecided=()=>state.levels[state.program]===''&&coursePlans[state.program].length>1;
 const description=()=>{
  const choices=coursePlans[state.program];
  return choices.length===1?'':state.program==='Preuniversitario'?level():level()+' grado';
 };
 let configStatus='pending', rows=null, timetableError=false;
 const programInfo={
  Preuniversitario:[
   'Si vas a postular a la universidad, elige tu área para ver los cursos. Practicarás con exámenes por curso, simulacros quincenales y seminarios de refuerzo.',
   'Si aún no sabes qué área elegir, busca tu carrera en el catálogo de la portada o pide orientación en Secretaría.'],
  Primaria:[
   'Prekids acompaña a estudiantes de 1.º a 6.º de primaria. Los ejercicios de lectura, comunicación y matemática se adaptan al grado escolar.',
   'Las clases son por la mañana. Consulta qué talleres se ofrecen para el grado elegido y en qué días se realizan.'],
  Secundaria:[
   'Para estudiantes de 1.º a 5.º de secundaria que quieren reforzar matemática, ciencias y razonamiento. El grado determina el nivel de los ejercicios.',
   'Pregunta por los talleres de la tarde y confirma qué opciones hay para tu grado antes de elegir el turno.'],
  COAR:[
   'Practica comprensión lectora, resolución de problemas y entrevista personal para postular a un Colegio de Alto Rendimiento.',
   'El folleto de PreU orienta este grupo a quienes terminaron 1.º de secundaria con promedio mayor a 15. Consulta los requisitos del grupo en tu sede y revisa por separado las bases de la convocatoria COAR.'],
  Dirimencia:[
   'Preparación en aptitud académica para quienes postulan por una modalidad especial, como primeros puestos, deportistas calificados o traslados.',
   'Las modalidades y los requisitos cambian según la universidad. Indica a Secretaría a qué institución y modalidad postulas para elegir tu ciclo.']
 };
 // Una sola selección para el buscador, la ficha, la guía y el mensaje.
 function choose(change){
  if(change.program)state.program=change.program;
  if(change.city)state.city=change.city;
  if('level' in change)state.levels[state.program]=change.level;
  if(change.reason)state.reason=change.reason;
  if('career' in change)state.career=change.career;
  if(undecided()||state.program!=='Preuniversitario'||state.career?.prep!==level())state.career=null;
  all('[data-city]').forEach(input=>input.value=state.city);
  all('[data-program]').forEach(input=>input.value=state.program);
  for(const input of all('[data-level]')){
   if(input.dataset.populated!==state.program){
    input.dataset.populated=state.program;
    const opts=coursePlans[state.program];
    input.closest('label').hidden=opts.length===1;
    input.previousElementSibling.textContent=state.program==='Preuniversitario'?'Área de preparación':'Grado';
    const options=opts.map(([label])=>[label,label]);
    if(opts.length>1&&!program.contains(input))options.unshift(['','Por definir']);
    replace(input,options);
   }
   input.value=program.contains(input)||coursePlans[state.program].length===1?level():(state.levels[state.program]||'');
  }
  $('#guide-reason').value=$('#consult-reason').value=state.reason;
  for(const field of all('.pu-guide [data-program],#contact-modal [data-program]')){
   field.closest('label').hidden=state.reason==='advice';
  }
  for(const field of all('.pu-guide [data-level],#contact-modal [data-level]')){
   field.closest('label').hidden=state.reason==='advice'||coursePlans[state.program].length===1;
  }
  $('#copy-status').textContent=$('#consult-status').textContent='';
  renderMessage();
  if(program.open)renderPlan();
 }
 replace($('#consult-reason'),[...$('#guide-reason').options].map(o=>[o.value,o.text]));
 all('[data-program]').forEach(input=>replace(input,names.map(name=>[name,name])));
 for(const key of ['city','program','level']){
  all('[data-'+key+']').forEach(input=>input.onchange=()=>choose({[key]:input.value}));
 }
 all('#guide-reason,#consult-reason').forEach(input=>input.onchange=()=>choose({reason:input.value}));
 const office=()=>$('#portal-sites [data-site="'+state.city+'"]');
 function renderMessage(){
  const place=cityName[state.city];
  const details=state.levels[state.program]&&description()?' ('+description()+')':'';
  const objective=state.career?' Me interesa '+state.career.name+' en '+state.career.uni+'.':'';
  const questions={
   all:'¿Cuándo empieza el próximo ciclo? ¿Qué turnos tienen vacantes y cuánto cuestan la matrícula y el ciclo?',
   hours:'¿Qué días y a qué hora hay clases? ¿Qué turnos tienen vacantes?',
   price:'¿Cuánto debo pagar al matricularme? ¿Cuánto cuesta el ciclo completo y qué opciones de beca hay?',
   docs:'¿Qué documentos debo llevar y en qué horario atiende Secretaría?'
  };
  const intro='quisiera información para la matrícula en ';
  const message=state.reason==='advice'?
   'Hola, PreU. Quiero estudiar en la sede de '+place+' y aún no sé qué programa elegir. ¿Podrían orientarme?':
   'Hola, PreU. '+intro+state.program+details+' en la sede de '+place+'.'+objective+' '+questions[state.reason];
  const link=office().querySelector('[data-contact-link] a');
  $('#contact-phone').textContent=place+' · '+office().querySelector('[data-contact-link]').textContent;
  for(const id of ['guide','consult']){
   $('#'+id+'-message').textContent=message;
   const dest=$('#'+id+'-link');
   dest.hidden=!link;
   if(!link){dest.removeAttribute('href');continue}
   const url=new URL(link.href);url.searchParams.set('text',message);
   dest.href=url.href;dest.setAttribute('aria-label','Abrir WhatsApp de '+place);
  }
  $('#guide-message').classList.toggle('no-contact',!link);
  if(!link)$('#copy-status').textContent='WhatsApp pendiente de confirmación. Puedes copiar la consulta o visitar la sede.';
 }
 for(const id of ['guide','consult']){
  $('#'+id+'-copy').onclick=async()=>{
   const text=$('#'+id+'-message'),status=id==='guide'?$('#copy-status'):$('#consult-status');
   let copied=false;
   try{await navigator.clipboard.writeText(text.textContent);copied=true}
   catch{
    const selection=window.getSelection();
    selection.selectAllChildren(text);
    try{copied=document.execCommand('copy')}catch{}
    if(copied)selection.removeAllRanges();
   }
   status.textContent=copied?'Mensaje copiado.':'Selecciona el texto y usa la opción Copiar de tu dispositivo.';
  };
 }
 function renderTimetable(){
  const name=state.program, holder=$('#plan-times'),pause=recessFor(name);
  const blocks=templateBlocks(name,'COMPLETO',state.city);
  holder.replaceChildren();
  for(const type of new Set(blocks.map(b=>b.type))){
   const group=blocks.filter(b=>b.type===type);
   const days=group[0].days;
   const row=el('div','');
   row.append(el('strong',type==='Clase'?'Mañana':type),
    el('span',days.join('')==='01234'?'Lunes a viernes':days.map(i=>weekDays[i]).join(' · ')),
    el('b',period12(group[0].start,group.at(-1).end)));
   holder.append(row);
  }
  $('#plan-break').textContent='Receso de '+period12(pause.start,pause.end)+'. Confirma el turno de tu salón en Secretaría.';
  const target=$('#published');
  target.replaceChildren();
  if(!rows){target.textContent=timetableError?'No pudimos consultar las clases publicadas. Confirma el horario con tu sede.':'Buscando clases publicadas…';return}
  const matching=rows.filter(r=>r.site===state.city&&r.modality===name&&(!r.audience||r.audience===level()));
  if(!matching.length){target.textContent='Aún no hay clases publicadas para esta selección.';return}
  const box=el('details','');
  box.append(el('summary','Clases publicadas ('+matching.length+')'));
  let prev='';
  for(const row of matching){
   const range=formatAcademicDate(row.start_date)+' al '+formatAcademicDate(row.end_date);
   if(prev!==range){box.append(el('strong','Del '+range));prev=range}
   const shift={MAÑANA:'Mañana',TARDE:'Tarde',COMPLETO:'Completo'}[row.shift];
   box.append(el('p',[weekDays[row.weekday],period12(row.start_time,row.end_time),row.course,shift].filter(Boolean).join(' · ')));
  }
  target.append(box);
 }
 function renderPlan(){
  const name=state.program,info=brochures[name];
  $('#program-name').textContent=name==='Primaria'?'Primaria · Prekids':name;
  $('#program-summary').textContent=programInfo[name][0];
  $('#program-context').textContent=['Academia PreU',cityName[state.city],description()].filter(Boolean).join(' · ');
  $('#picked-career').hidden=!state.career;
  $('#picked-career span').textContent=state.career?state.career.name+' · '+state.career.uni:'';
  const fees=$('#plan-fees');
  fees.replaceChildren();
  const configured=feeSettings.some(f=>f.site===state.city&&f.program===name);
  tuition(state.city,name).forEach((price,i)=>{
   const item=el('div','');item.append(el('span',feeTitles[i]),el('strong',feeDisplay(price)));fees.append(item);
  });
  const source=configStatus==='failed'?'No pudimos actualizar la información. Mostramos el folleto de PreU.':configStatus==='pending'?'Consultando tarifas de tu sede…':configured?'Importes publicados por tu sede.':'Importes del folleto de PreU.';
  $('#fee-note').textContent=source+' Confirma los montos del ciclo y si incluyen la matrícula. «Consultar» indica que falta confirmar el precio.';
  const subjects=coursePlans[name].find(([n])=>n===level())[1].split(', ');
  $('#course-text').replaceChildren(...subjects.map(s=>el('li',s)));
  $('#subject-heading').textContent='Cursos'+(description()?' · '+description():'');
  $('#extras-title').textContent=name==='Preuniversitario'?'Formación complementaria':name==='Dirimencia'?'Tipos de ciclo':info.extra;
  $('#plan-extras').textContent=info.activities.join(' · ');
  $('#plan-tip').textContent=programInfo[name][1];
  $('#visit-location').textContent=['Sede '+cityName[state.city],office().querySelector('[data-contact-address]').textContent,office().querySelector('[data-contact-link]').textContent].join(' · ');
  renderTimetable();
 }
 function show(dialog){
  frontCarousel.setVisible(false);
  dialog.showModal();
  dialog.scrollTop=0;
  dialog.querySelector('.pu-scroll').scrollTop=0;
 }
 function viewPlan(change={}){
  const viewed=change.program||state.program;
  choose({...change,reason:'all',level:change.level||state.levels[viewed]||coursePlans[viewed][0][0]});
  renderPlan();show(program);
 }
 $('#picked-career button').onclick=()=>choose({career:null});
 $('#find-plan').onsubmit=e=>{e.preventDefault();viewPlan()};
 all('[data-open]').forEach(b=>b.onclick=()=>viewPlan({program:b.dataset.open}));
 all('[data-inquire]').forEach(b=>b.onclick=()=>{
  if(program.open)program.close();
  choose({reason:'all'});show(contact);
 });
 all('[data-close]').forEach(b=>b.onclick=()=>b.closest('dialog').close());
 all('.pu-modal').forEach(dialog=>{
  dialog.addEventListener('close',()=>{
   if(!root.querySelector('dialog[open]')&&!root.hidden)frontCarousel.setVisible(true);
  });
  dialog.addEventListener('click',event=>{
   if(event.target!==dialog)return;
   const r=dialog.getBoundingClientRect();
   if(event.clientX<r.left||event.clientX>r.right||event.clientY<r.top||event.clientY>r.bottom)dialog.close();
  });
 });
 // Preparar un documento normal de impresión sin recortar el contenido de la ventana modal.
 $('#print-plan').onclick=()=>{
  $('#print-sheet')?.remove();
  const sheet=el('section','');
  sheet.id='print-sheet';
  sheet.append(el('h1','Academia PreU · '+cityName[state.city]),
   el('h2',[state.program,description()].filter(Boolean).join(' · ')));
  if(state.career)sheet.append(el('p',$('#picked-career span').textContent));
  sheet.append(el('p',$('#program-summary').textContent),$('.pu-plan').cloneNode(true));
  sheet.querySelectorAll('[id]').forEach(node=>{node.classList.add('print-'+node.id);node.removeAttribute('id')});
  sheet.querySelectorAll('details').forEach(d=>d.open=true);
  root.append(sheet);window.print();
 };
 window.addEventListener('afterprint',()=>$('#print-sheet')?.remove());
 all('[data-filter]').forEach(b=>b.onclick=()=>{
  all('[data-filter]').forEach(item=>item.setAttribute('aria-pressed',String(item===b)));
  all('[data-group]').forEach(item=>item.hidden=b.dataset.filter!=='all'&&item.dataset.group!==b.dataset.filter);
 });
 const goal=$('#goal'),goalAction=$('#goal-action'),goalText=$('#goal-text');
 const intro=goalText.textContent;
 const recommendations={
  Primaria:'En Primaria, el punto de partida es el grado del estudiante. Consulta qué ejercicios y talleres se ofrecen para su edad.',
  Secundaria:'Secundaria te ayuda a repasar los cursos del colegio. Si tu objetivo principal es un examen universitario, compara también Preuniversitario.',
  COAR:'El grupo COAR combina razonamiento y comprensión lectora con preparación para la entrevista. Confirma si tu grado corresponde al grupo.',
  Preuniversitario:'En Preuniversitario eliges un área según la carrera. Si aún no sabes cuál te corresponde, usa el buscador de carreras que está debajo.',
  Dirimencia:'Consulta por Dirimencia si postulas por primeros puestos, deporte calificado o traslado. Revisa primero qué tipo de evaluación exige tu universidad.',
  orientar:'Secretaría puede orientarte. Cuéntale en qué grado estás o si terminaste el colegio, y qué cursos quieres reforzar.'
 };
 goal.onchange=()=>{
  const value=goal.value;
  goalText.textContent=recommendations[value]||intro;goalAction.hidden=!value;
  goalAction.textContent=value==='orientar'?'Pedir orientación →':'Ver '+value+' →';
 };
 goalAction.onclick=()=>{
  if(goal.value==='orientar'){choose({reason:'advice'});show(contact)}
  else if(names.includes(goal.value))viewPlan({program:goal.value});
 };
 all('.pu-tabs button').forEach(b=>b.onclick=()=>{
  all('.pu-tabs button').forEach(item=>{
   item.setAttribute('aria-pressed',String(item===b));$('#'+item.getAttribute('aria-controls')).hidden=item!==b;
  });
 });
 async function careers(){
  const uni=$('#uni-public'),area=$('#area-public'),q=$('#career-query');
  const list=$('#career-options'),title=$('#career-title'),clear=$('#clear-careers');
  const norm=s=>s.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase().trim();
  const catalog=await getPublic('programs');
  const available=catalog.flatMap(u=>u.areas.flatMap(a=>a.careers.map(name=>({
   name,uni:u.name,code:u.code,prep:a.institutionalArea,area:a.name,search:norm(name+' '+u.name)
  }))));
  replace(uni,[['','Todas'],...catalog.map(u=>[u.code,u.name])]);
  const pageSize=8,prev=$('#career-prev'),next=$('#career-next'),pager=$('#career-pager');
  let offset=0;
  function render(start=0){
   offset=typeof start==='number'?start:0;
   const terms=norm(q.value).split(/\s+/);
   const matches=available.filter(c=>(!uni.value||c.code===uni.value)&&(!area.value||c.area===area.value)&&terms.every(t=>c.search.includes(t)));
   title.textContent=matches.length===1?'1 resultado':matches.length+' resultados';
   list.replaceChildren();
   if(!matches.length){
    list.append(el('li','Prueba con otra palabra o quita un filtro. Si no encuentras tu carrera, consulta a Secretaría.'));
   }
   pager.hidden=matches.length<=pageSize;
   prev.disabled=offset===0;next.disabled=offset+pageSize>=matches.length;
   $('#career-range').textContent=matches.length?(offset+1)+'–'+Math.min(offset+pageSize,matches.length)+' de '+matches.length:'';
   for(const c of matches.slice(offset,offset+pageSize)){
    const row=el('li',''),button=el('button','');
    button.type='button';
    const desc=el('span','');
    desc.append(el('strong',c.name),el('small',c.uni+' · '+c.area));
    button.append(desc,el('span','PreU · '+c.prep+' →'));
    button.onclick=()=>viewPlan({program:'Preuniversitario',level:c.prep,career:c});
    row.append(button);list.append(row);
   }
   list.scrollTop=0;
  }
  function updateAreas(){
   const areas=[...new Set(available.filter(c=>!uni.value||uni.value===c.code).map(c=>c.area))];
   replace(area,[['','Todas'],...areas.map(name=>[name,name])]);
   render();
  }
  prev.onclick=()=>render(Math.max(0,offset-pageSize));
  next.onclick=()=>render(offset+pageSize);
  uni.disabled=area.disabled=false;
  uni.onchange=updateAreas;area.onchange=render;q.oninput=render;
  clear.onclick=()=>{q.value='';uni.value='';updateAreas();q.focus()};
  updateAreas();
 }
 const menu=$('#pu-menu'),bar=$('.pu-header'),nav=$('#pu-nav');
 function toggleMenu(open){
  menu.setAttribute('aria-expanded',String(open));
  nav.classList.toggle('is-open',open);
  menu.setAttribute('aria-label',open?'Cerrar menú':'Menú de navegación');
  if(open)nav.scrollTop=0;
 }
 const mobileNav=matchMedia('(max-width:970px)');
 mobileNav.onchange=()=>toggleMenu(false);
 menu.onclick=()=>toggleMenu(!nav.classList.contains('is-open'));
 document.addEventListener('click',e=>{if(!menu.contains(e.target))toggleMenu(false)});
 document.addEventListener('focusin',e=>{if(!bar.contains(e.target))toggleMenu(false)});
 document.addEventListener('keydown',e=>{if(e.key==='Escape'&&nav.classList.contains('is-open')){toggleMenu(false);menu.focus()}});
 const links=all('#pu-nav a');
 function highlight(){
  if(root.hidden)return;
  let current=links[0];
  for(const link of links)if($(link.hash).getBoundingClientRect().top<bar.offsetHeight+100)current=link;
  for(const link of links){
   if(link===current)link.setAttribute('aria-current','location');else link.removeAttribute('aria-current');
  }
 }
 window.addEventListener('scroll',highlight,{passive:true});highlight();
 choose({});
 loadPublicContacts().then(()=>{renderMessage();if(program.open)renderPlan()});
 careers().catch(()=>{
  $('#career-title').textContent='El catálogo no está disponible.';
  $('#career-query').disabled=true;
  $('#clear-careers').textContent='Reintentar';
  $('#clear-careers').onclick=()=>location.reload();
  $('#career-options').append(el('li','También puedes pedir orientación en Secretaría.'));
 });
 getPublic('presentation').then(data=>{
  if(typeof showProgramPhotos==="function")showProgramPhotos(data.programImages||{});
  feeSettings=data.fees;weekPlans=data.templates;configStatus='ready';
  frontCarousel.setImages(data.images);frontCarousel.setVideo(data.video);
 }).catch(()=>{configStatus='failed'}).finally(()=>{if(program.open)renderPlan()});
 getPublic('timetable').then(data=>{rows=data}).catch(()=>{timetableError=true}).finally(()=>{if(program.open)renderTimetable()});
 window.addEventListener('preu:fees',()=>{if(program.open)renderPlan()});
})();
