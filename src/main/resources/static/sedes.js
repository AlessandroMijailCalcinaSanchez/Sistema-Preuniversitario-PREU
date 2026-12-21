function displayWhatsApp(number){
 const digits=String(number??'').replace(/[^0-9]/g,'');
 return digits.match(/^(?:51)?(9[0-9]{2})([0-9]{3})([0-9]{3})$/);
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
  const result=await getPublic('academy');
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
  $('#contact-status').hidden=false;
 }
}
