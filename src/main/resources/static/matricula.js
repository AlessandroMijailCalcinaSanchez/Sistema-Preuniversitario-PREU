'use strict';

// Una sola ficha en memoria. Nunca se persisten DNI, fotos o claves en el navegador.
function enrollmentSteps({area,form,submit,register,availability,summary,nav,isAux,cycles}){
 const f=form.elements;
 const [course,goal,student,fees,access]=[...form.querySelectorAll('fieldset:not(.portrait-editor)')];
 const docs=form.querySelector('.portrait-editor');
 const create=(tag,cls,text='')=>Object.assign(lineText(tag,text),{className:cls});
 const review=create('div','reg-review');
 const steps=[
  ['Cupo','Comprueba el DNI y la vacante',[course]],
  ['Estudiante','Completa la ficha del estudiante',[student,goal]],
  ['Documentos','Revisa los documentos y el carné',[docs]],
  ['Importes','Define los importes y el acceso',[fees,...(access?[access]:[])]],
  ['Revisión','Confirma la matrícula',[review]]
 ];
 const heading=create('h3','reg-title');
 heading.tabIndex=-1;
 const number=create('span','reg-index');
 const top=create('header','reg-top');
 const path=create('div','reg-progress');
 path.setAttribute('role','group');
 path.setAttribute('aria-label','Pasos de la matrícula');
 const notice=create('div','reg-note');
 const error=create('div','reg-error');
 error.setAttribute('role','alert');
 error.tabIndex=-1;
 const prev=btn('Atrás',()=>show(step-1));
 const next=btn('Continuar',advance,'primary');
 next.classList.add('reg-next');
 const footer=create('div','reg-footer');
 const restart=btn('Cambiar estudiante',()=>{
  if(!busy&&confirm('Se borrarán los datos de esta ficha sin guardar. ¿Empezar con otro DNI?'))reload(false);
 },'micro-btn');
 const labels=steps.map(([label],i)=>{
  const b=btn('',()=>{if(!busy&&i<step)show(i)},'reg-step');
  b.append(create('span','',String(i+1)),create('strong','',label));
  b.setAttribute('aria-label',(i+1)+'. '+label);
  path.append(b);
  return b;
 });
 let step=0,checked=null,busy=false;
 const choice=field=>field.value?field.selectedOptions?.[0]?.textContent||field.value:'Por definir';
 const selected=()=>cycles.find(c=>String(c.id)===f.cycle_id.value);
 const name=()=>[f.first_name.value.trim(),f.last_name.value.trim()].join(' ');
 const fieldText=field=>field.value.trim()||'Sin indicar';
 const pending=()=>[!f.dni_copy.checked&&'copia del DNI',!f.paper_photo.checked&&'foto física'].filter(Boolean);
 const hasPhoto=()=>!docs.querySelector('.crop-tools').hidden;
 const academic=()=>[choice(f.site),choice(f.cycle_id),choice(f.shift),'Salón '+choice(f.classroom_id)].join(' · ');
 const alertUser=text=>{
  error.hidden=false;error.textContent=text;error.focus();
 };
 function moveTop(){
  heading.focus({preventScroll:true});
  top.scrollIntoView({block:'start'});
 }
 function show(index,scroll=true){
  if(busy||index<0||index>=steps.length)return;
  step=index;
  error.hidden=true;
  number.textContent='Paso '+(step+1)+' de '+steps.length;
  heading.textContent=steps[step][1];
  labels.forEach((label,i)=>{
   label.disabled=i>=step;
   label.firstChild.textContent=i<step?'✓':String(i+1);
   if(i===step)label.setAttribute('aria-current','step');else label.removeAttribute('aria-current');
   for(const el of steps[i][2])el.hidden=i!==step||(el===access&&Boolean(checked?.account));
  });
  restart.hidden=!checked||step!==0;
  notice.hidden=step===0;
  if(step>0)notice.textContent=step===1?
   [checked.existing?'Expediente existente':'Estudiante nuevo',checked.seats===1?'1 vacante':checked.seats+' vacantes','El cupo se verifica de nuevo al confirmar.'].join(' · '):
   name()+' · '+academic();
  if(step===2)paintCard();
  if(step===4)buildReview();
  prev.hidden=step===0;next.hidden=step===4;submit.hidden=step!==4;
  next.textContent=['Verificar y continuar','Continuar','Ver importes','Revisar matrícula'][step]||'Continuar';
  if(scroll)moveTop();
 }
 function validate(index){
  const must=(field,message)=>field.setCustomValidity(field.value.trim()?'':message);
  if(index===0&&(f.cycle_id.disabled||f.shift.disabled&&f.cycle_id.value)){
   alertUser(availability.textContent||'Elige un ciclo y un salón disponibles.');return false;
  }
  if(index===1){
   must(f.first_name,'Escribe los nombres.');must(f.last_name,'Escribe los apellidos.');
  }
  if(index===3){
   if(!f.discount_reason.disabled)must(f.discount_reason,'Indica el motivo de la beca.');
   if(access&&!access.disabled&&!f.password.disabled){
    const pw=f.password.value;
    f.password.setCustomValidity(!pw.trim()||[...pw].length<6||[...pw].length>128||pw.toLowerCase()===f.username.value.trim().toLowerCase()?
     'Usa de 6 a 128 caracteres y una contraseña distinta al usuario.':'');
    f.confirm_password.setCustomValidity(f.confirm_password.value!==pw?'Las contraseñas no coinciden.':'');
   }
  }
  for(const group of steps[index][2]){
   const invalid=[...group.querySelectorAll('input,select')].find(el=>el.willValidate&&!el.validity.valid);
   if(invalid){
    if(step!==index)show(index);
    invalid.focus();invalid.reportValidity();return false;
   }
  }
  return true;
 }
 function lock(state){
  busy=state;
  form.setAttribute('aria-busy',String(state));
  form.inert=state;
  nav.history.disabled=state;
  nav.create.disabled=state;
 }
 async function advance(){
  if(busy||step===4||!validate(step))return;
  if(step===2&&docs.hasAttribute('aria-busy'))return alertUser('Espera a que se cargue la foto.');
  if(step===0){
   const data=Object.fromEntries(['dni','site','cycle_id','classroom_id','shift'].map(k=>[k,f[k].value]));
   lock(true);next.textContent='Comprobando…';error.hidden=true;
   let result;
   try{
    result=await formAPI('enrollments/check')(data);
    if(typeof result.existing!=='boolean'||!(result.seats>0))throw Error('No se pudo verificar el cupo. Vuelve a intentarlo.');
    if(checked&&checked.existing!==result.existing)throw Error('El expediente cambió. Pulsa Cambiar estudiante para volver a verificarlo.');
   }catch(e){
    lock(false);next.textContent='Verificar y continuar';alertUser(e.message);return;
   }
   lock(false);
   if(!area.isConnected)return;
   if(!checked&&result.existing&&!isAux){
    f.first_name.value=result.first_name;f.last_name.value=result.last_name;
    f.first_name.readOnly=f.last_name.readOnly=true;
    f.education_level.value=result.education_level||'';
    f.education_level.onchange();f.academic_grade.value=result.academic_grade||'';
   }
   checked=result;
   f.dni.readOnly=true;
   if(access)access.disabled=!!result.account;
   identity.hidden=!result.existing;
   identity.textContent=isAux?'Escribe los nombres tal como figuran en el expediente. Secretaría validará esta matrícula.':
    'Se reutilizará el expediente del DNI '+data.dni+'. Los datos de contacto que dejes vacíos se conservarán.';
   portalHint.textContent=isAux?'Secretaría habilitará el acceso al validar la matrícula.':
    result.account?'El estudiante conservará su cuenta y contraseña.':'';
   portalHint.hidden=!portalHint.textContent;
  }
  show(step+1);
 }
 const identity=create('p','reg-info');
 student.querySelector('legend').after(identity);
 const portalHint=create('p','reg-info');
 fees.append(summary,portalHint);
 course.querySelector('legend').textContent='Sede y ciclo académico';
 course.querySelector('.grid-form').prepend(f.dni.closest('label'));
 course.append(availability,restart);
 f.dni.title='Escribe los 8 dígitos del DNI.';
 f.first_name.maxLength=f.last_name.maxLength=90;
 for(const field of [f.phone,f.guardian_phone])field.title='Escribe 9 dígitos o deja este campo vacío.';
 if(access){
  f.username.maxLength=40;
  f.username.pattern='[a-zA-Z][a-zA-Z0-9._\\-]{3,39}';
  f.username.title='De 4 a 40 caracteres. Empieza con una letra y usa letras, números, punto, guion o guion bajo.';
 }
 const portrait=create('div','reg-card');
 const picture=create('div','reg-picture');
 const personal=create('div','reg-person');
 const school=create('div','reg-school','Academia PreU');
 portrait.append(school,picture,personal,create('span','reg-proof','Vista previa · Sin validez para asistencia'));
 const docSummary=create('p','reg-info');
 docSummary.setAttribute('aria-live','polite');
 const media=create('div','reg-media');
 const controls=create('div','reg-tools');
 controls.append(...[...docs.children].slice(1),docSummary);
 media.append(controls,portrait);
 docs.append(media);
 function paintCard(){
  if(hasPhoto()){
   const canvas=document.createElement('canvas');
   canvas.width=225;canvas.height=300;
   canvas.getContext('2d').drawImage(docs.querySelector('.crop-tools canvas'),0,0,225,300);
   picture.replaceChildren(canvas);
  }else picture.textContent=(f.first_name.value.trim()[0]+f.last_name.value.trim()[0]).toUpperCase();
  personal.replaceChildren(create('small','','Estudiante · '+choice(f.site)),create('strong','',name()),
    create('span','',selected()?.modality+' · '+choice(f.classroom_id)),create('span','',choice(f.shift)));
  const remaining=pending();
  docSummary.textContent=(remaining.length?'Por entregar · '+remaining.join(' y ')+'.':'Documentos físicos completos.')+
    (hasPhoto()?' Foto digital lista.':' Sin foto digital nueva.');
 }
 const refreshPhoto=()=>{if(step===2)paintCard()};
 docs.addEventListener('input',refreshPhoto);
 docs.addEventListener('change',refreshPhoto);
 docs.querySelector('.crop-tools').addEventListener('click',refreshPhoto);
 function buildReview(){
  review.replaceChildren();
  function block(title,index,items){
   const section=create('section','reg-block');
   const head=create('div','reg-head');
   const edit=btn('Editar',()=>show(index),'micro-btn');
   edit.setAttribute('aria-label','Editar '+title.toLowerCase());
   head.append(create('h4','',title),edit);
   const list=create('dl','');
   for(const [label,value] of items)list.append(create('dt','',label),create('dd','',value));
   section.append(head,list);review.append(section);
  }
  const cycle=selected();
  block('Cupo',0,[['Sede',choice(f.site)],['Ciclo',choice(f.cycle_id)],['Fin',formatAcademicDate(cycle.end_date)],['Turno y salón',choice(f.shift)+' · '+choice(f.classroom_id)]]);
  const details=[['Estudiante',name()],['DNI',f.dni.value],['Celular',fieldText(f.phone)],['Apoderado',fieldText(f.guardian)],['Área',f.area.value||'Por definir']];
  if(f.education_level.value)details.push(['Estudios',[f.education_level.value,f.academic_grade.value&&choice(f.academic_grade)].filter(Boolean).join(' · ')]);
  if(f.target_university.value)details.push(['Universidad',choice(f.target_university)],['Carrera',choice(f.professional_career)]);
  block('Estudiante',1,details);
  block('Documentos',2,[['Copia del DNI',f.dni_copy.checked?'Recibida':'Pendiente'],['Foto física',f.paper_photo.checked?'Recibida':'Pendiente'],['Foto digital',hasPhoto()?'Lista':'Sin adjuntar']]);
  const {fee,monthly,first,percent}=enrollmentAmounts(f);
  const totals=[['Matrícula',money(fee)],['Mensualidad',money(monthly)]];
  if(percent)totals.push(['Beca del '+percent+' %','− '+money(monthly-first)],['Motivo',fieldText(f.discount_reason)]);
  totals.push(['Primer mes',money(first)],['Total inicial',money(fee+first)]);
  block('Importes',3,totals);
  const confirm=create('label','reg-confirm');
  const tick=document.createElement('input');
  tick.type='checkbox';tick.required=true;
  confirm.append(tick,create('span','',isAux?'Revisé la ficha y quiero enviarla a Secretaría para su validación.':'Revisé los datos y los importes. Confirmo la matrícula.'));
  const info=create('p','reg-info',(portalHint.textContent||'Se creará una cuenta para el estudiante.')+' Esta operación no registra un cobro.');
  review.append(info,confirm);
 }
 async function reload(history){
  try{
   await renderSection(active);
   if(history)$('#section .desk-tabs button:last-child')?.click();
   window.scrollTo(0,0);
  }catch(e){msg(e.message,true)}
 }
 function receipt(result){
  const pendingApproval=result.status==='PENDIENTE DE VALIDACIÓN';
  const box=create('div','reg-receipt');
  box.append(create('p','reg-success',pendingApproval?'Enviada a Secretaría para validación':'Matrícula confirmada'),
   create('h3','',name()),create('p','',academic()),create('p','','Matrícula N.º '+result.id+' · '+result.student_code),
   create('strong','','Total inicial '+money(result.initial_total_cents)+' · Sin cobro registrado'));
  if(pending().length)box.append(create('p','reg-info','Por entregar · '+pending().join(' y ')));
  if(result.temporary_password){
   const secret=create('div','reg-secret');
   secret.append(create('strong','','Acceso del estudiante · Se muestra una sola vez'),
    create('p','','Usuario: '+result.username),create('p','','Contraseña inicial: '+result.temporary_password),
    btn('Ocultar credenciales',()=>secret.replaceChildren(lineText('p','Credenciales ocultas.')),'micro-btn'));
   box.append(secret);
  }else if(result.existing_account)box.append(create('p','','El estudiante conserva su cuenta.'));
  const buttons=create('div','reg-footer');
  buttons.append(btn('Ver seguimiento',()=>reload(true)),btn('Otra matrícula',()=>reload(false),'primary'));
  box.append(buttons);
  const success=panel('Registro de matrícula',box);
  area.replaceChildren(success);
  success.tabIndex=-1;success.focus();window.scrollTo(0,0);
 }
 form.noValidate=true;
 form.autocomplete='off';
 form.onsubmit=async event=>{
  event.preventDefault();
  if(busy)return;
  if(step!==4)return advance();
  if(event.submitter!==submit)return;
  for(let i=0;i<=4;i++)if(!validate(i))return;
  const data=Object.fromEntries(new FormData(form));
  data.expected_existing=checked.existing;
  lock(true);submit.textContent='Guardando…';error.hidden=true;
  try{
   const result=await register(data);
   if(!result?.id)throw Error('No se pudo comprobar el registro. Revisa Seguimiento antes de reintentar.');
   if(area.isConnected)receipt(result);
  }catch(e){
   lock(false);submit.textContent=confirmText;
   alertUser(e.status?e.message:'Se interrumpió la conexión. Revisa Seguimiento antes de volver a confirmar.');
  }
 };
 form.addEventListener('input',e=>{
  error.hidden=true;
  if(e.target.setCustomValidity)e.target.setCustomValidity('');
 });
 const confirmText=isAux?'Enviar a Secretaría':'Confirmar matrícula';
 submit.textContent=confirmText;
 top.append(number,heading,path);
 footer.append(prev,next,submit);
 form.prepend(top,notice);
 form.append(course,student,goal,docs,fees);
 if(access)form.append(access);
 form.append(review,error,footer);
 show(0,false);
}
function enrollmentAmounts(f){
 const fee=Math.round(Number(f.registration_soles.value)*100);
 const monthly=Math.round(Number(f.monthly_soles.value)*100);
 const percent=f.scholarship.value==='yes'?Number(f.discount_percent.value):0;
 return {fee,monthly,percent,first:Math.round(monthly*(100-percent)/100)};
}

// Las acciones del historial actualizan solo esta lista y dejan intacta la ficha.
function enrollmentHistory(isAux){
 const controls=lineText('form','');
 controls.className='reg-filter';
 const section=panel(isAux?'Mis matrículas':'Matrículas registradas',controls,
  isAux?'Solo se muestran tus registros. Secretaría revisa las matrículas enviadas.':'Busca por nombre, código o DNI completo. Los filtros de documentos excluyen las matrículas anuladas.');
 section.classList.add('reg-history');
 const search=document.createElement('input');
 search.type='search';search.maxLength=100;search.autocomplete='off';
 search.placeholder='Nombre, código o DNI';
 const filter=document.createElement('select');
 for(const [key,label] of [['','Todos los registros'],['PENDIENTES','Documentos pendientes'],['DNI','Falta copia del DNI'],['FOTO','Falta foto física'],['COMPLETO','Documentos completos']])
  filter.append(new Option(label,key));
 const find=lineText('button','Buscar');find.className='primary';find.type='submit';
 const reset=btn('Limpiar',()=>{search.value=filter.value='';apply()});
 for(const [title,el] of [['Estudiante',search],['Documentos físicos',filter]]){
  const label=lineText('label',title);label.append(el);controls.append(label);
 }
 controls.append(find,reset);
 const output=lineText('div',''),pager=lineText('div',''),status=lineText('p','');
 pager.className='reg-footer';status.setAttribute('role','status');
 section.append(status,output,pager);
 let sequence=0,filters={search:'',document:''},pages=[0],saving=false;
 const apply=()=>{
  filters={search:search.value.trim(),document:filter.value};
  load([0]);
 };
 controls.onsubmit=e=>{e.preventDefault();apply()};
 filter.onchange=apply;
 section.addEventListener('openhistory',()=>load(pages));
 async function change(question,path,body={}){
  if(saving||!confirm(question))return;
  saving=true;output.inert=true;
  try{
   await formAPI('enrollments/'+path)(body);
   msg('Registro actualizado.');
   await load(pages);
  }catch(e){msg(e.message,true)}
  finally{saving=false;output.inert=false}
 }
 function tableFor(records){
  const actions=[{label:'Constancia',when:r=>r.status==='VALIDADA',click:r=>{
   const {observación,...detail}=r;
   printRecord('Constancia de matrícula · '+r.código,detail);
  }}];
  if(isAux)actions.push({label:'Reenviar',when:r=>r.status==='RECHAZADA',
   click:r=>change('¿Enviar de nuevo el expediente a Secretaría?',r.matrícula+'/resubmit')});
  else{
   for(const [key,document,label] of [['copia_DNI','DNI','Recibir copia de DNI'],['foto_física','FOTO','Recibir foto física']]){
    actions.push({label,when:r=>r[key]==='Pendiente'&&r.status!=='ANULADA',click:r=>
     change(label+' · ¿Confirmas la entrega de '+r.estudiante+' para '+r.ciclo+'?',r.matrícula+'/documents',{document})});
   }
   actions.push({label:'Anular',when:r=>r.status!=='ANULADA',click:r=>{
    const reason=prompt('Motivo de anulación obligatorio')?.trim();
    if(reason)change('¿Anular la matrícula de '+r.estudiante+' para '+r.ciclo+'?',r.matrícula+'/annul',{reason});
   }});
  }
  return actionTable(records.map(record=>{
   const row={matrícula:record.id,código:record.student_code,estudiante:record.first_name+' '+record.last_name,
    sede:record.site,ciclo:record.cycle+' · '+record.modality,salón:record.room,turno:shiftLabel(record.shift),estado:record.display_status,
    copia_DNI:record.requirements_dni?'Sí':'Pendiente',foto_física:record.requirements_photos?'Sí':'Pendiente',
    foto_digital:record.digital_photo?'Sí':'—',importe_matrícula:money(record.enrollment_fee_cents),
    saldo_matrícula:money(record.registration_balance_cents),primer_mes:money(record.fee_cents),
    universidad:record.target_university,área:record.admission_area||record.area,carrera:record.professional_career,observación:record.validation_note};
   return Object.defineProperty(row,'status',{value:record.status});
  }),actions);
 }
 async function load(stack){
  const id=++sequence;
  section.setAttribute('aria-busy','true');
  status.textContent='Buscando matrículas…';
  output.replaceChildren();pager.replaceChildren();
  try{
   const rows=await formAPI('enrollments/search')({...filters,before:stack.at(-1)});
   if(id!==sequence)return;
   if(!rows.length&&stack.length>1)return load(stack.slice(0,-1));
   pages=stack;
   status.textContent=rows.length?'Página '+stack.length:'Sin matrículas para esta selección.';
   pager.hidden=stack.length===1&&rows.length<=25;
   if(rows.length)output.append(tableFor(rows.slice(0,25)));
   if(stack.length>1)pager.append(btn('Anterior',()=>load(stack.slice(0,-1))));
   if(rows.length>25)pager.append(btn('Siguiente',()=>load([...stack,rows[24].id]),'primary'));
  }catch(e){
   if(id===sequence)status.textContent='No se pudo cargar la lista. '+e.message;
  }finally{if(id===sequence)section.removeAttribute('aria-busy')}
 }
 return section;
}
