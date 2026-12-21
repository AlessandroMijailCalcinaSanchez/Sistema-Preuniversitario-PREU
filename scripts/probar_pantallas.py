"""Pruebas de la interfaz con Chrome y Playwright. Solo usa datos locales simulados."""
import json
from pathlib import Path
from urllib.parse import urlsplit
from playwright.sync_api import sync_playwright

RES = Path(__file__).resolve().parents[1] / 'src/main/resources'
SIZES = [(320,568), (360,800), (390,844), (430,932), (768,1024), (844,390),
         (971,740), (1024,768), (1101,800), (1051,750), (1366,768), (1920,1080)]
CATALOG = json.loads((RES/'admission-catalog.json').read_text(encoding='utf-8'))
USER = dict(username='cuenta.de.prueba', site='PUNO')
PROGRAM = dict(modality='Preuniversitario',site='PUNO',start_date='2025-01-01',end_date='2099-12-31')
API = {
    'backups/status': dict(storage='railway',free=224000000,total=536870912,low=False,automatic='verified',
        copies=[dict(name='SIGE-PreU-20261221-142031-2118caa3',automatic=False,created=1797880831000),
                dict(name='SIGE-AUTO-2026-12-21',automatic=True,created=1797833300000)]),
    'public/programs': CATALOG,
    'public/presentation': dict(templates=[],fees=[],images=[],videos=[],programImages={},video=''),
    'public/academy': dict(sites=[]),
    'setup/status': dict(initial_setup_required=False, can_setup_here=False),
    'dashboard': dict(matriculas_validadas=124, estudiantes_activos=128),
    'academic-overview': dict(cycles=[],rooms=[],trend=[],areas=[]),
    'attendance/live': dict(day='2026-01-05',rows=[dict(room='A',room_id=1,student='Cuenta Ejemplo',code='P1',state='Puntual',shift='MAÑANA')]),
    'accounts':[dict(username='usuario.ejemplo',person='Estudiante de prueba',role='ESTUDIANTE',site='PUNO',state='ACTIVO')],
    'sites':[dict(code='PUNO',name='Puno')],
    'backups':['SIGE-AUTO-2025-01-05'],
    'attendance/tolerances':dict(minutos=5),
    'roster':[dict(codigo='P001',apellidos='Ejemplo',nombres='Estudiante',sede='PUNO',turno='MAÑANA',ciclo='Verano',ciclo_id=1,modalidad='COAR',salon='A')],
    'cycles': [dict(**PROGRAM,id=1,name='Verano',status='ACTIVO')],
    'classrooms': [dict(**PROGRAM,id=1,active=1,name='A',shift='MAÑANA')],
    'schedules': [dict(**PROGRAM,cycle_id=1,classroom_id=1,weekday=0,cycle='Verano',
                       classroom='A',shift='MAÑANA',course='Razonamiento matemático',
                       teacher='Docente de prueba',start_time='07:00',end_time='08:00')],
    'enrollments/catalog': dict(universities=CATALOG,institutionalAreas=['Ingenierías']),
    'payments': [dict(at='2026-01-05',kind='Matrícula',amount_cents=5000,reference='P-001')],
    'cards/my': dict(name='Nombre de prueba',code='P1',site='PUNO',qr_url='/logo.png'),
}

def fixture(route):
    path = urlsplit(route.request.url).path[5:]
    if path=='dashboard' and USER.get('role')=='ESTUDIANTE':
        route.fulfill(json=dict(matriculas_validadas=1,simulacros_publicados=4,asistencias=27))
    elif path.endswith('.png'):
        route.fulfill(path=RES/'static/logo.png')
    elif path=='me' and 'role' not in USER:
        route.fulfill(status=401,json={})
    else:
        route.fulfill(json={'user':USER} if path=='me' else API.get(path,[]))

def widths(label):
    page.evaluate('document.fonts.ready')
    for w,h in SIZES:
        page.set_viewport_size(dict(width=w,height=h))
        page.evaluate('new Promise(done=>requestAnimationFrame(()=>requestAnimationFrame(()=>done(true))))')
        extra = page.evaluate('''() => {
          const root=document.documentElement;
          const errors=[];
          if(root.scrollWidth>innerWidth+1){
            errors.push("ancho="+root.scrollWidth);
            for(const el of document.querySelectorAll('body *')){
              const r=el.getBoundingClientRect();
              if(r.width && r.right>innerWidth+1 && !el.closest('.data-scroll,.gallery-track'))
                errors.push(el.tagName+"."+el.className+"#"+el.id);
              if(errors.length>6)break;
            }
          }
          const dock=document.querySelector('#quick-nav');
          if(!document.querySelector('#workspace').hidden){
            if((dock.offsetWidth>0)!==(innerWidth<=1050))errors.push("barra");
            if([...dock.children].some(el=>el.scrollWidth>el.clientWidth+1))errors.push("atajo");
          }
          for(const el of document.querySelectorAll('dialog[open],.pu-modal[open] .pu-scroll,.data-scroll:has(.day-only)')){
            if(el.scrollWidth>el.clientWidth+2)errors.push("desborde en "+el.className);
          }
          return errors;
        }''')
        if extra:
            failures.append((label,w,h,extra))
            print('REVISAR',label,w,h,extra,flush=True)
    print(label,len(SIZES),'tamaños',flush=True)

with sync_playwright() as client:
    browser=client.chromium.launch(channel='chrome', headless=True)
    page=browser.new_page(reduced_motion='reduce')
    page.set_default_timeout(4500)
    failures=[]
    page.on('pageerror',lambda e:failures.append(str(e)))
    page.route('**/api/**',fixture)
    def local(route):
        path=urlsplit(route.request.url).path.strip('/') or 'index.html'
        file=(RES/'static'/path).resolve()
        if file.is_relative_to(RES/'static') and file.is_file():
            route.fulfill(path=file)
        else:
            route.fulfill(status=404,body='')
    page.route('https://preu.test/**',lambda route: route.fallback() if '/api/' in route.request.url else local(route))
    def preview(name,width=390,height=844):
        page.set_viewport_size(dict(width=width,height=height))
        page.evaluate("window.scrollTo(0,0)")
        page.screenshot(path='vistas/'+name+'.png',animations='disabled')
    def settings(theme,scale='normal'):
        page.locator('.appearance:visible').click()
        page.locator(f'#appearance-panel [data-look="{theme}"]').click()
        page.locator(f'#appearance-panel [data-read="{scale}"]').click()
        page.locator('#appearance-panel footer .primary').click()
        page.wait_for_selector('#appearance-panel',state='hidden')
        assert page.locator('body').get_attribute('data-read')==scale

    def check_contrast(*selectors):
        # Colores sólidos calculados sobre el componente realmente visible.
        for selector in selectors:
            el=page.locator(selector).first
            assert el.is_visible(),selector
            ratio=el.evaluate('''el=>{
              const rgb=s=>s.match(/[0-9.]+/g).map(Number);
              const lum=arr=>arr.slice(0,3).reduce((n,v,i)=>{
                const c=v/255;
                return n+[.2126,.7152,.0722][i]*(c<=.04045?c/12.92:((c+.055)/1.055)**2.4);
              },0);
              let bg=el;
              while(bg.parentElement && rgb(getComputedStyle(bg).backgroundColor)[3]===0)bg=bg.parentElement;
              const fg=lum(rgb(getComputedStyle(el).color)),back=lum(rgb(getComputedStyle(bg).backgroundColor));
              return (Math.max(fg,back)+.05)/(Math.min(fg,back)+.05);
            }''')
            if ratio<4.5:
                failures.append(('contraste',selector,ratio))
                print('REVISAR contraste',selector,ratio,flush=True)
    page.emulate_media(color_scheme='light')
    page.goto('https://preu.test/')
    widths('Portada')
    check_contrast('.pu-login','.pu-copy .pu-yellow','.pu-finder .pu-btn','#pu-nav a','.pu-logo','.pu-card-body p')
    preview('portada-grande',1440,900)
    preview('portada')
    page.locator('#pu-menu').click()
    page.locator('#pu-nav .appearance').click()
    preview('preferencias')
    widths('Apariencia')
    page.keyboard.press('Escape')
    page.emulate_media(color_scheme='dark')
    page.wait_for_selector('body.dark')
    widths('Portada oscura')
    check_contrast('.pu-login','.pu-copy .pu-yellow','.pu-finder .pu-btn','#pu-nav a','.pu-logo','.pu-card-body p')
    settings('dark','xl')
    page.emulate_media(color_scheme='light')
    page.reload()
    page.wait_for_selector('body.dark[data-read=xl]')
    widths('Texto ampliado')
    preview('noche',1366,820)
    settings('auto')
    assert not page.locator('body.dark').count()
    page.locator('#find-plan button').last.click()
    page.wait_for_selector('#program-modal[open]')
    widths('Programa')
    preview('programa')
    page.keyboard.press('Escape')
    page.locator('.pu-login').click()
    page.wait_for_selector('#login-view')
    widths('Acceso')
    preview('acceso',1366,820)
    settings('dark','large')
    widths('Acceso oscuro')
    check_contrast('#login-view .primary','#login-view label','#login-view input')
    preview('acceso-noche')
    settings('light')
    for role in ['ADMINISTRADOR','SECRETARÍA','AUXILIAR','DOCENTE','ESTUDIANTE']:
        USER['role']=role
        page.reload()
        page.wait_for_selector('#workspace:not([hidden]) #section:not([aria-busy]) > *')
        assert 'No se pudo cargar' not in page.locator('#section').inner_text()
        widths(role)
        if role=='ADMINISTRADOR':
            preview('centro')
            preview('escritorio',1366,768)
        if role=='ESTUDIANTE':
            preview('estudiante')
        page.set_viewport_size(dict(width=360,height=780))
        page.locator('#more-menu').click()
        page.wait_for_selector('#sidebar.open')
        check_contrast('#role-nav button.active')
        if role=='ADMINISTRADOR':
            preview('menu')
        page.keyboard.press('Escape')
        assert page.locator('#more-menu').evaluate('b=>document.activeElement===b')
        if role in ['ADMINISTRADOR','SECRETARÍA']:
            page.locator('#quick-nav [data-label="Nueva matrícula"]').click()
            page.wait_for_selector('.enrollment-form')
            assert '31/12/2099' in page.locator('#enrollment-period').inner_text()
            widths('Matrícula '+role)
            if role=='ADMINISTRADOR':
                preview('matricula')
            page.fill('input[name="first_name"]','Prueba')
            page.locator('.desk-tabs button').last.click()
            page.locator('.desk-tabs button').first.click()
            assert page.input_value('input[name="first_name"]')=='Prueba'
        else:
            if role=='ESTUDIANTE':
                page.locator('.view-switch').first.click()
                assert page.locator('.record-set').first.get_attribute('data-view')=='table'
                page.locator('#quick-nav [data-label="Mi horario semanal"]').click()
                page.wait_for_selector('.confirmed-week.day-only')
                widths('Horario')
                preview('horario')
            page.set_viewport_size(dict(width=390,height=844))
            page.locator('#quick-nav button').nth(3).click()
            page.wait_for_selector('.r6-id')
            widths('Carné '+role)
            page.locator('.r6-id .primary').click()
            page.wait_for_selector('.present-code[open]')
            widths('QR '+role)
            page.keyboard.press('Escape')
        page.reload()
        page.wait_for_selector('#workspace:not([hidden]) #section:not([aria-busy]) > *')
        if role in ('SECRETARÍA','DOCENTE'):
            settings('dark','xl')
            if role=='SECRETARÍA':
                preview('centro-noche',1366,850)
            assert page.locator('body.dark').count()==1
        page.set_viewport_size(dict(width=1366,height=850))
        page.wait_for_selector('#role-nav button.active')
        check_contrast('#current-title','#role-nav button.active','#breadcrumb')
        routes=page.locator('#role-nav button').evaluate_all('buttons=>buttons.map(b=>b.dataset.label)')
        for i,route in enumerate(routes):
            page.locator('#role-nav button').nth(i).dispatch_event('click')
            page.wait_for_selector('#section:not([aria-busy])',state='attached')
            assert page.locator('#current-title').inner_text()==route, (role,i,route,page.locator('#current-title').inner_text())
            if 'No se pudo cargar este módulo' in page.locator('#section').inner_text():
                failures.append((role,route,page.locator('#section').inner_text()[:150]))
                print('REVISAR',failures[-1],flush=True)
            if route=='Respaldos':
                assert 'Volumen conectado' in page.locator('#section').inner_text()
                preview('respaldos',1366,870)
                preview('respaldos-movil')
                page.get_by_role('button',name='Verificar',exact=True).first.click()
                page.wait_for_selector('.backup-center:not([aria-busy=true])')
                assert 'Integridad comprobada' in page.locator('.backup-center').inner_text()
                API['backups/status'].update(low=True,automatic='error')
                page.locator('.backup-center').get_by_role('button',name='Actualizar',exact=True).click()
                page.wait_for_selector('.backup-item[data-tone=bad]')
                assert 'Queda poco espacio' in page.locator('#section').inner_text()
            widths(role+' / '+route)
        if page.locator('body.dark').count():
            settings('auto')
        print('OK',role,len(routes),'menús',flush=True)
    browser.close()
    assert not failures, failures
