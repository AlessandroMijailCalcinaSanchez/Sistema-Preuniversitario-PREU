'use strict';
let current=null,csrf='',menu=[],active='';
const $=s=>document.querySelector(s), t=s=>document.createTextNode(String(s??''));
const menuMap={
'ADMINISTRADOR':['Centro de mando','Estudiantes y validación','Control acceso y mora','Nueva matrícula','Matriculados','Exportar Excel','Salones y vacantes','Horarios','Asignar cursos','Plana docente','Ciclos académicos','Gestión de simulacros','Auditoría en vivo','Usuarios y accesos','Configuración de sedes'],
'SECRETARÍA':['Centro de mando','Estudiantes y validación','Control acceso y mora','Nueva matrícula','Matriculados','Exportar Excel','Salones y vacantes','Escanear QR / Asistencia','Horarios','Asignar cursos','Plana docente','Ciclos académicos','Gestión de simulacros','Auditoría en vivo','Usuarios y accesos','Configuración de sedes'],
'AUXILIAR':['Matrícula y seguimiento','Escanear QR / Asistencia','Horarios por salón','Asistencia y alertas','Mi carné QR auxiliar'],
'DOCENTE':['Mi horario semanal','Pagos quincenales (15d)','Subir material didáctico','Ejercicios de simulacro','Mi carné QR docente'],
'ESTUDIANTE':['Inicio y vigencia','Mis simulacros y meta','Material didáctico','Mi horario semanal','Mi carné digital QR','Mi información']
};
const navIcons={
 'Centro de mando': `<svg aria-hidden="true"
  class="lucide lucide-layout-dashboard"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <rect width="7" height="9" x="3" y="3" rx="1" />
  <rect width="7" height="5" x="14" y="3" rx="1" />
  <rect width="7" height="9" x="14" y="12" rx="1" />
  <rect width="7" height="5" x="3" y="16" rx="1" />
</svg>`,
 'Estudiantes y validación': `<svg aria-hidden="true"
  class="lucide lucide-users"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
  <circle cx="9" cy="7" r="4" />
  <path d="M22 21v-2a4 4 0 0 0-3-3.87" />
  <path d="M16 3.13a4 4 0 0 1 0 7.75" />
</svg>`,
 'Control acceso y mora': `<svg aria-hidden="true"
  class="lucide lucide-wallet"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M19 7V4a1 1 0 0 0-1-1H5a2 2 0 0 0 0 4h15a1 1 0 0 1 1 1v4h-3a2 2 0 0 0 0 4h3a1 1 0 0 0 1-1v-2a1 1 0 0 0-1-1" />
  <path d="M3 5v14a2 2 0 0 0 2 2h15a1 1 0 0 0 1-1v-4" />
</svg>`,
 'Nueva matrícula': `<svg aria-hidden="true"
  class="lucide lucide-user-plus"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M16 21v-2a4 4 0 0 0-4-4H6a4 4 0 0 0-4 4v2" />
  <circle cx="9" cy="7" r="4" />
  <line x1="19" x2="19" y1="8" y2="14" />
  <line x1="22" x2="16" y1="11" y2="11" />
</svg>`,
 'Salones y vacantes': `<svg aria-hidden="true"
  class="lucide lucide-school"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M14 22v-4a2 2 0 1 0-4 0v4" />
  <path d="m18 10 3.447 1.724a1 1 0 0 1 .553.894V20a2 2 0 0 1-2 2H4a2 2 0 0 1-2-2v-7.382a1 1 0 0 1 .553-.894L6 10" />
  <path d="M18 5v17" />
  <path d="m4 6 7.106-3.553a2 2 0 0 1 1.788 0L20 6" />
  <path d="M6 5v17" />
  <circle cx="12" cy="9" r="2" />
</svg>`,
 'Asignar cursos': `<svg aria-hidden="true"
  class="lucide lucide-calendar-days"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M8 2v4" />
  <path d="M16 2v4" />
  <rect width="18" height="18" x="3" y="4" rx="2" />
  <path d="M3 10h18" />
  <path d="M8 14h.01" />
  <path d="M12 14h.01" />
  <path d="M16 14h.01" />
  <path d="M8 18h.01" />
  <path d="M12 18h.01" />
  <path d="M16 18h.01" />
</svg>`,
 'Plana docente': `<svg aria-hidden="true"
  class="lucide lucide-graduation-cap"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M21.42 10.922a1 1 0 0 0-.019-1.838L12.83 5.18a2 2 0 0 0-1.66 0L2.6 9.08a1 1 0 0 0 0 1.832l8.57 3.908a2 2 0 0 0 1.66 0z" />
  <path d="M22 10v6" />
  <path d="M6 12.5V16a6 3 0 0 0 12 0v-3.5" />
</svg>`,
 'Ciclos académicos': `<svg aria-hidden="true"
  class="lucide lucide-calendar-range"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <rect width="18" height="18" x="3" y="4" rx="2" />
  <path d="M16 2v4" />
  <path d="M3 10h18" />
  <path d="M8 2v4" />
  <path d="M17 14h-6" />
  <path d="M13 18H7" />
  <path d="M7 14h.01" />
  <path d="M17 18h.01" />
</svg>`,
 'Gestión de simulacros': `<svg aria-hidden="true"
  class="lucide lucide-clipboard-list"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <rect width="8" height="4" x="8" y="2" rx="1" ry="1" />
  <path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2" />
  <path d="M12 11h4" />
  <path d="M12 16h4" />
  <path d="M8 11h.01" />
  <path d="M8 16h.01" />
</svg>`,
 'Auditoría en vivo': `<svg aria-hidden="true"
  class="lucide lucide-history"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M3 12a9 9 0 1 0 9-9 9.75 9.75 0 0 0-6.74 2.74L3 8" />
  <path d="M3 3v5h5" />
  <path d="M12 7v5l4 2" />
</svg>`,
 'Configuración de sedes': `<svg aria-hidden="true"
  class="lucide lucide-settings"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M12.22 2h-.44a2 2 0 0 0-2 2v.18a2 2 0 0 1-1 1.73l-.43.25a2 2 0 0 1-2 0l-.15-.08a2 2 0 0 0-2.73.73l-.22.38a2 2 0 0 0 .73 2.73l.15.1a2 2 0 0 1 1 1.72v.51a2 2 0 0 1-1 1.74l-.15.09a2 2 0 0 0-.73 2.73l.22.38a2 2 0 0 0 2.73.73l.15-.08a2 2 0 0 1 2 0l.43.25a2 2 0 0 1 1 1.73V20a2 2 0 0 0 2 2h.44a2 2 0 0 0 2-2v-.18a2 2 0 0 1 1-1.73l.43-.25a2 2 0 0 1 2 0l.15.08a2 2 0 0 0 2.73-.73l.22-.39a2 2 0 0 0-.73-2.73l-.15-.08a2 2 0 0 1-1-1.74v-.5a2 2 0 0 1 1-1.74l.15-.09a2 2 0 0 0 .73-2.73l-.22-.38a2 2 0 0 0-2.73-.73l-.15.08a2 2 0 0 1-2 0l-.43-.25a2 2 0 0 1-1-1.73V4a2 2 0 0 0-2-2z" />
  <circle cx="12" cy="12" r="3" />
</svg>`,
 'Matrícula y seguimiento': `<svg aria-hidden="true"
  class="lucide lucide-clipboard-check"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <rect width="8" height="4" x="8" y="2" rx="1" ry="1" />
  <path d="M16 4h2a2 2 0 0 1 2 2v14a2 2 0 0 1-2 2H6a2 2 0 0 1-2-2V6a2 2 0 0 1 2-2h2" />
  <path d="m9 14 2 2 4-4" />
</svg>`,
 'Escanear QR / Asistencia': `<svg aria-hidden="true"
  class="lucide lucide-scan-line"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M3 7V5a2 2 0 0 1 2-2h2" />
  <path d="M17 3h2a2 2 0 0 1 2 2v2" />
  <path d="M21 17v2a2 2 0 0 1-2 2h-2" />
  <path d="M7 21H5a2 2 0 0 1-2-2v-2" />
  <path d="M7 12h10" />
</svg>`,
 'Horarios por salón': `<svg aria-hidden="true"
  class="lucide lucide-calendar-check"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M8 2v4" />
  <path d="M16 2v4" />
  <rect width="18" height="18" x="3" y="4" rx="2" />
  <path d="M3 10h18" />
  <path d="m9 16 2 2 4-4" />
</svg>`,
 'Asistencia y alertas': `<svg aria-hidden="true"
  class="lucide lucide-bell"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M10.268 21a2 2 0 0 0 3.464 0" />
  <path d="M3.262 15.326A1 1 0 0 0 4 17h16a1 1 0 0 0 .74-1.673C19.41 13.956 18 12.499 18 8A6 6 0 0 0 6 8c0 4.499-1.411 5.956-2.738 7.326" />
</svg>`,
 'Mi carné QR auxiliar': `<svg aria-hidden="true"
  class="lucide lucide-id-card"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M16 10h2" />
  <path d="M16 14h2" />
  <path d="M6.17 15a3 3 0 0 1 5.66 0" />
  <circle cx="9" cy="11" r="2" />
  <rect x="2" y="5" width="20" height="14" rx="2" />
</svg>`,
 'Mi horario semanal': `<svg aria-hidden="true"
  class="lucide lucide-calendar-clock"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M21 7.5V6a2 2 0 0 0-2-2H5a2 2 0 0 0-2 2v14a2 2 0 0 0 2 2h3.5" />
  <path d="M16 2v4" />
  <path d="M8 2v4" />
  <path d="M3 10h5" />
  <path d="M17.5 17.5 16 16.3V14" />
  <circle cx="16" cy="16" r="6" />
</svg>`,
 'Pagos quincenales (15d)': `<svg aria-hidden="true"
  class="lucide lucide-coins"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <circle cx="8" cy="8" r="6" />
  <path d="M18.09 10.37A6 6 0 1 1 10.34 18" />
  <path d="M7 6h1v4" />
  <path d="m16.71 13.88.7.71-2.82 2.82" />
</svg>`,
 'Subir material didáctico': `<svg aria-hidden="true"
  class="lucide lucide-book-open"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M12 7v14" />
  <path d="M3 18a1 1 0 0 1-1-1V4a1 1 0 0 1 1-1h5a4 4 0 0 1 4 4 4 4 0 0 1 4-4h5a1 1 0 0 1 1 1v13a1 1 0 0 1-1 1h-6a3 3 0 0 0-3 3 3 3 0 0 0-3-3z" />
</svg>`,
 'Ejercicios de simulacro': `<svg aria-hidden="true"
  class="lucide lucide-notebook-pen"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M13.4 2H6a2 2 0 0 0-2 2v16a2 2 0 0 0 2 2h12a2 2 0 0 0 2-2v-7.4" />
  <path d="M2 6h4" />
  <path d="M2 10h4" />
  <path d="M2 14h4" />
  <path d="M2 18h4" />
  <path d="M21.378 5.626a1 1 0 1 0-3.004-3.004l-5.01 5.012a2 2 0 0 0-.506.854l-.837 2.87a.5.5 0 0 0 .62.62l2.87-.837a2 2 0 0 0 .854-.506z" />
</svg>`,
 'Mi carné QR docente': `<svg aria-hidden="true"
  class="lucide lucide-id-card"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M16 10h2" />
  <path d="M16 14h2" />
  <path d="M6.17 15a3 3 0 0 1 5.66 0" />
  <circle cx="9" cy="11" r="2" />
  <rect x="2" y="5" width="20" height="14" rx="2" />
</svg>`,
 'Inicio y vigencia': `<svg aria-hidden="true"
  class="lucide lucide-house"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M15 21v-8a1 1 0 0 0-1-1h-4a1 1 0 0 0-1 1v8" />
  <path d="M3 10a2 2 0 0 1 .709-1.528l7-5.999a2 2 0 0 1 2.582 0l7 5.999A2 2 0 0 1 21 10v9a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2z" />
</svg>`,
 'Mis simulacros y meta': `<svg aria-hidden="true"
  class="lucide lucide-chart-column"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M3 3v16a2 2 0 0 0 2 2h16" />
  <path d="M18 17V9" />
  <path d="M13 17V5" />
  <path d="M8 17v-3" />
</svg>`,
 'Material didáctico': `<svg aria-hidden="true"
  class="lucide lucide-library"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="m16 6 4 14" />
  <path d="M12 6v14" />
  <path d="M8 8v12" />
  <path d="M4 4v16" />
</svg>`,
 'Mi carné digital QR': `<svg aria-hidden="true"
  class="lucide lucide-contact"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M16 2v2" />
  <path d="M7 22v-2a2 2 0 0 1 2-2h6a2 2 0 0 1 2 2v2" />
  <path d="M8 2v2" />
  <circle cx="12" cy="11" r="3" />
  <rect x="3" y="4" width="18" height="18" rx="2" />
</svg>`,
 'Mi información': `<svg aria-hidden="true"
  class="lucide lucide-user-round"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <circle cx="12" cy="8" r="5" />
  <path d="M20 21a8 8 0 0 0-16 0" />
</svg>`
};
function menuGlyph(path){
 return '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path d="'+path+'"/></svg>';
}
navIcons['Matriculados']=menuGlyph('M4 5h16v15H4z M8 3v4 M16 3v4 M8 13l3 3 5-6');
navIcons['Exportar Excel']=menuGlyph('M13 3H4v18h16V9l-6-6z M14 3v6h6 M8 12l5 6 M13 12l-5 6');
navIcons['Horarios']=menuGlyph('M3 5h18v16H3z M7 3v4 M17 3v4 M3 10h18 M9 10v11 M15 10v11 M3 15h18');
navIcons['Usuarios y accesos']=navIcons['Estudiantes y validación'];
const cacheNames={'Centro de mando':'dashboard','Inicio y vigencia':'dashboard','Estudiantes y validación':'students','Matrícula y seguimiento':'enrollments','Nueva matrícula':'enrollments','Control acceso y mora':'payments','Salones y vacantes':'classrooms','Asignar cursos':'schedules','Horarios por salón':'schedules','Mi horario semanal':'schedules','Plana docente':'teachers','Ciclos académicos':'cycles','Auditoría en vivo':'audit','Asistencia y alertas':'attendance','Mi información':'students','Mi carné digital QR':'attendance','Mi carné QR docente':'attendance','Mi carné QR auxiliar':'attendance','Escanear QR / Asistencia':'attendance','Configuración de sedes':'sites'};
async function api(path,opts={}){
 const headers=csrf?{'X-CSRF-Token':csrf}:{};
 if(!(opts.body instanceof FormData))headers['Content-Type']='application/json';
 const res=await fetch('/api/'+path,{...opts,headers,cache:'no-store',credentials:'same-origin'});
 const content=await res.json().catch(()=>({}));
 if(!res.ok)throw Error(content.detail||content.message||'Error del servidor (código '+res.status+')');
 return content;
}
function msg(text,bad=false){const el=$('#toast');el.textContent=text;el.style.borderLeft='4px solid '+(bad?'#ff8686':'#faa337');el.classList.add('show');clearTimeout(window._toastTimer);window._toastTimer=setTimeout(()=>el.classList.remove('show'),5200)}
function showAuth(name){
 frontCarousel.setVisible(false);
 $('#public-portal').hidden=true;
 $('#auth-screen').hidden=false;
 $('#workspace').hidden=true;
 for(const id of ['login-view','setup-view','password-view'])$('#'+id).hidden=(id!==name);
 window.scrollTo(0,0);
 $('#'+name).querySelector('input')?.focus();
}
function showApp(data){
 current=data.user;csrf=data.csrf;menu=menuMap[current.role]||[];
 if(data.must_change){showAuth('password-view');return}
 frontCarousel.setVisible(false);
 $('#public-portal').hidden=true;$('#auth-screen').hidden=true;$('#workspace').hidden=false;
 if(['#inicio','#sedes','#sede-puno','#sede-juliaca','#programas','#identidad'].includes(location.hash))history.replaceState(null,'',location.pathname+location.search);
 $('#account-name').textContent=current.username;
 $('#account-role').textContent=current.role+' · '+(current.site||'Todas las sedes');
 $('#avatar').textContent=current.username[0].toUpperCase();
 renderNav();showMenu(menu[0]);
}
function displayWhatsApp(number){
 const digits=String(number??'').replace(/[^0-9]/g,'');
 return digits.match(/^(?:51)?(9[0-9]{2})([0-9]{3})([0-9]{3})$/);
}
function initializeIdentityCarousel(){
 const carousel=$('#identidad');
 const slides=[...carousel.querySelectorAll('.identity-slides article')];
 const tabs=[...carousel.querySelectorAll('[data-slide]')];
 let activeSlide=0;
 function select(index){
  activeSlide=(index+slides.length)%slides.length;
  for(const [position,slide] of slides.entries()){
   const selected=position===activeSlide;
   slide.classList.toggle('is-inactive',!selected);
   slide.setAttribute('aria-hidden',String(!selected));
   tabs[position].setAttribute('aria-pressed',String(selected));
  }
 }
 carousel.classList.add('is-ready');
 for(const panel of carousel.querySelectorAll('[hidden]'))panel.hidden=false;
 for(const button of tabs)button.onclick=()=>select(Number(button.dataset.slide));
 for(const button of carousel.querySelectorAll('[data-step]')){
  button.onclick=()=>select(activeSlide+Number(button.dataset.step));
 }
 carousel.addEventListener('keydown',event=>{
  if(event.key!=='ArrowLeft'&&event.key!=='ArrowRight')return;
  event.preventDefault();
  select(activeSlide+(event.key==='ArrowRight'?1:-1));
  if(tabs.includes(event.target))tabs[activeSlide].focus();
 });
 select(0);
}
function updateOfficePhoto(card,site){
 const expected='/api/public/academy/'+site.code+'/photo';
 if(site.office_photo_url!==expected)return;
 const figure=card.querySelector('figure');
 const image=figure.querySelector('img');
 const reference=image.src;
 const originalAlt=image.alt;
 const caption=figure.querySelector('figcaption');
 const referenceCaption=caption.textContent;
 image.addEventListener('error',()=>{
  figure.classList.remove('office-published');
  image.src=reference;
  image.alt=originalAlt;
  caption.textContent=referenceCaption;
 },{once:true});
 figure.classList.add('office-published');
 image.src=expected;
 image.alt='Oficina de atención · '+site.name;
 caption.textContent='Oficina de atención · '+site.name;
}
async function loadPublicContacts(){
 try{
  const result=await api('public/academy');
  for(const site of result.sites){
   const card=document.querySelector('#portal-sites [data-site="'+(site.code==='PUNO'?'PUNO':site.code==='JULIACA'?'JULIACA':'')+'"]');
   if(!card)continue;
   card.querySelector('[data-contact-name]').textContent=site.name;
   card.querySelector('[data-contact-address]').textContent=site.address||'Dirección por confirmar';
   const directions=card.querySelector('[data-office-directions]');
   const city=site.code==='PUNO'?'Puno':'Juliaca';
   directions.hidden=!site.address;
   if(site.address)directions.href='https://www.google.com/maps/search/?api=1&query='+encodeURIComponent(site.address+', '+city+', Perú');
   updateOfficePhoto(card,site);
   const contact=card.querySelector('[data-contact-link]');
   contact.replaceChildren();
   const phone=displayWhatsApp(site.whatsapp);
   if(!phone){
    contact.textContent='WhatsApp por confirmar';
    continue;
   }
   const link=document.createElement('a');
   link.href='https://wa.me/51'+phone.slice(1).join('');
   link.target='_blank';
   link.rel='noopener noreferrer';
   link.textContent='WhatsApp +51 '+phone.slice(1).join(' ');
   contact.append(link);
  }
 }catch{
  // Los contactos institucionales iniciales están disponibles desde la portada aun si la consulta falla.
 }
}
async function initialize(){
 initializeIdentityCarousel();
 loadPublicContacts();
 try{showApp(await api('me'))}catch{if(location.hash==='#acceso')document.querySelector('[data-portal-access]').click()}
}
document.querySelectorAll('[data-portal-access]').forEach(button=>{
 button.addEventListener('click',async ()=>{
  button.disabled=true;
  try{
   const setup=await api('setup/status');
   if(setup.initial_setup_required&&!setup.can_setup_here){
    msg(setup.token_required?'La instalación en la nube no está habilitada. Contacta al responsable del servidor.':'La configuración inicial debe realizarse en el equipo de la academia.',true);
    return;
   }
   const tokenField=$('#setup-token-label input');
   $('#setup-token-label').hidden=!setup.token_required;
   tokenField.disabled=!setup.token_required;
   tokenField.required=!!setup.token_required;
   showAuth(setup.can_setup_here?'setup-view':'login-view');
   if(current?.must_change)showAuth('password-view');
  }catch(error){msg(error.message,true)}
  finally{button.disabled=false}
 });
});
$('#portal-back').onclick=()=>{
 if(location.hash==='#acceso')history.replaceState(null,'',location.pathname);
 $('#auth-screen').hidden=true;
 $('#public-portal').hidden=false;
 frontCarousel.setVisible(true);
 window.scrollTo(0,0);
 document.querySelector('[data-portal-access]').focus();
};
function clearAccessError(form){
 const message=form.querySelector('.auth-error');
 message.textContent='';
 message.hidden=true;
}
function bindAccessForm(id,handler){
 const form=$('#'+id);
 form.addEventListener('input',()=>clearAccessError(form));
 form.addEventListener('submit',async event=>{
  event.preventDefault();
  const submit=form.querySelector('button[type="submit"], button.primary');
  if(submit.disabled)return;
  clearAccessError(form);
  submit.disabled=true;
  const label=submit.textContent;
  submit.textContent='Procesando…';
  try{
   await handler(Object.fromEntries(new FormData(form)));
   form.reset();
   for(const button of form.querySelectorAll('[data-password-toggle]')){
    const field=document.getElementById(button.dataset.passwordToggle);
 button.innerHTML=`<svg aria-hidden="true"
  class="lucide lucide-eye"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0" />
  <circle cx="12" cy="12" r="3" />
</svg><svg aria-hidden="true"
  class="lucide lucide-eye-off"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49" />
  <path d="M14.084 14.158a3 3 0 0 1-4.242-4.242" />
  <path d="M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143" />
  <path d="m2 2 20 20" />
</svg>`;
 field.type='password';
    if(field.type==='text')button.click();
   }
  }catch(error){
   const message=form.querySelector('.auth-error');
   message.hidden=false;
   message.textContent=error.message;
  }finally{
   submit.textContent=label;
   submit.disabled=false;
  }
 });
}
document.querySelectorAll('[data-password-toggle]').forEach(button=>{
 const field=document.getElementById(button.dataset.passwordToggle);
 button.innerHTML=`<svg aria-hidden="true"
  class="lucide lucide-eye"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M2.062 12.348a1 1 0 0 1 0-.696 10.75 10.75 0 0 1 19.876 0 1 1 0 0 1 0 .696 10.75 10.75 0 0 1-19.876 0" />
  <circle cx="12" cy="12" r="3" />
</svg><svg aria-hidden="true"
  class="lucide lucide-eye-off"
  xmlns="http://www.w3.org/2000/svg"
  width="24"
  height="24"
  viewBox="0 0 24 24"
  fill="none"
  stroke="currentColor"
  stroke-width="2"
  stroke-linecap="round"
  stroke-linejoin="round"
>
  <path d="M10.733 5.076a10.744 10.744 0 0 1 11.205 6.575 1 1 0 0 1 0 .696 10.747 10.747 0 0 1-1.444 2.49" />
  <path d="M14.084 14.158a3 3 0 0 1-4.242-4.242" />
  <path d="M17.479 17.499a10.75 10.75 0 0 1-15.417-5.151 1 1 0 0 1 0-.696 10.75 10.75 0 0 1 4.446-5.143" />
  <path d="m2 2 20 20" />
</svg>`;
 field.type='password';
 button.onclick=()=>{
  const visible=field.type==='password';
  field.type=visible?'text':'password';
  button.setAttribute('aria-pressed',String(!visible));
  button.setAttribute('aria-label',visible?'Ocultar contraseña':'Mostrar contraseña');
 };
});
function validateChosenPassword(value){
 const size=[...value].length;
 if(size<6||size>128||!value.trim())throw Error('La contraseña debe tener entre 6 y 128 caracteres.');
}
bindAccessForm('login-form',async data=>showApp(await formAPI('auth/login')(data)));
bindAccessForm('setup-form',async data=>{
 validateChosenPassword(data.password);
 if(data.password!==data.confirm_password)throw Error('Las contraseñas no coinciden.');
 if(data.password.toLowerCase()===data.username.trim().toLowerCase())throw Error('La contraseña debe ser distinta del nombre de usuario.');
 const result=await formAPI('setup/initialize')(data);
 showAuth('login-view');
 msg(result.message);
});
bindAccessForm('password-form',async data=>{
 validateChosenPassword(data.new);
 if(data.old===data.new)throw Error('La contraseña nueva debe ser distinta de la anterior.');
 await formAPI('auth/change-password')(data);
 showApp(await api('me'));
 msg('Contraseña actualizada.');
});
$('#logout').onclick=async()=>{try{await api('auth/logout',{method:'POST',body:'{}'})}finally{location.reload()}};
$('#theme').onclick=()=>{document.body.classList.toggle('dark');try{localStorage.setItem('preu_theme',document.body.classList.contains('dark')?'dark':'light')}catch{}};try{if(localStorage.getItem('preu_theme')==='dark')document.body.classList.add('dark')}catch{};
const narrowMenu=matchMedia('(max-width:1050px)');
function setMenu(open){
 $('#sidebar').classList.toggle('open',open&&narrowMenu.matches);
 $('#sidebar').hidden=!open&&!narrowMenu.matches;
 $('#sidebar').inert=!open;
 $('#nav-shade').hidden=!open||!narrowMenu.matches;
 $('#toggle-nav').setAttribute('aria-expanded',String(open));
 $('#toggle-nav').setAttribute('aria-label',open?'Ocultar menú':'Mostrar menú');
}
$('#toggle-nav').onclick=()=>setMenu($('#sidebar').inert);
$('#nav-shade').onclick=()=>setMenu(false);
narrowMenu.onchange=()=>setMenu(!narrowMenu.matches);
setMenu(!narrowMenu.matches);
document.addEventListener('keydown',event=>{
 if(event.key==='Escape'&&!$('#nav-shade').hidden){
  setMenu(false);
  $('#toggle-nav').focus();
 }
});

$('#today').textContent=new Intl.DateTimeFormat('es-PE',{timeZone:'America/Lima',weekday:'short',day:'2-digit',month:'short',year:'numeric'}).format(new Date());
function renderNav(){
 $('#menu-search').value='';
 const nav=$('#role-nav');
 nav.replaceChildren();
 const groups={
  'Centro de mando':'General','Estudiantes y validación':'Gestión estudiantil',
  'Salones y vacantes':'Organización académica','Auditoría en vivo':'Administración'
 };
 for(const label of menu){
  if(groups[label]||label===menu[0]){
   const heading=document.createElement('div');
   heading.className='nav-caption';
   heading.textContent=groups[label]||'Mi espacio';
   nav.append(heading);
  }
  const button=document.createElement('button');
  button.innerHTML=navIcons[label]||'';
  button.append(t(label));
  button.onclick=()=>showMenu(label);
  button.dataset.label=label;
  nav.append(button);
 }
}
function showMenu(name){
 if(active&&document.querySelector('.week-grid [data-dirty]')&&!confirm('Hay cursos sin guardar. ¿Salir de esta sección?'))return;
 stopCamera();
 filterNavigation('');
 window.scrollTo(0,0);
 active=name;$('#current-title').textContent=name;$('#breadcrumb').textContent='Academia PreU / '+name;for(const btn of $('#role-nav').querySelectorAll('button'))btn.classList.toggle('active',btn.dataset.label===name);if(narrowMenu.matches)setMenu(false);renderSection(name).catch(e=>msg(e.message,true));}
function panel(title,body,subtitle=''){const el=document.createElement('section');el.className='panel';const h=document.createElement('h2');h.textContent=title;el.append(h);if(subtitle){const p=document.createElement('p');p.className='subhead';p.textContent=subtitle;el.append(p)}if(body instanceof Node)el.append(body);else if(body)el.insertAdjacentHTML('beforeend',body);return el}
function placeholder(text){const d=document.createElement('div');d.className='hint';d.textContent=text;return d}
function makeForm(title,fields,action,description=''){const fragment=document.createElement('div');fragment.className='grid-form';const form=document.createElement('form');form.className='grid-form';for(const f of fields){const label=document.createElement('label');label.textContent=f[1];let input;if(f[2]==='time'){input=timeSelect(f[4])}else if(f[2]&&Array.isArray(f[2])){input=document.createElement('select');for(const value of f[2]){const opt=document.createElement('option');opt.value=value[0];opt.textContent=value[1];input.append(opt)}}else if(f[2]==='textarea'){input=document.createElement('textarea');input.rows=4}else{input=document.createElement('input');input.type=f[2]||'text'}if(f[2]==='number'){input.step=f[0].endsWith('_soles')?'0.01':'1';if(f[0]==='rate_soles'){input.min='0';input.max='1000000';}}input.name=f[0];input.required=f[3]!==false;if(f[4]!==undefined)input.value=f[4];if(f[5])input.placeholder=f[5];label.append(input);form.append(label)}const submit=document.createElement('button');submit.className='primary';submit.textContent='Guardar';form.append(submit);form.onsubmit=async e=>{e.preventDefault();if(submit.disabled)return;const data=Object.fromEntries(new FormData(form));submit.disabled=true;try{const result=await action(data);await renderSection(active);if(result?.temporary_password){const out=panel('Credenciales nuevas — copiar ahora',document.createTextNode('Usuario: '+result.username+'\nContraseña inicial: '+result.temporary_password+'\nEsta contraseña no volverá a mostrarse.'));out.style.whiteSpace='pre-wrap';$('#section').prepend(out)}msg('Operación realizada.')}catch(x){msg(x.message,true)}finally{submit.disabled=false}};return panel(title,form,description)}
const etiquetasInstitucionales={"rate_cents":"Pago por hora (S/)", "id": "Identificador", "code": "Código", "first_name": "Nombres", "last_name": "Apellidos", "phone": "Teléfono", "guardian": "Apoderado", "area": "Área", "site": "Sede", "created_at": "Fecha de registro", "professional_career": "Carrera", "target_university": "Universidad", "admission_area": "Área de admisión", "guardian_phone": "Teléfono del apoderado", "guardian_relationship": "Parentesco", "address": "Dirección", "birth_date": "Fecha de nacimiento", "education_level": "Nivel educativo", "academic_grade": "Grado", "graduation_school": "Colegio", "graduation_year": "Año de egreso", "enrollment_id": "Matrícula", "month_number": "Mes", "amount_cents": "Importe", "paid_cents": "Pagado", "scholarship": "Beca", "cycle": "Ciclo", "student_id": "Estudiante", "cycle_id": "Ciclo", "classroom_id": "Salón", "plan": "Plan", "fee_cents": "Tarifa", "enrollment_fee_cents": "Derecho de matrícula", "registration_balance_cents": "Saldo de matrícula", "status": "Estado", "created_by": "Registrado por", "validated_by": "Validado por", "validated_at": "Fecha de validación", "revoked": "Revocado", "created_role": "Rol de registro", "validation_note": "Observación", "display_status": "Estado", "student_code": "Código del estudiante", "shift": "Turno", "kind": "Concepto", "reference": "Referencia", "at": "Fecha y hora", "voided": "Anulado", "action": "Operación", "day": "Día", "state": "Estado", "delay_minutes": "Minutos de tardanza", "operator_id": "Responsable", "source": "Origen", "name": "Nombre", "modality": "Modalidad", "start_date": "Fecha de inicio", "end_date": "Fecha de fin", "cycle_group": "Grupo de ciclo", "capacity": "Capacidad", "active": "Activo", "level": "Nivel", "courses": "Cursos", "sites": "Sedes", "username": "Usuario", "role": "Rol", "teacher_id": "Docente", "course": "Curso", "start_time": "Hora de inicio", "end_time": "Hora de fin", "filename": "Archivo", "title": "Título", "description": "Descripción", "score": "Puntaje", "rank": "Puesto", "total": "Total", "month": "Mes", "category": "Categoría", "details": "Detalles", "target": "Registro", "requirements_dni": "DNI presentado", "requirements_photos": "Fotografías presentadas", "digital_photo": "Fotografía digital", "balance_cents": "Saldo", "review_status": "Estado de revisión", "updated_at": "Actualizado", "correct": "Correctas", "incorrect": "Incorrectas", "blank": "En blanco", "attendance": "Asistencia", "students": "Estudiantes", "payments": "Pagos", "enrollments": "Matrículas", "teachers": "Docentes", "classrooms": "Salones", "cycles": "Ciclos", "materials": "Materiales", "exams": "Simulacros"};
function etiquetaInstitucional(k){return etiquetasInstitucionales[k]||k.replaceAll("_"," ");}
function table(rows){const wrap=document.createElement('div');wrap.className='data-scroll';wrap.tabIndex=0;wrap.setAttribute('aria-label','Tabla de registros');if(!rows?.length){wrap.innerHTML='<div class="empty">No hay registros disponibles en este módulo.</div>';return wrap}const tab=document.createElement('table'),head=document.createElement('thead'),tr=document.createElement('tr'),keys=Object.keys(rows[0]).filter(x=>!['password_hash','csrf','token_hash'].includes(x));for(const k of keys){const th=document.createElement('th');th.scope='col';th.textContent=etiquetaInstitucional(k);tr.append(th)}head.append(tr);tab.append(head);const tbody=document.createElement('tbody');for(const item of rows){const r=document.createElement('tr');for(const k of keys){const td=document.createElement('td');td.textContent=k.endsWith('_cents')?money(item[k]):displayTime(item[k]);r.append(td)}tbody.append(r)}tab.append(tbody);wrap.append(tab);return wrap}
async function listPanel(title,endpoint,desc=''){const list=await api(endpoint);return panel(title,table(Array.isArray(list)?list:[]),desc)}
function noModule(name){return panel('Módulo en proceso de migración',placeholder(name+' todavía no cuenta con todas las operaciones del sistema anterior. La navegación está reservada, pero no permite generar datos ficticios ni simular operaciones completadas.'))}
const sitesForUser=()=>current.role==='ADMINISTRADOR'?[["PUNO","Puno"],["JULIACA","Juliaca"]]:[[current.site,current.site==='PUNO'?'Puno':'Juliaca']];
const money=cents=>new Intl.NumberFormat('es-PE',{style:'currency',currency:'PEN'}).format(Number(cents||0)/100);
function printRecord(title,data){
 const popup=window.open('','_blank','width=850,height=950');
 if(!popup){msg('Permite abrir ventanas para imprimir o guardar como PDF.',true);return}
 popup.document.open();popup.document.write('<!doctype html><html lang="es"><head><meta charset="utf-8"><title>SIGE PreU - Documento</title><style>body{font:14px Segoe UI,Arial,sans-serif;color:#14213c;max-width:780px;margin:38px auto;padding:0 20px}header{border-bottom:5px solid #ffe600;background:#0b249e;color:white;padding:22px;border-radius:11px 11px 0 0}h1{font-size:23px;margin:8px 0}h2{font-size:18px;margin:22px 0}table{border-collapse:collapse;width:100%}td{border-bottom:1px solid #dfe6f3;padding:12px}td:first-child{width:40%;color:#4b6087;font-weight:700}.foot{margin-top:34px;font-size:11px;color:#536684}button{background:#f6a534;padding:11px 20px;border:0;border-radius:8px;cursor:pointer}@media print{button{display:none}body{margin:15px auto}}</style></head><body><header><div>ACADEMIA PREUNIVERSITARIA PREU</div><h1>Especialistas en tu Ingreso</h1><div>Puno · Juliaca</div></header><h2 id="docTitle"></h2><table id="fields"></table><p class="foot">Documento informativo generado desde SIGE PreU · Consulta registrada en la aplicación. La autenticidad de pagos debe comprobarse con Tesorería.</p><button onclick="window.print()">Imprimir / Guardar como PDF</button></body></html>');popup.document.close();
 popup.document.title=title+' · SIGE PreU';popup.document.getElementById('docTitle').textContent=title;
 const table=popup.document.getElementById('fields');for(const [key,val] of Object.entries(data)){
  const tr=popup.document.createElement('tr'),k=popup.document.createElement('td'),v=popup.document.createElement('td');k.textContent=etiquetaInstitucional(key);v.textContent=key.endsWith('_cents')?money(val):String(val??'');tr.append(k,v);table.append(tr)
 }
 popup.focus();
}
function btn(text,onclick,variant='outline'){const b=document.createElement('button');b.className=variant;b.type='button';b.textContent=text;b.addEventListener('click',onclick);return b;}
function actionTable(rows, actions){
 const panelTable=table(rows);if(!rows?.length||!actions.length)return panelTable;
 const head=panelTable.querySelector('thead tr');const th=document.createElement('th');th.textContent='ACCIONES';head.append(th);
 for(const [i,tr] of [...panelTable.querySelectorAll('tbody tr')].entries()){
  const cell=document.createElement('td');const group=document.createElement('div');group.className='row-actions';
  for(const item of actions){if(item.when&&!item.when(rows[i]))continue;group.append(btn(item.label,()=>item.click(rows[i]),'micro-btn'));}
  cell.append(group);tr.append(cell);
 }return panelTable;
}
function formSheet(title,description,fields,callback){return makeForm(title,fields,callback,description);}
function formAPI(route,method='POST'){return d=>api(route,{method,body:JSON.stringify(d)});}
async function confirmAction(question,route,data={}){
 if(!window.confirm(question))return;
 try{const result=await api(route,{method:'POST',body:JSON.stringify(data)});msg('Operación registrada.');await renderSection(active);showCredentials(result)}catch(e){msg(e.message,true)}
}
function showCredentials(result){if(!result?.temporary_password)return;const p=document.createElement('pre');p.className='results';p.textContent='Usuario: '+result.username+'\nContraseña inicial: '+result.temporary_password+'\nEsta contraseña se muestra una sola vez.';$('#section').prepend(panel('Credenciales generadas',p));}
function dataPanel(title,rows,description='',actions=[]){return panel(title,actionTable(rows,actions),description)}
async function studentsSection(){
 const p=$('#section');
 const all=await api('student-enrollment-desk');const bar=document.createElement('div');bar.className='toolbar';
 const query=document.createElement('input');query.type='search';query.placeholder='Buscar DNI, nombre o código';query.setAttribute('aria-label','Buscar estudiantes');
 const room=document.createElement('select');room.append(new Option('Todas las sedes',''),...sitesForUser().map(s=>new Option(s[1],s[0])));room.hidden=current.role!=='ADMINISTRADOR';
 const status=document.createElement('select');status.append(new Option('Todos los estados',''),...['VALIDADA','PENDIENTE DE VALIDACIÓN','RECHAZADA','ANULADA'].map(v=>new Option(v==='RECHAZADA'?'Observada / rechazada':v,v)));
 const cards=document.createElement('div'),holder=document.createElement('div');bar.append(query,room,status);p.append(panel('Estudiantes y validación',bar,'Matrículas registradas y cobros efectivos por concepto. Los pagos anulados no se incluyen.'),cards,holder);
 const actions=[];
 if(['ADMINISTRADOR','SECRETARÍA'].includes(current.role))actions.push({label:'Fotografía',click:r=>{const input=document.createElement('input');input.type='file';input.accept='image/png,image/jpeg,image/webp';input.onchange=async()=>{const file=input.files[0];if(!file)return;const data=new FormData();data.append('file',file);try{const res=await fetch('/api/students/'+r.id+'/photo',{method:'POST',body:data,headers:{'X-CSRF-Token':csrf},credentials:'same-origin'});const body=await res.json().catch(()=>({}));if(!res.ok)throw Error(body.detail||'No se pudo guardar la fotografía.');msg('Fotografía del estudiante actualizada')}catch(e){msg(e.message,true)}};input.click()}},{label:'Carné QR',click:async r=>{try{const info=await api('cards/students/'+r.id);const image=document.createElement('img');image.className='credential-qr';image.src=info.qr_url;image.alt='Código QR firmado del estudiante';const card=panel('Carné digital · '+info.name,image,info.code+' · '+info.site);holder.prepend(card)}catch(e){msg(e.message,true)}}},{label:'Clave',click:async r=>{if(!confirm('¿Restablecer la contraseña de '+r.first_name+' '+r.last_name+'?'))return;try{showCredentials(await api('students/'+r.id+'/reset-password',{method:'POST',body:'{}'}));msg('Contraseña temporal emitida')}catch(e){msg(e.message,true)}}});
 if(current.role==='ADMINISTRADOR')actions.push({label:'Archivar',click:async r=>{const code=prompt('Para archivar escribe el código del estudiante: '+r.code);if(code===null)return;const reason=prompt('Motivo obligatorio para archivar el expediente');if(reason===null)return;await confirmAction('La baja bloqueará su acceso, sin borrar pagos ni notas. ¿Continuar?','students/'+r.id+'/archive',{confirm_code:code,reason})}});
 const pendingActions=current.role==='SECRETARÍA'?[{label:'Aprobar',when:r=>r.status==='PENDIENTE DE VALIDACIÓN',click:r=>confirmAction('¿Validar matrícula y habilitar cuenta estudiantil?','enrollments/'+r.enrollment_id+'/validate')},{label:'Observar',when:r=>r.status==='PENDIENTE DE VALIDACIÓN',click:r=>{const reason=prompt('Motivo de la observación');if(reason?.trim())confirmAction('¿Enviar observación a Auxiliar?','enrollments/'+r.enrollment_id+'/observe',{reason})}}]:[];
 const draw=()=>{
  const rows=all.filter(r=>[r.code,r.dni,r.first_name,r.last_name,r.cycle].join(' ').toLocaleLowerCase().includes(query.value.toLocaleLowerCase())&&(!room.value||r.site===room.value)&&(!status.value||r.status===status.value));
  summaryCards(cards,[['Matrículas',rows.length],['Validadas',rows.filter(r=>r.status==='VALIDADA').length],['Pendientes',rows.filter(r=>r.status==='PENDIENTE DE VALIDACIÓN').length]]);
  const view=rows.map(r=>{const v={'Estudiante':r.last_name+', '+r.first_name,'DNI':r.dni,'Código':r.code,'Sede':r.site,'Ciclo':r.cycle,'Registrado por':r.created_role,'Estado':r.status==='RECHAZADA'&&r.validation_note?'OBSERVADA':r.status,'Matrícula pagada':money(r.registration_paid_cents),'Saldo matrícula':money(Math.max(0,r.enrollment_fee_cents-r.registration_paid_cents)),'Mensualidades pagadas':money(r.monthly_paid_cents),'Primera mensualidad':money(r.fee_cents),'Beca primer mes':r.discount_percent?r.discount_percent+'%':'Sin beca','Motivo beca':r.discount_reason||'—','Observación':r.validation_note||'—'};Object.defineProperties(v,{id:{value:r.student_id},enrollment_id:{value:r.enrollment_id},status:{value:r.status},code:{value:r.code},first_name:{value:r.first_name},last_name:{value:r.last_name}});return v;});
  holder.replaceChildren(dataPanel('Resultados ('+rows.length+')',view,'Solo Secretaría puede validar matrículas del Auxiliar.',[...pendingActions,...actions.map(a=>({...a,when:r=>r.status==='VALIDADA'&&(!a.when||a.when(r))}))]));
 };query.oninput=draw;room.onchange=draw;status.onchange=draw;draw();
 if(current.role==='ADMINISTRADOR'){
  const archived=await api('students/archived');p.append(dataPanel('Expedientes archivados',archived,'La restauración no reactiva accesos ni matrículas.',[{label:'Restaurar',click:r=>confirmAction('¿Restaurar la ficha de '+r.code+'?','students/'+r.id+'/restore')}]))
 }
}
const shiftOptions=[
 ['MAÑANA','Mañana'],['TARDE','Tarde'],['COMPLETO','Completo (mañana y tarde)']
];
function shiftLabel(value){
 return shiftOptions.find(([code])=>code===String(value).toUpperCase())?.[1]||value;
}
function setSelectOptions(select,prompt,choices){
 select.replaceChildren(new Option(prompt,''),...choices.map(([value,label])=>new Option(label,value)));
}
async function enrollmentsSection(){
 const data=await api('enrollments');const isAux=current.role==='AUXILIAR';
 const actions=[{label:'Constancia',when:r=>r.status==='VALIDADA',click:r=>printRecord('Constancia de matrícula · '+r.student_code,data.find(record=>record.id===r.id))},...(isAux?[{label:'Reenviar',when:r=>r.status==='RECHAZADA',click:r=>confirmAction('¿Enviar de nuevo el expediente a Secretaría?','enrollments/'+r.id+'/resubmit')}]:[]),...(['ADMINISTRADOR','SECRETARÍA'].includes(current.role)?[{label:'Anular',when:r=>r.status!=='ANULADA',click:r=>{const reason=prompt('Motivo de anulación obligatorio');if(reason)confirmAction('¿Anular la matrícula?','enrollments/'+r.id+'/annul',{reason})}}]:[])];
 if(!isAux){
  for(const [key,document,label] of [['copia_DNI','DNI','Recibir copia de DNI'],['foto_física','FOTO','Recibir foto física']]){
   actions.push({label,when:row=>row[key]==='Pendiente'&&row.status!=='ANULADA',
    click:row=>confirmAction(label+' · ¿Confirmas la entrega de '+row.estudiante+'?', 'enrollments/'+row.id+'/documents',{document})});
  }
 }
 const rows=data.map(record=>{
  const row={
   matrícula:record.id,código:record.student_code,estudiante:record.first_name+' '+record.last_name,sede:record.site,
   turno:shiftLabel(record.shift),universidad:record.target_university,área:record.admission_area||record.area,
   carrera:record.professional_career,copia_DNI:record.requirements_dni?'Sí':'Pendiente',
   foto_física:record.requirements_photos?'Sí':'Pendiente',foto_digital:record.digital_photo?'Sí':'—',importe_matrícula:money(record.enrollment_fee_cents),saldo_matrícula:money(record.registration_balance_cents),primer_mes:money(record.fee_cents),estado:record.display_status,observación:record.validation_note
  };
  Object.defineProperties(row,{id:{value:record.id},status:{value:record.status},student_code:{value:record.student_code}});
  return row;
 });
 $('#section').append(dataPanel(isAux?'Mis matrículas y seguimiento':'Matrículas registradas',rows,'Las matrículas del Auxiliar requieren aprobación de Secretaría.',actions));
 const [cycles,rooms,catalog,pricing]=await Promise.all(['cycles','classrooms','enrollments/catalog','public/presentation'].map(endpoint=>api(endpoint)));
 feeSettings=pricing.fees;
 const choices=sitesForUser();
 const groups=[
  ['Ciclo y salón',[
   ['site','Sede',choices],['cycle_id','Ciclo académico',[]],['shift','Turno',[]],['classroom_id','Salón',[]]
  ]],
  ['Objetivo universitario',[
   ['target_university','Universidad',[],false],['admission_area','Área de admisión',[],false],
   ['professional_career','Carrera profesional',[],false],['area','Área de preparación',[],false]
  ]],
  ['Datos del estudiante',[
   ['dni','DNI (8 dígitos)'],['first_name','Nombres'],['last_name','Apellidos'],
   ['phone','Celular (opcional)','tel',false],['address','Dirección (opcional)','text',false],
   ['guardian','Apoderado (opcional)','text',false],['guardian_phone','Celular del apoderado (opcional)','tel',false],
   ['guardian_relationship','Parentesco','text',false],['birth_date','Fecha de nacimiento','date',false],
   ['education_level','Nivel de estudios',[['','Por definir'],['Primaria','Primaria'],['Secundaria','Secundaria'],['Egresado','Egresado']],false],
   ['academic_grade','Grado',[],false],['graduation_school','Colegio de procedencia','text',false],
   ['graduation_year','Año de egreso','number',false]
  ]],
  ['Matrícula y mensualidad',[
   ['registration_soles','Matrícula única (S/)','number',true,undefined,'0.00 si está exonerada'],
   ['monthly_soles','Mensualidad (S/)','number',true,undefined,'Confirmar importe'],
   ['scholarship','Beca del primer mes',[['no','Sin beca'],['yes','Aplicar beca']]],
   ['discount_percent','Descuento (%)','number',false],
   ['discount_reason','Motivo de la beca','text',false]
  ]]
 ];
 if(!isAux)groups.push(['Acceso al portal para estudiantes nuevos',[
  ['username','Usuario (vacío para generar)','text',false],
  ['password_mode','Contraseña inicial',[['AUTO','Generar automáticamente'],['MANUAL','Crear manualmente']]],
  ['password','Contraseña inicial','password',false],
  ['confirm_password','Confirmar contraseña','password',false]
 ]]);
 const enrollment=formSheet('Matricular estudiante','Selecciona la sede, el ciclo, el turno y el salón. Puedes completar el objetivo universitario cuando el estudiante lo haya definido.',
  groups.flatMap(group=>group[1]),data=>{
   const base=Number(data.monthly_soles),discount=Number(data.discount_percent||0);
   if(!Number.isFinite(base)||base<=0||base>1000000||!Number.isInteger(discount)||discount<0||discount>100){
    throw Error('Revisa la mensualidad y el porcentaje de beca.');
   }
   data.enrollment_fee_cents=Math.round(Number(data.registration_soles)*100);
   delete data.registration_soles;
   delete data.scholarship;
   attachPortrait(data);
   data.monthly_cents=Math.round(base*100);
   delete data.monthly_soles;
   return formAPI('enrollments')(data);
  });
 const form=enrollment.querySelector('form');
 form.classList.add('enrollment-form');
 const controls=form.elements;
 const submit=form.querySelector('button');
 const availability=placeholder('');
 availability.setAttribute('role','status');
 submit.textContent='Registrar matrícula';
 if(!isAux){
  controls.username.autocomplete='off';
  controls.password_mode.onchange=()=>{
   const manual=controls.password_mode.value==='MANUAL';
   for(const field of [controls.password,controls.confirm_password]){
    field.disabled=!manual;
    field.required=manual;
    field.autocomplete='new-password';
    field.value='';
    field.closest('label').hidden=!manual;
   }
  };
  controls.password_mode.onchange();
 }
 const academicHint=placeholder('');
 academicHint.setAttribute('role','status');
 for(const [name,fields] of groups){
  const fieldset=document.createElement('fieldset');
  const legend=document.createElement('legend');
  legend.textContent=name;
  const grid=document.createElement('div');
  grid.className='grid-form';
  for(const [key] of fields)grid.append(controls.namedItem(key).closest('label'));
  fieldset.append(legend,grid);
  if(fields.some(([key])=>key==='target_university'))fieldset.append(academicHint);
  form.insertBefore(fieldset,submit);
 }
 const attachPortrait=portraitEditor(form,submit);
 form.insertBefore(availability,submit);
 controls.dni.inputMode='numeric';
 controls.dni.pattern='[0-9]{8}';
 controls.dni.maxLength=8;
 controls.phone.pattern='[0-9]{9}';
 controls.phone.maxLength=9;
 controls.guardian_phone.pattern='[0-9]{9}';
 controls.guardian_phone.maxLength=9;
 controls.birth_date.max=new Date().toLocaleDateString('sv-SE',{timeZone:'America/Lima'});
 controls.graduation_year.min='1900';
 controls.graduation_year.max=controls.birth_date.max.slice(0,4);
 function refreshGrades(){
  const count={Primaria:6,Secundaria:5}[controls.education_level.value]||0;
  setSelectOptions(controls.academic_grade,'Por definir',Array.from({length:count},(_,i)=>[String(i+1),(i+1)+'.º']));
  controls.academic_grade.disabled=!count;
 }
 controls.education_level.onchange=refreshGrades;
 refreshGrades();
 controls.monthly_soles.min='0.01';
 controls.monthly_soles.max='1000000';
 controls.registration_soles.min='0';
 controls.registration_soles.max='1000000';
 controls.discount_percent.min='1';
 controls.discount_percent.max='100';
 const {target_university:universitySelect,admission_area:admissionSelect,professional_career:careerSelect,area:prepSelect}=controls;
 const selectedUniversity=()=>catalog.universities.find(item=>item.code===universitySelect.value);
 const areaOptions=catalog.institutionalAreas.map(area=>[area,area]);
 function refreshCareers(){
  const university=selectedUniversity();
  const admission=university?.areas.find(area=>area.name===admissionSelect.value);
  setSelectOptions(careerSelect,'Por definir',admission?.careers.map(career=>[career,career])||[]);
  careerSelect.disabled=!admission;
  prepSelect.value=admission?.institutionalArea||'';
  academicHint.textContent=admission?'Área de preparación PreU: '+admission.institutionalArea+'.':
   university?'Selecciona el área de admisión para ver las carreras disponibles.':'';
 }
 function refreshAreas(){
  const university=selectedUniversity();
  setSelectOptions(admissionSelect,'Seleccionar área',university?.areas.map(area=>[area.name,area.name])||[]);
  admissionSelect.disabled=!university;
  admissionSelect.required=Boolean(university);
  prepSelect.disabled=Boolean(university);
  prepSelect.closest('label').hidden=Boolean(university);
  refreshCareers();
 }
 setSelectOptions(universitySelect,'Por definir',catalog.universities.map(item=>[item.code,item.name]));
 setSelectOptions(prepSelect,'Por definir',areaOptions);
 universitySelect.addEventListener('change',refreshAreas);
 admissionSelect.addEventListener('change',refreshCareers);
 refreshAreas();

 function compatibleRooms(){
  const cycle=cycles.find(item=>String(item.id)===controls.cycle_id.value);
  return cycle?rooms.filter(room=>Number(room.active)===1&&room.site===cycle.site&&room.modality===cycle.modality):[];
 }
 function refreshRooms(){
  const shift=controls.shift.value;
  const available=compatibleRooms().filter(room=>String(room.shift).toUpperCase()===shift);
  setSelectOptions(controls.classroom_id,'Seleccionar salón',available.map(room=>[String(room.id),room.name]));
  controls.classroom_id.disabled=available.length===0;
  availability.textContent=controls.cycle_id.disabled?'La sede todavía no tiene ciclos activos.':
   !controls.cycle_id.value?'':controls.shift.disabled?'El ciclo no tiene salones activos compatibles.':
   shift==='COMPLETO'?'El turno completo incluye horarios de mañana y tarde en una sola matrícula.':'';
  submit.disabled=controls.classroom_id.disabled;
 }
 function refreshShifts(){
  const available=compatibleRooms();
  const shifts=shiftOptions.filter(([code])=>available.some(room=>String(room.shift).toUpperCase()===code));
  setSelectOptions(controls.shift,'Seleccionar turno',shifts);
  controls.shift.disabled=shifts.length===0;
  if(shifts.length===1)controls.shift.value=shifts[0][0];
  refreshRooms();
 }
 const feeHint=document.createElement('div');
 feeHint.className='fee-hint';feeHint.setAttribute('aria-live','polite');
 controls.registration_soles.closest('fieldset').querySelector('legend').after(feeHint);
 function suggestFees(){
  const cycle=cycles.find(c=>String(c.id)===controls.cycle_id.value);
  const prices=cycle?tuition(cycle.site,cycle.modality):[null,null,null];
  controls.registration_soles.value=prices[0]?.toFixed(2)??'';
  controls.monthly_soles.value=prices[1]?.toFixed(2)??'';
  feeHint.hidden=!cycle;feeHint.replaceChildren();
  if(cycle){
   const box=lineText('div','');box.className='price-strip';
   priceStrip(box,cycle.site,cycle.modality);
   feeHint.append(lineText('strong',cycle.modality+' · Tarifas referenciales'),box,btn('Usar referencias',suggestFees,'micro-btn'));
  }
  updateFees();
 }
 controls.cycle_id.addEventListener('change',suggestFees);
 function refreshCycles(){
  const available=cycles.filter(item=>item.site===controls.site.value&&item.status==='ACTIVO');
  setSelectOptions(controls.cycle_id,'Seleccionar ciclo',available.map(cycle=>[String(cycle.id),cycle.name+' · '+cycle.modality]));
  controls.cycle_id.disabled=available.length===0;
  if(available.length===1)controls.cycle_id.value=String(available[0].id);
  refreshShifts();suggestFees();
 }
 controls.site.addEventListener('change',refreshCycles);
 controls.cycle_id.addEventListener('change',refreshShifts);
 controls.shift.addEventListener('change',refreshRooms);
 const summary=document.createElement('output');
 summary.className='fee-summary';
 form.insertBefore(summary,submit);
 function updateFees(){
  const enabled=controls.scholarship.value==='yes';
  for(const field of [controls.discount_percent,controls.discount_reason]){
   field.disabled=!enabled;
   field.required=enabled;
   field.closest('label').hidden=!enabled;
  }
  const fee=Math.round(Number(controls.registration_soles.value)*100);
  const monthly=Math.round(Number(controls.monthly_soles.value)*100);
  const percent=enabled?Number(controls.discount_percent.value):0;
  const first=Math.round(monthly*(100-percent)/100);
  summary.textContent=(!controls.monthly_soles.value||!controls.registration_soles.value)?'Completa la matrícula y la mensualidad.':[controls.registration_soles,controls.monthly_soles,controls.discount_percent].every(field=>field.validity.valid)?
   'Matrícula '+money(fee)+' · Primer mes '+money(first)+' · Total inicial '+money(fee+first)+' · Desde el segundo mes '+money(monthly):
   'Completa los importes para calcular el total inicial.';
 }
 form.addEventListener('input',updateFees);
 controls.scholarship.addEventListener('change',updateFees);
 updateFees();
 refreshCycles();
 $('#section').append(enrollment);
}
async function schedulesSection(){
 const area=$('#section');
 const section=active;
 const manage=['ADMINISTRADOR','SECRETARÍA'].includes(current.role);
 if(section!=='Asignar cursos'){
  const confirmed=await confirmedSchedule();
  if(active!==section)return;
  if(manage)area.append(levelTemplatePreview());
  if(current.role==='ADMINISTRADOR')area.append(weekSettings());
  const history=document.createElement('div');
  history.id='weekly-history';
  history.append(confirmed);
  if(manage){
   const bar=document.createElement('div');bar.className='schedule-bridge';
   bar.append(btn('Asignar cursos',()=>{
    const key=confirmed.querySelector('.schedule-tools select')?.value;
    if(/^\d+-\d+$/.test(key))scheduleSelection=key.split('-');
    showMenu('Asignar cursos');
   },'primary'));
   area.append(bar);
  }
  area.append(history);
  return;
 }
 if(manage){
  const [cycles,rooms,teachers,settings]=await Promise.all(['cycles','classrooms','teachers','public/presentation'].map(path=>api(path)));
  if(active!==section)return;
  weekPlans=settings.templates;
  const bar=document.createElement('div');bar.className='schedule-bridge';
  bar.append(btn('Ver horarios',()=>showMenu('Horarios')));
  area.append(bar,weeklyEditor(cycles,rooms,teachers));
  if(cycles.length&&rooms.length&&teachers.length){
   const special=document.createElement('details');
   special.className='special-hours';
   special.innerHTML='<summary>Clase especial</summary>';
   area.append(special);
   special.append(formSheet('Bloque adicional','',[['cycle_id','Ciclo',cycles.map(x=>[String(x.id),x.name+' · '+x.modality+' · '+x.site])],['classroom_id','Salón',rooms.map(x=>[String(x.id),x.name+' · '+x.site+' · '+shiftLabel(x.shift)])],['teacher_id','Docente',teachers.map(x=>[String(x.id),x.name])],['course','Curso'],['weekday','Día',[[0,'Lunes'],[1,'Martes'],[2,'Miércoles'],[3,'Jueves'],[4,'Viernes'],[5,'Sábado'],[6,'Domingo']]],['start_time','Hora inicial','time'],['end_time','Hora final','time'],['blocks','Cantidad de bloques','number',true,1]],formAPI('schedules')));
  }
  else area.append(panel('Requisitos',placeholder('Necesitas ciclos, salones y docentes registrados para asignar horarios.')));
 }
}
async function materialsSection(){
 const area=$('#section');
 const rows=await api('materials');
 const actions=[{label:'Descargar',click:r=>window.open('/api/materials/'+r.id+'/download','_blank','noopener')}];
 const role=current.role;
 const isReviewer=['ADMINISTRADOR','SECRETARÍA'].includes(role);
 if(isReviewer){
  actions.push(
   {label:'Aprobar',when:r=>r.review_status==='PENDIENTE',
    click:r=>confirmAction('¿Publicar este material en la biblioteca?','materials/'+r.id+'/review',{decision:'APROBADO'})},
   {label:'Rechazar',when:r=>r.review_status==='PENDIENTE',click:r=>{
    const reason=window.prompt('Indica el motivo del rechazo.');
    if(reason?.trim())return confirmAction('¿Rechazar este material?','materials/'+r.id+'/review',{decision:'RECHAZADO',reason});
   }}
  );
 }
 const labels=rows.map(row=>{
  const item={
   título:row.title, curso:row.course, ciclo:row.cycle, sede:row.site,
   área:row.area, archivo:row.filename, estado:row.review_status, observación:row.review_note
  };
  Object.defineProperties(item,{
   id:{value:row.id},review_status:{value:row.review_status}
  });
  return item;
 });
 if(role!=='DOCENTE'){
  area.append(dataPanel('Biblioteca institucional',labels,'',actions));
  return;
 }

 const cycles=(await api('cycles')).filter(c=>['PREUNIVERSITARIO','COAR'].includes(c.modality.toUpperCase()));
 const form=document.createElement('form');
 form.className='grid-form';
 form.innerHTML='<label>Título<input name="title" required maxlength="140"></label>'+
  '<label>Curso<input name="course" required maxlength="100"></label>'+
  '<label>Tema<input name="topic" maxlength="150"></label>'+
  '<label>Tipo de recurso<select name="kind"><option>GUIA</option><option>BOLETIN</option><option>COMPENDIO</option><option>SEMINARIO</option><option>BANCO DE PREGUNTAS</option></select></label>'+
  '<label>Ciclo<select name="cycle_id" required></select></label>'+
  '<label>Área<select name="area"><option value="">Seleccionar área</option><option>Ingenierías</option><option>Biomédicas</option><option>Sociales</option></select></label>'+
  '<label>Versión publicada que se reemplazará<select name="replaces_id"><option value="">Material nuevo</option></select></label>'+
  '<label>PDF de hasta 100 MB<input name="file" type="file" accept=".pdf,application/pdf" required></label>'+
  '<button class="primary">Enviar a revisión</button>';
 const cycleSelect=form.elements.namedItem('cycle_id');
 const replacement=form.elements.namedItem('replaces_id');
 const areaSelect=form.elements.namedItem('area');
 for(const cycle of cycles)cycleSelect.append(new Option(cycle.name+' · '+cycle.modality+' · '+cycle.site,cycle.id));

 function updateOptions(){
  const cycle=cycles.find(c=>String(c.id)===cycleSelect.value);
  const coar=cycle?.modality.toUpperCase()==='COAR';
  areaSelect.disabled=!cycle||coar;
  areaSelect.required=Boolean(cycle&&!coar);
  replacement.replaceChildren(new Option('Material nuevo',''));
  for(const row of rows.filter(r=>String(r.cycle_id)===cycleSelect.value && r.review_status==='APROBADO')){
   replacement.append(new Option(row.title,row.id));
  }
 }
 cycleSelect.addEventListener('change',updateOptions);
 replacement.addEventListener('change',()=>{
  const row=rows.find(r=>String(r.id)===replacement.value);
  if(!row)return;
  for(const key of ['title','course','topic','kind','area'])form.elements.namedItem(key).value=row[key]??'';
 });
 updateOptions();
 const submit=form.querySelector('button');
 submit.disabled=!cycles.length;
 form.onsubmit=async event=>{
  event.preventDefault();
  const data=new FormData(form);
  if(!data.get('replaces_id'))data.delete('replaces_id');
  submit.disabled=true;
  try{
   await api('materials',{method:'POST',body:data});
   msg('Material enviado a revisión.');
   await renderSection(active);
  }catch(error){msg(error.message,true)}
  finally{submit.disabled=false}
 };
 area.append(dataPanel('Mis materiales',labels,'',actions));
 area.append(panel('Subir material didáctico',form,cycles.length?'':'Necesitas un ciclo de Preuniversitario o COAR asignado.'));
}

async function portalNotices(){
 const entries=await api('notices');
 const list=document.createElement('div');
 if(!entries.length)list.append(placeholder('No tienes avisos.'));
 for(const entry of entries){
  const item=document.createElement('article');
  const title=document.createElement('h3');
  title.textContent=entry.title;
  const body=document.createElement('p');
  body.textContent=entry.body;
  const time=document.createElement('small');
  time.textContent=(entry.at||'').slice(0,10)+(Number(entry.read)?' · Leído':' · Sin leer');
  item.append(title,body,time);
  if(!Number(entry.read)){
   const mark=btn('Marcar como leído',async()=>{
    mark.disabled=true;
    try{
     await api('notices/'+entry.id+'/read',{method:'POST'});
     time.textContent=(entry.at||'').slice(0,10)+' · Leído';
     mark.remove();
    }catch(error){mark.disabled=false;msg(error.message,true)}
   });
   item.append(' ',mark);
  }
  list.append(item);
 }
 return panel('Mis avisos',list);
}

function operationsReport(){
 const form=document.createElement('form');
 form.className='grid-form';
 form.innerHTML='<label>Desde<input name="from" type="date" required></label>'+
  '<label>Hasta<input name="to" type="date" required></label>'+
  '<label>Sede<select name="site"></select></label><button class="primary">Consultar reporte</button>';
 const options=form.elements.namedItem('site');
 if(current.role==='ADMINISTRADOR')options.append(new Option('Todas las sedes',''));
 for(const [value,label] of sitesForUser())options.append(new Option(label,value));
 const today=new Date().toLocaleDateString('sv-SE',{timeZone:'America/Lima'});
 form.elements.namedItem('to').value=today;
 form.elements.namedItem('from').value=today.slice(0,8)+'01';
 const output=document.createElement('div');
 const submit=form.querySelector('button');
 form.onsubmit=async event=>{
  event.preventDefault();
  const query=new URLSearchParams(new FormData(form)).toString();
  submit.disabled=true;
  try{
   const rows=await api('reports/operations?'+query);
   const download=document.createElement('a');
   download.href='/api/reports/operations.csv?'+query;
   download.textContent='Descargar reporte en CSV';
   output.replaceChildren(table(rows),download);
  }catch(error){output.replaceChildren(placeholder(error.message))}
  finally{submit.disabled=false}
 };
 const report=panel('Reporte de operaciones por sede',form,
  'Incluye matrículas vigentes validadas, ingresos registrados, cierres, entradas, faltas vigentes y simulacros publicados en el período.');
 report.append(output);
 return report;
}

async function exercisesSection(){
 const area=$('#section');area.append(await listPanel('Mis ejercicios propuestos','exercises/my','Banco docente independiente de los exámenes oficiales.'));
 const fields=[['modality','Modalidad',[["Preuniversitario","Preuniversitario"],["Secundaria","Secundaria"],["Primaria","Primaria"],["COAR","COAR"],["Dirimencia","Dirimencia"]]],['area','Área académica'],['course','Curso'],['statement','Enunciado','textarea'],['A','Alternativa A'],['B','Alternativa B'],['C','Alternativa C'],['D','Alternativa D'],['E','Alternativa E'],['answer','Clave correcta',[["A","A"],["B","B"],["C","C"],["D","D"],["E","E"]]],['explanation','Resolución paso a paso','textarea']];
 area.append(formSheet('Proponer ejercicio','Esta aportación no se publica como examen oficial.',fields,formAPI('exercises')));
}
async function resultsSection(){
 const area=$('#section');const myResults=await api('exams/my-results');area.append(dataPanel('Mis simulacros publicados',myResults,'Solo se muestran las notas oficiales publicadas. La ausencia se señala como Ausente.',[{label:'Reporte',click:r=>printRecord('Reporte académico · '+r.title,r)}]));
 const cycles=await api('cycles');const goals=await api('goals/my');area.append(dataPanel('Mis metas académicas',goals));
 if(cycles.length)area.append(formSheet('Actualizar mi meta personal','El objetivo es personal; no modifica calificaciones oficiales.',[['cycle_id','Ciclo académico',cycles.map(x=>[String(x.id),x.name+' · '+x.modality])],['goal_score','Puntaje objetivo','number',true,2500]],formAPI('goals/my')));
 const exams=await api('exams');if(exams.length){const sel=document.createElement('select');sel.className='filter';sel.append(new Option('Seleccionar simulacro',''));for(const x of exams)sel.append(new Option(x.title+' · '+x.exam_date,x.id));const output=document.createElement('div');const load=btn('Ver mi puesto y detalles',async()=>{if(!sel.value)return;try{const rows=await api('exams/'+sel.value+'/ranking');output.replaceChildren(dataPanel('Mi resultado y puesto',rows));const qs=await api('exams/'+sel.value+'/questions');output.append(dataPanel('Revisión de preguntas',qs,'Compara tus respuestas con la clave y revisa las resoluciones disponibles.'))}catch(e){msg(e.message,true)}});area.append(panel('Revisar simulacro publicado',(()=>{const d=document.createElement('div');d.className='actions';d.append(sel,load);return d})()));area.append(output)}
}
function importExamAnswers(id, refresh) {
 const form=document.createElement('form');
 form.className='grid-form';
 const label=document.createElement('label');
 label.textContent='Archivo CSV UTF-8';
 const input=document.createElement('input');
 input.type='file';
 input.accept='.csv,text/csv';
 input.name='file';
 input.required=true;
 label.append(input);
 const submit=document.createElement('button');
 submit.className='primary';
 submit.textContent='Importar respuestas';
 const template=document.createElement('a');
 template.href='/api/exams/'+id+'/answers-template.csv';
 template.textContent='Descargar plantilla con estudiantes pendientes';
 form.append(label,submit,template);
 form.onsubmit=async event=>{
  event.preventDefault();
  submit.disabled=true;
  try{
   const result=await api('exams/'+id+'/answers-import',{method:'POST',body:new FormData(form)});
   msg('Se registraron '+result.graded+' calificaciones y '+result.absent+' ausencias.');
   await refresh();
  }catch(error){msg(error.message,true)}
  finally{submit.disabled=false}
 };
 return panel('Importar respuestas del simulacro',form,
  'Usa PRESENTE con A–E o un guion por respuesta en blanco. Usa AUSENTE con las respuestas vacías. Conserva solo las filas que deseas importar.');
}

function examCourseReport(id){
 const content=document.createElement('div');
 const button=btn('Ver reporte por curso',async()=>{
  button.disabled=true;
  try{
   const report=await api('exams/'+id+'/course-report');
   const summary='Estudiantes incluidos: '+report.graded+
    (report.without_detail?' · Resultados sin detalle: '+report.without_detail:'');
   content.replaceChildren(placeholder(summary),table(report.courses));
  }catch(error){content.replaceChildren(placeholder(error.message))}
  finally{button.disabled=false}
 });
 const section=panel('Rendimiento por curso',button);
 section.append(content);
 return section;
}

async function examsSection(){
 const area=$('#section'),cycles=await api('cycles'),rooms=await api('classrooms'),exams=await api('exams');
 area.append(dataPanel('Simulacros registrados',exams,'Estado Borrador: editable. Estado Publicado: visible para los estudiantes participantes.'));
 if(cycles.length&&rooms.length)area.append(formSheet('Crear simulacro','Preuniversitario utiliza factores oficiales UNA Puno 2026. Máximos: 60 preguntas Preuniversitario/Dirimencia y 30 las demás modalidades.',[['title','Nombre del simulacro'],['cycle_id','Ciclo',cycles.map(x=>[String(x.id),x.name+' · '+x.modality+' · '+x.site])],['classroom_id','Salón',rooms.map(x=>[String(x.id),x.name+' · '+x.site])],['area','Área académica',[["Ingenierías","Ingenierías"],["Biomédicas","Biomédicas"],["Sociales","Sociales"]]],['exam_type','Tipo de prueba',[["S","S"],["Q","Q"],["R","R"],["T","T"]]],['exam_date','Fecha','date'],['question_count','Número de preguntas','number',true,60]],formAPI('exams')));
 if(!exams.length)return;
 const pick=document.createElement('select');pick.className='filter';for(const ex of exams)pick.append(new Option(ex.title+' · #'+ex.id+' · '+ex.status,ex.id));const holder=document.createElement('div');const top=document.createElement('div');top.className='actions';top.append(pick,btn('Actualizar simulacro',()=>loadExam()));area.append(panel('Editor y control de publicación',top,'Registra preguntas y respuestas de estudiantes. No se publican resultados incompletos.'));area.append(holder);
 let loadSequence = 0;
 pick.addEventListener('change', loadExam);
 async function loadExam(){
  const sequence = ++loadSequence;
  const id = pick.value;
  holder.replaceChildren(placeholder('Cargando simulacro…'));
  try{
  const [questions, validation, ranking, participants] = await Promise.all(
   ['questions','validation','ranking','participants'].map(section => api('exams/'+id+'/'+section))
  );
  if (sequence !== loadSequence) return;
  holder.replaceChildren();const val=panel('Validación para publicación',table([validation]),'Todos los alumnos elegibles deben tener una calificación real o ausencia registrada.');holder.append(val);
  const drafted=exams.find(x=>String(x.id)===String(id))?.status==='BORRADOR';
  if(drafted){const pub=btn('Publicar resultados',()=>confirmAction('¿Publicar resultados oficiales? Ya no se podrán editar directamente.','exams/'+id+'/publish'),'primary');pub.disabled=!validation.publishable;val.append(pub)}
  if (drafted) {
   holder.append(dataPanel('Participantes del ciclo y salón', participants));
   if(participants.some(student=>student.estado==='PENDIENTE')) holder.append(importExamAnswers(id,loadExam));
  }
  holder.append(dataPanel('Preguntas del simulacro',questions,'Distribución y factores según modalidad. Solo se muestran claves después de publicación a los estudiantes.'));
  if(drafted){const nums=questions.map(q=>[String(q.number),q.number+' · '+q.course]);holder.append(formSheet('Registrar o corregir pregunta','Las preguntas se guardan antes de calificar. Los factores oficiales no pueden modificarse.',[['number','Pregunta',nums],['topic','Tema','text',false],['statement','Enunciado','textarea'],['A','Alternativa A'],['B','Alternativa B'],['C','Alternativa C'],['D','Alternativa D'],['E','Alternativa E'],['answer','Respuesta correcta',[["A","A"],["B","B"],["C","C"],["D","D"],["E","E"]]],['explanation','Resolución','textarea',false]],async d=>{const n=d.number;delete d.number;return api('exams/'+id+'/questions/'+n,{method:'PUT',body:JSON.stringify(d)})}));
   if(participants.length){const form=document.createElement('form');form.className='grid-form';form.innerHTML='<label>Estudiante<select name="student_id" required></select></label><label>Respuestas en orden (A,B,-,C...)<textarea name="answers" rows="3" placeholder="Una respuesta por pregunta, separada por comas. Usa - para blanco."></textarea></label><label class="checklabel"><input type="checkbox" name="absent"> Estudiante ausente</label><button class="primary">Registrar calificación</button>';
    const studentSelect = form.elements.namedItem('student_id');
    studentSelect.append(new Option('Seleccionar estudiante', ''));
    for (const student of participants) {
     const label = student.last_name + ', ' + student.first_name + ' · ' + student.code + ' · ' + student.estado;
     studentSelect.append(new Option(label, student.student_id));
    }
    form.onsubmit=async ev=>{ev.preventDefault();const d=Object.fromEntries(new FormData(form));const absent=form.elements.namedItem('absent').checked;const responses=d.answers.split(/[,;\n]/).map(x=>x.trim());try{await api('exams/'+id+'/grade',{method:'POST',body:JSON.stringify({student_id:d.student_id,absent,answers:absent?[]:responses})});msg('Calificación registrada');await loadExam()}catch(e){msg(e.message,true)}};
    holder.append(panel('Calificar evaluación en papel',form,'Selecciona a un estudiante del salón y registra sus respuestas o su ausencia.'));
   }
  }
  if(current.role==='ADMINISTRADOR')holder.append(formSheet('Anular pregunta (Administrador)','Requiere motivo y recalcula las calificaciones detalladas.',[['number','Número de pregunta','number'],['reason','Motivo obligatorio']],d=>{const num=d.number;delete d.number;return api('exams/'+id+'/questions/'+num+'/annul',{method:'POST',body:JSON.stringify(d)})}));
  const results = dataPanel('Ranking y resultados',ranking,'Orden por puntaje, aciertos y apellidos.');
  if (!drafted && ranking.length) {
   const download = document.createElement('a');
   download.href = '/api/exams/' + id + '/ranking.csv';
   download.download = 'ranking-simulacro-' + id + '.csv';
   download.textContent = 'Descargar ranking en CSV';
   results.append(download);
  }
  holder.append(results,examCourseReport(id));
 }catch(e){
  if (sequence === loadSequence) holder.replaceChildren(placeholder(e.message));
 }}
 await loadExam();
}
async function cardSection(){
 const area=$('#section');try{
  let card;
  if(current.role==='ESTUDIANTE'){
   const students=await api('students');if(!students.length)throw Error('No hay expediente estudiantil activo.');card=await api('cards/students/'+students[0].id);
  }else card=await api('cards/my');
  const node=document.createElement('div');node.className='id-card';const inner=document.createElement('div');inner.className='id-card-inner';
  const pic=document.createElement('img');pic.src=card.qr_url;pic.alt='Código QR institucional';pic.className='credential-qr';
  const info=document.createElement('div');info.innerHTML='<div class="kicker">IDENTIFICACIÓN DIGITAL · PREU</div><h2></h2><p></p><small></small>';
  info.querySelector('h2').textContent=card.name||current.username;info.querySelector('p').textContent=[card.code,card.role,card.site].filter(Boolean).join(' · ');info.querySelector('small').textContent=card.purpose||'Credencial institucional con QR firmado';
  if(current.role==='ESTUDIANTE'){
   const portrait=document.createElement('img');
   portrait.className='student-portrait';
   portrait.alt='Foto del estudiante';
   portrait.onerror=()=>portrait.remove();
   portrait.src='/api/students/'+current.student_id+'/photo';
   info.prepend(portrait);
  }
  inner.append(pic,info);node.append(inner);area.append(panel('Mi carné digital',node,'La vigencia depende de las reglas del servidor; el QR de personal no marca asistencia.'));
  if(current.role==='ESTUDIANTE'){area.append(await listPanel('Mi historial de asistencias','attendance'));area.append(await listPanel('Mis faltas','attendance/absences'));}
 }catch(e){area.append(panel('Carné no disponible',placeholder(e.message)))}
}
async function payrollSection(){const area=$('#section'),rows=await api('payroll/my');const enhanced=rows.map(x=>({...x,pago_estimado_semanal:money(x.pago_estimado_semanal_cents),pago_estimado_quincenal:money(x.pago_estimado_semanal_cents*2)}));area.append(dataPanel('Proyección de honorarios',enhanced,'Cálculo orientativo por bloques asignados. «Pagado» requiere comprobante financiero real; no se asigna automáticamente.'))}
async function cashSection(area){
 const [payments, billing, closures] = await Promise.all(['payments','balances','cash/closures'].map(path => api(path)));
 const actions = [
  {label:'Comprobante', when:r=>!Number(r.voided), click:r=>printRecord('Comprobante de pago · '+r.reference,r)},
  {label:'Anular pago', when:r=>!Number(r.voided)&&/^(MATRICULA|MENSUALIDAD_MES_[0-9]+)$/.test(r.kind),
   click:r=>{
    const reason = window.prompt('Indica el motivo de anulación del pago '+r.reference);
    if(reason?.trim()) return confirmAction('¿Anular este pago y actualizar el saldo?', 'payments/'+r.id+'/void', {reason});
   }}
 ];
 const paymentPanel=formSheet('Registrar pago','Registra cada concepto con su propia referencia.',[
  ['enrollment_id','ID matrícula','number'],
  ['kind','Concepto',[['MENSUALIDAD','Mensualidad'],['MATRICULA','Matrícula']]],
  ['month_number','Mes (1 a 60)','number',true,1],
  ['amount_soles','Importe (S/)','number'],['reference','Referencia del comprobante']
 ],data=>{
  data.amount_cents=Math.round(Number(data.amount_soles)*100);
  delete data.amount_soles;
  return formAPI('payments/record')(data);
 });
 const paymentFields=paymentPanel.querySelector('form').elements;
 paymentFields.amount_soles.min='0.01';
 paymentFields.month_number.min='1';
 paymentFields.month_number.max='60';
 paymentFields.kind.onchange=()=>{
  const registration=paymentFields.kind.value==='MATRICULA';
  paymentFields.month_number.disabled=registration;
  paymentFields.month_number.closest('label').hidden=registration;
 };

 const closurePanel = dataPanel('Cierres diarios de caja', closures, '', [
  {label:'Imprimir cierre',click:r=>printRecord('Cierre de caja · '+r.site+' · '+r.day,r)}
 ]);
 const today = new Date().toLocaleDateString('sv-SE',{timeZone:'America/Lima'});
 if(current.role==='SECRETARÍA' && !closures.some(row=>row.day===today)){
  closurePanel.append(btn('Cerrar caja de hoy', ()=>
   confirmAction('¿Cerrar la caja de '+current.site+' por hoy?', 'cash/close', {confirm:true}), 'primary'));
 }
 const log=current.role==='ADMINISTRADOR'?await attendanceLog():null;
 if(active==='Control acceso y mora'){const records=await api('student-enrollment-desk');accessOverview(area,records);financeDesk(area,billing,payments,actions,closurePanel,paymentPanel,log,today);}
}

async function attendanceControlSection(configurable=false){
 const area=$('#section');
 const [absences,suspensions]=await Promise.all([api('attendance/absences'),api('attendance/suspensions')]);
 const actions=[{label:'Solicitar rectificación', when:r=>r.revision==='SIN SOLICITUD', click:r=>{
  const reason=window.prompt('Describe el motivo de rectificación.');
  if(reason?.trim()) return confirmAction('¿Registrar la solicitud?', 'attendance/absences/'+r.id+'/review-request', {reason});
 }}];
 if(current.role==='SECRETARÍA'){
  actions.push(
   {label:'Aprobar',when:r=>r.revision==='PENDIENTE',click:r=>confirmAction('¿Rectificar esta falta?','attendance/absences/'+r.id+'/review',{decision:'RECTIFICADA'})},
   {label:'Rechazar',when:r=>r.revision==='PENDIENTE',click:r=>confirmAction('¿Rechazar esta solicitud?','attendance/absences/'+r.id+'/review',{decision:'RECHAZADA'})}
  );
 }
 area.append(dataPanel('Faltas y rectificaciones',absences,'',actions));
 area.append(dataPanel('Días de clases suspendidas',suspensions));
 if(current.role==='SECRETARÍA'){
  area.append(formSheet('Registrar suspensión de clases','La suspensión aplica a toda la sede durante la fecha indicada.',
   [['day','Fecha','date'],['reason','Motivo','textarea']],formAPI('attendance/suspensions')));
 }
 if(current.role==='AUXILIAR'||current.role==='SECRETARÍA'){
  const today=new Date().toLocaleDateString('sv-SE',{timeZone:'America/Lima'});
  const form=document.createElement('form');form.className='grid-form';
  form.innerHTML='<label>Fecha de asistencia<input name="day" type="date" required></label><label class="checklabel"><input name="confirm" type="checkbox" required> Confirmo que la jornada terminó y que se revisaron las marcaciones</label><button class="primary">Cerrar asistencia del día</button>';
  form.elements.namedItem('day').value=today;
  form.onsubmit=async e=>{e.preventDefault();if(!confirm('Esta operación registra faltas para alumnos con horario programado y sin entrada. ¿Continuar?'))return;try{const data={day:form.elements.namedItem('day').value,confirm:form.elements.namedItem('confirm').checked};const result=await api('attendance/close',{method:'POST',body:JSON.stringify(data)});msg('Día cerrado. Faltas registradas: '+result.absences_created);await renderSection(active)}catch(x){msg(x.message,true)}};
  area.append(panel('Cierre diario de asistencia',form,'Revisa la fecha antes de confirmar. El cierre no admite nuevas marcaciones del mismo día.'));
  try{
   const values=await api('attendance/tolerances');area.append(dataPanel('Reglas de puntualidad', [values]));
   if(configurable&&current.role==='SECRETARÍA')area.append(formSheet('Configurar tolerancias por sede','La hora base se usa cuando el salón carece de horario para ese día.',[['site','Sede',sitesForUser()],['base_time','Hora base','time',true,values.base_time||'08:00'],['on_time_minutes','Minutos de puntualidad','number',true,values.on_time_minutes??10],['late_minutes','Minutos de tardanza','number',true,values.late_minutes??30]],formAPI('attendance/tolerances','PUT')));
  }catch(x){msg(x.message,true)}
 }
}
function officePhotoForm(site){
 const form=document.createElement('form');
 form.className='grid-form';
 const label=document.createElement('label');
 label.textContent='Foto de la oficina · JPG o PNG';
 const upload=document.createElement('input');
 upload.type='file';
 upload.name='file';
 upload.accept='image/jpeg,image/png';
 upload.required=true;
 label.append(upload);
 const submit=document.createElement('button');
 submit.className='primary';
 submit.textContent='Publicar foto';
 form.append(label,submit);
 form.onsubmit=async event=>{
  event.preventDefault();
  submit.disabled=true;
  try{
   await api('sites/'+site.code+'/photo',{method:'POST',body:new FormData(form)});
   msg('Foto publicada para '+site.name+'.');
   await renderSection(active);
  }catch(error){msg(error.message,true)}
  finally{submit.disabled=false}
 };
 return panel('Foto de oficina · '+site.name,form,'Publica una foto real del local. Tamaño máximo: 8 MB.');
}

async function siteSettings(area){
 if(current.role==='ADMINISTRADOR')area.append(await priceEditor(),await coverEditor(),await promoEditor());
 const sites=await api('sites');
 area.append(dataPanel('Datos publicados por sede',sites));
 for(const site of sites){
  const form=formSheet(site.name,'Estos datos se muestran en la portada pública.',
   [['address','Dirección','text',false,site.address??''],['whatsapp','WhatsApp','tel',false,site.whatsapp??'']],
   formAPI('sites/'+site.code+'/contact','PUT'));
  area.append(form,officePhotoForm(site));
 }
}

async function auditSection(area){
 const form=document.createElement('form');
 form.className='grid-form';
 form.innerHTML='<label>Sede<select name="site"></select></label>'+
  '<label>Acción exacta<input name="action" maxlength="70" placeholder="Ej. REGISTRO_PAGO"></label>'+
  '<button class="primary">Consultar</button>';
 const sites=form.elements.namedItem('site');
 if(current.role==='ADMINISTRADOR')sites.append(new Option('Todas las sedes',''));
 for(const [value,label] of sitesForUser())sites.append(new Option(label,value));
 const output=document.createElement('div');
 const submit=form.querySelector('button');
 async function renderLog(){
  submit.disabled=true;
  try{
   const params=new URLSearchParams(new FormData(form));
   params.set('action',params.get('action').trim().toUpperCase());
   const rows=await api('audit?'+params.toString());
   output.replaceChildren(table(rows.map(row=>({
    fecha:String(row.at??'').slice(0,19).replace('T',' '), usuario:row.actor_name,id_usuario:row.actor_id,
    rol:row.role,sede:row.site||'General',acción:row.action,registro:row.target,
    detalle:row.details==='{}'?'':row.details
   }))));
  }catch(error){output.replaceChildren(placeholder(error.message))}
  finally{submit.disabled=false}
 }
 form.onsubmit=event=>{event.preventDefault();renderLog()};
 const section=panel('Bitácora de operaciones',form,'Últimos 150 registros que coinciden con los filtros. Hora de Perú.');
 section.append(output);area.append(section);
 await renderLog();
}

function formatAcademicDate(value){
 return /^\d{4}-\d{2}-\d{2}$/.test(value??'')?value.split('-').reverse().join('/'):value??'';
}

async function renderSection(name){
 const area=$('#section');area.replaceChildren();if(!current)return;
 try{
 if(name==='Centro de mando')return commandCenter(area);
 if(name==='Inicio y vigencia'){
  const data=await api('dashboard');const cards=document.createElement('div');cards.className='cards';
  for(const [i,[k,v]] of Object.entries(data).filter(([key,value])=>typeof value==='number').entries()){
   const el=document.createElement('div');el.className='metric';const glyph=document.createElement('span');glyph.className='metric-icon';glyph.textContent=['♢','▦','◉','◈','▤','◎'][i%6];
   const label=document.createElement('small');label.textContent=etiquetaInstitucional(k).toUpperCase();const big=document.createElement('strong');big.textContent=v.toLocaleString('es-PE');el.append(glyph,label,big);cards.append(el)
  }area.append(cards);
  const welcome=document.createElement('div');welcome.className='welcome-card';welcome.innerHTML='<small>ACADEMIA PREUNIVERSITARIA PREU</small><h2></h2><p>Especialistas en tu Ingreso · Sedes Puno y Juliaca</p>';
  welcome.querySelector('h2').textContent='Bienvenido, '+current.username;
  area.prepend(welcome);
  if(name==='Inicio y vigencia'){
   area.append(await portalNotices());
   const payments=await api('payments');
   const history=payments.map(row=>({
    fecha:row.at?.slice(0,10), referencia:row.reference, concepto:row.kind,
    importe_cents:row.amount_cents, estado:Number(row.voided)?'ANULADO':'REGISTRADO'
   }));
   area.append(dataPanel('Mis pagos',history));
  }
  area.append(panel('Accesos principales',btn('Mis resultados',()=>showMenu('Mis simulacros y meta'))));return;
 }
 if(name==='Estudiantes y validación')return await studentsSection();
 if(name==='Nueva matrícula'||name==='Matrícula y seguimiento')return await enrollmentsSection();
 if(name==='Salones y vacantes'){area.append(await listPanel('Salones y capacidad','classrooms'));area.append(formSheet('Crear salón','El turno completo permite programar bloques de mañana y tarde para el mismo salón.',[['site','Sede',sitesForUser()],['name','Nombre'],['capacity','Capacidad máxima','number',true,30],['shift','Turno',shiftOptions],['modality','Modalidad',[["Preuniversitario","Preuniversitario"],["Dirimencia","Dirimencia"],["Secundaria","Secundaria"],["Primaria","Primaria"],["COAR","COAR"]]]],formAPI('classrooms')));return}
 if(name==='Ciclos académicos'){
  const cycles=await api('cycles');
  area.append(cycleForm(),dataPanel('Ciclos registrados',groupCycles(cycles)));
  return;
 }
 if(name==='Configuración de sedes'){await siteSettings(area);return}
 if(['Matriculados','Exportar Excel'].includes(name))return rosterView(area,name);
 if(name==='Usuarios y accesos'){await accountSection(area);return}
 if(name==='Control acceso y mora'){return await cashSection(area)}
 if(name==='Escanear QR / Asistencia'){area.append(makeScanner());area.append(await attendanceLog());await attendanceControlSection(true);return}
 if(name==='Asistencia y alertas'){area.append(await attendanceLog());await attendanceControlSection();return}
 if(['Horarios','Asignar cursos','Horarios por salón','Mi horario semanal'].includes(name))return await schedulesSection();
 if(name==='Plana docente'){area.append(await listPanel('Plana docente','teachers'));area.append(formSheet('Registrar docente','La cuenta se crea con contraseña inicial.',[['site','Sede',sitesForUser()],['name','Nombre completo'],['dni','DNI'],['phone','Celular','text',false],['level','Nivel','text',false],['area','Área','text',false],['courses','Cursos','text',false],['rate_soles','Pago por hora (S/)','number',true,25]],data=>{const amount=Number(data.rate_soles);if(!Number.isFinite(amount)||amount<0||amount>1000000)throw Error('Importe por hora inválido.');return formAPI('teachers')({...data,rate_cents:Math.round(amount*100)})}));return}
 if(name==='Gestión de simulacros')return await examsSection();
 if(name==='Mis simulacros y meta')return await resultsSection();
 if(['Subir material didáctico','Material didáctico','Revisión de biblioteca'].includes(name))return await materialsSection();
 if(name==='Ejercicios de simulacro')return await exercisesSection();
 if(['Mi carné digital QR','Mi carné QR docente','Mi carné QR auxiliar'].includes(name))return await cardSection();
 if(name==='Pagos quincenales (15d)')return await payrollSection();
 if(name==='Auditoría en vivo')return await auditSection(area);
 if(name==='Mi información'){const mine=await api('students');if(mine.length){const img=document.createElement('img');img.src='/api/students/'+mine[0].id+'/photo';img.alt='Fotografía registrada del estudiante';img.className='profile-photo';img.onerror=()=>img.style.display='none';area.append(panel('Mi fotografía oficial',img,'La fotografía es opcional y se gestiona desde el padrón por el personal autorizado.'))}area.append(await listPanel('Mi expediente personal','students'));area.append(await listPanel('Mis matrículas','enrollments'));return}
 area.append(noModule(name));
 }catch(err){area.append(panel('No se pudo cargar este módulo',placeholder(err.message)));msg(err.message,true)}
}
function passwordResetForm(){const form=document.createElement('form');form.className='grid-form';form.innerHTML='<label>ID del estudiante<input name="id" type="number" min="1" required placeholder="Ejemplo: 21"></label><button class="primary">Generar clave temporal</button>';form.onsubmit=async e=>{e.preventDefault();try{const r=await api('students/'+form.elements.namedItem('id').value+'/reset-password',{method:'POST',body:'{}'});const pre=document.createElement('pre');pre.className='results';pre.textContent='Usuario: '+r.username+'\nClave temporal: '+r.temporary_password+'\nCopia esta contraseña ahora. No puede consultarse después.';form.parentElement.append(pre);msg('Clave restablecida')}catch(x){msg(x.message,true)}};return panel('Restablecimiento de contraseña estudiantil',form,'Las contraseñas actuales nunca se pueden visualizar; solo restablecer.')}
async function action(path,data){try{const r=await api(path,{method:'POST',body:JSON.stringify(data)});await renderSection(active);if(r.temporary_password){const el=document.createElement('pre');el.className='results';el.textContent='Usuario: '+r.username+'\nClave temporal: '+r.temporary_password;$('#section').prepend(el)}else msg('Operación confirmada')}catch(x){msg(x.message,true)}}
function makeScanner(){
 const el=document.createElement('div');el.className='panel scanner-panel';
 el.innerHTML='<h2>Escanear QR · Asistencia</h2><p>La cámara se adapta al teléfono en vertical. Usa el carné QR firmado o introduce el código del estudiante si no puede leerse.</p><div class="scanner"><video id="camera" playsinline autoplay muted></video></div><div class="actions"><button id="camera-start" type="button" class="primary">Activar cámara</button><button id="camera-switch" type="button" class="outline">Cambiar cámara</button><button id="camera-stop" type="button" class="outline">Detener cámara</button></div><p class="subhead" id="scan-status" role="status">Cámara apagada. La cámara necesita HTTPS o localhost y permisos del navegador.</p><div class="actions"><label class="upload-label">Escanear imagen de QR <input id="qr-photo" type="file" accept="image/*"></label><button id="clear-code" type="button" class="outline">Limpiar lectura</button></div>';
 const form=document.createElement('form');form.className='grid-form';
 form.innerHTML='<label>Código de estudiante (alternativa manual)<input name="student_code" maxlength="48" placeholder="Código del estudiante"></label><label>Marcación<select name="action"><option value="ENTRADA">Entrada</option><option value="SALIDA">Salida</option></select></label><button class="primary">Confirmar asistencia</button>';
 const status=el.querySelector('#scan-status');let capturedQr='',facing='environment';
 function state(message){status.textContent=message}
 function clear(){capturedQr='';form.elements.namedItem('student_code').value='';state('Lectura limpiada. Puedes escanear o escribir un código.');}
 function result(code){if(code.startsWith('PREU1.')){capturedQr=code;form.elements.namedItem('student_code').value='';state('QR institucional firmado detectado. Confirma entrada o salida.');stopCamera();return}
  if(/^[a-zA-Z0-9-]{3,48}$/.test(code)){capturedQr='';form.elements.namedItem('student_code').value=code;state('Código leído. Confirma la marcación.');stopCamera();return}
  state('El QR no es válido para asistencia. Introduce el código del estudiante.');}
 const preview=scannerControls(el);
 const video=el.querySelector('#camera');
 preview.devices.onchange=()=>start(preview.devices.value);
 async function detector(){
  if(window.BarcodeDetector){
   try{return new BarcodeDetector({formats:['qr_code']})}catch{}
  }
  return localReader();
 }
 async function start(deviceId){
  stopCamera();
  clear();
  const generation=window.cameraGeneration;
  try{
   if(!navigator.mediaDevices?.getUserMedia)throw Error('Activa los permisos de cámara en HTTPS o localhost.');
   const source=typeof deviceId==='string'&&deviceId?{deviceId:{exact:deviceId}}:{facingMode:{ideal:facing}};
   const stream=await navigator.mediaDevices.getUserMedia({audio:false,video:{...source,width:{ideal:1080},height:{ideal:1440},aspectRatio:{ideal:.75}}});
   if(generation!==window.cameraGeneration||!el.isConnected){stream.getTracks().forEach(track=>track.stop());return}
   window._stream=stream;
   video.srcObject=stream;
   await video.play();
   await preview.connect(stream);
   let reader=await detector();
   if(generation!==window.cameraGeneration)return;
   state('Centra el QR en el marco. Si la imagen está de lado, pulsa Girar 90°.');
   let last=0,busy=false;
   async function frame(time){
    if(generation!==window.cameraGeneration)return;
    window.cameraFrame=requestAnimationFrame(frame);
    if(video.readyState<2)return;
    preview.paint(video);
    if(busy||time-last<350)return;
    last=time;busy=true;
    try{
     const codes=await reader.detect(preview.canvas);
     if(generation===window.cameraGeneration&&codes.length)result(codes[0].rawValue);
    }catch{reader=localReader()}
    finally{busy=false}
   }
   window.cameraFrame=requestAnimationFrame(frame);
  }catch(error){if(generation===window.cameraGeneration){stopCamera();state(error.message)}}
 }
 form.elements.student_code.oninput=()=>{capturedQr=''};
 form.onsubmit=async event=>{event.preventDefault();const action=form.elements.namedItem('action').value;const code=form.elements.namedItem('student_code').value.trim();
  if(!capturedQr&&!code){msg('Escanea el QR o escribe el código del estudiante.',true);return}
  try{const response=capturedQr?await api('attendance/scan',{method:'POST',body:JSON.stringify({qr:capturedQr,action})}):await api('attendance/manual',{method:'POST',body:JSON.stringify({student_code:code,action})});
    clear();stopCamera();
    const receipt=response.student_code+' · '+limaTime(response.at)+' · '+response.state+(response.delay_minutes?' · '+response.delay_minutes+' min desde el inicio':'');
    await renderSection(active);
    if($('#scan-status'))$('#scan-status').textContent=receipt;
    msg(receipt)
  }catch(error){msg(error.message,true)}};
 el.querySelector('#camera-start').onclick=start;
 el.querySelector('#camera-switch').onclick=()=>{facing=facing==='environment'?'user':'environment';start()};
 el.querySelector('#camera-stop').onclick=()=>{stopCamera();state('Cámara apagada. La entrada manual sigue disponible.')};
 el.querySelector('#clear-code').onclick=clear;
 el.querySelector('#qr-photo').onchange=async event=>{const file=event.target.files[0];if(!file)return;let bitmap;
  try{stopCamera();clear();const reader=localReader();bitmap=await createImageBitmap(file);const results=await reader.detect(bitmap);if(results.length)result(results[0].rawValue);else state('No se encontró un código QR en la imagen. Prueba otra foto o escribe el código.')}
  catch(error){state(error.message);msg(error.message,true)}finally{bitmap?.close();event.target.value=''}};
 el.append(form);return el;
}
function stopCamera(){
 window.cameraGeneration=(window.cameraGeneration||0)+1;
 cancelAnimationFrame(window.cameraFrame);
 const canvas=$('.scanner canvas');
 if(canvas)canvas.getContext('2d').clearRect(0,0,canvas.width,canvas.height);
 if(window._stream)window._stream.getTracks().forEach(t=>t.stop());window._stream=null;const camera=$('#camera');if(camera)camera.srcObject=null}
window.addEventListener('beforeunload',stopCamera);
initialize();

const programPicker=$('#guide-program');
const sitePicker=$('#guide-site');
function updateGuide(){
 const level=updateCourses(programPicker.value);
 const card=document.querySelector('[data-site="'+sitePicker.value+'"]');
 const link=card.querySelector('[data-contact-link] a');
 const action=$('#guide-link');
 action.hidden=!link;
 if(!link)return;
 const url=new URL(link.href);
 url.searchParams.set('text','Hola, quisiera consultar horarios, vacantes y costos para '+programPicker.value+level+' en la sede de '+sitePicker.selectedOptions[0].text+'.');
 action.href=url.href;
}
for(const card of document.querySelectorAll('.portal-program-grid article')){
 const program=card.querySelector('h3').textContent;
 programPicker.append(new Option(program,program));
 const link=document.createElement('a');
 link.href='#guide-program';
 link.textContent='Consultar ↗';
 link.setAttribute('aria-label','Consultar por '+program);
 link.onclick=()=>{programPicker.value=program;updateGuide()};
 const more=btn('Más información',()=>programDetails(program,more),'program-more');
 more.setAttribute('aria-label','Más información de '+program);
 card.append(more,link);
}
$('#course-level').onchange=programPicker.onchange=sitePicker.onchange=updateGuide;
const finder=$('#find-plan');
for(const name of ['Preuniversitario','Primaria','Secundaria','COAR','Dirimencia'])finder.elements.program.append(new Option(name,name));
finder.onsubmit=event=>{
 event.preventDefault();
 programPicker.value=finder.elements.program.value;
 sitePicker.value=finder.elements.city.value;
 updateGuide();
 programDetails(programPicker.value,finder.querySelector('button'));
};
function refreshContacts(){
 for(const anchor of document.querySelectorAll('[data-quick]')){
  const link=document.querySelector('#portal-sites [data-site="'+anchor.dataset.quick+'"] [data-contact-link] a');
  if(!link){anchor.hidden=true;continue}
  anchor.hidden=false;anchor.href=link.href;
  anchor.target='_blank';anchor.rel='noopener noreferrer';
  anchor.setAttribute('aria-label','WhatsApp '+anchor.textContent.trim()+' '+link.textContent.replace('WhatsApp ',''));
 }
 updateGuide();
}
new MutationObserver(refreshContacts).observe($('#portal-sites'),{childList:true,subtree:true});
refreshContacts();
updateGuide();

async function accountSection(area){

 const form=document.createElement('form');
 form.className='grid-form account-form';
 form.innerHTML=`
  <label>Rol<select name="role"></select></label>
  <label>Sede<select name="site"></select></label>
  <label>Usuario<input name="username" required minlength="4" maxlength="40" autocomplete="off" placeholder="Ej. maria.puno"></label>
  <label>Contraseña inicial<select name="password_mode"><option value="AUTO">Generar automáticamente</option><option value="MANUAL">Crear manualmente</option></select></label>
  <label>Contraseña<input name="password" type="password" autocomplete="new-password" placeholder="Mínimo 6 caracteres" required></label>
  <label>Confirmar contraseña<input name="confirm_password" type="password" autocomplete="new-password" required></label>
  <label>Nombre completo<input name="name" required maxlength="130"></label>
  <label>DNI del docente<input name="dni" required pattern="[0-9]{8}" inputmode="numeric"></label>
  <label>Programa o nivel<input name="level" maxlength="100" placeholder="Preuniversitario, Secundaria"></label>
  <label>Áreas de enseñanza<input name="area" maxlength="200" placeholder="Ingenierías, Biomédicas"></label>
  <label>Cursos<input name="courses" maxlength="400" placeholder="Álgebra, Geometría"></label>
  <label>Pago por hora (S/)<input name="rate" type="number" min="0" step="0.01" required></label>
  <div class="account-note"></div><button class="primary">Crear cuenta</button>`;
 const fields=form.elements;
 const submit=form.querySelector('button');
 const note=form.querySelector('.account-note');
 const roles=['SECRETARÍA','AUXILIAR','DOCENTE','ESTUDIANTE'];
 if(current.role==='ADMINISTRADOR')roles.unshift('ADMINISTRADOR');
 for(const role of roles)fields.role.append(new Option(role,role));
 for(const [code,label] of sitesForUser())fields.site.append(new Option(label,code));
 function enable(key,visible){
  const input=fields.namedItem(key);
  input.disabled=!visible;
  input.closest('label').hidden=!visible;
 }
 function configure(){
  const teacher=fields.role.value==='DOCENTE';
  const student=fields.role.value==='ESTUDIANTE';
  enable('site',!student&&fields.role.value!=='ADMINISTRADOR');
  enable('username',!student);
  fields.username.required=!teacher;
  enable('password_mode',!student);
  for(const key of ['password','confirm_password']){
   enable(key,!student&&fields.password_mode.value==='MANUAL');
   fields[key].value='';
  }
  for(const key of ['name','dni','rate','level','area','courses'])enable(key,teacher);
  note.textContent=student?'Elige el usuario y la contraseña en Nueva matrícula. La cuenta se activa al validarla. Si ya existe, consulta el directorio.':
   teacher?'Puedes dejar el usuario vacío para usar el código del docente.':
   'Usa de 4 a 40 caracteres. Empieza con una letra y continúa con letras sin tildes, números, puntos, guiones o guiones bajos.';
  submit.textContent=student?'Ir a Nueva matrícula':'Crear cuenta';
 }
 fields.role.onchange=fields.password_mode.onchange=configure;
 configure();
 const result=document.createElement('div');
 result.setAttribute('aria-live','polite');
 const search=document.createElement('input');
 search.type='search';
 search.placeholder='Buscar por usuario, nombre, rol o sede';
 search.setAttribute('aria-label',search.placeholder);
 const directory=document.createElement('div');
 const bar=document.createElement('div');
 bar.className='directory-tools';
 const byRole=document.createElement('select'),byState=document.createElement('select');
 const total=lineText('strong','');
 for(const [field,name] of [[byRole,'Rol'],[byState,'Estado']]){
  field.setAttribute('aria-label',name);
  field.onchange=draw;
 }
 bar.append(search,byRole,byState,total);
 const overview=document.createElement('div');
 let accounts=[];
 function draw(){
  const term=search.value.toLocaleLowerCase().trim();
  const rows=accounts.filter(row=>(!byRole.value||row.role===byRole.value)&&(!byState.value||row.state===byState.value)&&[row.username,row.person,row.role,row.site].join(' ').toLocaleLowerCase().includes(term));
  total.textContent=rows.length+' de '+accounts.length;
  const activeCount=rows.filter(r=>r.state==='ACTIVO').length;
  summaryCards(overview,[['Cuentas',rows.length],['Disponibles',activeCount],['Inactivas',rows.length-activeCount]]);
  pageList(directory,rows,row=>{
   const entry=personRow(row.username,row.person||row.role,pair(row.role,row.site||'Ambas sedes'),
    tag(row.state==='ACTIVO'?'Disponible':'Inactiva',row.state==='ACTIVO'?'good':'pending'),
    btn('Consultar',()=>accountCard(row,refresh),'micro-btn'));
   entry.querySelector('button').setAttribute('aria-label','Consultar '+row.username);
   return entry;
  });
 }
 async function refresh(){
  accounts=await api('accounts');
  fillFilter(byRole,'Todos los roles',accounts.map(a=>a.role));
  fillFilter(byState,'Todos los estados',accounts.map(a=>a.state));
  draw();
 }
 search.oninput=draw;
 const create=document.createElement('details');
 create.className='week-admin';
 create.append(lineText('summary','Crear usuario'),form);
 const desk=lineText('div','');desk.className='desk account-desk';
 directory.className='account-directory';
 desk.append(overview,bar,directory);
 area.append(create,result,panel('Cuentas creadas y disponibles',desk));
 form.onsubmit=async event=>{
  event.preventDefault();
  if(fields.role.value==='ESTUDIANTE'){showMenu('Nueva matrícula');return}
  if(submit.disabled)return;
  const data=Object.fromEntries(new FormData(form));
  const teacher=data.role==='DOCENTE';
  if(teacher)data.rate_cents=Math.round(Number(data.rate)*100);
  submit.disabled=true;
  try{
   const created=await formAPI(teacher?'teachers':'staff')(data);
   const info=document.createElement('div');
   info.className='access-guide';
   const credential=document.createElement('code');
   credential.textContent='Usuario: '+created.username+'\nContraseña inicial: '+created.temporary_password;
   info.append(credential,btn('Ocultar credenciales',()=>result.replaceChildren()));
   result.replaceChildren(panel('Cuenta creada',info,'Entrega estos datos en privado. La contraseña solo se muestra aquí hasta que cierres esta ficha o salgas del menú.'));
   form.reset();create.open=false;
   configure();
   result.scrollIntoView({block:'nearest'});
   try{await refresh()}catch{msg('Cuenta creada. Vuelve a abrir el directorio para actualizarlo.',true)}
  }catch(error){msg(error.message,true)}
  finally{submit.disabled=false}
 };
 await refresh();
}

async function careerExplorer(){
 const university=$('#uni-public'),area=$('#area-public');
 const title=$('#career-title'),list=$('#career-options');
 try{
  const catalog=await api('public/programs');
  for(const item of catalog)university.append(new Option(item.name,item.code));
  function showCareers(){
   const selected=catalog[university.selectedIndex].areas[area.selectedIndex];
   title.textContent='Preparación PreU · '+selected.institutionalArea;
   list.replaceChildren(...selected.careers.map(name=>{
    const li=document.createElement('li');
    li.textContent=name;
    return li;
   }));
  }
  function showAreas(){
   area.replaceChildren(...catalog[university.selectedIndex].areas.map(item=>new Option(item.name,item.name)));
   showCareers();
  }
  university.onchange=showAreas;
  area.onchange=showCareers;
  showAreas();
 }catch{
  university.disabled=area.disabled=true;
  title.textContent='Consulta el catálogo de carreras con Secretaría de tu sede.';
 }
}
careerExplorer();

function showPromo(id){
 frontCarousel.setVideo(id);
}
api('public/presentation').then(data=>{feeSettings=data.fees;updateGuide();frontCarousel.setImages(data.images);showPromo(data.video)}).catch(()=>showPromo(''));
async function promoEditor(){
 const box=document.createElement('div');box.className='promo-library';
 box.innerHTML='<div class="promo-upload"><label>Seleccionar videos MP4 (hasta 100 MB por archivo)<input type="file" accept="video/mp4,.mp4" multiple></label><p>Los videos publicados se eligen al azar en cada visita a la portada. Se recomienda MP4 con H.264.</p><p role="status" aria-live="polite"></p><div class="actions"></div></div><div class="promo-grid"></div>';
 const file=box.querySelector('input'),note=box.querySelector('[role=status]'),grid=box.querySelector('.promo-grid');
 let busy=false;
 const publish=btn('Publicar videos',upload,'primary');publish.disabled=true;
 box.querySelector('.actions').append(publish);
 file.onchange=()=>{publish.disabled=!file.files.length;note.textContent=`${file.files.length} archivo(s) seleccionado(s)`};
 async function refresh(){
  const rows=await api('promotion');grid.replaceChildren();
  if(!rows.length)grid.textContent='No hay videos publicados. La portada mostrará las fotografías institucionales.';
  for(const row of rows){
   const card=document.createElement('article');card.className='promo-card';
   const video=document.createElement('video');video.controls=true;video.playsInline=true;video.preload='none';video.src='/api/public/promo?v='+encodeURIComponent(row.id);
   const name=document.createElement('strong');name.textContent=row.name;
   const size=document.createElement('p');size.textContent=(row.bytes/1048576).toFixed(1)+' MB · Publicado';
   const remove=btn('Retirar video',async()=>{
    if(busy||!confirm('¿Retirar este video de la portada?'))return;
    busy=true;box.inert=true;video.pause();
    try{await api('promotion/'+encodeURIComponent(row.id),{method:'DELETE'});await refresh();note.textContent='Video retirado.'}catch(e){note.textContent=e.message}finally{busy=false;box.inert=false}
   });card.append(video,name,size,remove);grid.append(card);
  }
  showPromo((await api('public/presentation')).video);
 }
 async function upload(){
  if(busy)return;
  const files=Array.from(file.files);if(!files.length)return;
  busy=true;box.inert=true;let ok=0;const errors=[];
  try{for(const [i,f] of files.entries()){
   note.textContent=`Publicando ${i+1} de ${files.length}: ${f.name}`;
   if(f.size>104857600||!f.name.toLowerCase().endsWith('.mp4')){errors.push(f.name+': formato o tamaño no permitido');continue}
   const data=new FormData();data.append('file',f);
   try{await api('promotion',{method:'POST',body:data});ok++}catch(e){errors.push(f.name+': '+e.message)}
  }file.value='';publish.disabled=true;await refresh();note.textContent=`${ok} video(s) publicado(s). `+errors.join(' · ');
  }catch(e){note.textContent=e.message}finally{busy=false;box.inert=false}
 }
 await refresh();return panel('Biblioteca de videos de portada',box);
}

async function coverEditor(){
 const box=document.createElement('div');box.className='promo-library';
 box.innerHTML='<div class="promo-upload"><label>Fotografías de portada (JPG o PNG, máximo 10 MB por archivo)<input type="file" accept="image/jpeg,image/png" multiple></label><p>Las imágenes publicadas sustituyen la fotografía principal original. Las fotografías de las sedes y los videos se conservan. Al retirar todas las imágenes se recupera la portada original.</p><p role="status" aria-live="polite"></p><div class="actions"></div></div><div class="promo-grid"></div>';
 const file=box.querySelector('input'),note=box.querySelector('[role=status]'),grid=box.querySelector('.promo-grid');
 async function refresh(){const rows=await api('cover-images');grid.replaceChildren();frontCarousel.setImages(rows);
  if(!rows.length)grid.textContent='Se utiliza la fotografía original de PreU.';
  for(const row of rows){const card=document.createElement('article');card.className='promo-card';const img=document.createElement('img');img.src=row.src;img.alt=row.title;img.loading='lazy';
   const label=document.createElement('label');label.textContent='Título de la fotografía';const title=document.createElement('input');title.value=row.title;title.maxLength=120;label.append(title);
   const save=btn('Guardar título',()=>work(async()=>{await api('cover-images/'+row.id,{method:'PUT',body:JSON.stringify({title:title.value})});await refresh();note.textContent='Título actualizado.'}));
   const remove=btn('Retirar imagen',()=>{if(confirm('¿Retirar esta fotografía de la portada?'))work(async()=>{await api('cover-images/'+row.id,{method:'DELETE'});await refresh();note.textContent='Imagen retirada.'})});card.append(img,label,save,remove);grid.append(card);
  }
 }
 async function work(fn){box.inert=true;try{await fn()}catch(e){note.textContent=e.message}finally{box.inert=false}}
 const publish=btn('Publicar fotografías',()=>work(async()=>{const files=Array.from(file.files);let ok=0;const errors=[];for(const f of files){note.textContent='Publicando '+f.name;const data=new FormData();data.append('file',f);data.append('title',f.name.replace(/\.[^.]+$/,'').slice(0,120)||'Academia PreU');try{await api('cover-images',{method:'POST',body:data});ok++}catch(e){errors.push(f.name+': '+e.message)}}file.value='';publish.disabled=true;await refresh();note.textContent=ok+' fotografía(s) publicada(s). '+errors.join(' · ')}),'primary');publish.disabled=true;file.onchange=()=>{publish.disabled=!file.files.length};box.querySelector('.actions').append(publish);await refresh();return panel('Biblioteca de fotografías de portada',box);
}
