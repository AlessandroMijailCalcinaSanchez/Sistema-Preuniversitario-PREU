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
function studentTrend(trend){
 const sum=trend.reduce((n,r)=>n+r.total,0);
 const box=metricFigure('Estudiantes matriculados',sum,'Acumulado de estudiantes únicos · 6 meses','trend');
 const periods=[];
 const month=new Date().toLocaleDateString('sv-SE',{timeZone:'America/Lima'}).slice(0,7);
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
async function commandCenter(area){
 const shell=campusNode('div','campus');
 shell.innerHTML='<section class="overview-head"><div><span>ACADEMIA PREU</span><h2>Resumen académico</h2></div><div class="overview-filters"><label>Sede<select id="overview-site"></select></label><label>Ciclo<select id="overview-cycle"></select></label></div></section><div class="chart-grid" aria-live="polite"></div>';
 const site=shell.querySelector('#overview-site'),cycle=shell.querySelector('#overview-cycle');
 const grid=shell.querySelector('.chart-grid');
 if(current.role==='ADMINISTRADOR')site.append(new Option('Ambas sedes',''));
 for(const [value,name] of sitesForUser())site.append(new Option(name,value));
 site.disabled=site.options.length===1;
 const resetCycle=()=>cycle.replaceChildren(new Option('Todos los activos','0'));
 resetCycle();
 const refresh=btn('Actualizar',()=>load(),'outline');
 shell.querySelector('.overview-filters').append(refresh);
 let cycleOptions=[];
 function openRoster(target,areaName=''){
  const chosen=cycleOptions.find(c=>String(c.id)===cycle.value);
  pendingRosterFilters={Sede:site.value,Área:areaName,'Estado del ciclo':'Activo',Ciclo:chosen?chosen.name+' #'+chosen.id:''};
  showMenu(target);
 }
 const shortcuts=campusNode('div','campus-shortcuts');
 for(const [label,target] of [['Nueva matrícula','Nueva matrícula'],['Matriculados','Matriculados'],['Horarios','Horarios'],['Exportar Excel','Exportar Excel'],['Revisar materiales','Biblioteca virtual']]){
  const button=btn(label,()=>['Matriculados','Exportar Excel'].includes(target)?openRoster(target):showMenu(target),target==='Nueva matrícula'?'primary':'outline');
  shortcuts.append(button);
 }
 const summary=campusNode('section','daily-stats');
 shell.append(shortcuts,summary);
 area.append(shell,operationsReport());
 let version=0;
 async function load(){
  const request=++version;
  const params=new URLSearchParams({site:site.value,cycle:cycle.value});
  const selected=cycle.value;
  grid.setAttribute('aria-busy','true');
  refresh.disabled=true;grid.inert=true;shortcuts.inert=true;
  try{
   const [d,global]=await Promise.all([api('academic-overview?'+params),api('dashboard')]);
   if(request!==version||!shell.isConnected)return;
   resetCycle();
   cycleOptions=d.cycles;
   for(const c of d.cycles)cycle.append(new Option([c.name,c.modality,c.site].join(' · '),String(c.id)));
   cycle.value=selected;
   grid.replaceChildren(studentTrend(d.trend),classroomBars(d.rooms),areaWheel(d.areas,name=>openRoster('Exportar Excel',name)),vacancyBars(d.rooms));
   summary.replaceChildren(lineText('h3',current.role==='ADMINISTRADOR'?'Actividad general · Ambas sedes':'Actividad general · '+current.site));
   const stats=campusNode('div','daily-grid');
   const titles={estudiantes_activos:'Estudiantes activos',matriculas_validadas:'Matrículas validadas',matriculas_pendientes:'Por validar',mensualidades_sin_cubrir:'Mensualidades pendientes',docentes_registrados:'Docentes',simulacros_publicados:'Simulacros publicados',asistencias_hoy:'Asistencias de hoy',ingresos_hoy_soles:'Ingresos de hoy'};
   for(const [k,label] of Object.entries(titles)){
    if(global[k]!==undefined)stats.append(pair(k==='ingresos_hoy_soles'?money(global[k]*100):global[k],label));
   }
   summary.append(stats);
  }catch(e){if(request===version)grid.replaceChildren(lineText('p',e.message))}
  finally{if(request===version){grid.removeAttribute('aria-busy');refresh.disabled=false;grid.inert=false;shortcuts.inert=false}}
 }
 site.onchange=()=>{resetCycle();load()};cycle.onchange=load;
 await load();
}
