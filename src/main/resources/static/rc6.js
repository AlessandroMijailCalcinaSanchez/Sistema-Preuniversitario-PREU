'use strict';
function limaDay(){return new Date().toLocaleDateString('sv-SE',{timeZone:'America/Lima'})}
function r6Box(css=''){const el=document.createElement('div');el.className=css;return el}
function r6Find(hint='Buscar'){
 const input=document.createElement('input');input.type='search';input.placeholder=hint;
 input.setAttribute('aria-label',hint);return input;
}
function r6Select(hint,items){
 const pick=document.createElement('select');pick.setAttribute('aria-label',hint);
 pick.append(new Option(hint,''));for(const [value,label] of items)pick.append(new Option(label,value));return pick;
}
function r6Matches(value,query){
 const clean=x=>String(x).normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLocaleLowerCase();
 return clean(value).includes(clean(query.trim()));
}
function searchablePanel(title,rows,actions,help){
 const box=r6Box('r6-stack'),search=r6Find('Buscar en la lista'),list=r6Box();
 function render(){list.replaceChildren(actionTable(rows.filter(r=>r6Matches(Object.values(r).join(' '),search.value)),actions))}
 search.oninput=render;render();box.append(search,list);return panel(title,box,help);
}
function showProgramPhotos(map){
 for(const card of document.querySelectorAll('.pu-card')){
  const key=card.querySelector('[data-open]')?.dataset.open,box=card.querySelector('.pu-card-photo');
  if(!box)continue;
  box.querySelector('.r6-cover')?.remove();
  if(!/^\/api\/public\/program-image\/[a-f0-9-]{36}\.jpg$/.test(map[key]||''))continue;
  const img=document.createElement('img');img.alt='';img.className='r6-cover';img.onerror=()=>img.remove();img.src=map[key];box.prepend(img);
 }
}
async function programEditor(){
 let photos=(await api('public/presentation')).programImages||{};
 const grid=r6Box('r6-programs');
 for(const [index,name] of ['Primaria','Secundaria','COAR','Preuniversitario','Dirimencia'].entries()){
  const tile=r6Box('r6-program pu-photo-'+index),photo=r6Box('pu-card-photo'),picker=document.createElement('input');
  picker.type='file';picker.accept='image/jpeg,image/png';picker.hidden=true;picker.setAttribute('aria-label','Foto de '+name);
  const note=lineText('small','');note.setAttribute('role','status');
  const choose=btn('Elegir foto',()=>picker.click()),save=btn('Publicar',()=>send(false),'primary');
  const reset=btn('Restaurar original',()=>send(true),'micro-btn'),cancel=btn('Descartar',()=>display(),'micro-btn');
  const controls=r6Box('r6-tools');controls.append(choose,save,cancel,reset);
  const draw=src=>{
   photo.replaceChildren();
   if(src){const img=new Image();img.alt='Foto de '+name;img.className='r6-cover';img.src=src;photo.append(img)}
  };
  function display(){
   picker.value='';draw(photos[name]);save.hidden=cancel.hidden=true;
   reset.hidden=!photos[name];note.textContent=photos[name]?'Foto publicada':'Imagen original';
  }
  picker.onchange=()=>{
   const file=picker.files[0];if(!file)return;
   if(!['image/png','image/jpeg'].includes(file.type)||file.size>10485760){display();note.textContent='Elige un JPG o PNG de hasta 10 MB.';return}
   const source=new FileReader();
   source.onload=()=>{
    if(picker.files[0]!==file)return;
    const probe=new Image();
    probe.onerror=()=>{display();note.textContent='No se pudo leer la imagen.'};
    probe.onload=()=>{
     if(picker.files[0]!==file)return;
     if(probe.width*probe.height>24000000){display();note.textContent='La foto supera los 24 megapíxeles.';return}
     draw(source.result);save.hidden=cancel.hidden=false;reset.hidden=true;
     note.textContent='Vista previa · '+probe.width+' × '+probe.height+' px';
    };
    probe.src=source.result;
   };
   source.readAsDataURL(file);
  };
  async function send(restore){
   if(restore&&!confirm('¿Restaurar la imagen original de '+name+'?'))return;
   const data=new FormData();if(!restore)data.append('file',picker.files[0]);
   const buttons=[save,choose,reset,cancel];buttons.forEach(b=>b.disabled=true);note.textContent='Guardando…';
   try{
    photos=await api('program-images/'+encodeURIComponent(name),restore?{method:'DELETE'}:{method:'POST',body:data});
    showProgramPhotos(photos);display();msg('Imagen actualizada · '+name);
   }catch(e){note.textContent=e.message}finally{buttons.forEach(b=>b.disabled=false)}
  }
  display();tile.append(photo,lineText('h3',name),note,picker,controls);grid.append(tile);
 }
 return panel('Fotos de los programas',grid,'Elige una foto, revisa el encuadre y pulsa Publicar. Usa JPG o PNG horizontal de hasta 10 MB. Cada cambio se aplica a un programa de la portada en ambas sedes.');
}
function staffEditor(row,refresh,dialog){
 const box=document.createElement('details');box.className='r6-staff';
 box.append(lineText('summary','Editar carné de '+row.role.toLowerCase()));
 const form=document.createElement('form');
 form.innerHTML='<label>Nombre que aparecerá en el carné<input name="name" required maxlength="130"></label><label>Foto vertical opcional · JPG o PNG<input type="file" name="file" accept="image/png,image/jpeg"></label><label><input type="checkbox" name="clear" value="true"> Quitar la foto guardada</label><p role="status"></p><button type="submit" class="primary">Guardar carné</button>';
 const f=form.elements;f.namedItem('name').value=row.person||'';
 f.clear.onchange=()=>f.file.disabled=f.clear.checked;
 form.onsubmit=async event=>{
  event.preventDefault();const submit=form.querySelector('button');submit.disabled=true;
  try{await api('cards/staff/'+row.id,{method:'POST',body:new FormData(form)});await refresh();dialog.close();msg('Carné actualizado.')}
  catch(e){form.querySelector('p').textContent=e.message}finally{submit.disabled=false}
 };
 box.append(form);return box;
}
async function backupSection(area){
 const box=r6Box('r6-stack backup-center'),status=lineText('p',''),list=r6Box(),summary=r6Box('backup-summary');
 status.setAttribute('role','status');
 const create=btn('Crear y verificar copia',()=>run('create'),'primary');
 const reload=btn('Actualizar',()=>run('refresh'));
 const bar=r6Box('r6-tools');bar.append(create,reload);
 const date=new Intl.DateTimeFormat('es-PE',{dateStyle:'medium',timeStyle:'short',timeZone:'America/Lima'});
 function size(bytes){
  const gb=bytes>=1073741824;
  return (bytes/(gb?1073741824:1048576)).toLocaleString('es-PE',{maximumFractionDigits:1})+(gb?' GiB':' MiB');
 }
 function item(title,value,note,tone='neutral'){
  const card=r6Box('backup-item');card.dataset.tone=tone;
  card.append(lineText('span',title),lineText('strong',value),lineText('small',note));
  return card;
 }
 let busy=false;
 async function load(){
  const result=await api('backups/status');
  const {copies,storage,free,total,low,automatic}=result;
  const host=storage==='railway'?item('Almacenamiento','Volumen conectado','Datos y copias en Railway.','ok'):
    storage==='local'?item('Almacenamiento','Disco del servidor','Comprueba que el disco conserve los datos al actualizar.'):
    item('Almacenamiento','Revisar volumen','Comprueba la conexión antes de reiniciar.','bad');
  const states={
   verified:['Verificada hoy','Se conservan hasta 90 días.','ok'],
   pending:['Pendiente','El servidor revisa las copias cada hora.','warn'],
   missing:['No disponible','Falta la copia de hoy. Crea una copia manual.','bad'],
   disabled:['Desactivada','Crea una copia manual antes de actualizar.','warn'],
   error:['Falló la copia','Revisa el almacenamiento. Se reintentará en una hora.','bad']
  };
  const disk=item('Espacio libre',size(free),low?'Queda poco espacio. Revisa el disco antes de crear más copias.':'De '+size(total)+' en el disco de datos.',low?'warn':'neutral');
  if(total>0){
   const meter=document.createElement('progress');meter.max=total;meter.value=total-free;
   meter.setAttribute('aria-label','Espacio ocupado');disk.append(meter);
  }
  summary.replaceChildren(host,item('Copia automática',...states[automatic]),disk);
  list.replaceChildren();
  if(!copies.length){
   list.append(lineText('p','Aún no hay copias guardadas. Pulsa «Crear y verificar copia» para guardar la primera.'));
   return;
  }
  const rows=copies.map(c=>({Fecha:date.format(c.created),Tipo:c.automatic?'Automática':'Manual',Archivo:c.name}));
  list.append(lineText('h3','Historial de copias'),lineText('p','Más reciente primero · Hora de Lima'),
   actionTable(rows,[{label:'Verificar',click:r=>run('verify',r.Archivo)}]));
 }
 async function run(action,name){
  if(busy)return;
  busy=true;create.disabled=reload.disabled=true;
  box.setAttribute('aria-busy','true');
  status.textContent=action==='verify'?'Comprobando integridad…':action==='create'?'Guardando la base y los archivos…':'Actualizando…';
  try{
   let message='';
   if(action==='create'){
    const result=await formAPI('backups')({});
    message='Copia creada y verificada · '+result.name;
   }else if(action==='verify'){
    await formAPI('backups/verify')({name});
    message='Integridad comprobada · '+name;
   }
   try{await load();status.textContent=message}
   catch(e){summary.replaceChildren();list.replaceChildren();status.textContent=message+' No se pudo actualizar el estado. '+e.message}
  }catch(e){status.textContent=e.message}
  finally{busy=false;create.disabled=reload.disabled=false;box.setAttribute('aria-busy','false')}
 }
 box.append(summary,bar,status,list,lineText('p','Guarda también una copia privada fuera del servidor. Si pierdes el disco, puedes perder los datos y sus respaldos. Las copias manuales se conservan hasta que las retires.'));
 area.append(panel('Protección de datos',box,'Cada copia incluye la base, las fotos, los documentos y la clave QR. Solo el administrador puede gestionar los respaldos.'));
 await run('refresh');
}
async function scholarshipsSection(area){
 const rows=await api('scholarships'),box=r6Box('r6-stack'),list=r6Box(),editor=r6Box(),bar=r6Box('r6-tools');
 const find=r6Find('Estudiante, código o ciclo'),pick=r6Select('Todos los estudiantes',[['1','Con beca'],['0','Sin beca']]),site=r6Select('Ambas sedes',sitesForUser());
 const cards=r6Box();bar.append(find,site,pick);box.append(cards,bar,editor,list);
 function edit(r){
  const form=formSheet('Beca de '+r.student,'La beca se aplica a la primera mensualidad. Para retirarla, indica 0 % y registra el motivo.',[
   ['percent','Descuento (%)','number',true,r.discount_percent],['reason','Motivo del cambio','text',true]
  ],formAPI('scholarships/'+r.id));
  const rate=form.querySelector('input'),info=lineText('p','');rate.min=0;rate.max=100;
  rate.oninput=()=>info.textContent='Primera mensualidad con descuento · '+money(Math.round(r.base_fee_cents*(100-Number(rate.value))/100));
  rate.oninput();form.append(info,btn('Cancelar',()=>editor.replaceChildren()));editor.replaceChildren(form);rate.focus();
 }
 function render(){
  const filtered=rows.filter(r=>(!site.value||r.site===site.value)&&(!pick.value||Number(pick.value)===Number(r.discount_percent>0))&&r6Matches([r.code,r.student,r.cycle,r.modality].join(' '),find.value));
  summaryCards(cards,[['Matrículas',filtered.length],['Con beca',filtered.filter(r=>r.discount_percent>0).length],['Descuento total',money(filtered.reduce((n,r)=>n+Math.max(0,r.base_fee_cents-r.amount_cents),0))]]);
  pageList(list,filtered,r=>personRow(r.student,r.code+' · '+r.site,pair(r.modality,r.cycle),pair(r.discount_percent+' % · '+money(r.amount_cents),r.discount_reason||'Sin beca'),r.paid_cents>0?tag('Con abonos','good'):btn('Editar beca',()=>edit(r),'micro-btn')));
 }
 for(const input of [find,site,pick])input.oninput=render;
 render();area.append(panel('Becas y descuentos',box,'Solo se puede cambiar la beca antes de recibir pagos de mensualidades. El motivo queda en la auditoría.'));
}
async function teacherPayments(area){
 const admin=current.role==='ADMINISTRADOR',rows=await api('teacher-payments');
 if(admin){
  const teachers=await api('teachers');
  if(teachers.length){
   const sheet=formSheet('Registrar pago realizado','Registra el comprobante de un pago ya efectuado. El sistema no hace transferencias ni modifica la caja de matrículas.',[
    ['site','Sede',sitesForUser()],['teacher_id','Docente',[]],['period_from','Desde','date'],['period_to','Hasta','date'],
    ['paid_on','Fecha del pago','date',true,limaDay()],['amount_soles','Importe (S/)','number'],['reference','Referencia del comprobante']
   ],d=>{
    d.amount_cents=Math.round(Number(d.amount_soles)*100);delete d.amount_soles;
    return formAPI('teacher-payments')(d);
   });
   const f=sheet.querySelector('form').elements;
   f.paid_on.max=limaDay();f.amount_soles.min='0.01';f.period_from.onchange=()=>f.period_to.min=f.period_from.value;
   f.site.onchange=()=>{
    const items=teachers.filter(t=>String(t.sites).includes('"'+f.site.value+'"'));
    f.teacher_id.replaceChildren(new Option(items.length?'Elige un docente':'Sin docentes en esta sede',''),...items.map(t=>new Option(t.name+' · '+t.code,t.id)));
   };f.site.onchange();area.append(sheet);
  }else area.append(panel('Sin docentes registrados',btn('Registrar docente',()=>showMenu('Plana docente'))));
 }
 const data=rows.map(r=>{
  const view={Docente:r.teacher,Sede:r.site,Periodo:formatAcademicDate(r.period_from)+' – '+formatAcademicDate(r.period_to),Fecha:formatAcademicDate(r.paid_on),Importe:money(r.amount_cents),Referencia:r.reference,Estado:r.voided?'Anulado · '+r.void_reason:'Registrado'};
  Object.defineProperty(view,'id',{value:r.id});return view;
 });
 const actions=[{label:'Imprimir',click:r=>printRecord('Registro de honorarios',r)}];
 if(admin)actions.push({label:'Anular',when:r=>r.Estado==='Registrado',click:r=>{
  const reason=prompt('Indica el motivo de la anulación.');if(reason?.trim())confirmAction('¿Anular este registro?','teacher-payments/'+r.id+'/void',{reason});
 }});
 area.append(searchablePanel('Historial de pagos',data,actions,'Total registrado sin anulaciones · '+money(rows.reduce((n,r)=>n+(r.voided?0:r.amount_cents),0))+'. Puedes buscar por fecha, nombre o referencia.'));
}
let r6LiveTimer=0,r6LiveVersion=0;
function stopLive(){clearTimeout(r6LiveTimer);r6LiveVersion++}
async function liveSection(area){
 const version=r6LiveVersion,box=r6Box('r6-stack'),metrics=r6Box(),bar=r6Box('r6-tools'),list=r6Box(),status=lineText('small','Actualizando…');
 const room=r6Select('Todos los salones',[]),state=r6Select('Todos los estados',[]),search=r6Find('Nombre o código');
 const reload=btn('Actualizar',()=>load());status.setAttribute('role','status');
 const byRoom=r6Box();bar.append(room,state,search,reload,btn('Abrir lector QR',()=>showMenu('Escanear QR / Asistencia'),'primary'));
 box.append(bar,status,metrics,byRoom,list);
 area.append(panel('Asistencia de hoy · '+current.site,box,'Las tardanzas cuentan como presentes. Una entrada pendiente solo se considera falta cuando se cierra el día. Actualización cada 15 segundos.'));
 let rows=[];
 function stats(items){
  const n=s=>items.filter(r=>r.state===s).length;
  return {Presentes:n('Puntual')+n('Tardanza'),Tardanzas:n('Tardanza'),Ausentes:n('Ausente'),'Sin marcar':n('Sin marcar'),Justificadas:n('Justificada')};
 }
 function draw(){
  const scope=rows.filter(r=>!room.value||String(r.room_id)===room.value);
  summaryCards(metrics,Object.entries(stats(scope)));
  const groups=new Map();for(const r of scope){if(!groups.has(r.room_id))groups.set(r.room_id,[]);groups.get(r.room_id).push(r)}
  byRoom.replaceChildren(table([...groups.values()].map(items=>({Salón:items[0].room,Turno:items[0].shift,...stats(items)}))));
  const visible=scope.filter(r=>(!state.value||r.state===state.value)&&r6Matches(r.student+' '+r.code,search.value));
  list.replaceChildren(lineText('h3','Detalle de estudiantes · '+visible.length),table(visible.map(r=>({Estudiante:r.student,Código:r.code,Salón:r.room,Programa:r.modality,Estado:r.state,Entrada:r.at?displayTime(r.at).slice(11):'—',Retraso:r.state==='Tardanza'?r.delay_minutes+' min':'—'}))));
 }
 function options(field,items){
  const old=field.value;field.replaceChildren(field.options[0],...[...items].map(([k,v])=>new Option(v,k)));
  field.value=items.has(old)?old:'';
 }
 async function load(){
  if(version!==r6LiveVersion||!box.isConnected||reload.disabled)return;
  clearTimeout(r6LiveTimer);reload.disabled=true;
  try{
   if(document.hidden)return;
   const result=await api('attendance/live');if(version!==r6LiveVersion)return;
   rows=result.rows;
   options(room,new Map(rows.map(r=>[String(r.room_id),r.room+' · '+r.shift])));
   options(state,new Map(rows.map(r=>[r.state,r.state])));
   draw();status.textContent=(result.suspended?'Clases suspendidas':result.closed?'Día cerrado':'Jornada abierta')+' · '+formatAcademicDate(result.day)+' · Actualizado a las '+new Date().toLocaleTimeString('es-PE',{timeZone:'America/Lima'});
  }catch(e){status.textContent='No se pudo actualizar. '+e.message}
  finally{reload.disabled=false;if(version===r6LiveVersion&&box.isConnected)r6LiveTimer=setTimeout(load,15000)}
 }
 room.onchange=state.onchange=search.oninput=draw;
 await load();
}
function r6Rate(r){return Number(r.max_score)>0?Number(r.score)*100/Number(r.max_score):0}
function r6Percent(n){return n.toLocaleString('es-PE',{maximumFractionDigits:1})+' %'}
async function gradesSection(area,name){
 const teacher=current.role==='DOCENTE',progress=name==='Mi progreso';
 const rows=await api(teacher?'teaching/results':'exams/my-results');
 const box=r6Box('r6-stack'),bar=r6Box('r6-tools'),metrics=r6Box(),results=r6Box('r6-stack');
 const search=r6Find(teacher?'Estudiante, código o simulacro':'Buscar simulacro');
 const programs=r6Select('Todos los programas',[...new Set(rows.map(r=>r.modality))].map(v=>[v,v]));
 const roomName=r=>[r.site,r.room,r.shift].join(' · ');
 const room=r6Select('Todos los salones',[...new Set(rows.map(roomName))].map(v=>[v,v]));
 const exam=r6Select('Todos los simulacros',new Map(rows.map(r=>[r.exam_id,formatAcademicDate(r.exam_date)+' · '+r.title])));
 bar.append(search,programs);if(teacher)bar.append(room,exam);
 function draw(){
  const subset=rows.filter(r=>(!programs.value||r.modality===programs.value)&&(!room.value||roomName(r)===room.value)&&(!exam.value||String(r.exam_id)===exam.value)&&r6Matches([r.title,r.student,r.code].join(' '),search.value));
  const marks=subset.filter(r=>!Number(r.absent)),avg=marks.length?marks.reduce((n,r)=>n+r6Rate(r),0)/marks.length:0;
  const data=[['Evaluaciones rendidas',marks.length],['Promedio',marks.length?r6Percent(avg):'—'],['Ausencias',subset.length-marks.length]];
  if(teacher)data.unshift(['Estudiantes',new Set(subset.map(r=>r.code)).size]);
  else if(marks.length>=2)data.push(['Variación reciente',((r6Rate(marks[0])-r6Rate(marks[1])).toFixed(1))+' puntos porcentuales']);
  summaryCards(metrics,data);results.replaceChildren();
  if(!subset.length){results.append(placeholder(rows.length?'Cambia los filtros para ver otros resultados.':'Aún no hay resultados publicados.'));return}
  if(progress&&marks.length){
   const diagram=r6Box('r6-plot');
   for(const r of marks.slice(0,12).reverse()){
    const line=r6Box('r6-mark'),meter=document.createElement('progress');meter.max=100;meter.value=r6Rate(r);meter.setAttribute('aria-label',r.title);
    line.append(pair(r.title,formatAcademicDate(r.exam_date)),meter,lineText('strong',r6Percent(r6Rate(r))));diagram.append(line);
   }
   const totals=r6Box('r6-tools');
   for(const [key,label] of [['correct','Correctas'],['incorrect','Incorrectas'],['blank','En blanco']]){
    const count=marks.reduce((n,r)=>n+Number(r[key]),0);
    const all=marks.reduce((n,r)=>n+Number(r.correct)+Number(r.incorrect)+Number(r.blank),0);
    const card=r6Box('r6-part'),meter=document.createElement('progress');meter.max=all||1;meter.value=count;meter.setAttribute('aria-label',label);
    card.append(pair(count,label),meter);totals.append(card);
   }
   results.append(lineText('h3','Evolución de los últimos 12 simulacros rendidos'),diagram,lineText('h3','Respuestas de todas las pruebas filtradas'),totals);
  }
  if(progress){results.append(btn('Consultar historial de notas',()=>showMenu('Historial de notas')));return}
  const dataRows=subset.map(r=>({
   ...(teacher?{Estudiante:r.student,Código:r.code,Salón:roomName(r)}:{}),
   Fecha:formatAcademicDate(r.exam_date),Simulacro:r.title,Programa:r.modality,
   Puntaje:r.absent?'Ausente':r.score+' / '+r.max_score,Porcentaje:r.absent?'—':r6Percent(r6Rate(r)),
   Correctas:r.absent?'—':r.correct,Incorrectas:r.absent?'—':r.incorrect,'En blanco':r.absent?'—':r.blank
  }));
  results.append(actionTable(dataRows,[{label:'Imprimir',click:r=>printRecord('Resultado de simulacro',r)}]));
 }
 for(const field of [search,programs,room,exam])field.oninput=draw;
 draw();box.append(bar,metrics,results);
 area.append(panel(name,box,'Cada resultado se expresa como porcentaje del puntaje máximo de su prueba. El promedio excluye las ausencias y solo considera resultados publicados.'));
}
async function studentBills(area){
 const rows=await api('student/balances'),due=r=>Math.max(0,r.amount_cents-r.paid_cents),today=limaDay();
 const pending=rows.filter(r=>due(r)>0),total=items=>money(items.reduce((n,r)=>n+due(r),0));
 const box=r6Box('r6-stack'),cards=r6Box(),list=r6Box(),filter=r6Select('Todos los conceptos',[['pending','Solo pendientes'],['paid','Solo cubiertos']]);
 summaryCards(cards,[['Pendiente de pago',total(pending.filter(r=>!r.due||r.due<=today))],['Vencido',total(pending.filter(r=>r.due&&r.due<today))],['Por vencer',total(pending.filter(r=>r.due&&r.due>today))]]);
 function render(){
  const records=rows.filter(r=>!filter.value||(filter.value==='pending')===(due(r)>0));
  list.replaceChildren(table(records.map(r=>({Ciclo:r.cycle,Programa:r.modality,Concepto:r.month_number?'Mensualidad '+r.month_number:'Matrícula',
   Vencimiento:r.due?formatAcademicDate(r.due):'—',Importe:money(r.amount_cents),Pagado:money(r.paid_cents),Saldo:money(due(r)),
   Estado:due(r)?(r.due&&r.due<today?'Vencido':r.due&&r.due>today?'Por vencer':'Pendiente'):r.scholarship===100?'Beca total':'Cubierto'}))));
 }
 filter.onchange=render;render();box.append(cards,filter,list,btn('Ver mis pagos',()=>showMenu('Inicio y vigencia')));
 area.append(panel('Estado de mis pagos',box,'Revisa los conceptos de cada ciclo. El total pendiente incluye lo vencido. Para verificar un abono, presenta tu referencia en Secretaría.'));
}
async function calendarSection(area){
 const rows=await api('student/calendar'),today=limaDay(),box=r6Box('r6-stack');
 const future=rows.filter(r=>r.exam_date>=today),past=rows.filter(r=>r.exam_date<today).reverse();
 function group(title,items){
  box.append(lineText('h3',title));if(!items.length){box.append(placeholder('Sin fechas en este periodo.'));return}
  const list=r6Box();
  pageList(list,items,r=>personRow(r.title,r.modality+' · '+r.room,pair(formatAcademicDate(r.exam_date),r.exam_date===today?'Hoy':new Date(r.exam_date+'T12:00:00').toLocaleDateString('es-PE',{weekday:'long'})),pair(r.site,'Turno del salón · '+r.shift),tag(r.state,r.state==='Anunciado'?'wait':'good')));
  box.append(list);
 }
 group('Próximos simulacros',future);group('Fechas anteriores',past);
 box.append(btn('Consultar notas',()=>showMenu('Historial de notas')));area.append(panel('Calendario de mi salón',box,'Aquí aparecen las fechas que anuncia la academia para los salones en los que tienes matrícula validada.'));
}
async function cardSection(){
 const area=$('#section'),role=current.role,student=role==='ESTUDIANTE';
 try{
  const data=await api('cards/my'),box=r6Box('r6-id'),tools=r6Box('r6-stack'),image=new Image();
  image.className='r6-credential';image.alt='Carné de '+data.name+' · '+data.code+' · '+data.site+' · '+data.role;
  const link=document.createElement('a');link.href='/api/cards/my/credential.png';link.download='PreU-'+data.code+'.png';link.textContent='Descargar PNG';link.className='r6-download';
  const print=btn('Imprimir o guardar PDF',()=>{
   const sheet=document.createElement('div');sheet.id='r6-print';const clone=image.cloneNode();sheet.append(clone);document.body.append(sheet);
   const done=()=>sheet.remove();window.addEventListener('afterprint',done,{once:true});
   clone.decode().then(()=>window.print()).catch(()=>{done();msg('No se pudo preparar la impresión.',true)});
  });
  const note=lineText('p','Preparando el carné…');note.setAttribute('role','status');
  link.hidden=print.disabled=true;
  image.onload=()=>{link.hidden=print.disabled=false;note.textContent='Para imprimir a tamaño de tarjeta, utiliza escala 100 % y desactiva los encabezados y pies de página.'};
  image.onerror=()=>{note.textContent='No se pudo generar el carné completo. Puedes consultar el QR original.'};
  image.src=link.href;
  const original=document.createElement('a');original.href=data.qr_url;original.textContent='Abrir solo el QR';original.target='_blank';original.rel='noopener';
  const present=btn('Mostrar QR ampliado',()=>presentQR(data.qr_url,original),'primary');
  tools.append(pair(data.name,[data.code,data.site].join(' · ')),present,link,print,original,note);
  if(student&&data.cycle)tools.append(pair(data.cycle,formatAcademicDate(data.start_date)+' – '+formatAcademicDate(data.end_date)));
  box.append(image,tools);area.append(panel('Mi carné digital',box,data.purpose||'Presenta el código QR en la entrada. La vigencia se comprueba al registrar la asistencia.'));
  if(student)area.append(await listPanel('Mi historial de asistencias','attendance'),await listPanel('Mis faltas','attendance/absences'));
 }catch(e){area.append(panel('Carné no disponible',placeholder(e.message)))}
}
