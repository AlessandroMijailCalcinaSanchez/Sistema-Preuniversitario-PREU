'use strict';
// Las rutas se obtienen siempre del menú permitido para la sesión actual.
const quickRoutes={
 ADMINISTRADOR:[['Centro de mando','Inicio'],['Nueva matrícula','Matrícula'],['Matriculados','Alumnos'],['Finanzas','Finanzas']],
 'SECRETARÍA':[['Centro de mando','Inicio'],['Nueva matrícula','Matrícula'],['Escanear QR / Asistencia','Escanear'],['Pagos','Pagos']],
 AUXILIAR:[['Asistencia en vivo','En vivo'],['Escanear QR / Asistencia','Escanear'],['Horarios por salón','Horario'],['Mi carné QR auxiliar','Carné']],
 DOCENTE:[['Mi horario semanal','Horario'],['Rendimiento de mis alumnos','Notas'],['Subir material didáctico','Material'],['Mi carné QR docente','Carné']],
 ESTUDIANTE:[['Inicio y vigencia','Inicio'],['Mi horario semanal','Horario'],['Historial de notas','Notas'],['Mi carné digital QR','Carné']]
};
function buildQuickNav(){
 const bar=$('#quick-nav');
 bar.replaceChildren();
 function shortcut(label,icon,action,title){
  const item=btn('',action,'quick-link');
  item.innerHTML=icon;
  item.append(lineText('span',label));
  item.title=title;
  item.setAttribute('aria-label',label===title?title:label+' · '+title);
  bar.append(item);
  return item;
 }
 for(const [route,label] of quickRoutes[current.role]||[]){
  if(menu.includes(route))shortcut(label,navIcons[route]||menuGlyph('M4 4h16v16H4z'),()=>showMenu(route),route).dataset.label=route;
 }
 const more=shortcut('Menú',menuGlyph('M3 6h18M3 12h18M3 18h18'),()=>setMenu(true),'Menú completo');
 more.id='more-menu';
 more.setAttribute('aria-controls','sidebar');
 more.setAttribute('aria-expanded','false');
}
let menuOpener=null;
function setMenu(open,restore=true){
 const drawer=narrowMenu.matches&&open;
 const sidebar=$('#sidebar'),shade=$('#nav-shade');
 const closing=!shade.hidden&&!drawer;
 if(drawer&&shade.hidden)menuOpener=document.activeElement;
 sidebar.classList.toggle('open',drawer);
 sidebar.hidden=!open&&!narrowMenu.matches;
 sidebar.inert=!open;
 shade.hidden=!drawer;
 if(drawer){
  sidebar.setAttribute('role','dialog');
  sidebar.setAttribute('aria-modal','true');
 }else{
  sidebar.removeAttribute('role');
  sidebar.removeAttribute('aria-modal');
 }
 $('#workspace .content').inert=drawer;
 $('#skip-panel').inert=drawer;
 document.body.classList.toggle('menu-visible',drawer);
 $('#toggle-nav').setAttribute('aria-expanded',String(open));
 $('#toggle-nav').setAttribute('aria-label',open?'Ocultar menú':'Mostrar menú');
 $('#more-menu')?.setAttribute('aria-expanded',String(drawer));
 if(drawer){
  $('#close-menu').focus({preventScroll:true});
  $('#role-nav .active')?.scrollIntoView({block:'nearest'});
 }else if(closing&&restore){
  const back=menuOpener?.offsetWidth?menuOpener:$('#toggle-nav');
  back.focus({preventScroll:true});
 }
}
function bindNavigation(){
 $('#toggle-nav').onclick=()=>setMenu($('#sidebar').inert);
 $('#skip-panel').onclick=()=>$('.main-content').focus();
 $('#nav-shade').onclick=$('#close-menu').onclick=()=>setMenu(false);
 narrowMenu.onchange=()=>setMenu(!narrowMenu.matches);
 setMenu(!narrowMenu.matches);
 const scheduleSize=matchMedia('(max-width:960px)');
 scheduleSize.onchange=e=>{
  for(const bar of document.querySelectorAll('.day-picker'))bar.onLayoutChange?.(e.matches);
 };
 document.addEventListener('keydown',e=>{
  if($('#workspace').hidden||document.querySelector('dialog[open]'))return;
  if(e.key==='Escape'&&!$('#nav-shade').hidden){e.preventDefault();setMenu(false);return}
  if(e.key==='Tab'&&!$('#nav-shade').hidden){
   const first=$('#close-menu'),last=$('#logout');
   if(e.shiftKey&&document.activeElement===first){e.preventDefault();last.focus()}
   else if(!e.shiftKey&&document.activeElement===last){e.preventDefault();first.focus()}
  }
  if(e.key==='/'&&!e.ctrlKey&&!e.metaKey&&!e.altKey&&!e.target.matches('input,textarea,select,[contenteditable]')){
   e.preventDefault();setMenu(true);$('#menu-search').focus();
  }
 });
 window.addEventListener('popstate',event=>{
  const entry=event.state;
  if($('#workspace').hidden||!current||entry?.session!==navigationSession||!menu.includes(entry.route))return;
  if(entry.route===active)return;
  if(!showMenu(entry.route,true))history.go(navigationIndex-entry.index);
  else navigationIndex=entry.index;
 });
}
const navigationSession=Date.now();
let navigationIndex=0;
function hasPendingEdits(){
 return Boolean(document.querySelector('.week-grid [data-dirty],.enrollment-form[data-edited]'));
}
function showMenu(name,fromHistory=false){
 if(!menu.includes(name))return false;
 if(narrowMenu.matches)setMenu(false,false);
 if(active===name){
  window.scrollTo(0,0);
  $('#current-title').focus({preventScroll:true});
  return true;
 }
 if(active&&hasPendingEdits()&&!confirm('Hay cambios sin guardar. ¿Quieres salir y descartarlos?')){
  $('#current-title').focus({preventScroll:true});return false;
 }
 stopCamera();
 filterNavigation('');
 if(!fromHistory){
  if(active)navigationIndex++;
  const entry={session:navigationSession,route:name,index:navigationIndex};
  if(active)history.pushState(entry,'');else history.replaceState(entry,'');
 }
 active=name;
 $('#current-title').textContent=name;
 $('#breadcrumb').textContent='Academia PreU · '+(current.site||'Todas las sedes');
 let primary=false;
 for(const node of document.querySelectorAll('#role-nav button, #quick-nav button')){
  const selected=node.dataset.label===name;
  if(selected&&node.classList.contains('quick-link'))primary=true;
  node.classList.toggle('active',selected);
  if(selected)node.setAttribute('aria-current','page');else node.removeAttribute('aria-current');
 }
 $('#more-menu')?.classList.toggle('active',!primary);
 window.scrollTo(0,0);
 $('#current-title').focus({preventScroll:true});
 renderSection(name).catch(error=>msg(error.message,true));
 return true;
}

// La ficha y el historial comparten la misma instancia del formulario.
function enrollmentNavigation(area,editor,historyPanel,isAux){
 const form=editor.querySelector('form');
 const tabs=lineText('div','');
 tabs.className='desk-tabs';
 tabs.setAttribute('role','group');
 tabs.setAttribute('aria-label','Matrículas');
 function select(edit){
  editor.hidden=!edit;historyPanel.hidden=edit;
  create.setAttribute('aria-pressed',String(edit));history.setAttribute('aria-pressed',String(!edit));
 }
 const create=btn('Nueva matrícula',()=>select(true));
 const history=btn('Seguimiento',()=>select(false));
 tabs.append(create,history);
 const jump=document.createElement('select');
 jump.setAttribute('aria-label','Ir a una parte de la matrícula');
 jump.append(new Option('Ir a una sección…',''));
 const sections=[...form.querySelectorAll('fieldset')];
 for(const [i,box] of sections.entries()){
  const legend=box.querySelector('legend');
  if(!legend)continue;
  jump.append(new Option((i+1)+'. '+legend.textContent,i));
  box.tabIndex=-1;
 }
 jump.onchange=()=>{
  const box=sections[jump.value];
  if(!box)return;
  jump.value='';
  box.focus({preventScroll:true});box.scrollIntoView({block:'start'});
 };
 jump.className='section-jump';
 form.before(jump);
 form.addEventListener('input',()=>{form.dataset.edited='yes'});
 form.addEventListener('change',()=>{form.dataset.edited='yes'});
 area.append(tabs,editor,historyPanel);
 select(!isAux);
}

// En ambos formatos se conserva la tabla original con sus botones y encabezados.
function table(rows){
 const wrap=document.createElement('div');
 wrap.className='data-scroll';
 wrap.tabIndex=0;
 wrap.setAttribute('aria-label','Tabla de registros');
 if(!rows?.length){
  wrap.append(lineText('div','No hay registros disponibles en este módulo.'));
  wrap.firstChild.className='empty';
  return wrap;
 }
 const tab=document.createElement('table'),head=document.createElement('thead');
 const tr=document.createElement('tr'),body=document.createElement('tbody');
 const keys=Object.keys(rows[0]).filter(x=>!['password_hash','csrf','token_hash'].includes(x));
 const labels=keys.map(etiquetaInstitucional);
 for(const label of labels){
  const th=lineText('th',label);th.scope='col';tr.append(th);
 }
 head.append(tr);
 for(const row of rows){
  const record=document.createElement('tr');
  keys.forEach((key,index)=>{
   const value=key.endsWith('_cents')?money(row[key]):formatAcademicDate(displayTime(row[key]));
   const cell=document.createElement('td');
   const caption=lineText('span',labels[index]);
   caption.className='record-key';caption.setAttribute('aria-hidden','true');
   cell.append(caption,lineText('span',value==null||value===''?'—':String(value)));
   record.append(cell);
  });
  body.append(record);
 }
 tab.append(head,body);wrap.append(tab);
 const box=lineText('div',''),tools=lineText('div','');
 box.className='record-set';tools.className='record-tools';
 const count=lineText('span',rows.length+(rows.length===1?' registro':' registros'));
 const toggle=btn('Alternar vista',()=>{
  const cards=getComputedStyle(body).display!=='grid';
  box.dataset.view=cards?'cards':'table';
  wrap.scrollLeft=0;
 },'view-switch');
 toggle.textContent='';
 toggle.append(lineText('span','Ver tabla'),lineText('span','Ver fichas'));
 tools.append(count,toggle);
 box.append(tools,wrap);
 return box;
}

function presentQR(url,original){
 const modal=document.createElement('dialog');
 modal.className='present-code';
 modal.setAttribute('aria-label','Código QR del carné');
 const image=new Image();
 image.alt='Código QR para registrar la asistencia';
 image.onerror=()=>{modal.close();msg('No se pudo mostrar el código. Usa el enlace al QR original.',true)};
 image.src=url;
 const close=btn('Cerrar',()=>modal.close(),'primary');
 modal.append(image,close);
 modal.addEventListener('close',()=>{modal.remove();original.closest('.r6-stack')?.querySelector('button')?.focus()},{once:true});
 modal.onclick=e=>{if(e.target===modal)modal.close()};
 document.body.append(modal);
 modal.showModal();
}
