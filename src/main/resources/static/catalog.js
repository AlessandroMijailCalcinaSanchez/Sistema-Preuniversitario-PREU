// Planes comunes de los folletos. Los nombres del folleto no sustituyen a una cuenta docente.
const brochureCourses={
 Ingenierías:{
  'Aritmética':'Alí Ticona, Snayder','Álgebra':'Reynaldo, Maykol, Gian','Geometría':'Alí, Sheyla',
  'Trigonometría':'Tayro, Mayckol','Física I':'Elard (Panchito), Cristian','Física II':'Elard, Elvis',
  'Química I':'Farid, Denilson, Keywy','Química II':'Denilson, Farid','Economía':'Plinio (Truquito)',
  'Razonamiento matemático':'Carles (Carval), El Alterno','Razonamiento verbal':'Aguirre, Diego C., Plinio'
 },
 Biomédicas:{
  'Matemática I':'Alí Ticona, Snayder','Biología':'Edy, Rodrigo','Anatomía':'Edyamen','Zoología y botánica':'Plinio',
  'Física I':'Panchito, Cristian','Física II':'Elvis, Cristian','Química I':'Farid, Denilson','Química II':'Denilson, Farid',
  'Razonamiento matemático':'Carval, El Alterno','Razonamiento verbal':'Aguirre, Diego C.'
 },
 Sociales:{
  'Matemática I':'Alí Ticona, Yefer','Historia':'Huguito, Alexander','Geografía':'Plinio (Truquito)',
  'Economía':'Christian Muñoz','Cívica':'Rocío Api','Literatura':'Katerin, Ruth Ana',
  'Comunicación':'H. Machaca, Jhems Q.','Psicología':'Abel, José Turpo','Filosofía':'José Turpo, Abel',
  'Razonamiento matemático':'Carval, El Alterno','Razonamiento verbal':'Aguirre, Plinio, Diego C.'
 },
 Secundaria:{
  'Aritmética':'Alí Ticona','Álgebra':'Reynaldo, Yefer','Geometría':'Alí','Trigonometría':'Luis Fernando',
  'Física I':'Elard (Panchito)','Física II':'Cristian','Química I':'Farid, Denilson','Química II':'Denilson, Farid',
  'Economía':'Plinio','Razonamiento matemático':'Carval, El Alterno','Razonamiento verbal':'Diego C., Ruth Ana'
 }
};
const schoolWorkshops=['Oratoria','Ajedrez','Inglés','Danza','Deporte'];
const brochures={
 Primaria:{intro:'Prekids · De 1.º a 6.º grado. Refuerzo escolar por grado con práctica de comunicación y matemática.',extra:'Talleres',activities:schoolWorkshops,fees:[50,260,null]},
 Secundaria:{intro:'De 1.º a 5.º grado. Matemática, ciencias y razonamiento con talleres de formación integral.',extra:'Talleres',activities:schoolWorkshops,fees:[50,250,250]},
 COAR:{intro:'Grupo especial para estudiantes que culminaron 1.º de secundaria con promedio mayor a 15.',extra:'Taller',activities:['Entrevista personal'],fees:[50,null,250]},
 Preuniversitario:{intro:'Sistema DECO · Preparación por área con exámenes por curso, simulacros quincenales y seminarios de reforzamiento de lunes a viernes, de 3:30 a 5:30 p. m.',extra:'Aptitudes y actitudes',activities:['Quechua','Aymara','Inglés','Cultura general','Cultura regional'],fees:[50,290,650]},
 Dirimencia:{intro:'Dirimencia y aptitud académica para primeros puestos, deportistas calificados y traslados internos o externos.',extra:'Ciclos',activities:['Verano','Semestral','Repaso'],fees:[null,null,null]}
};
const schoolPlan=(count,courses)=>Array.from({length:count},(_,i)=>[(i+1)+'.º',courses.join(', ')]);
const coursePlans={
 Primaria:schoolPlan(6,['Lógico matemático','Matemática','Comunicación','Razonamiento verbal','Introducción al álgebra','Introducción a la geometría']),
 Secundaria:schoolPlan(5,Object.keys(brochureCourses.Secundaria)),
 COAR:[['Preparación COAR','Competencia matemática, Comunicación, Razonamiento matemático, Comprensión lectora']],
 Preuniversitario:['Ingenierías','Biomédicas','Sociales'].map(area=>[area,Object.keys(brochureCourses[area]).join(', ')]),
 Dirimencia:[['Preparación para dirimencia','Razonamiento matemático, Razonamiento verbal']]
};
let feeSettings=[];
const feeTitles=['Matrícula','Mensualidad','Ciclo completo'];
function tuition(site,program){
 const chosen=feeSettings.find(f=>f.site===site&&f.program===program);
 return chosen?chosen.value.split(',').map(v=>v===''?null:Number(v)/100):brochures[program].fees;
}
function feeDisplay(value){
 return value==null?'Consultar':money(Math.round(value*100));
}
function priceStrip(target,site,program){
 target.replaceChildren(...tuition(site,program).map((value,i)=>{
  const group=document.createElement('div');
  group.append(lineText('small',feeTitles[i]),lineText('strong',feeDisplay(value)));
  return group;
 }));
}
async function priceEditor(){
 feeSettings=(await api('public/presentation')).fees;
 const form=document.createElement('form');
 form.className='fee-editor';
 form.innerHTML='<div class="grid-form"><label>Sede<select name="site"></select></label><label>Programa<select name="mode"></select></label></div><div class="grid-form amounts"></div><div class="fee-controls"><button class="primary">Guardar tarifas</button></div>';
 const {site,mode}=form.elements;
 for(const [code,label] of sitesForUser())site.append(new Option(label,code));
 for(const label of Object.keys(brochures))mode.append(new Option(label,label));
 const fields=feeTitles.map((name,i)=>{
  const label=lineText('label',name+' (S/)');
  const input=document.createElement('input');
  input.type='number';input.step='0.01';input.min=i===1?'0.01':'0';input.max='1000000';input.placeholder='Consultar';
  label.append(input);form.querySelector('.amounts').append(label);return input;
 });
 function show(){
  tuition(site.value,mode.value).forEach((value,i)=>fields[i].value=value==null?'':value.toFixed(2));
 }
 site.onchange=mode.onchange=show;show();
 async function save(restore){
  const [registration,monthly,cycle]=fields.map(input=>input.value===''?null:Math.round(input.valueAsNumber*100));
  form.inert=true;
  try{
   await formAPI('program-fees','PUT')({site:site.value,mode:mode.value,registration,monthly,cycle,restore});
   feeSettings=(await api('public/presentation')).fees;
   show();window.dispatchEvent(new Event("preu:fees"));msg('Tarifas actualizadas · '+mode.value+' · '+site.value);
  }catch(e){msg(e.message,true)}finally{form.inert=false}
 }
 form.onsubmit=e=>{e.preventDefault();save(false)};
 form.querySelector('.fee-controls').append(btn('Restaurar folleto',()=>{
  if(confirm('¿Restaurar las referencias de '+mode.value+' para '+site.value+'?'))save(true);
 }));
 return panel('Tarifas por programa',form,'Publicación por sede y valores sugeridos para nuevas matrículas. Deja en blanco los importes por consultar.');
}

// La ficha de cada docente registrado se mantiene separada de la referencia impresa.
function teacherPanel(host,teacher,audience,teachers,cycle){
 const box=document.createElement('section');
 box.className='faculty-panel';
 box.innerHTML=`<div class="faculty-current" aria-live="polite"></div>
 <details><summary>Docentes, cursos y áreas</summary>
 <div class="faculty-controls"><select aria-label="Origen de los docentes"><option value="site">Docentes de la sede</option><option value="print">Referencia del folleto</option></select>
 <input type="search" placeholder="Docente, curso o área" aria-label="Buscar docente, curso o área"></div>
 <div class="faculty-list"></div></details>`;
 host.querySelector('.week-help').before(box);
 const [source,query]=box.querySelectorAll('select,input');
 const edit=btn('Editar ficha docente',()=>{
  const t=teachers.find(t=>String(t.id)===teacher.value);
  if(!t)return;
  const dlg=document.createElement('dialog');dlg.className='account-card';
  dlg.setAttribute('aria-label','Editar ficha docente');
  const header=lineText('header','');
  header.append(lineText('h2',t.name),btn('Cerrar',()=>dlg.close(),'micro-btn'));
  const form=document.createElement('form');
  for(const [key,name,max] of [['level','Programa o nivel',100],['area','Áreas de enseñanza',200],['courses','Cursos',400]]){
   const label=lineText('label',name),input=document.createElement('input');
   input.name=key;input.value=t[key]||'';input.maxLength=max;
   label.append(input);form.append(label);
  }
  const err=lineText('p','');err.setAttribute('role','alert');
  const save=lineText('button','Guardar ficha');save.className='primary';
  form.append(err,save);dlg.append(header,form);
  dlg.onclose=()=>dlg.remove();
  form.onsubmit=async e=>{
   e.preventDefault();
   const data=Object.fromEntries(new FormData(form));
   save.disabled=true;
   try{
    await formAPI('teachers/'+t.id+'/subjects','PUT')({...data,site:cycle().site});
    Object.assign(t,data);
    for(const option of teacher.options)if(option.value===String(t.id))option.textContent=[t.name,t.area,t.courses].filter(Boolean).join(' · ');
    render();dlg.close();msg('Ficha docente actualizada.');
   }catch(error){err.textContent=error.message}
   finally{save.disabled=false}
  };
  document.querySelector('#section').append(dlg);dlg.showModal();
 },'micro-btn profile-edit');
 box.querySelector('.faculty-current').after(edit);
 const list=box.querySelector('.faculty-list');
 const clean=v=>String(v||'').normalize('NFD').replace(/[\u0300-\u036f]/g,'').toLowerCase();
 function render(){
  const c=cycle();
  const roster=teachers.filter(t=>c&&String(t.sites).includes(c.site));
  const selected=roster.find(t=>String(t.id)===teacher.value);
  const current=box.querySelector('.faculty-current');
  current.replaceChildren();
  edit.hidden=!selected;
  if(selected){
   current.append(pair('Docente',selected.name),pair('Áreas y nivel',[selected.area,selected.level].filter(Boolean).join(' · ')||'Sin especificar'),pair('Cursos',selected.courses||'Sin especificar'));
  }else current.append(lineText('small','Elige un docente de la sede para confirmar los cursos.'));
  const plans=coursePlans[c?.modality]||[];
  const names=new Set(plans.filter(([area])=>!audience.value||area===audience.value).flatMap(([,subjects])=>subjects.split(', ')));
  if(c&&c.modality!=='Dirimencia')for(const name of brochures[c.modality].activities)names.add(name);
  for(const name of String(selected?.courses||'').split(/[,;|\n]/))if(name.trim())names.add(name.trim());
  const choices=host.querySelector('#weekly-courses');
  if(choices)choices.replaceChildren(...[...names].map(name=>new Option(name,name)));
  list.replaceChildren();
  const filter=clean(query.value.trim());
  if(source.value==='site'){
   const records=roster.filter(t=>clean([t.name,t.courses,t.area,t.level].join(' ')).includes(filter));
   for(const t of records){
    const row=lineText('div','');row.className='faculty-row';
    const button=btn(selected===t?'Seleccionado':'Elegir',()=>{
     teacher.value=String(t.id);teacher.dispatchEvent(new Event('change'));box.querySelector('details').open=false;
    },'micro-btn');
    row.append(pair(t.name,[t.level,t.area].filter(Boolean).join(' · ')||'Área por completar'),lineText('span',t.courses||'Cursos por completar'),button);list.append(row);
   }
   if(!records.length)list.append(lineText('p',roster.length?'Sin coincidencias.':'No hay docentes registrados en esta sede.'));
  }else{
   const groups=c?.modality==='Preuniversitario'?(audience.value?[audience.value]:['Ingenierías','Biomédicas','Sociales']):[c?.modality];
   list.append(lineText('small','Nombres de referencia. Solo se asignan docentes registrados en la sede.'));
   for(const area of groups){
    for(const [subject,staff] of Object.entries(brochureCourses[area]||{})){
     if(!clean([subject,staff,area].join(' ')).includes(filter))continue;
     const row=lineText('div','');row.className='faculty-row';
     row.append(pair(subject,area),lineText('span',staff));list.append(row);
    }
   }
   if(list.childElementCount===1)list.append(lineText('p',filter?'Sin coincidencias.':'El folleto no especifica docentes para esta modalidad.'));
  }
 }
 source.onchange=query.oninput=render;
 return render;
}

function accountCard(row,refresh){
 const dlg=document.createElement('dialog');
 dlg.className='account-card';dlg.setAttribute('aria-label','Datos de acceso');
 const title=lineText('header','');
 title.append(lineText('h2',row.username),btn('Cerrar',()=>dlg.close(),'micro-btn'));
 const body=lineText('div','');body.className='access-details';
 function date(v){return v?new Date(v.split('[')[0]).toLocaleString('es-PE',{timeZone:'America/Lima',hour12:true}):'Sin registro'}
 body.append(pair('Titular',row.person||row.username),pair('Rol',row.role),pair('Sede',row.site||'Ambas sedes'),
  pair('Estado',row.state),pair('Creación',date(row.created_at)),pair('Último ingreso',date(row.last_access)));
 const self=row.id===current.id;
 const allowed=row.state==='ACTIVO'&&(self||current.role==='ADMINISTRADOR'||['ESTUDIANTE','DOCENTE','AUXILIAR'].includes(row.role));
 dlg.append(title,body,lineText('p',Number(row.must_change)?'Cambio de contraseña pendiente.':'La contraseña actual está protegida y no se puede consultar.'));
 if(current.role==='ADMINISTRADOR'&&['DOCENTE','AUXILIAR'].includes(row.role))dlg.append(staffEditor(row,refresh,dlg));
 if(allowed){
  const form=document.createElement('form');
  form.innerHTML=`<label>Contraseña<select name="password_mode"><option value="AUTO">Generar nueva</option><option value="MANUAL">Definir manualmente</option></select></label>
   <label>Contraseña actual<input name="old" type="password" required autocomplete="current-password"></label>
   <label>Nueva contraseña<input name="password" type="password" required autocomplete="new-password" placeholder="De 6 a 128 caracteres"></label>
   <label>Confirmar contraseña<input name="confirm_password" type="password" required autocomplete="new-password"></label>
   <p role="alert"></p><button type="submit" class="primary"></button>`;
  const f=form.elements;
  if(self)f.password_mode.value='MANUAL';
  const change=()=>{
   for(const [field,show] of [[f.password_mode,!self],[f.old,self],[f.password,f.password_mode.value==='MANUAL'],[f.confirm_password,f.password_mode.value==='MANUAL']]){
    field.disabled=!show;field.closest('label').hidden=!show;
    if(!show&&field.type==='password')field.value='';
   }
  };
  f.password_mode.onchange=change;change();
  const submit=form.querySelector('button');
  submit.textContent=self?'Cambiar mi contraseña':'Restablecer contraseña';
  form.onsubmit=async event=>{
   event.preventDefault();
   if(submit.disabled)return;
   const data=Object.fromEntries(new FormData(form));
   const error=form.querySelector('[role=alert]');
   error.textContent='';
   if(data.password!==data.confirm_password){error.textContent='Las contraseñas no coinciden.';return}
   if(!self&&!confirm('¿Cambiar la contraseña de '+row.username+' y cerrar sus sesiones abiertas?'))return;
   submit.disabled=true;
   try{
    dlg.inert=true;
    if(self){
     await formAPI('auth/change-password')({old:data.old,new:data.password});
     dlg.close();msg('Contraseña actualizada.');
    }else{
     const result=await formAPI('accounts/'+row.id+'/reset-password')(data);
     const receipt=lineText('div','');receipt.className='new-secret';
     const key=document.createElement('input');
     key.type='password';key.readOnly=true;key.autocomplete='off';key.value=result.temporary_password;
     key.setAttribute('aria-label','Nueva contraseña');
     const reveal=btn('Mostrar',()=>{
      key.type=key.type==='password'?'text':'password';reveal.textContent=key.type==='text'?'Ocultar':'Mostrar';
     },'micro-btn');
     receipt.append(lineText('strong','Nueva contraseña de '+result.username),key,reveal,lineText('small','Entrégala en privado. Al cerrar la ficha se ocultará definitivamente.'));
     form.replaceWith(receipt);
    }
    await refresh();
   }catch(e){if(form.isConnected)error.textContent=e.message;else msg(e.message,true)}
   finally{dlg.inert=false;submit.disabled=false}
  };
  dlg.append(form);
 }
 dlg.oncancel=e=>{if(dlg.inert)e.preventDefault()};
 dlg.onclose=()=>{dlg.replaceChildren();dlg.remove()};
 document.querySelector('#section').append(dlg);dlg.showModal();
}
