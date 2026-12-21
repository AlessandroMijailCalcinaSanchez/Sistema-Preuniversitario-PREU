'use strict';
(() => {
 const panel=document.getElementById('appearance-panel');
 const system=matchMedia('(prefers-color-scheme: dark)');
 const themeButtons=[...panel.querySelectorAll('[data-look]')];
 const sizeButtons=[...panel.querySelectorAll('[data-read]')];
 const note=document.getElementById('display-note');
 const meta=document.querySelector('meta[name="theme-color"]');
 let fromMenu=false;
 let mode='auto',size='normal';
 function load(){
  try{
   mode=localStorage.getItem('preu_theme');
   size=localStorage.getItem('preu_size');
  }catch{}
  if(!themeButtons.some(b=>b.dataset.look===mode))mode='auto';
  if(!sizeButtons.some(b=>b.dataset.read===size))size='normal';
  render();
 }
 function render(){
  const dark=mode==='dark'||(mode==='auto'&&system.matches);
  document.body.classList.toggle('dark',dark);
  document.body.dataset.read=size;
  meta.setAttribute('content',dark?'#081324':'#0b1f4d');
  for(const b of themeButtons)b.setAttribute('aria-pressed',String(b.dataset.look===mode));
  for(const b of sizeButtons)b.setAttribute('aria-pressed',String(b.dataset.read===size));
 }
 function apply(nextMode,nextSize){
  mode=nextMode;
  size=nextSize;
  render();
  try{
   localStorage.setItem('preu_theme',mode);
   localStorage.setItem('preu_size',size);
   note.textContent='Cambios guardados en este navegador.';
  }catch{note.textContent='Los cambios se aplican solo en esta página.'}
 }
 for(const b of themeButtons)b.onclick=()=>apply(b.dataset.look,size);
 for(const b of sizeButtons)b.onclick=()=>apply(mode,b.dataset.read);
 document.getElementById('reset-look').onclick=()=>apply('auto','normal');
 for(const button of document.querySelectorAll('button.appearance')){
  button.onclick=()=>{
   fromMenu=!!button.closest("#pu-nav");
   panel.showModal();
  };
 }
 panel.addEventListener('close',()=>{
  if(fromMenu&&matchMedia('(max-width:970px)').matches)
   document.getElementById('pu-menu').focus();
 });
 system.addEventListener('change',render);
 window.addEventListener('storage',event=>{
  if(!event.key||['preu_theme','preu_size'].includes(event.key))load();
 });
 load();
})();
