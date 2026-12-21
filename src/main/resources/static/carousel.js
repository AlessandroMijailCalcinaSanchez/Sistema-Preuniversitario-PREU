// Las fichas de sede pueden sustituir sus imágenes de referencia tras cargar los contactos.
const frontCarousel = (()=>{
 const root=document.querySelector('.hero-gallery');
 const stage=root.querySelector('.gallery-stage');
 const image=stage.querySelector('img');
 const video=stage.querySelector('video');
 const title=root.querySelector('.gallery-title');
 const track=root.querySelector('.gallery-track');
 const toggle=root.querySelector('[data-gallery-toggle]');
 const reduced=matchMedia('(prefers-reduced-motion: reduce)');
 const photoTime=8000;
 const cover={src:image.src,alt:image.alt,title:'Academia PreU'};
 const offices=Array.from(document.querySelectorAll('#portal-sites figure'),figure=>{
  const photo=figure.querySelector('img');
  const caption=figure.querySelector('figcaption');
  const fallback={src:photo.src,alt:photo.alt,title:caption.textContent};
  return {photo,caption,fallback};
 });
 let custom=[],items=[cover,...offices],current=cover,videoItem=null;
 let running=false,visible=true,inView=false,frame=0,started=0,elapsed=0;
 let stall=0,session=0;
 const showingVideo=()=>Boolean(current&&current===videoItem);
 const active=()=>running&&visible&&inView&&!document.hidden;
 const describe=item=>item.caption?.textContent||item.title;
 function progress(amount){
  const marker=track.children[items.indexOf(current)];
  if(marker)marker.style.setProperty('--played',Math.min(1,Math.max(0,amount)));
 }
 function buttons(){
  track.replaceChildren();
  for(const item of items){
   const button=document.createElement('button');
   button.type='button';
   if(item===videoItem)button.className='video-marker';
   button.onclick=()=>select(item);
   track.append(button);
  }
 }
 function update(){
  const label=running?'Pausar carrusel':'Reproducir carrusel';
  toggle.title=label;
  toggle.setAttribute('aria-label',label);
  toggle.querySelector('path').setAttribute('d',running?'M9 6v12M15 6v12':'M8 5l11 7-11 7z');
  title.setAttribute('aria-live',running?'off':'polite');
  title.textContent=describe(current);
  root.classList.toggle('on-cover',current===cover);
  root.classList.toggle('on-video',showingVideo());
  root.classList.toggle('on-custom',custom.includes(current));
  Array.from(track.children).forEach((button,i)=>{
   button.setAttribute('aria-current',String(items[i]===current));
   button.title=describe(items[i]);
   button.setAttribute('aria-label','Mostrar '+button.title);
  });
 }
 function move(step){
  select(items[(items.indexOf(current)+step+items.length)%items.length]);
 }
 function stop(){
  session++;
  clearTimeout(stall);
  if(frame){
   cancelAnimationFrame(frame);
   elapsed+=performance.now()-started;
   frame=0;
  }
  if(!video.paused)video.pause();
 }
 function tick(now){
  if(!active()||showingVideo())return;
  const fraction=(elapsed+now-started)/photoTime;
  if(fraction>=1){move(1);return}
  progress(fraction);
  frame=requestAnimationFrame(tick);
 }
 function watchBuffer(){
  clearTimeout(stall);
  if(active()&&showingVideo())stall=setTimeout(()=>{
   if(active()&&showingVideo()&&video.readyState<3)move(1);
  },10000);
 }
 function resume(){
  update();
  if(!active())return;
  if(!showingVideo()){
   if(!frame){started=performance.now();frame=requestAnimationFrame(tick)}
   return;
  }
  const token=session;
  watchBuffer();
  video.play().catch(err=>{
   if(token!==session||!active()||!showingVideo())return;
   clearTimeout(stall);
   if(err.name==='NotAllowedError'){
    // Un navegador puede exigir un gesto. Mantén los controles disponibles.
    title.textContent='Pulsa reproducir para ver el video';
    stall=setTimeout(()=>{if(video.paused&&active())move(1)},photoTime);
   }else if(err.name!=='AbortError')move(1);
  });
 }
 function select(item){
  stop();
  current=item;
  elapsed=0;
  const isVideo=showingVideo();
  video.hidden=!isVideo;
  image.hidden=isVideo;
  if(isVideo){
   video.muted=true;
   if(video.src!==item.src||video.error)video.src=item.src;
   else if(video.readyState)video.currentTime=0;
  }else{
   const photo=item.photo||item;
   image.alt=photo.alt;
   image.src=photo.src;
  }
  if(!reduced.matches&&image.animate)(isVideo?video:image).animate([{opacity:.4},{opacity:1}],{duration:300});
  resume();progress(0);
 }
 function setVideo(id){
  if((videoItem?.id||'')===id)return;
  if(showingVideo())select(custom[0]||cover);
  video.removeAttribute('src');video.load();
  videoItem=id?{id,title:'Conoce la academia · Video',src:new URL('/api/public/promo?v='+encodeURIComponent(id),location.href).href}:null;
  rebuild();
 }
 function rebuild(){
  const photos=custom.length?custom:[cover];
  items=[photos[0],...(videoItem?[videoItem]:[]),...photos.slice(1),...offices];
  buttons();if(!items.includes(current))select(items[0]);else update();
 }
 function setImages(rows){
  custom=(rows||[]).map(r=>({src:r.src,title:r.title,alt:r.title}));rebuild();
 }
 function setRunning(flag){
  running=flag;
  if(!running)stop();
  resume();
 }
 function syncVisibility(){
  if(!active())stop();
  else resume();
 }
 function setVisible(flag){visible=flag;syncVisibility()}
 root.querySelector('[data-gallery-prev]').onclick=()=>move(-1);
 root.querySelector('[data-gallery-next]').onclick=()=>move(1);
 toggle.onclick=()=>setRunning(!running);
 root.addEventListener('keydown',event=>{
  if(event.target===video||!['ArrowRight','ArrowLeft'].includes(event.key))return;
  event.preventDefault();move(event.key==='ArrowRight'?1:-1);
 });
 let touch;
 stage.addEventListener('touchstart',event=>{
  touch=event.touches.length===1&&!showingVideo()?event.touches[0]:null;
 },{passive:true});
 stage.addEventListener('touchend',event=>{
  if(!touch||showingVideo())return;
  const point=event.changedTouches[0],dx=point.clientX-touch.clientX,dy=point.clientY-touch.clientY;
  if(Math.abs(dx)>45&&Math.abs(dx)>Math.abs(dy)*1.5)move(dx<0?1:-1);
  touch=null;
 },{passive:true});
 image.onerror=()=>{
  if(showingVideo())return;
  if(current.fallback&&image.src!==current.fallback.src){
   image.src=current.fallback.src;image.alt=current.fallback.alt;
   title.textContent=current.fallback.title;
  }else if(current!==cover){
   if(!items.includes(cover)){items.unshift(cover);buttons()}select(cover);
  }
 };
 video.onplaying=()=>{
  if(video.paused)return;
  if(!showingVideo()||!visible||document.hidden){video.pause();return}
  clearTimeout(stall);
  running=true;update();
 };
 video.onpause=()=>{
  if(showingVideo()&&active()&&video.paused&&!video.ended&&!video.seeking&&!video.error)setRunning(false);
 };
 video.onwaiting=watchBuffer;
 video.ontimeupdate=()=>{
  if(showingVideo()&&video.duration)progress(video.currentTime/video.duration);
 };
 video.onended=()=>{if(showingVideo()&&active())move(1)};
 video.onerror=()=>{if(showingVideo()&&video.getAttribute('src'))move(1)};
 document.addEventListener('visibilitychange',syncVisibility);
 reduced.addEventListener('change',()=>{if(reduced.matches)setRunning(false)});
 buttons();update();
 new IntersectionObserver(entries=>{
  const entry=entries.at(-1);
  inView=entry.isIntersecting&&entry.intersectionRatio>=.12;
  syncVisibility();
 },{threshold:[0,.12]}).observe(stage);
 new MutationObserver(update).observe(document.querySelector('#portal-sites'),{subtree:true,childList:true});
 return {setVideo,setVisible,setImages};
})();
