// Resumen académico. Cada consulta vuelve a aplicar el alcance de sede del usuario.
function campusNode(tag,cls,content=''){
 const node=lineText(tag,content);node.className=cls;return node;
}
function metricFigure(title,total,description,palette){
 const box=campusNode('section','stat-box '+palette);
 const header=campusNode('div','stat-title');
 const heading=lineText('h3',title);
 const symbol=campusNode('span','stat-symbol');
 const icons={trend:'Matriculados',rooms:'Salones y vacantes',areas:'Reportes',vacancies:'Nueva matrícula'};
 symbol.innerHTML=navIcons[icons[palette]]||navIcons['Centro de mando'];
 heading.prepend(symbol);
 header.append(heading,lineText('strong',total.toLocaleString('es-PE')));
 box.append(header,campusNode('p','stat-sub',description));
 return box;
}
function studentTrend(trend,asOf){
 const sum=trend.reduce((n,r)=>n+r.total,0);
 const box=metricFigure('Estudiantes matriculados',sum,'Acumulado de estudiantes únicos · 6 meses','trend');
 const periods=[];
 const month=asOf.slice(0,7);
 const [y,m]=month.split('-').map(Number);
 for(let i=5;i>=0;i--){
  const date=new Date(y,m-1-i,1);
  const key=date.getFullYear()+'-'+String(date.getMonth()+1).padStart(2,'0');
  const count=trend.filter(r=>r.month<=key).reduce((s,r)=>s+r.total,0);
  periods.push({label:date.toLocaleString('es-PE',{month:'short'}).replace('.',''),count});
 }
 const figure=campusNode('div','line-view');
 const ns='http://www.w3.org/2000/svg';
 function svg(tag,attrs){
  const el=document.createElementNS(ns,tag);
  for(const [name,value] of Object.entries(attrs))el.setAttribute(name,value);
  return el;
 }
 const plot=svg('svg',{viewBox:'0 0 360 130',role:'img','aria-label':periods.map(p=>p.label+' '+p.count).join(', ')});
 const gradient=svg('linearGradient',{id:'students-fade',x2:'0%',y2:'100%'});
 gradient.append(svg('stop',{offset:'0%','stop-color':'currentColor','stop-opacity':'.26'}),svg('stop',{offset:'100%','stop-color':'currentColor','stop-opacity':'.02'}));
 plot.append(gradient);
 for(const y of [26,67,108])plot.append(svg('path',{d:'M19 '+y+'H341',stroke:'var(--line)','stroke-dasharray':'3 4'}));
 const points=periods.map((p,i)=>[20+i*64,105-76*p.count/Math.max(sum,1)]);
 const line='M'+points.join(' L');
 plot.append(svg('path',{d:line+' V108 H20 Z',fill:'url(#students-fade)'}),
  svg('path',{d:line,stroke:'currentColor',fill:'none','stroke-width':3,'stroke-linejoin':'round'}));
 points.forEach(([x,y],i)=>{
  plot.append(svg('circle',{cx:x,cy:y,r:4,fill:'var(--surface)',stroke:'currentColor','stroke-width':2.5}));
  for(const [v,at,weight] of [[periods[i].count,y-10,700],[periods[i].label,126,500]]){
   const label=svg('text',{x,y:at,'text-anchor':'middle',fill:weight===700?'var(--ink)':'var(--muted)','font-size':11,'font-weight':weight});
   label.textContent=v;plot.append(label);
  }
 });
 figure.append(plot);box.append(figure);
 return box;
}
function classroomBars(rooms){
 const distinct=[...new Map(rooms.map(r=>[r.id,r])).values()];
 const box=metricFigure('Salones activos',distinct.length,'Distribución por turno','rooms');
 const bars=campusNode('div','room-bars');
 const groups=shiftOptions.map(([value,label])=>[label.split(' (')[0],distinct.filter(r=>r.shift===value).length]);
 const max=Math.max(1,...groups.map(g=>g[1]));
 for(const [label,count] of groups){
  const col=campusNode('div','room-col');
  const fill=campusNode('div','room-fill');
  fill.style.height=(count/max*70)+'%';
  col.append(lineText('strong',count),fill,lineText('span',label));
  bars.append(col);
 }
 box.append(bars);
 return box;
}
function areaWheel(rows,openArea){
 const sum=rows.reduce((n,r)=>n+r.total,0);
 const box=metricFigure('Matrículas por área',sum,'Distribución de matrículas validadas','areas');
 const wrap=campusNode('div','area-wrap');
 const wheel=campusNode('div','area-wheel');
 const list=campusNode('div','area-legend');
 const segments=[];
 const colors=['#2563eb','#0d9488','#fbbf24','#94a3b8','#be4569','#0284c7'];
 const names=['Ingenierías','Biomédicas','Sociales','Sin área'];
 let accumulated=0;
 const classes=[...new Set([...names,...rows.map(r=>r.category)])];
 classes.forEach((name,i)=>{
  const count=rows.find(row=>row.category===name)?.total||0;
  const color=colors[i%colors.length];
  if(i===3&&!count)return;
  const row=campusNode('div','legend-item');
  row.style.setProperty('--swatch',color);
  const part=sum?count/sum*100:0;
  const label=count?btn(name,()=>openArea(name),'area-detail'):lineText('span',name);
  if(count){
   label.title='Ver matrículas de '+name;
   label.setAttribute('aria-label',label.title);
  }
  row.append(label,lineText('small',part.toLocaleString('es-PE',{maximumFractionDigits:1})+' %'),lineText('strong',count));
  list.append(row);
  if(count){segments.push(color+' '+accumulated+'% '+(accumulated+part)+'%');accumulated+=part}
 });
 if(sum)wheel.style.background='conic-gradient('+segments.join(',')+')';
 const center=campusNode('div','wheel-center');
 center.append(lineText('strong',sum),lineText('small','Total'));wheel.append(center);
 wrap.append(wheel,list);box.append(wrap);
 return box;
}
function vacancyBars(rooms){
 const available=rooms.filter(r=>r.cycle_id).map(r=>({...r,free:Math.max(0,r.capacity-r.confirmed-r.pending)}));
 const total=k=>available.reduce((n,r)=>n+r[k],0);
 const box=metricFigure('Vacantes disponibles',total('free'),'Capacidad '+total('capacity')+' · Ocupadas '+total('confirmed')+' · Reservadas '+total('pending'),'vacancies');
 const list=campusNode('div','seat-list');
 if(!available.length)list.append(campusNode('p','no-seats','Sin salones vinculados a ciclos activos.'));
 for(const r of available.sort((a,b)=>a.free/a.capacity-b.free/b.capacity)){
  const row=campusNode('div','seat');
  const top=campusNode('div','seat-title');
  top.append(lineText('strong',r.name),lineText('span',r.free+' de '+r.capacity+(r.free===1?' libre':' libres')));
  const bar=campusNode('div','seat-bar');
  const part=campusNode('i','');
  part.style.width=(100*r.free/r.capacity)+'%';
  if(!r.free)row.classList.add('full');
  bar.append(part);
  row.append(top,bar,lineText('small',r.site+' · '+r.cycle+' · '+shiftLabel(r.shift)));
  list.append(row);
 }
 if(available.length>2){list.tabIndex=0;list.setAttribute('aria-label','Vacantes de todos los salones')}
 box.append(list);
 return box;
}
// El panel solo recibe agregados. Los nombres se consultan en los módulos autorizados.
let debtPreset=null,validationPreset=null;
const dashSum=(rows,key)=>rows.reduce((sum,r)=>sum+Number(r[key]||0),0);
const dashPercent=(n,d)=>d?(100*n/d).toLocaleString('es-PE',{maximumFractionDigits:1})+' %':'—';
const dashSite=code=>code==='PUNO'?'Puno':'Juliaca';
const dashFree=r=>Math.max(0,r.capacity-r.confirmed-r.pending);
const dashScore=exams=>dashPercent(dashSum(exams,'points'),100*dashSum(exams,'papers'));
function dashWeek(metrics,day){
 return Array.from({length:7},(_,i)=>{
  const date=new Date(day+'T12:00:00Z');
  date.setUTCDate(date.getUTCDate()-6+i);
  const key=date.toISOString().slice(0,10);
  const items=metrics.week.filter(r=>r.day===key);
  const label=date.toLocaleDateString('es-PE',{weekday:'short',timeZone:'America/Lima'}).replace('.','');
  return {key,label:i===6?'Hoy':label,entries:dashSum(items,'entries'),late:dashSum(items,'late'),cents:dashSum(items,'cents')};
 });
}
function dashBars(days,cash,selection){
 const grid=campusNode('div','cmd-bars'),output=campusNode('p','cmd-readout');
 output.setAttribute('aria-live','polite');
 const key=cash?'cents':'entries',max=Math.max(1,...days.map(r=>r[key]));
 function describe(r){
  return formatAcademicDate(r.key)+' · '+(cash?money(r.cents)+' cobrados':r.entries+' entradas · '+r.late+(r.late===1?' tardanza':' tardanzas'));
 }
 function choose(i){
  selection.index=i;
  [...grid.children].forEach((column,j)=>column.setAttribute('aria-pressed',String(i===j)));
  output.textContent=describe(days[i]);
 }
 for(const [i,r] of days.entries()){
  const button=btn('',()=>choose(i),'cmd-bar');
  button.setAttribute('aria-label',describe(r));
  button.title=describe(r);
  const track=campusNode('span','cmd-track'),fill=campusNode('span','cmd-fill');
  fill.style.height=(r[key]/max*100)+'%';
  if(!cash&&r.late){
   const late=campusNode('span','cmd-late');
   late.style.height=(r.late/r.entries*100)+'%';fill.append(late);
  }
  const val=cash?r.cents/100:r.entries;
  const compact=val.toLocaleString('es-PE',{notation:val>=1000?'compact':'standard',maximumFractionDigits:val>=100?0:2});
  track.append(fill);
  button.append(lineText('b',compact),track,lineText('span',r.label));
  grid.append(button);
 }
 choose(selection.index);
 return [grid,output];
}
function dashListRow(title,note,value,action){
 const row=action?btn('',action,'cmd-row'):campusNode('div','cmd-row');
 const info=campusNode('span','cmd-info');
 info.append(lineText('strong',title),lineText('small',note));
 row.append(info,lineText('b',value+(action?'  ›':'')));
 return row;
}
function dashBreakdown(data,mode,selection,finance){
 const m=data.metrics,day=data.instant.slice(0,10);
 const box=campusNode('section','cmd-box');
 const titles=['Entradas de la semana','Cobros de la semana','Saldos vencidos por ciclo','Rendimiento en simulacros','Disponibilidad por salón','Asistencia por salón'];
 const notes=['Últimos 7 días · Azul para puntuales y dorado para tardanzas.','Últimos 7 días · Soles cobrados sin pagos anulados.','Selecciona un ciclo para revisar sus pagos vencidos.','Porcentaje del puntaje máximo por prueba publicada. Se excluyen los ausentes.','Los cupos reservados ya se descontaron del total disponible.','Las entradas pendientes no se contabilizan como faltas.'];
 box.append(lineText('h3',titles[mode]),lineText('p',notes[mode]));
 if(mode<2){
  box.append(...dashBars(dashWeek(m,day),mode===1,selection));
  return box;
 }
 const list=campusNode('div','cmd-scroll');
 if(mode===2)for(const debt of m.debts){
  list.append(dashListRow(debt.cycle+' · '+debt.modality,dashSite(debt.site)+' · '+debt.students+' con deuda · Desde '+formatAcademicDate(debt.oldest),money(debt.cents),()=>finance(debt)));
 }
 if(mode===3)for(const exam of m.exams){
  const row=dashListRow(exam.title,formatAcademicDate(exam.exam_date)+' · '+dashSite(exam.site)+' · '+exam.papers+' evaluaciones',dashScore([exam]));
  if(exam.papers){
   const meter=document.createElement('progress');meter.max=100;meter.value=Math.max(0,exam.points/exam.papers);meter.setAttribute('aria-label',exam.title);row.append(meter);
  }
  list.append(row);
 }
 if(mode===4)for(const room of data.rooms.filter(r=>r.cycle_id).sort((a,b)=>dashFree(a)-dashFree(b))){
  list.append(dashListRow(room.name+' · '+room.modality,dashSite(room.site)+' · '+room.cycle+' · '+shiftLabel(room.shift),dashFree(room)+' de '+room.capacity+' libres'));
 }
 if(mode===5){
  for(const r of m.attendance.filter(r=>['Sin marcar','Ausente'].includes(r.state))){
   list.append(dashListRow(r.room+' · '+r.cycle,dashSite(r.site)+' · '+r.state,String(r.total)));
  }
  if(!list.childElementCount)list.append(lineText('p','Sin faltas ni entradas pendientes.'));
 }
 if(!list.childElementCount)list.append(campusNode('p','cmd-empty',mode===2?'No hay saldos vencidos en esta selección.':mode===3?'Aún no hay simulacros publicados.':'Aún no hay salones vinculados al ciclo.'));
 if(list.childElementCount>3){list.tabIndex=0;list.setAttribute('aria-label',titles[mode])}
 box.append(list);return box;
}
function dashCompare(data,selectSite){
 const box=campusNode('section','cmd-box cmd-compare');
 box.append(lineText('h3','Comparación de sedes'),lineText('p','Selecciona una sede para ver sus ciclos activos.'));
 const group=campusNode('div','cmd-sites');
 for(const site of ['PUNO','JULIACA']){
  const scoped=key=>data.metrics[key].filter(r=>r.site===site);
  const row=btn('',()=>selectSite(site),'cmd-site');
  const head=campusNode('span','cmd-location',dashSite(site)+'  ›');
  const week=scoped('week').filter(r=>r.day===data.instant.slice(0,10));
  row.append(head);
  const seats=data.rooms.filter(r=>r.cycle_id&&r.site===site).reduce((n,r)=>n+dashFree(r),0);
  for(const [label,n] of [['Estudiantes',dashSum(scoped('totals'),'students')],['Entradas hoy',dashSum(week,'entries')],['Cobros hoy',money(dashSum(week,'cents'))],['Vencido',money(dashSum(scoped('debts'),'cents'))],['Vacantes',seats],['Rendimiento',dashScore(scoped('exams'))]]){
   const cell=campusNode('span','cmd-cell');
   cell.append(lineText('small',label),lineText('b',n));row.append(cell);
  }
  group.append(row);
 }
 box.append(group);return box;
}
async function commandCenter(area){
 const shell=campusNode('div','campus cmd');
 shell.innerHTML='<section class="overview-head"><div><span>ACADEMIA PREU</span><h2>Resumen académico</h2></div><div class="overview-filters"><label>Sede<select id="overview-site"></select></label><label>Ciclo<select id="overview-cycle"></select></label></div></section><div class="cmd-sync"><span></span></div><p class="cmd-error" role="alert"></p><div class="cmd-content"></div>';
 const site=shell.querySelector('#overview-site'),cycle=shell.querySelector('#overview-cycle');
 const content=shell.querySelector('.cmd-content'),info=shell.querySelector('.cmd-sync span'),error=shell.querySelector('.cmd-error');
 const admin=current.role==='ADMINISTRADOR';
 if(admin)site.append(new Option('Ambas sedes',''));
 for(const [value,name] of sitesForUser())site.append(new Option(name,value));
 site.disabled=site.options.length===1;
 const resetCycle=()=>cycle.replaceChildren(new Option('Todos los activos','0'));
 resetCycle();
 const version=r6LiveVersion,selection={index:6};
 let ticket=0,mode=0,automatic=true,snapshot=null,controller=null;
 const refresh=btn('Actualizar',()=>load(false),'outline');
 const pause=btn('Pausar',()=>{
  automatic=!automatic;
  pause.textContent=automatic?'Pausar':'Reanudar';
  clearTimeout(r6LiveTimer);
  if(automatic)load(false);else syncText();
 },'cmd-pause');
 shell.querySelector('.cmd-sync').append(pause);
 shell.querySelector('.overview-filters').append(refresh);
 function syncText(){
  const when=snapshot?new Date(snapshot.instant).toLocaleTimeString('es-PE',{timeZone:'America/Lima',hour:'2-digit',minute:'2-digit',second:'2-digit'}):'Sin actualizar';
  info.textContent=when+' · Lima · '+(automatic?'Cada 30 s':'En pausa');
  info.dataset.mode=error.textContent?'error':automatic?'on':'off';
 }
 function roster(target,areaName=''){
  const chosen=snapshot.cycles.find(c=>String(c.id)===cycle.value);
  pendingRosterFilters={Sede:site.value,Área:areaName,'Estado del ciclo':'Activo',Ciclo:chosen?chosen.name+' #'+chosen.id:''};
  showMenu(target);
 }
 function finance(debt){
  debtPreset={site:debt.site,id:String(debt.cycle_id),name:debt.cycle};
  showMenu(admin?'Finanzas':'Deudas y vigencia');
 }
 function selectSite(code){site.value=code;site.onchange()}
 const shortcuts=campusNode('div','campus-shortcuts');
 for(const [label,target] of [['Nueva matrícula','Nueva matrícula'],['Matriculados','Matriculados'],['Horarios','Horarios'],['Exportar Excel','Exportar Excel'],['Revisar materiales','Biblioteca virtual']]){
  shortcuts.append(btn(label,()=>['Matriculados','Exportar Excel'].includes(target)?roster(target):showMenu(target),target==='Nueva matrícula'?'primary':'outline'));
 }
 const reports=campusNode('details','cmd-reports');
 reports.append(lineText('summary','Reporte de operaciones por fechas · Filtros independientes'),operationsReport());
 const general=campusNode('details','cmd-reports');
 general.append(lineText('summary','Actividad general · '+(admin?'Ambas sedes':current.site)+' · Todos los ciclos'));
 const extra=campusNode('div','daily-grid');general.append(extra);
 general.ontoggle=async()=>{
  if(!general.open)return;
  extra.textContent='Consultando…';
  try{
   const totals=await api('dashboard');
   const labels={estudiantes_activos:'Estudiantes activos',matriculas_validadas:'Matrículas validadas',matriculas_pendientes:'Por validar',mensualidades_sin_cubrir:'Mensualidades pendientes',docentes_registrados:'Docentes',simulacros_publicados:'Simulacros publicados',asistencias_hoy:'Asistencias de hoy',ingresos_hoy_soles:'Ingresos de hoy'};
   extra.replaceChildren();
   for(const [key,label] of Object.entries(labels))if(key in totals)extra.append(pair(key==='ingresos_hoy_soles'?money(totals[key]*100):totals[key],label));
  }catch(e){extra.textContent=e.message}
 };
 area.append(shell,general,reports);
 function render(){
  const d=snapshot,m=d.metrics,day=d.instant.slice(0,10);
  const count=state=>dashSum(m.attendance.filter(r=>r.state===state),'total');
  const today=m.week.filter(r=>r.day===day),entries=dashSum(today,'entries'),late=dashSum(today,'late');
  const full=d.rooms.filter(r=>r.cycle_id&&!dashFree(r)).length;
  const free=d.rooms.filter(r=>r.cycle_id).reduce((n,r)=>n+dashFree(r),0);
  const pending=dashSum(m.totals,'pending');
  const cards=campusNode('div','cmd-cards'),workspace=campusNode('div','cmd-work');
  const alerts=campusNode('section','cmd-box cmd-alerts');
  function choose(index){
   mode=index;
   [...cards.children].forEach((b,i)=>b.setAttribute('aria-pressed',String(i===index)));
   workspace.firstElementChild.replaceWith(dashBreakdown(d,index,selection,finance));
  }
  const items=[
   ['Asistencia hoy',entries,late+(late===1?' tardanza':' tardanzas'),'Asistencia en vivo'],
   ['Cobros de hoy',money(dashSum(today,'cents')),'Pagos vigentes','Pagos'],
   ['Saldo vencido',money(dashSum(m.debts,'cents')),dashSum(m.debts,'bills')+(dashSum(m.debts,'bills')===1?' concepto':' conceptos'),'Deudas y vigencia'],
   ['Rendimiento',dashScore(m.exams),m.exams.length+(m.exams.length===1?' simulacro':' simulacros'),'Reportes'],
   ['Vacantes',free,full+(full===1?' salón lleno':' salones llenos'),'Salones y vacantes']
  ];
  items.forEach(([title,value,note,icon],i)=>{
   const card=btn('',()=>choose(i),'cmd-card'),symbol=campusNode('span','cmd-icon');
   symbol.innerHTML=navIcons[icon]||navIcons['Centro de mando'];symbol.setAttribute('aria-hidden','true');
   card.setAttribute('aria-pressed',String(i===mode));
   card.append(symbol,lineText('span',title),lineText('strong',value),lineText('small',note));
   cards.append(card);
  });
  alerts.append(lineText('h3','Por revisar'),lineText('p','Matrículas pendientes y asistencia de hoy.'));
  const jump=index=>()=>{
   choose(index);
   const target=workspace.firstElementChild;
   target.tabIndex=-1;target.focus({preventScroll:true});target.scrollIntoView({block:'nearest'});
  };
  const actions=[
   ['Matrículas por validar',pending,()=>{
    validationPreset={site:site.value,id:cycle.value,label:cycle.selectedOptions[0].textContent};
    showMenu('Estudiantes y validación');
   }],
   ['Entradas sin marcar',count('Sin marcar'),jump(5)],
   ['Faltas registradas',count('Ausente'),jump(5)],
   ['Ciclos con deuda vencida',m.debts.length,jump(2)],
   ['Salones sin cupo',full,jump(4)]
  ];
  for(const [name,n,act] of actions){
   const row=btn('',act,'cmd-alert');row.disabled=!n;
   row.append(lineText('span',name),lineText('b',n));alerts.append(row);
  }
  const meta=campusNode('p','cmd-note','Justificadas: '+count('Justificada')+' · Sin clase: '+count('Sin clase')+' · Suspendidas: '+count('Suspendida'));
  alerts.append(meta);
  workspace.append(dashBreakdown(d,mode,selection,finance),alerts);
  const grid=campusNode('div','chart-grid');
  grid.append(studentTrend(d.trend,d.instant),classroomBars(d.rooms),areaWheel(d.areas,name=>roster('Exportar Excel',name)),vacancyBars(d.rooms));
  content.replaceChildren(cards,workspace);
  if(!d.cycles.length){
   const empty=campusNode('div','cmd-setup');
   empty.append(lineText('strong','Aún no hay ciclos activos para esta selección.'),btn('Ver ciclos',()=>showMenu('Ciclos académicos'),'outline'));
   content.prepend(empty);
  }
  if(admin&&!site.value&&cycle.value==='0')content.append(dashCompare(d,selectSite));
  content.append(shortcuts,grid);
 }
 function alive(){return version===r6LiveVersion&&shell.isConnected}
 function schedule(){
  if(automatic&&alive())r6LiveTimer=setTimeout(()=>load(true),30000);
 }
 async function load(background,changed=false){
  if(!alive())return;
  clearTimeout(r6LiveTimer);
  if(background&&document.hidden){
   schedule();return;
  }
  if(changed){snapshot=null;content.replaceChildren();selection.index=6;error.textContent=''}
  const id=++ticket,selected=cycle.value,params=new URLSearchParams({site:site.value,cycle:selected});
  controller?.abort();controller=new AbortController();
  if(background)params.set('background','1');
  const requestController=controller,signal=requestController.signal,timeout=setTimeout(()=>requestController.abort(),15000);
  refresh.disabled=true;
  if(!snapshot)info.textContent='Consultando datos…';
  try{
   const d=await api('academic-overview?'+params,{signal});
   if(!alive()||ticket!==id)return;
   if(!d.metrics||!d.instant)throw Error('El servidor aún no ofrece el resumen actualizado.');
   const unchanged=background&&snapshot&&JSON.stringify({...snapshot,instant:snapshot.instant.slice(0,10)})===JSON.stringify({...d,instant:d.instant.slice(0,10)});
   if(!unchanged){
    const oldFocus=document.activeElement;
    const key=['cmd-card','cmd-bar','cmd-alert','cmd-site'].find(k=>oldFocus.classList.contains(k));
    const pos=key?[...content.querySelectorAll('.'+key)].indexOf(oldFocus):-1;
    const scroll=content.querySelector('.cmd-scroll')?.scrollTop||0;
    if(!snapshot||JSON.stringify(snapshot.cycles)!==JSON.stringify(d.cycles)){
     resetCycle();
     for(const c of d.cycles)cycle.append(new Option([c.name,c.modality,c.site].join(' · '),String(c.id)));
     cycle.value=selected;
    }
    snapshot=d;render();
    if(pos>=0)content.querySelectorAll('.'+key)[pos]?.focus({preventScroll:true});
    if(scroll&&content.querySelector('.cmd-scroll'))content.querySelector('.cmd-scroll').scrollTop=scroll;
   }else snapshot=d;
   error.textContent='';
  }catch(e){
   if(ticket===id&&alive()&&[401,403].includes(e.status)){
    snapshot=null;content.replaceChildren();extra.replaceChildren();general.open=false;
    if(e.status===401){automatic=false;location.reload();return}
    resetCycle();
   }
   if(ticket===id&&alive())error.textContent=(snapshot?'Se conservan las cifras de la última consulta. ':'')+(signal.aborted?'La consulta tardó demasiado.':e.message)+' Pulsa Actualizar para reintentar.';
  }finally{
   clearTimeout(timeout);
   if(ticket===id&&alive()){refresh.disabled=false;syncText();schedule()}
  }
 }
 site.onchange=()=>{resetCycle();load(false,true)};cycle.onchange=()=>load(false,true);
 await load(false);
}
