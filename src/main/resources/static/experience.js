function lineText(tag,text){
 const node=document.createElement(tag);
 node.textContent=text;
 return node;
}
function filterNavigation(term){
 const search=document.querySelector('#menu-search');
 search.value=term;
 const fold=value=>value.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();
 const nav=document.querySelector('#role-nav');
 for(const button of nav.querySelectorAll('button')){
  button.hidden=!fold(button.dataset.label).includes(fold(term.trim()));
 }
 for(const caption of nav.querySelectorAll('.nav-caption')){
  caption.hidden=Boolean(term.trim());
 }
 if(nav.querySelector('button:not([hidden])'))nav.querySelector('.no-results')?.remove();
 else if(!nav.querySelector('.no-results')){
  const empty=lineText('p','Sin coincidencias');
  empty.className='no-results';nav.append(empty);
 }
}
const menuSearch=document.querySelector('#menu-search');
menuSearch.oninput=()=>filterNavigation(menuSearch.value);
menuSearch.onkeydown=event=>{
 if(event.key==='Escape'&&menuSearch.value){event.preventDefault();event.stopPropagation();filterNavigation('')}
 if(event.key==='Enter'&&!event.isComposing)document.querySelector('#role-nav button:not([hidden])')?.click();
};

function breakRow(row,columns,program){
 const pause=recessFor(program);
 row.className='pause';
 const cell=row.insertCell();
 cell.colSpan=columns;
 const line=document.createElement('div');
 line.className='break-label';
 line.append(lineText('strong','Receso'),lineText('span',period12(pause.start,pause.end)));
 cell.append(line);
}

function dayControls(table,count){
 const bar=document.createElement('div');
 bar.className='day-picker';
 bar.dataset.days=String(count);
 function show(index){
  for(const row of table.rows){
   if(row.cells.length===1){row.cells[0].colSpan=index?2:count+1;continue}
   for(const cell of row.cells)cell.hidden=index>0&&cell.cellIndex!==0&&cell.cellIndex!==index;
  }
  table.classList.toggle('day-only',index>0);
  Array.from(bar.children).forEach((child,i)=>child.setAttribute('aria-pressed',String(i===index)));
 }
 ['Semana',...weekDays.slice(0,count)].forEach((name,i)=>{
  const button=btn(i?name.slice(0,3):name,()=>{bar.dataset.manual='yes';show(i)},'day-tab');
  button.setAttribute('aria-label',name);
  bar.append(button);
 });
 const today=['Mon','Tue','Wed','Thu','Fri','Sat','Sun'].indexOf(new Date().toLocaleDateString('en-US',{timeZone:'America/Lima',weekday:'short'}))+1;
 const autoDay=()=>show(today>=1&&today<=count?today:1);
 if(matchMedia('(max-width:960px)').matches)autoDay();else show(0);
 // Un cambio de orientación conserva el día elegido y todos los campos editados.
 bar.onLayoutChange=compact=>{
  if(bar.dataset.manual)return;
  if(compact)autoDay();else show(0);
 };
 return bar;
}

async function confirmedSchedule(){
 const staff=['ADMINISTRADOR','SECRETARÍA','AUXILIAR'].includes(current.role);
 const [rows,cycles,rooms,config]=await Promise.all([api('schedules'),staff?api('cycles'):[],staff?api('classrooms'):[],api('public/presentation')]);
 weekPlans=config.templates;
 if(!staff&&!rows.length)return panel('Horario confirmado',placeholder('Todavía no hay clases confirmadas.'));
 const root=document.createElement('div');
 root.className='schedule-view';
 const toolbar=document.createElement('div');
 toolbar.className='schedule-tools';
 const filter=document.createElement('select');
 filter.setAttribute('aria-label','Filtrar horario por ciclo y salón');
 if(rows.length)filter.append(new Option('Todas las clases confirmadas',''));
 const groupKey=row=>row.cycle_id+'-'+row.classroom_id;
 const groups=new Map(rows.map(row=>[groupKey(row),row]));
 if(staff)for(const c of cycles.filter(c=>c.status==='ACTIVO')){
  for(const r of rooms.filter(r=>Number(r.active)&&r.site===c.site&&r.modality===c.modality)){
   const key=c.id+'-'+r.id;
   if(!groups.has(key))groups.set(key,{cycle:c.name,modality:c.modality,site:c.site,classroom:r.name,shift:r.shift,start_date:c.start_date,end_date:c.end_date});
  }
 }
 for(const [id,row] of groups){
  filter.append(new Option([row.cycle,row.modality,row.site,row.classroom,shiftLabel(row.shift)].join(' · '),id));
 }
 if(groups.size)filter.value=groups.keys().next().value;
 else if(!rows.length)return panel('Horario semanal',placeholder('Registra un ciclo activo y un salón compatible para consultar su horario.'));
 const print=btn('Imprimir / PDF',()=>window.print());
 toolbar.append(filter,print);
 const content=document.createElement('div');
 root.append(toolbar,content);
 function draw(){
  const selected=rows.filter(row=>!filter.value||groupKey(row)===filter.value);
  const count=Math.max(5,...selected.map(row=>row.weekday+1));
  const table=document.createElement('table');
  table.className='confirmed-week';
  const head=table.createTHead().insertRow();
  for(const name of ['Hora',...weekDays.slice(0,count)])head.append(lineText('th',name));
  const body=table.createTBody();
  const interval=row=>row.start_time+' – '+row.end_time;
  const times=new Set(selected.map(interval));
  const group=groups.get(filter.value);
  const blocks=group?templateBlocks(group.modality,group.shift,group.site):[];
  for(const b of blocks)times.add(b.start+' – '+b.end);
  const pause=group?recessFor(group.modality):null;
  const pauseTime=pause?pause.start+' – '+pause.end:'';
  const includeBreak=!!pause&&(blocks.some(b=>b.start<pause.start)||selected.some(r=>r.start_time<'13:20'))&&!selected.some(r=>r.start_time<pause.end&&r.end_time>pause.start);
  if(includeBreak)times.add(pauseTime);
  for(const time of [...times].sort()){
   const tr=body.insertRow();
   if(includeBreak&&time===pauseTime){
    breakRow(tr,count+1,group.modality);continue;
   }
   const heading=document.createElement('th');heading.append(hourBand(...time.split(' – ')));tr.append(heading);
   for(let day=0;day<count;day++){
    const cell=tr.insertCell();
    const matches=selected.filter(row=>row.weekday===day&&interval(row)===time);
    if(!matches.length){
     const slot=blocks.find(b=>b.start+' – '+b.end===time&&b.days.includes(day));
     const overlaps=slot&&selected.some(r=>r.weekday===day&&r.start_time<slot.end&&r.end_time>slot.start);
     if(slot&&!overlaps&&staff){
      const hint=lineText('span','Por asignar');
      hint.className='slot-free';cell.append(hint);
     }else cell.textContent='—';
    }
    for(const row of matches){
     const block=document.createElement('article');
     block.className=row.start_time<'13:30'?'am':'pm';
     block.append(lineText('strong',row.course),lineText('small',row.teacher),
      lineText('small',[row.site,row.classroom,row.audience].filter(Boolean).join(' · ')));
     if(!filter.value)block.append(lineText('small',row.cycle+' · '+row.modality));
     cell.append(block);
    }
   }
  }
  const scroll=document.createElement('div');
  scroll.className='data-scroll';
  scroll.append(table);
  const title=group?filter.selectedOptions[0].text+(' · '+formatAcademicDate(group.start_date)+' al '+formatAcademicDate(group.end_date)):'Academia PreU · '+selected.length+(selected.length===1?' bloque semanal':' bloques semanales');
  content.replaceChildren(lineText('h3',title),dayControls(table,count),scroll);
 }
 filter.onchange=draw;
 draw();
 return panel('Horario semanal',root);
}

function clock12(time){
 const [h,m]=time.split(':');
 return (Number(h)%12||12)+':'+m+(Number(h)<12?' a. m.':' p. m.');
}
function period12(start,end){return clock12(start)+' – '+clock12(end)}
function displayTime(value){
 const s=String(value??'');
 if(/^\d{2}:\d{2}$/.test(s))return clock12(s);
 return s.replace(/^(\d{4}-\d\d-\d\d)[T ](\d\d:\d\d)(:\d\d)?(?:[.Z+\-\d:\[\]A-Za-z_/]*)$/,(_,date,time,seconds)=>date+' '+clock12(time).replace(' ',(seconds||'')+' '));
}
function timeSelect(initial){
 const input=document.createElement('select');
 input.append(new Option('Hora',''));
 for(let n=0;n<1440;n++){
  const value=String(Math.floor(n/60)).padStart(2,'0')+':'+String(n%60).padStart(2,'0');
  if(n%5===0||value===initial)input.append(new Option(clock12(value),value));
 }
 return input;
}
function fillFilter(select,title,values){
 const prev=select.value;
 select.replaceChildren(new Option(title,''));
 for(const value of [...new Set(values.filter(Boolean))].sort())select.append(new Option(value,value));
 if(values.includes(prev))select.value=prev;
}
let pendingRosterFilters=null;
async function rosterView(area,section){
 const exporting=section==='Exportar Excel';
 const preset=pendingRosterFilters;
 pendingRosterFilters=null;
 const data=await api('roster');
 if(active!==section)return;
 const fields=['Área','Sede','Ciclo','Estado del ciclo','Modalidad','Grado','Salón','Turno'];
 const records=data.map(row=>({
  Código:row.codigo,Apellidos:row.apellidos,Nombres:row.nombres,Sede:row.sede,
  Ciclo:row.ciclo+' #'+row.ciclo_id,'Estado del ciclo':row.estado_ciclo==='ACTIVO'?'Activo':'Inactivo',Modalidad:row.modalidad,Área:row.area||'Sin área',
  Grado:row.grado||'',Salón:row.salon,Turno:shiftLabel(row.turno)
 }));
 const ids=new Map(records.map((r,i)=>[r,data[i].matricula_id]));
 const root=document.createElement('div'),filters=document.createElement('div'),output=document.createElement('div');
 filters.className='roster-filters';
 const controls=fields.map(name=>{
  const label=lineText('label',name),select=document.createElement('select');
  const placeholder={'Área':'Todas las áreas','Sede':'Todas las sedes','Ciclo':'Todos los ciclos','Estado del ciclo':'Todos los estados','Modalidad':'Todas las modalidades'};
  fillFilter(select,placeholder[name]||'Todos',records.map(r=>r[name]));
  if(preset?.[name]){
   if(![...select.options].some(o=>o.value===preset[name]))select.append(new Option(preset[name],preset[name]));
   select.value=preset[name];
  }
  select.onchange=draw;
  label.append(select);filters.append(label);
  return select;
 });
 let visible=[];
 const search=document.createElement('input');
 search.value=preset?.query||'';search.type='search';search.placeholder='Nombre, apellido o código';
 search.setAttribute('aria-label',search.placeholder);search.oninput=draw;
 const count=lineText('strong','');count.setAttribute('aria-live','polite');
 const actions=document.createElement('div');
 actions.className='directory-tools';
 const download=btn('Descargar CSV',()=>{
  const quote=v=>'"'+String(v).replace(/^([\s]*[=+@-])/,"'$1").replaceAll('"','""')+'"';
  const lines=[Object.keys(visible[0]),...visible.map(r=>Object.values(r))];
  const file=new Blob(['\uFEFF',lines.map(r=>r.map(quote).join(';')).join('\r\n')],{type:'text/csv;charset=utf-8'});
  const link=document.createElement('a');
  link.href=URL.createObjectURL(file);link.download='Matriculados-PreU-'+new Date().toLocaleDateString('sv-SE',{timeZone:'America/Lima'})+'.csv';
  link.click();setTimeout(()=>URL.revokeObjectURL(link.href),30000);
 },'primary');
 const action=btn(exporting?'Descargar Excel':'Exportar Excel',async()=>{
  if(!exporting){
   pendingRosterFilters={query:search.value,...Object.fromEntries(controls.map((c,i)=>[fields[i],c.value]))};
   showMenu('Exportar Excel');return;
  }
  const selected=visible.map(r=>ids.get(r));
  root.inert=true;action.textContent='Preparando…';
  try{
   const res=await fetch('/api/roster/excel',{method:'POST',headers:{'Content-Type':'application/json','X-CSRF-Token':csrf},
     body:JSON.stringify({ids:selected,area:controls[0].value})});
   if(!res.ok)throw Error((await res.json()).detail||'No se pudo generar el archivo.');
   const link=document.createElement('a');
   link.href=URL.createObjectURL(await res.blob());
   link.download='Matriculados-'+(controls[0].value||'PreU').replace(/[^a-zA-ZÀ-ÿ0-9]+/g,'-')+'-'+new Date().toLocaleDateString('sv-SE',{timeZone:'America/Lima'})+'.xlsx';
   link.click();setTimeout(()=>URL.revokeObjectURL(link.href),30000);
   msg('Excel generado · '+selected.length+(selected.length===1?' registro':' registros'));
  }catch(e){msg(e.message,true)}
  finally{root.inert=false;action.textContent='Descargar Excel'}
 },exporting?'excel-btn':'primary');
 actions.append(search,count,btn('Limpiar',()=>{controls.forEach(c=>c.value='');search.value='';draw()}));
 if(exporting){download.className='outline';actions.append(download)}
 actions.append(action);
 root.className='desk roster-desk';
 const totals=document.createElement('div');
 root.append(totals,filters,actions,output);
 area.append(panel(exporting?'Padrón de matriculados':'Matrículas validadas',root));
 function draw(){
  const rows=records.filter(r=>controls.every((c,i)=>!c.value||r[fields[i]]===c.value));
  const fold=s=>s.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();
  visible=rows.filter(r=>fold([r.Código,r.Apellidos,r.Nombres].join(' ')).includes(fold(search.value.trim())));
  count.textContent=visible.length+' de '+records.length;
  action.disabled=download.disabled=!visible.length;
  summaryCards(totals,[['Matrículas',visible.length],['Estudiantes',new Set(visible.map(r=>r.Código)).size],['Ciclos',new Set(visible.map(r=>r.Ciclo)).size]]);
  pageList(output,visible,r=>personRow(r.Apellidos+', '+r.Nombres,r.Código+' · '+r.Sede,
    pair(r.Modalidad,r.Ciclo),pair(r.Salón+' · '+r.Turno,[r.Área,r.Grado].filter(Boolean).join(' · ')),tag('Validada','good')));
 }
 draw();
}

function hourBand(start,end){
 const span=document.createElement('span');
 span.className='hour-band';
 span.append(lineText('span',clock12(start)),lineText('span',clock12(end)));
 return span;
}

function tag(text,tone){
 const badge=lineText('span',text);
 badge.className='state-pill '+tone;
 return badge;
}
function pair(title,detail){
 const box=document.createElement('div');
 box.append(lineText('strong',title),lineText('small',detail||''));
 return box;
}
function summaryCards(node,items){
 node.className='desk-metrics';
 node.replaceChildren(...items.map(([title,n])=>pair(n,title)));
}
function personRow(name,detail,...cells){
 const entry=document.createElement('article');
 entry.className='person-row';
 const initials=name.split(/[, ]+/).filter(Boolean).slice(0,2).map(x=>x[0]).join('').toUpperCase();
 const avatar=lineText('span',initials);
 avatar.setAttribute('aria-hidden','true');
 entry.append(avatar,pair(name,detail),...cells);
 return entry;
}
function pageList(node,rows,render){
 let start=0;
 const size=15;
 function draw(){
  node.replaceChildren();
  if(!rows.length){node.append(lineText('p','Sin resultados para esta selección.'));return}
  const move=n=>{start+=n;draw();node.scrollIntoView({block:'start'})};
  const pager=document.createElement('div');
  pager.className='desk-pager';
  const prev=btn('Anterior',()=>move(-size)),next=btn('Siguiente',()=>move(size));
  prev.disabled=!start;next.disabled=start+size>=rows.length;
  pager.append(prev,lineText('span',(start+1)+' – '+Math.min(start+size,rows.length)+' de '+rows.length),next);
  node.append(...rows.slice(start,start+size).map(render));
  if(rows.length>size)node.append(pager);
 }
 draw();
}
function financeDesk(area,bills,payments,actions,closure,payment,log,today,preset=null){
 const main=document.createElement('div'),tabs=document.createElement('div');
 main.className='desk';tabs.className='desk-tabs';
 const cards=document.createElement('div'),bar=document.createElement('div'),results=document.createElement('div');
 bar.className='desk-query';
 const search=document.createElement('input');
 search.type='search';search.placeholder='Nombre, código o ID';
 search.setAttribute('aria-label',search.placeholder);
 function selector(name,options){
  const el=document.createElement('select');
  el.setAttribute('aria-label',name);
  el.append(new Option(name,''),...options.map(x=>new Option(x,x)));
  return el;
 }
 const site=selector('Todas',[...new Set(bills.map(b=>b.site))]);
 const kind=selector('Todos',['Mensualidad','Matrícula']);
 const status=selector('Todos',['Vencido','Pendiente','Pagado','Beca total']);
 site.hidden=current.role!=='ADMINISTRADOR';
 const controls=[search,site,kind,status];
 const cycle=selector('Todos los ciclos',[]);
 const cycles=new Map(bills.map(r=>[String(r.cycle_id),r.cycle+' #'+r.cycle_id]));
 if(preset){
  cycles.set(preset.id,preset.name+' #'+preset.id);
  if(![...site.options].some(o=>o.value===preset.site))site.append(new Option(preset.site,preset.site));
  site.value=preset.site;status.value='Vencido';
 }
 for(const [id,name] of cycles)cycle.append(new Option(name,id));
 if(preset)cycle.value=preset.id;
 controls.push(cycle);
 controls.forEach((el,i)=>{
  if(el.hidden)return;
  const label=lineText('label',['Buscar','Sede','Concepto','Estado','Ciclo'][i]);
  label.append(el);bar.append(label);
 });
 bar.append(btn('Limpiar' ,()=>{controls.forEach(c=>c.value='');draw()}));
 main.append(cards,bar,results);
 const receiptBox=r6Box('r6-stack'),receiptSearch=r6Find('Nombre, código o referencia'),view=r6Box(),barReceipts=r6Box('r6-tools');
 const first=btn('Buscar',()=>query(true)),more=btn('Ver más',()=>query(false));
 let shown=payments,term='';
 receiptSearch.maxLength=120;
 function receipts(){
  const rows=shown.map(p=>{
   const row={Estudiante:p.last_name+', '+p.first_name,Código:p.student_code,Sede:p.site,Referencia:p.reference,
    Concepto:p.kind.replace('MENSUALIDAD_MES_','Mes ').replace('MATRICULA','Matrícula'),Importe:money(p.amount_cents),
    Fecha:displayTime(p.at),Estado:Number(p.voided)?'Anulado':'Registrado'};
   Object.defineProperty(row,'payment',{value:p});return row;
  });
  view.replaceChildren(actionTable(rows,actions.map(a=>({label:a.label,when:r=>a.when(r.payment),click:r=>a.click(r.payment)}))));
 }
 async function query(reset){
  if(first.disabled)return;
  first.disabled=more.disabled=true;
  try{
   const q=reset?receiptSearch.value.trim():term;
   const data=await api('payments?'+new URLSearchParams({search:q,before:reset?0:shown.at(-1)?.id||0}));
   term=q;shown=reset?data:shown.concat(data);more.hidden=data.length<100;receipts();
  }catch(e){msg(e.message,true)}finally{first.disabled=more.disabled=false}
 }
 receiptSearch.onkeydown=e=>{if(e.key==='Enter'){e.preventDefault();query(true)}};
 barReceipts.append(receiptSearch,first,btn('Limpiar',()=>{receiptSearch.value='';query(true)}));
 more.hidden=shown.length<100;receiptBox.append(barReceipts,view,more);receipts();
 const sections=[['Saldos',main],['Registrar pago',payment],['Comprobantes',receiptBox],['Caja',closure]];
 if(log)sections.push(['Asistencia',log]);
 function open(index){
  sections.forEach(([,node],i)=>{
   node.hidden=i!==index;
   tabs.children[i].setAttribute('aria-pressed',i===index);
  });
 }
 const shell=document.createElement('div');
 shell.append(tabs);
 sections.forEach(([title,node],i)=>{tabs.append(btn(title,()=>open(i)));shell.append(node)});
 const secretary=current.role==='SECRETARÍA';
 const start=['Deudas y vigencia','Pagos','Comprobantes','Cierre de caja'].indexOf(active);
 tabs.hidden=secretary;
 if(start===0)payment.prepend(btn('Volver a los saldos',()=>open(0),'micro-btn'));
 if(start===1)payment.prepend(btn('Buscar por estudiante',()=>showMenu('Deudas y vigencia'),'micro-btn'));
 area.append(panel(secretary?active:'Control de pagos',shell));
 open(Math.max(0,start));
 const clean=v=>v.normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();
 const data=bills.map(r=>{
  const remaining=Math.max(0,r.amount_cents-r.paid_cents);
  const state=remaining?(r.due&&r.due<today?'Vencido':'Pendiente'):(r.scholarship===100?'Beca total':'Pagado');
  return {...r,remaining,state,concept:r.month_number?'Mensualidad':'Matrícula'};
 }).sort((a,b)=>Number(b.state==='Vencido')-Number(a.state==='Vencido')||b.remaining-a.remaining);
 const fields=payment.querySelector('form').elements;
 const identity=lineText('p','');
 payment.querySelector('form').before(identity);
 fields.enrollment_id.oninput=()=>{identity.textContent=''};
 function collect(r){
  fields.enrollment_id.value=r.enrollment_id;
  fields.kind.value=r.month_number?'MENSUALIDAD':'MATRICULA';
  fields.kind.onchange();
  fields.month_number.value=r.month_number||1;
  fields.amount_soles.value=(r.remaining/100).toFixed(2);
  fields.reference.value='';
  identity.textContent=r.last_name+', '+r.first_name+' · '+r.site+' · '+r.cycle;
  open(1);fields.reference.focus();
 }
 function draw(){
  const term=clean(search.value.trim());
  const rows=data.filter(r=>(!cycle.value||String(r.cycle_id)===cycle.value)&&(!site.value||r.site===site.value)&&(!kind.value||kind.value===r.concept)&&
   (!status.value||status.value===r.state)&&clean([r.last_name,r.first_name,r.code,r.enrollment_id,r.cycle].join(' ')).includes(term));
  const sum=items=>money(items.reduce((n,r)=>n+r.remaining,0));
  summaryCards(cards,[['Matrículas',new Set(rows.map(r=>r.enrollment_id)).size],['Saldo registrado',sum(rows)],['Vencido con fecha',sum(rows.filter(r=>r.state==='Vencido'))]]);
  pageList(results,rows,r=>{
   const opts=document.createElement('div');opts.className='pay-actions';
   opts.append(tag(r.state,r.remaining?(r.state==='Vencido'?'late':'wait'):'good'));
   if(r.remaining)opts.append(btn('Cobrar',()=>collect(r),'micro-btn'));
   const info=[r.due?'Vence '+formatAcademicDate(r.due):'',r.scholarship?'Beca '+r.scholarship+'%':''].filter(Boolean);
   return personRow(r.last_name+', '+r.first_name,r.code+' · '+r.site+' · #'+r.enrollment_id,
    pair(r.concept+(r.month_number?' '+r.month_number:''),[r.cycle,...info].join(' · ')),
    pair(money(r.remaining),'Pagado '+money(r.paid_cents)+' de '+money(r.amount_cents)),opts);
  });
 }
 controls.forEach(el=>el.oninput=draw);draw();
}

function accessOverview(area,records){
 const bar=document.createElement('div'),cards=document.createElement('div'),results=document.createElement('div');bar.className='toolbar';
 const search=document.createElement('input');search.type='search';search.placeholder='Buscar estudiante, DNI o código';search.setAttribute('aria-label','Buscar vigencia');
 const state=document.createElement('select');state.append(new Option('Todos los estados',''),...['VIGENTE','POR INICIAR','POR VENCER','VENCIDA','NO HABILITADA','REVOCADA','CICLO NO ACTIVO'].map(x=>new Option(x,x)));
 const site=document.createElement('select');site.append(new Option('Todas las sedes',''),...sitesForUser().map(s=>new Option(s[1],s[0])));site.hidden=current.role!=='ADMINISTRADOR';bar.append(search,state,site);
 const shell=document.createElement('div');shell.append(cards,bar,results);area.append(panel('Vigencia de matrículas',shell,'Cobertura de mensualidades por mes calendario, limitada al fin del ciclo. Aviso desde siete días antes del vencimiento.'));
 function draw(){const scoped=records.filter(r=>(!site.value||r.site===site.value)&&[r.first_name,r.last_name,r.dni,r.code,r.cycle].join(' ').toLowerCase().includes(search.value.toLowerCase()));
 summaryCards(cards,[['Vigentes',scoped.filter(r=>r.access_status==='VIGENTE').length],['Por vencer (0–7 días)',scoped.filter(r=>r.access_status==='POR VENCER').length],['Vencidas',scoped.filter(r=>r.access_status==='VENCIDA').length]]);
 const rows=scoped.filter(r=>!state.value||r.access_status===state.value).sort((a,b)=>a.days_remaining-b.days_remaining);
 results.replaceChildren(table(rows.map(r=>({'Estudiante':r.last_name+', '+r.first_name,'Código':r.code,'Sede':r.site,'Ciclo':r.cycle,'Estado':r.access_status,'Vigencia hasta':r.status==='VALIDADA'?r.valid_until:'—','Días restantes':r.status==='VALIDADA'?Math.max(0,r.days_remaining):'—','Matrícula pagada':money(r.registration_paid_cents),'Mensualidades pagadas':money(r.monthly_paid_cents)}))));}
 search.oninput=state.onchange=site.onchange=draw;draw();
}
