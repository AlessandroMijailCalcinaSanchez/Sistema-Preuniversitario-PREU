function drawFrame(canvas,source,angle,zoom=1,x=0,y=0){
 const width=source.videoWidth||source.width,height=source.videoHeight||source.height;
 if(!width||!height)return;
 const sideways=angle%180!==0;
 const scale=zoom*Math.max(canvas.width/(sideways?height:width),canvas.height/(sideways?width:height));
 const dx=((sideways?height:width)*scale-canvas.width)*x/200;
 const dy=((sideways?width:height)*scale-canvas.height)*y/200;
 const ctx=canvas.getContext('2d',{willReadFrequently:true});
 ctx.save();
 ctx.fillStyle='white';
 ctx.fillRect(0,0,canvas.width,canvas.height);
 ctx.translate(canvas.width/2+dx,canvas.height/2+dy);
 ctx.rotate(angle*Math.PI/180);
 ctx.drawImage(source,-width*scale/2,-height*scale/2,width*scale,height*scale);
 ctx.restore();
}

function portraitEditor(form,submit){
 const box=document.createElement('fieldset');
 box.className='portrait-editor';
 box.innerHTML=`<legend>Documentos y foto del carné</legend>
 <div class="checklist"><label><input type="checkbox" name="dni_copy"> Copia del DNI presentada</label>
 <label><input type="checkbox" name="paper_photo"> Foto física tamaño carné presentada</label></div>
 <p>Los documentos sin marcar quedan pendientes. Puedes adjuntar una foto digital para el carné.</p>
 <button type="button" class="photo-entry"><strong>Añadir foto al carné</strong><span>Desde la cámara o la galería · Hasta 20 MB</span></button>
 <input type="file" accept="image/*" hidden>
 <dialog class="photo-window">
  <h3>Foto del carné</h3>
  <video playsinline muted autoplay hidden></video>
  <p role="status">Elige una imagen o toma una foto con la cámara.</p>
  <div class="actions">
   <button type="button" class="outline" data-file>Elegir archivo</button>
   <button type="button" class="primary" data-live>Usar cámara</button>
   <button type="button" class="primary" data-snap hidden>Capturar</button>
   <button type="button" class="outline" data-close>Cancelar</button>
  </div>
 </dialog>
 <div class="crop-tools" hidden><canvas width="450" height="600"></canvas><div>
 <label>Acercar<input type="range" min="1" max="4" step="0.05" value="1"></label>
 <label>Horizontal<input type="range" min="-100" max="100" value="0"></label>
 <label>Vertical<input type="range" min="-100" max="100" value="0"></label>
 <button type="button" class="outline">Girar 90°</button> <button type="button" class="outline">Quitar foto</button></div></div>`;
 form.insertBefore(box,submit);
 const tools=box.querySelector('.crop-tools'),canvas=box.querySelector('canvas');
 const sliders=[...box.querySelectorAll('[type=range]')];
 let image,angle=0,loading=false;
 function paint(){drawFrame(canvas,image,angle,...sliders.map(slider=>Number(slider.value)))}
 for(const slider of sliders)slider.oninput=paint;
 const [rotate,remove]=tools.querySelectorAll('button');
 rotate.onclick=()=>{angle=(angle+90)%360;paint()};
 const entry=box.querySelector('.photo-entry');
 const dialog=box.querySelector('dialog');
 const video=dialog.querySelector('video');
 const live=dialog.querySelector('[data-live]');
 const snap=dialog.querySelector('[data-snap]');
 const status=dialog.querySelector('p');
 const fileInput=box.querySelector('[type=file]');
 function stop(){
  video.srcObject?.getTracks().forEach(track=>track.stop());
  video.srcObject=null;
  video.hidden=snap.hidden=true;
  live.hidden=false;
 }
 function install(next){
  image?.close();
  image=next;angle=0;
  for(const slider of sliders)slider.value=slider.defaultValue;
  tools.hidden=false;
  paint();
  entry.querySelector('strong').textContent='Cambiar foto del carné';
 }
 entry.onclick=()=>{
  status.textContent='Elige una imagen o toma una foto con la cámara.';
  dialog.showModal();
 };
 remove.onclick=()=>{
  image?.close();image=null;tools.hidden=true;
  entry.querySelector('strong').textContent='Añadir foto al carné';
 };
 dialog.onclose=stop;

 dialog.querySelector('[data-close]').onclick=()=>dialog.close();
 dialog.querySelector('[data-file]').onclick=()=>{dialog.close();fileInput.click()};
 live.onclick=async()=>{
  live.disabled=true;
  try{
   const stream=await navigator.mediaDevices.getUserMedia({audio:false,video:{facingMode:{ideal:'user'},width:{ideal:1080},height:{ideal:1440}}});
   if(!dialog.open){stream.getTracks().forEach(track=>track.stop());return}
   video.srcObject=stream;video.hidden=false;
   await video.play();
   live.hidden=true;snap.hidden=false;
   status.textContent='Centra el rostro. Después podrás ajustar el encuadre.';
  }catch{
   stop();
   status.textContent='La cámara requiere permiso y HTTPS o localhost. También puedes elegir un archivo.';
  }finally{live.disabled=false}
 };
 snap.onclick=async()=>{
  snap.disabled=true;
  try{
   const next=await createImageBitmap(video);
   if(dialog.open){install(next);dialog.close()}else next.close();
  }catch{status.textContent='Espera a que aparezca la imagen e inténtalo nuevamente.'}
  finally{snap.disabled=false}
 };
 for(const input of box.querySelectorAll('[type=file]'))input.onchange=async()=>{
  const file=input.files[0];
  input.value='';
  if(!file||loading)return;
  loading=true;
  try{
   if(file.size>20*1024*1024)throw Error('Usa una imagen de hasta 20 MB.');
   const next=await createImageBitmap(file,{imageOrientation:'from-image'});
   install(next);
  }catch(error){msg(error.name==='Error'?error.message:'No se pudo abrir la foto. Prueba con JPG o PNG.',true)}
  finally{loading=false}
 };
 return data=>{
  if(loading)throw Error('Espera a que termine de cargar la fotografía.');
  data.dni_copy=form.elements.dni_copy.checked;
  data.paper_photo=form.elements.paper_photo.checked;
  if(image)data.portrait=canvas.toDataURL('image/jpeg',.88).split(',')[1];
 };
}

function localReader(){
 const surface=document.createElement('canvas');
 return {async detect(input){
  const ratio=Math.min(1,1400/Math.max(input.width,input.height));
  surface.width=Math.round(input.width*ratio);
  surface.height=Math.round(input.height*ratio);
  const ctx=surface.getContext('2d',{willReadFrequently:true});
  ctx.drawImage(input,0,0,surface.width,surface.height);
  const pixels=ctx.getImageData(0,0,surface.width,surface.height);
  const value=jsQR(pixels.data,pixels.width,pixels.height);
  return value?[{rawValue:value.data}]:[];
 }};
}
function scannerControls(el){
 const canvas=document.createElement('canvas');
 canvas.width=720;canvas.height=960;
 el.querySelector('.scanner').append(canvas);
 const controls=el.querySelector('.actions');
 const rotate=document.createElement('button');
 rotate.className='outline';rotate.type='button';rotate.textContent='Girar 90°';
 const devices=document.createElement('select');
 devices.setAttribute('aria-label','Dispositivo de cámara');
 devices.hidden=true;
 controls.append(rotate,devices);
 let angle=0;
 rotate.onclick=()=>{
  angle=(angle+90)%360;
  try{localStorage.setItem('preu-angle-'+devices.value,String(angle))}catch{}
 };
 return {devices,canvas,async connect(stream){
  const selected=stream.getVideoTracks()[0].getSettings().deviceId;
  const cameras=(await navigator.mediaDevices.enumerateDevices()).filter(item=>item.kind==='videoinput');
  devices.replaceChildren(...cameras.map((device,i)=>new Option(device.label||'Cámara '+(i+1),device.deviceId)));
  devices.value=selected||'';
  devices.hidden=cameras.length<2;
  const settings=stream.getVideoTracks()[0].getSettings();
  angle=matchMedia('(orientation: portrait)').matches&&settings.width>settings.height?90:0;
  try{angle=Number(localStorage.getItem('preu-angle-'+devices.value)??angle)}catch{}
 },paint(video){drawFrame(canvas,video,angle)}};
}

function limaTime(at){
 return new Date(at.split('[')[0]).toLocaleTimeString('es-PE',{timeZone:'America/Lima',hour12:true});
}
async function attendanceLog(){
 const section=panel('Registro de asistencia',null,'Hora de Perú · Las tolerancias se calculan desde la primera clase programada o la hora base de la sede.');
 const date=document.createElement('input');
 date.type='date';date.value=new Date().toLocaleDateString('sv-SE',{timeZone:'America/Lima'});
 date.setAttribute('aria-label','Fecha de asistencia');
 const results=document.createElement('div');
 async function refresh(){
  const rows=await api('attendance?limit=3000&day='+date.value);
  const records=rows.map(row=>({
   estudiante:row.first_name+' '+row.last_name,código:row.student_code,fecha:row.day,hora:limaTime(row.at),
   movimiento:row.action,estado:row.state==='TARDE'?'Fuera de tolerancia':row.state,
   minutos:row.delay_minutes,medio:row.source,aviso:row.notice||'—'
  }));
  results.replaceChildren(actionTable(records,[{label:'Abrir WhatsApp',
   when:r=>['PENDIENTE','REVISAR'].includes(r.aviso),
   click:r=>{
    const row=rows[records.indexOf(r)];
    window.open('https://wa.me/51'+row.guardian_phone+'?text='+encodeURIComponent(row.message),'_blank','noopener');
   }}]));
 }
 date.onchange=()=>refresh().catch(e=>msg(e.message,true));
 section.append(date,btn('Actualizar',date.onchange),results);
 await refresh();
 return section;
}

function updateCourses(program){
 const picker=document.querySelector('#course-level');
 const options=coursePlans[program];
 if(picker.dataset.program!==program){
  picker.dataset.program=program;
  picker.replaceChildren(...options.map(([label])=>new Option(label,label)));
 }
 picker.closest('label').hidden=options.length===1;
 document.querySelector('#course-label').textContent=program==='Preuniversitario'?'Área':'Grado';
 document.querySelector('#course-text').textContent=options[picker.selectedIndex][1]+'.';
 priceStrip(document.querySelector('#guide-prices'),sitePicker.value,program);
 return options.length>1?' · '+picker.value:'';
}
