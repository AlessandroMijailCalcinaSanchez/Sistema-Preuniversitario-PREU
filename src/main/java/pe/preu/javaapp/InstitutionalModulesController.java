package pe.preu.javaapp;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.sql.Statement;
import java.time.*;
import java.util.*;

/** Operaciones institucionales R5: permisos en servidor, validación y auditoría. */
@RestController
@RequestMapping("/api")
public class InstitutionalModulesController {
    private final JdbcTemplate db;
    private final AuthService auth;
    private static final long MAX_PDF_BYTES=100L*1024*1024;
    InstitutionalModulesController(JdbcTemplate db,AuthService auth){this.db=db;this.auth=auth;}
    private Map<String,Object> actor(HttpServletRequest req,boolean mutation){return auth.current(req,mutation);}
    private static String txt(Object v){return Objects.toString(v,"").strip();}
    private static String get(Map<String,Object> map,String key,int max){String value=txt(map.get(key));if(value.length()>max)bad("Longitud excesiva en "+key);return value;}
    private static String required(Map<String,Object> map,String key,int max){String value=get(map,key,max);if(value.isBlank())bad("Dato obligatorio: "+key);return value;}
    private static long number(Object obj){try{return Long.parseLong(txt(obj));}catch(Exception ex){bad("Identificador inválido");return -1;}}
    private static int integer(Object obj,int min,int max){long v=number(obj);if(v<min||v>max)bad("Valor fuera de rango");return (int)v;}
    private static void bad(String m){throw new ApiProblem(HttpStatus.BAD_REQUEST,m);}
    private static void fail(HttpStatus status,String m){throw new ApiProblem(status,m);}
    private static String now(){return ZonedDateTime.now(ZoneId.of("America/Lima")).toString();}
    private static boolean admin(Map<String,Object> u){return AccessRules.ADMIN.equals(u.get("role"));}
    private static boolean secretary(Map<String,Object> u){return AccessRules.SECRETARIA.equals(u.get("role"));}
    private Map<String,Object> one(String sql,Object...args){return db.query(sql,rs->rs.next()?AuthService.row(rs):null,args);}
    private void audit(Map<String,Object> actor,Object operationSite,String action,String target,String details){
        AuditTrail.record(db,actor,operationSite,action,target,details);
    }
    private long insert(String sql,Object...args){
        var key=new GeneratedKeyHolder();db.update(con->{var ps=con.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);for(int i=0;i<args.length;i++)ps.setObject(i+1,args[i]);return ps;},key);
        if(key.getKey()==null)throw new IllegalStateException("SQLite no devolvió identificador.");return key.getKey().longValue();
    }
    private void inSite(Map<String,Object> u,Object place){AuthService.scope(u,txt(place));}

    private Path photosRoot(){String root=System.getenv("PREU_DATA_DIR");if(root==null||root.isBlank())root="datos";return Path.of(root).toAbsolutePath().normalize().resolve("fotografias");}
    private Map<String,Object> studentForPhoto(long id,Map<String,Object> user,boolean write){
        var student=one("SELECT id,site,photo_path,archived_at FROM students WHERE id=?",id);
        if(student==null)fail(HttpStatus.NOT_FOUND,"Estudiante no registrado.");
        String role=txt(user.get("role"));
        if(AccessRules.ESTUDIANTE.equals(role)){
            if(write||number(user.get("student_id"))!=id)fail(HttpStatus.FORBIDDEN,"No tienes acceso a esta fotografía.");
        }else{AuthService.role(user,AccessRules.ADMIN,AccessRules.SECRETARIA);inSite(user,student.get("site"));}
        return student;
    }
    @PostMapping(value="/students/{id}/photo",consumes=MediaType.MULTIPART_FORM_DATA_VALUE) @Transactional
    public Map<String,Object> uploadPhoto(@PathVariable long id,@RequestParam("file") MultipartFile file,HttpServletRequest req) throws Exception {
        var u=actor(req,true);var student=studentForPhoto(id,u,true);
        if(file.isEmpty()||file.getSize()>2_000_000)bad("Fotografía de máximo 2 MB.");
        byte[] content=file.getBytes();String type;
        if(content.length>8&&(content[0]&255)==0x89&&content[1]=='P'&&content[2]=='N'&&content[3]=='G')type="png";
        else if(content.length>4&&(content[0]&255)==255&&(content[1]&255)==216&&(content[2]&255)==255)type="jpg";
        else if(content.length>12&&new String(content,0,4,StandardCharsets.US_ASCII).equals("RIFF")&&new String(content,8,4,StandardCharsets.US_ASCII).equals("WEBP"))type="webp";
        else {bad("Fotografía debe ser PNG, JPG o WebP reales.");return Map.of();}
        Path root=photosRoot();Files.createDirectories(root);String stored=UUID.randomUUID()+"."+type;Path path=root.resolve(stored);
        try{Files.write(path,content,StandardOpenOption.CREATE_NEW);
            db.update("UPDATE students SET photo_path=? WHERE id=?",stored,id);
            audit(u,student.get("site"),"ACTUALIZAR_FOTO","estudiante:"+id,"Fotografía guardada");
            String older=txt(student.get("photo_path"));
            // No borrar aquí el archivo anterior: podría existir una transacción sin confirmar.
            return Map.of("student_id",id,"photo_url","/api/students/"+id+"/photo");
        }catch(Exception ex){Files.deleteIfExists(path);throw ex;}
    }
    @GetMapping("/students/{id}/photo")
    public ResponseEntity<byte[]> studentPhoto(@PathVariable long id,HttpServletRequest req) throws Exception {
        var student=studentForPhoto(id,actor(req,false),false);String stored=txt(student.get("photo_path"));
        if(stored.isEmpty()){
            var photos=db.queryForList("SELECT p.jpeg FROM portraits p JOIN enrollments e ON e.id=p.enrollment_id WHERE e.student_id=? AND e.status='VALIDADA' AND e.revoked=0 ORDER BY e.id DESC LIMIT 1",byte[].class,id);
            if(!photos.isEmpty())return ResponseEntity.ok().contentType(MediaType.IMAGE_JPEG).cacheControl(org.springframework.http.CacheControl.noStore()).body(photos.get(0));
        }
        if(!stored.matches("[a-f0-9-]{36}\\.(png|jpg|webp)"))fail(HttpStatus.NOT_FOUND,"Fotografía todavía no registrada.");
        Path file=photosRoot().resolve(stored);if(!Files.isRegularFile(file))fail(HttpStatus.NOT_FOUND,"No se encontró el archivo de la fotografía.");
        String type=stored.endsWith(".png")?"image/png":stored.endsWith(".webp")?"image/webp":"image/jpeg";
        return ResponseEntity.ok().header(HttpHeaders.CONTENT_TYPE,type).cacheControl(org.springframework.http.CacheControl.noStore()).body(Files.readAllBytes(file));
    }
    @GetMapping("/students/archived")
    public List<Map<String,Object>> archived(HttpServletRequest req){
        var u=actor(req,false);AuthService.role(u,AccessRules.ADMIN);
        return db.queryForList("SELECT id,code,dni,first_name,last_name,site,archived_at,archive_reason FROM students WHERE archived_at IS NOT NULL ORDER BY archived_at DESC LIMIT 150");
    }
    @PostMapping("/students/{id}/archive") @Transactional
    public Map<String,Object> archive(@PathVariable long id,@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=actor(req,true);AuthService.role(u,AccessRules.ADMIN);
        var s=one("SELECT id,code,site,archived_at FROM students WHERE id=?",id);
        if(s==null)fail(HttpStatus.NOT_FOUND,"Estudiante inexistente");
        if(s.get("archived_at")!=null)fail(HttpStatus.CONFLICT,"El expediente ya está archivado.");
        if(!txt(s.get("code")).equals(required(p,"confirm_code",60)))bad("Confirma el código exacto del alumno.");
        String reason=required(p,"reason",500);
        db.update("UPDATE students SET archived_at=?,archive_reason=? WHERE id=? AND archived_at IS NULL",now(),reason,id);
        db.update("UPDATE users SET state='INACTIVO' WHERE student_id=?",id);
        db.update("DELETE FROM sessions WHERE user_id IN (SELECT id FROM users WHERE student_id=?)",id);
        db.update("UPDATE cards SET revoked=1 WHERE student_id=?",id);
        db.update("UPDATE enrollments SET revoked=1 WHERE student_id=?",id);
        audit(u,s.get("site"),"ARCHIVAR_ESTUDIANTE","estudiante:"+id,"Baja lógica con motivo registrado");
        return Map.of("id",id,"archived",true);
    }
    @PostMapping("/students/{id}/restore") @Transactional
    public Map<String,Object> restore(@PathVariable long id,HttpServletRequest req){
        var u=actor(req,true);AuthService.role(u,AccessRules.ADMIN);
        if(db.update("UPDATE students SET archived_at=NULL,archive_reason='' WHERE id=? AND archived_at IS NOT NULL",id)!=1)
            fail(HttpStatus.CONFLICT,"No existe un expediente archivado con ese ID.");
        // Solo la ficha: las sesiones, matrículas y credenciales no se reactivan automáticamente.
        audit(u,db.queryForObject("SELECT site FROM students WHERE id=?",String.class,id),"RESTAURAR_EXPEDIENTE","estudiante:"+id,"Sin reactivar cuenta o matrícula");
        return Map.of("id",id,"restored",true,"access_reactivated",false);
    }
    private Map<String,Object> enrollment(long id){
        var e=one("SELECT e.id,e.student_id,e.cycle_id,e.classroom_id,e.status,e.created_by,e.created_role,e.revoked,s.site,s.archived_at FROM enrollments e JOIN students s ON s.id=e.student_id WHERE e.id=?",id);
        if(e==null)fail(HttpStatus.NOT_FOUND,"Matrícula inexistente");return e;
    }
    @PostMapping("/enrollments/{id}/observe") @Transactional
    public Map<String,Object> observe(@PathVariable long id,@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=actor(req,true);AuthService.role(u,AccessRules.SECRETARIA);var e=enrollment(id);inSite(u,e.get("site"));
        if(!AccessRules.AUXILIAR.equals(e.get("created_role"))||!"PENDIENTE DE VALIDACIÓN".equals(e.get("status")))
            fail(HttpStatus.CONFLICT,"Solo se pueden observar matrículas pendientes del Auxiliar.");
        String note=required(p,"reason",500);
        // RECHAZADA se utiliza por compatibilidad con el CHECK del esquema SQLite anterior.
        db.update("UPDATE enrollments SET status='RECHAZADA',validation_note=?,observed_at=? WHERE id=?",note,now(),id);
        audit(u,e.get("site"),"OBSERVAR_MATRICULA","matricula:"+id,"Se registró motivo de subsanación");
        return Map.of("id",id,"display_status","OBSERVADA","reason",note);
    }
    @PostMapping("/enrollments/{id}/resubmit") @Transactional
    public Map<String,Object> resubmit(@PathVariable long id,HttpServletRequest req){
        var u=actor(req,true);AuthService.role(u,AccessRules.AUXILIAR);var e=enrollment(id);inSite(u,e.get("site"));
        if(number(e.get("created_by"))!=number(u.get("id"))||!"RECHAZADA".equals(e.get("status"))||AuthService.isTrue(e.get("revoked")))
            fail(HttpStatus.FORBIDDEN,"Solo puedes reenviar tus propias matrículas observadas y vigentes.");
        EnrollmentCapacity.requireVacancy(db, number(e.get("cycle_id")), number(e.get("classroom_id")));
        db.update("UPDATE enrollments SET status='PENDIENTE DE VALIDACIÓN' WHERE id=?",id);
        audit(u,e.get("site"),"REENVIAR_MATRICULA","matricula:"+id,"Se reenvió a Secretaría");
        return Map.of("id",id,"status","PENDIENTE DE VALIDACIÓN");
    }
    @PostMapping("/enrollments/{id}/annul") @Transactional
    public Map<String,Object> annul(@PathVariable long id,@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=actor(req,true);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);var e=enrollment(id);inSite(u,e.get("site"));
        String reason=required(p,"reason",500);
        if("ANULADA".equals(e.get("status")))fail(HttpStatus.CONFLICT,"Matrícula anulada anteriormente.");
        db.update("UPDATE enrollments SET status='ANULADA',revoked=1,validation_note=? WHERE id=?",reason,id);
        db.update("UPDATE cards SET revoked=1 WHERE student_id=?",e.get("student_id"));
        audit(u,e.get("site"),"ANULAR_MATRICULA","matricula:"+id,"Motivo registrado");return Map.of("id",id,"status","ANULADA");
    }
    @GetMapping("/billing")
    public List<Map<String,Object>> billing(HttpServletRequest req,@RequestParam(defaultValue="") String site){
        var u=actor(req,false);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA,AccessRules.ESTUDIANTE);
        String scope=AccessRules.ESTUDIANTE.equals(u.get("role"))?"":AuthService.scope(u,site);
        StringBuilder q=new StringBuilder("SELECT b.id,b.enrollment_id,b.month_number,b.amount_cents,b.paid_cents,b.scholarship,e.status,s.code,s.first_name,s.last_name,s.site FROM billing_periods b JOIN enrollments e ON e.id=b.enrollment_id JOIN students s ON s.id=e.student_id WHERE 1=1");
        List<Object> args=new ArrayList<>();
        if(AccessRules.ESTUDIANTE.equals(u.get("role"))){q.append(" AND e.student_id=?");args.add(u.get("student_id"));}
        else if(!scope.isBlank()){q.append(" AND s.site=?");args.add(scope);}
        q.append(" ORDER BY b.id DESC LIMIT 150");return db.queryForList(q.toString(),args.toArray());
    }
    @GetMapping("/public/timetable")
    public List<Map<String,Object>> publicTimetable(){
        return db.queryForList("""
            SELECT DISTINCT h.audience,c.site,c.modality,c.start_date,c.end_date,r.shift,h.weekday,h.start_time,h.end_time,h.course
            FROM schedules h JOIN cycles c ON c.id=h.cycle_id JOIN classrooms r ON r.id=h.classroom_id
            WHERE h.published=1 AND c.status='ACTIVO' AND c.end_date>=? AND r.active=1
            ORDER BY c.start_date,h.weekday,h.start_time
            """,LocalDate.now(ZoneId.of("America/Lima")).toString());
    }

    private String scheduleSite(Map<String,Object> u,long cycle,long room){
        AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);
        var match=one("""
            SELECT c.site FROM cycles c JOIN classrooms r ON r.site=c.site AND r.modality=c.modality
            WHERE c.id=? AND r.id=? AND c.status='ACTIVO' AND r.active=1
            """,cycle,room);
        if(match==null)bad("Selecciona un ciclo y un salón compatibles.");
        inSite(u,match.get("site"));
        return txt(match.get("site"));
    }

    @GetMapping("/timetable")
    public List<Map<String,Object>> timetable(@RequestParam long cycle,@RequestParam long room,HttpServletRequest req){
        scheduleSite(actor(req,false),cycle,room);
        return db.queryForList("""
            SELECT h.id,h.weekday,h.start_time,h.end_time,h.course,t.name AS teacher,h.published,h.audience
            FROM schedules h JOIN teachers t ON t.id=h.teacher_id WHERE h.cycle_id=? AND h.classroom_id=?
            UNION ALL SELECT NULL,weekday,start_time,end_time,course,NULL,0,NULL FROM timetable_drafts
            WHERE cycle_id=? AND classroom_id=? ORDER BY weekday,start_time
            """,cycle,room,cycle,room);
    }

    record Slot(int day,String start,String end,String course,String previous,Long teacher) {}
    record Week(long cycle,long room,Long teacher,boolean publish,String audience,List<Slot> slots) {}

    private void validatePeriod(String start,String end,String modality){
        boolean early=List.of("Primaria","Secundaria","COAR").contains(modality);
        String pauseStart=early?"10:00":"11:00", pauseEnd=early?"10:20":"11:20";
        if(start.compareTo(pauseEnd)<0 && end.compareTo(pauseStart)>0)
            bad("Receso de "+pauseStart+" a "+pauseEnd+" a. m.");
        if("Preuniversitario".equals(modality) && end.compareTo("13:20")>0 &&
            (start.compareTo("15:30")<0 || end.compareTo("17:30")>0))
            bad("Seminario de 3:30 a 5:30 p. m.");
    }

    @PostMapping("/timetable") @Transactional
    public Map<String,Object> saveWeek(@RequestBody Week week,HttpServletRequest req){
        var u=actor(req,true);
        String site=scheduleSite(u,week.cycle(),week.room());
        if(week.slots()==null||week.slots().isEmpty()||week.slots().size()>100)bad("Revisa los bloques.");
        if(week.publish()&&week.teacher()==null&&week.slots().stream().noneMatch(slot->slot!=null&&slot.teacher()!=null))bad("Asigna un docente antes de publicar.");
        String audience=txt(week.audience());
        if(!audience.isBlank()){
            String modality=db.queryForObject("SELECT modality FROM cycles WHERE id=?",String.class,week.cycle());
            boolean valid=switch(modality){
                case "Primaria" -> audience.matches("[1-6][.]º");
                case "Secundaria" -> audience.matches("[1-5][.]º");
                case "Preuniversitario" -> AcademicCatalog.INSTITUTIONAL_AREAS.contains(audience);
                default -> false;
            };
            if(!valid)bad("Grado o área incompatible con el ciclo.");
        }
        String program=db.queryForObject("SELECT modality FROM cycles WHERE id=?",String.class,week.cycle());
        for(Slot slot:week.slots()){
            if(slot==null||slot.day()<0||slot.day()>6||slot.course()==null||slot.course().length()>120)
                bad("Revisa el día y el curso.");
            try{
                if(slot.start().length()!=5||slot.end().length()!=5||!LocalTime.parse(slot.start()).isBefore(LocalTime.parse(slot.end())))
                    bad("Intervalo inválido.");
            }catch(java.time.format.DateTimeParseException|NullPointerException ex){bad("Hora inválida.");}
            if(!slot.course().isBlank())validatePeriod(slot.start(),slot.end(),program);
            var prior=one("SELECT course FROM timetable_drafts WHERE cycle_id=? AND classroom_id=? AND weekday=? AND start_time=?",
                    week.cycle(),week.room(),slot.day(),slot.start());
            if(!Objects.equals(prior==null?"":txt(prior.get("course")),txt(slot.previous())))
                fail(HttpStatus.CONFLICT,"El horario cambió. Actualiza la página antes de continuar.");
            db.update("DELETE FROM timetable_drafts WHERE cycle_id=? AND classroom_id=? AND weekday=? AND start_time=?",
                    week.cycle(),week.room(),slot.day(),slot.start());
            if(slot.course().isBlank())continue;
            var occupied=one("""
                SELECT course FROM schedules WHERE cycle_id=? AND classroom_id=? AND weekday=? AND start_time<? AND end_time>?
                UNION ALL SELECT course FROM timetable_drafts WHERE cycle_id=? AND classroom_id=? AND weekday=? AND start_time<? AND end_time>?
                """,week.cycle(),week.room(),slot.day(),slot.end(),slot.start(),week.cycle(),week.room(),slot.day(),slot.end(),slot.start());
            if(occupied!=null)fail(HttpStatus.CONFLICT,"Bloque ocupado por "+occupied.get("course")+" a las "+slot.start()+".");
            Long assignedTeacher=slot.teacher()!=null?slot.teacher():week.teacher();
            if(assignedTeacher==null){
                db.update("INSERT INTO timetable_drafts VALUES (?,?,?,?,?,?)",week.cycle(),week.room(),slot.day(),slot.start(),slot.end(),slot.course().strip());
            }else{
                var result=schedule(Map.of("cycle_id",week.cycle(),"classroom_id",week.room(),"teacher_id",assignedTeacher,
                        "course",slot.course(),"weekday",slot.day(),"start_time",slot.start(),"end_time",slot.end(),"blocks",1),req);
                db.update("UPDATE schedules SET published=?,audience=? WHERE id=?",week.publish()?1:0,audience,result.get("id"));
            }
        }
        audit(u,site,"GUARDAR_HORARIO","ciclo:"+week.cycle(),"Salón "+week.room()+" · Bloques "+week.slots().size());
        return Map.of("count",week.slots().size());
    }

    @PostMapping("/schedules/{id}/visibility") @Transactional
    public Map<String,Object> visibility(@PathVariable long id,@RequestBody Map<String,Object> body,HttpServletRequest req){
        var u=actor(req,true);
        var row=one("SELECT cycle_id,classroom_id FROM schedules WHERE id=?",id);
        if(row==null)bad("Bloque inexistente.");
        String site=scheduleSite(u,number(row.get("cycle_id")),number(row.get("classroom_id")));
        boolean visible=Boolean.TRUE.equals(body.get("published"));
        db.update("UPDATE schedules SET published=? WHERE id=?",visible?1:0,id);
        audit(u,site,"VISIBILIDAD_HORARIO","horario:"+id,visible?"Público":"Interno");
        return Map.of("published",visible);
    }
    @PostMapping("/schedules") @Transactional
    public Map<String,Object> schedule(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=actor(req,true);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);
        long cycle=number(p.get("cycle_id")),room=number(p.get("classroom_id")),teacher=number(p.get("teacher_id"));
        var c=one("SELECT id,site,modality,status,start_date,end_date FROM cycles WHERE id=?",cycle);
        var r=one("SELECT site,modality,active,name,shift FROM classrooms WHERE id=?",room);
        var t=one("SELECT sites FROM teachers WHERE id=?",teacher);
        if(c==null||r==null||t==null)bad("Ciclo, salón o docente inválido.");
        inSite(u,c.get("site"));String place=txt(c.get("site"));
        if(!place.equals(txt(r.get("site")))||!txt(c.get("modality")).equals(txt(r.get("modality")))||!AuthService.isTrue(r.get("active")))bad("Salón incompatible con el ciclo.");
        if(!txt(t.get("sites")).contains("\""+place+"\""))bad("El docente no está asignado a esta sede.");
        int weekday=integer(p.get("weekday"),0,6),blocks=integer(p.get("blocks"),1,12);
        String start=required(p,"start_time",5),end=required(p,"end_time",5),course=required(p,"course",120);
        try{if(!LocalTime.parse(start).isBefore(LocalTime.parse(end)))bad("La hora final debe ser posterior.");}catch(Exception e){bad("Horario inválido, usa HH:mm.");}
        validatePeriod(start,end,txt(c.get("modality")));
        if(one("""
                SELECT course FROM timetable_drafts WHERE cycle_id=? AND classroom_id=? AND weekday=?
                AND start_time<? AND end_time>?
                """,cycle,room,weekday,end,start)!=null)fail(HttpStatus.CONFLICT,"Hay un borrador en esa franja. Revísalo en el horario semanal.");
        Integer overlaps=db.queryForObject("""
                SELECT COUNT(*) FROM schedules h JOIN classrooms r ON r.id=h.classroom_id JOIN cycles prior ON prior.id=h.cycle_id
                WHERE prior.start_date<=? AND prior.end_date>=? AND h.weekday=? AND h.start_time<? AND h.end_time>?
                  AND (h.teacher_id=? OR (r.site=? AND (h.classroom_id=?
                       OR (r.name=? COLLATE NOCASE AND (UPPER(r.shift)='COMPLETO' OR ?='COMPLETO')))))
                """,Integer.class,c.get("end_date"),c.get("start_date"),weekday,end,start,teacher,place,room,r.get("name"),r.get("shift"));
        if(overlaps!=null&&overlaps>0)fail(HttpStatus.CONFLICT,"Cruce con otro curso del docente o salón.");
        long id=insert("INSERT INTO schedules(cycle_id,classroom_id,teacher_id,course,weekday,start_time,end_time,blocks) VALUES (?,?,?,?,?,?,?,?)",cycle,room,teacher,course,weekday,start,end,blocks);
        audit(u,place,"ASIGNAR_HORARIO","horario:"+id,"Horarios validados sin cruces");return Map.of("id",id);
    }
    @GetMapping("/payroll/my")
    public List<Map<String,Object>> payroll(HttpServletRequest req){
        var u=actor(req,false);AuthService.role(u,AccessRules.DOCENTE);
        return db.queryForList("SELECT c.name AS cycle,r.site,COUNT(h.id) AS sesiones_semanales,COALESCE(SUM(h.blocks),0) AS bloques_semanales,t.rate_cents,COALESCE(SUM(h.blocks),0)*t.rate_cents AS pago_estimado_semanal_cents FROM teachers t JOIN schedules h ON h.teacher_id=t.id JOIN cycles c ON c.id=h.cycle_id JOIN classrooms r ON r.id=h.classroom_id WHERE t.id=? GROUP BY c.id,r.site,t.rate_cents",u.get("teacher_id"));
    }
    @PostMapping("/exercises") @Transactional
    public Map<String,Object> exercise(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=actor(req,true);AuthService.role(u,AccessRules.DOCENTE);
        String answer=required(p,"answer",1).toUpperCase(Locale.ROOT);
        if(!Set.of("A","B","C","D","E").contains(answer))bad("Clave válida: A, B, C, D o E.");
        long id=insert("INSERT INTO exercise_bank(teacher_id,site,modality,area,course,statement,alternative_a,alternative_b,alternative_c,alternative_d,alternative_e,answer,explanation,created_at) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
          u.get("teacher_id"),u.get("site"),required(p,"modality",70),get(p,"area",70),required(p,"course",120),required(p,"statement",3000),required(p,"A",600),required(p,"B",600),required(p,"C",600),required(p,"D",600),required(p,"E",600),answer,required(p,"explanation",3000),now());
        audit(u,u.get("site"),"CREAR_EJERCICIO","ejercicio:"+id,"Banco docente no oficial");return Map.of("id",id);
    }
    @GetMapping("/exercises/my")
    public List<Map<String,Object>> exercises(HttpServletRequest req){
        var u=actor(req,false);AuthService.role(u,AccessRules.DOCENTE);
        return db.queryForList("SELECT id,modality,area,course,statement,alternative_a,alternative_b,alternative_c,alternative_d,alternative_e,answer,explanation,created_at FROM exercise_bank WHERE teacher_id=? ORDER BY id DESC LIMIT 150",u.get("teacher_id"));
    }
    @GetMapping("/goals/my")
    public List<Map<String,Object>> goals(HttpServletRequest req){
        var u=actor(req,false);AuthService.role(u,AccessRules.ESTUDIANTE);
        return db.queryForList("SELECT g.cycle_id,c.name,g.goal_score,g.updated_at FROM academic_goals g JOIN cycles c ON c.id=g.cycle_id WHERE g.student_id=? ORDER BY g.id DESC",u.get("student_id"));
    }
    @PostMapping("/goals/my") @Transactional
    public Map<String,Object> setGoal(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=actor(req,true);AuthService.role(u,AccessRules.ESTUDIANTE);
        long cycleId=number(p.get("cycle_id"));double goal;
        try{goal=Double.parseDouble(txt(p.get("goal_score")));}catch(Exception e){bad("Meta académica inválida.");return Map.of();}
        if(!Double.isFinite(goal)||goal<=0||goal>5000)bad("La meta debe estar entre 1 y 5000 puntos.");
        Integer valid=db.queryForObject("SELECT COUNT(*) FROM enrollments WHERE student_id=? AND cycle_id=? AND status='VALIDADA' AND revoked=0",Integer.class,u.get("student_id"),cycleId);
        if(valid==null||valid==0)fail(HttpStatus.FORBIDDEN,"Solo puedes fijar metas en tus ciclos validados.");
        db.update("INSERT INTO academic_goals(student_id,cycle_id,goal_score,updated_at) VALUES (?,?,?,?) ON CONFLICT(student_id,cycle_id) DO UPDATE SET goal_score=excluded.goal_score,updated_at=excluded.updated_at",u.get("student_id"),cycleId,goal,now());
        audit(u,u.get("site"),"ACTUALIZAR_META","ciclo:"+cycleId,"Meta individual actualizada");
        return Map.of("cycle_id",cycleId,"goal_score",goal);
    }
    private Path filesRoot(){String root=System.getenv("PREU_DATA_DIR");if(root==null||root.isBlank())root="datos";return Path.of(root).toAbsolutePath().normalize().resolve("materiales");}
    @PostMapping(value="/materials",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public Map<String,Object> upload(@RequestParam("file") MultipartFile file,@RequestParam String title,
            @RequestParam String course,@RequestParam(defaultValue="") String topic,
            @RequestParam(defaultValue="GUIA") String kind,@RequestParam(defaultValue="") String area,
            @RequestParam long cycle_id,@RequestParam(required=false) Long replaces_id,HttpServletRequest req) throws Exception {
        var actor=actor(req,true);
        AuthService.role(actor,AccessRules.DOCENTE);
        var cycle=one("SELECT site,modality FROM cycles WHERE id=?",cycle_id);
        if(cycle==null)bad("Ciclo inexistente.");
        inSite(actor,cycle.get("site"));
        if(one("SELECT 1 FROM schedules WHERE cycle_id=? AND teacher_id=? LIMIT 1",cycle_id,actor.get("teacher_id"))==null){
            fail(HttpStatus.FORBIDDEN,"Solo puedes enviar material de un ciclo que tienes asignado.");
        }
        String modality=txt(cycle.get("modality"));
        if(!Set.of("PREUNIVERSITARIO","COAR").contains(modality.toUpperCase(Locale.ROOT)))bad("La biblioteca está disponible para Preuniversitario y COAR.");
        String targetArea=area.strip();
        if(modality.equalsIgnoreCase("COAR"))targetArea="";
        else if(!Set.of("Ingenierías","Biomédicas","Sociales").contains(targetArea))bad("Selecciona el área de Preuniversitario.");
        if(title.isBlank()||title.length()>140||course.isBlank()||course.length()>100||topic.length()>150||kind.length()>40)bad("Revisa los datos del material.");
        if(replaces_id!=null){
            var previous=libraryItem(replaces_id);
            if(number(previous.get("created_by"))!=number(actor.get("id")))fail(HttpStatus.FORBIDDEN,"Solo puedes reemplazar tus propios materiales.");
            if(number(previous.get("cycle_id"))!=cycle_id||!"APROBADO".equals(previous.get("review_status")))fail(HttpStatus.CONFLICT,"El reemplazo debe corresponder al mismo ciclo y a un material aprobado.");
            if(one("SELECT id FROM materials WHERE replaces_id=? AND review_status='PENDIENTE'",replaces_id)!=null)fail(HttpStatus.CONFLICT,"Este material ya tiene un reemplazo pendiente.");
        }

        String original=txt(file.getOriginalFilename());
        if(file.isEmpty()||file.getSize()>MAX_PDF_BYTES||original.length()>200||!original.toLowerCase(Locale.ROOT).endsWith(".pdf")){
            bad("Selecciona un PDF de hasta 100 MB.");
        }
        Path dir=filesRoot();
        Files.createDirectories(dir);
        String stored=UUID.randomUUID()+".pdf";
        Path destination=dir.resolve(stored);
        try(var input=file.getInputStream()){
            byte[] signature=input.readNBytes(5);
            if(!Arrays.equals(signature,"%PDF-".getBytes(StandardCharsets.US_ASCII)))bad("El archivo no tiene una cabecera PDF válida.");
            try(var output=Files.newOutputStream(destination,StandardOpenOption.CREATE_NEW)){
                output.write(signature);
                input.transferTo(output);
            }
            long id=insert("""
                    INSERT INTO materials(cycle_id,area,course,title,filename,stored_path,created_by,at,topic,kind,modality,site,review_status,replaces_id)
                    VALUES (?,?,?,?,?,?,?,?,?,?,?,?,'PENDIENTE',?)
                    """,cycle_id,targetArea,course.strip(),title.strip(),original,stored,actor.get("id"),now(),topic,kind,modality,cycle.get("site"),replaces_id);
            audit(actor,cycle.get("site"),"ENVIAR_MATERIAL","material:"+id,"Pendiente de revisión");
            if(TransactionSynchronizationManager.isSynchronizationActive()){
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
                    @Override public void afterCompletion(int status){
                        if(status==STATUS_ROLLED_BACK){
                            try{Files.deleteIfExists(destination);}catch(java.io.IOException ex){
                                System.getLogger(InstitutionalModulesController.class.getName())
                                        .log(System.Logger.Level.WARNING,"No se pudo eliminar un archivo revertido",ex);
                            }
                        }
                    }
                });
            }
            return Map.of("id",id,"review_status","PENDIENTE");
        }catch(Exception ex){
            Files.deleteIfExists(destination);
            throw ex;
        }
    }

    private static final String LIBRARY_MEMBERSHIP="""
            EXISTS (SELECT 1 FROM enrollments e JOIN students s ON s.id=e.student_id
              WHERE e.cycle_id=m.cycle_id AND e.student_id=? AND e.status='VALIDADA'
                AND e.revoked=0 AND s.archived_at IS NULL AND s.site=c.site
                AND (UPPER(c.modality)='COAR' OR m.area='' OR LOWER(TRIM(m.area))=LOWER(TRIM(s.area))))
            """;
    private static final String STUDENT_LIBRARY_FILTER="""
            AND m.review_status='APROBADO' AND LOWER(m.filename) LIKE '%.pdf'
            AND UPPER(c.modality) IN ('PREUNIVERSITARIO','COAR') AND
            """;

    @GetMapping("/materials")
    public List<Map<String,Object>> materials(HttpServletRequest req){
        var actor=actor(req,false);
        String columns="SELECT m.id,m.title,m.course,m.topic,m.kind,m.filename,m.at,m.area,c.modality,c.name AS cycle,c.site,m.review_status,m.review_note,m.cycle_id,m.replaces_id";
        String base=columns+" FROM materials m JOIN cycles c ON c.id=m.cycle_id WHERE 1=1 ";
        String order=" ORDER BY (m.review_status='PENDIENTE') DESC,m.id DESC LIMIT 150";
        if(AccessRules.ESTUDIANTE.equals(actor.get("role")))return db.queryForList(base+STUDENT_LIBRARY_FILTER+LIBRARY_MEMBERSHIP+order,actor.get("student_id"));
        if(AccessRules.DOCENTE.equals(actor.get("role")))return db.queryForList(base+"AND m.created_by=?"+order,actor.get("id"));
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String site=AuthService.scope(actor,"");
        return site.isBlank()?db.queryForList(base+order):db.queryForList(base+"AND c.site=?"+order,site);
    }

    private Map<String,Object> libraryItem(long id){
        var material=one("SELECT m.*,c.site AS cycle_site FROM materials m JOIN cycles c ON c.id=m.cycle_id WHERE m.id=?",id);
        if(material==null)fail(HttpStatus.NOT_FOUND,"Material inexistente.");
        return material;
    }

    @PostMapping("/materials/{id}/review") @Transactional
    public Map<String,Object> reviewMaterial(@PathVariable long id,@RequestBody Map<String,Object> body,HttpServletRequest req){
        var actor=actor(req,true);
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
        var material=libraryItem(id);
        inSite(actor,material.get("cycle_site"));
        String decision=required(body,"decision",20);
        if(!Set.of("APROBADO","RECHAZADO").contains(decision))bad("Decisión de revisión inválida.");
        String note=get(body,"reason",500);
        if("RECHAZADO".equals(decision)&&note.isBlank())bad("Indica el motivo del rechazo.");
        int updated=db.update("""
                UPDATE materials SET review_status=?,reviewed_by=?,reviewed_at=?,review_note=?
                WHERE id=? AND review_status='PENDIENTE'
                """,decision,actor.get("id"),now(),note,id);
        if(updated!=1)fail(HttpStatus.CONFLICT,"El material ya fue revisado.");
        if("APROBADO".equals(decision)&&material.get("replaces_id")!=null){
            int replaced=db.update("UPDATE materials SET review_status='REEMPLAZADO' WHERE id=? AND review_status='APROBADO'",material.get("replaces_id"));
            if(replaced!=1)fail(HttpStatus.CONFLICT,"La versión anterior dejó de estar disponible.");
        }
        audit(actor,material.get("cycle_site"),"REVISAR_MATERIAL","material:"+id,decision);
        return Map.of("id",id,"review_status",decision);
    }

    @GetMapping("/materials/{id}/download")
    public ResponseEntity<Resource> download(@PathVariable long id,HttpServletRequest req) throws Exception {
        var actor=actor(req,false);
        var material=libraryItem(id);
        String role=txt(actor.get("role"));
        if(AccessRules.ESTUDIANTE.equals(role)){
            var allowed=one("SELECT m.id FROM materials m JOIN cycles c ON c.id=m.cycle_id WHERE m.id=? "+
                    STUDENT_LIBRARY_FILTER+LIBRARY_MEMBERSHIP,id,actor.get("student_id"));
            if(allowed==null)fail(HttpStatus.FORBIDDEN,"Material fuera de tu biblioteca.");
        }else if(AccessRules.DOCENTE.equals(role)){
            if(number(actor.get("id"))!=number(material.get("created_by")))fail(HttpStatus.FORBIDDEN,"Solo tus materiales.");
        }else{
            AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
            inSite(actor,material.get("cycle_site"));
        }
        String stored=txt(material.get("stored_path"));
        if(!stored.matches("[a-f0-9-]{36}\\.(pdf|docx?|pptx?|txt|png|jpe?g|webp)"))fail(HttpStatus.NOT_FOUND,"Archivo fuera del almacenamiento institucional.");
        Path path=filesRoot().resolve(stored);
        if(!Files.isRegularFile(path,LinkOption.NOFOLLOW_LINKS))fail(HttpStatus.NOT_FOUND,"Archivo ausente del almacenamiento institucional.");
        String filename=txt(material.get("filename")).replaceAll("[\\r\\n\"\\\\]","_");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,ContentDisposition.attachment().filename(filename,StandardCharsets.UTF_8).build().toString())
                .contentType(stored.endsWith(".pdf")?MediaType.APPLICATION_PDF:MediaType.APPLICATION_OCTET_STREAM)
                .contentLength(Files.size(path)).body(new FileSystemResource(path));
    }
    private boolean validPromo(String id){
        return id!=null && id.matches("[a-f0-9-]{36}[.]mp4") && Files.isRegularFile(filesRoot().resolve(id),LinkOption.NOFOLLOW_LINKS);
    }
    private Map<String,String> promos(){
        Map<String,String> result=new LinkedHashMap<>();
        for(var row:db.queryForList("SELECT key,value FROM settings WHERE site='' AND (key='PROMO_MP4' OR key LIKE 'PROMO_VIDEO:%') ORDER BY key")){
            String key=txt(row.get("key")), value=txt(row.get("value"));
            String id=key.equals("PROMO_MP4")?value:key.substring("PROMO_VIDEO:".length());
            if(validPromo(id))result.put(id,key.equals("PROMO_MP4")?"Video institucional anterior":value);
        }
        return result;
    }
    private List<Map<String,Object>> coverImages(){
        var result=new ArrayList<Map<String,Object>>();
        for(var row:db.queryForList("SELECT key,value FROM settings WHERE site='' AND key LIKE 'COVER_IMAGE:%' ORDER BY key")){
            String id=txt(row.get("key")).substring(12);
            if(id.matches("[a-f0-9-]{36}[.]jpg") && Files.isRegularFile(filesRoot().resolve(id),LinkOption.NOFOLLOW_LINKS))
                result.add(Map.of("id",id,"title",txt(row.get("value")),"src","/api/public/cover-image/"+id));
        }
        return result;
    }
    @GetMapping("/cover-images")
    public List<Map<String,Object>> listCoverImages(HttpServletRequest req){
        AuthService.role(actor(req,false),AccessRules.ADMIN);return coverImages();
    }
    @GetMapping("/public/cover-image/{id}")
    public ResponseEntity<Resource> coverImage(@PathVariable String id){
        if(coverImages().stream().noneMatch(r->id.equals(r.get("id"))))return ResponseEntity.notFound().build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options","nosniff")
            .contentType(MediaType.IMAGE_JPEG).body(new FileSystemResource(filesRoot().resolve(id)));
    }
    @PostMapping("/cover-images") @Transactional(rollbackFor=Exception.class)
    public Map<String,Object> uploadCoverImage(HttpServletRequest req,@RequestParam("file") MultipartFile file,@RequestParam("title") String title)throws java.io.IOException{
        var user=actor(req,true);AuthService.role(user,AccessRules.ADMIN);
        title=title.strip();if(title.isEmpty()||title.length()>120)bad("Escribe un título de 1 a 120 caracteres.");
        String id=storeImage(file);
        db.update("INSERT INTO settings(key,site,value) VALUES (?,'',?)","COVER_IMAGE:"+id,title);
        audit(user,"","PUBLICAR_IMAGEN","portada",id);return Map.of("id",id);
    }
    @PutMapping("/cover-images/{id}") @Transactional
    public Map<String,Object> renameCoverImage(HttpServletRequest req,@PathVariable String id,@RequestBody Map<String,Object> body){
        var user=actor(req,true);AuthService.role(user,AccessRules.ADMIN);String title=required(body,"title",120);
        if(db.update("UPDATE settings SET value=? WHERE site='' AND key=?",title,"COVER_IMAGE:"+id)==0)fail(HttpStatus.NOT_FOUND,"Imagen no encontrada.");
        audit(user,"","EDITAR_IMAGEN","portada",id);return Map.of("ok",true);
    }
    @DeleteMapping("/cover-images/{id}") @Transactional
    public Map<String,Object> removeCoverImage(HttpServletRequest req,@PathVariable String id){
        var user=actor(req,true);AuthService.role(user,AccessRules.ADMIN);
        if(coverImages().stream().noneMatch(r->id.equals(r.get("id"))))fail(HttpStatus.NOT_FOUND,"Imagen no encontrada.");
        db.update("DELETE FROM settings WHERE site='' AND key=?","COVER_IMAGE:"+id);
        audit(user,"","RETIRAR_IMAGEN","portada",id);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){public void afterCommit(){deletePromoFile(filesRoot().resolve(id));}});
        return Map.of("ok",true);
    }
    @PostMapping("/cards/staff/{id}") @Transactional(rollbackFor=Exception.class)
    public Map<String,Boolean> staffProfile(@PathVariable long id,@RequestParam("name") String name,
            @RequestParam(value="file",required=false) MultipartFile file,@RequestParam(defaultValue="false") boolean clear,HttpServletRequest req) throws java.io.IOException{
        var u=actor(req,true);AuthService.role(u,AccessRules.ADMIN);
        name=name.strip();
        if(name.isBlank()||name.length()>130)bad("Escribe el nombre completo del titular.");
        var found=db.queryForList("SELECT site,card_picture FROM users WHERE id=? AND role IN ('DOCENTE','AUXILIAR') AND deleted_at IS NULL",id);
        if(found.isEmpty())bad("Elige un docente o auxiliar.");
        String prior=txt(found.getFirst().get("card_picture"));
        String next=clear?"":file!=null&&!file.isEmpty()?storeImage(file):prior;
        db.update("UPDATE users SET card_name=?,card_picture=? WHERE id=?",name,next,id);
        if(!prior.equals(next)&&prior.matches("[a-f0-9-]{36}[.]jpg"))
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){public void afterCommit(){deletePromoFile(filesRoot().resolve(prior));}});
        audit(u,found.getFirst().get("site"),"EDITAR_CARNE","usuario:"+id,"Datos de identificación");
        return Map.of("ok",true);
    }
    @GetMapping("/cards/my/photo")
    public ResponseEntity<Resource> staffPhoto(HttpServletRequest req){
        var u=actor(req,false);AuthService.role(u,AccessRules.DOCENTE,AccessRules.AUXILIAR);
        String file=txt(u.get("card_picture"));
        if(!file.matches("[a-f0-9-]{36}[.]jpg")||!Files.isRegularFile(filesRoot().resolve(file),LinkOption.NOFOLLOW_LINKS))
            return ResponseEntity.notFound().build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).contentType(MediaType.IMAGE_JPEG).body(new FileSystemResource(filesRoot().resolve(file)));
    }
    private String storeImage(MultipartFile file) throws java.io.IOException{
        if(file.isEmpty()||file.getSize()>10L*1024*1024)bad("Selecciona una imagen JPG o PNG de hasta 10 MB.");
        java.awt.image.BufferedImage image;
        try(var input=javax.imageio.ImageIO.createImageInputStream(file.getInputStream())){
            if(input==null)throw new ApiProblem(HttpStatus.BAD_REQUEST,"Imagen inválida.");
            var readers=javax.imageio.ImageIO.getImageReaders(input);
            if(!readers.hasNext())throw new ApiProblem(HttpStatus.BAD_REQUEST,"Imagen inválida.");
            var reader=readers.next();
            try{reader.setInput(input,true,true);String format=reader.getFormatName();
                if(!format.equalsIgnoreCase("JPEG")&&!format.equalsIgnoreCase("PNG"))bad("Solo se admiten JPG y PNG.");
                if((long)reader.getWidth(0)*reader.getHeight(0)>24000000L)bad("Imagen demasiado grande: máximo 24 megapíxeles.");
                image=reader.read(0);
            }finally{reader.dispose();}
        }
        double scale=Math.min(1,1920.0/Math.max(image.getWidth(),image.getHeight()));
        var output=new java.awt.image.BufferedImage(Math.max(1,(int)(image.getWidth()*scale)),Math.max(1,(int)(image.getHeight()*scale)),java.awt.image.BufferedImage.TYPE_INT_RGB);
        var g=output.createGraphics();try{g.setColor(java.awt.Color.WHITE);g.fillRect(0,0,output.getWidth(),output.getHeight());g.setRenderingHint(java.awt.RenderingHints.KEY_INTERPOLATION,java.awt.RenderingHints.VALUE_INTERPOLATION_BICUBIC);g.drawImage(image,0,0,output.getWidth(),output.getHeight(),null);}finally{g.dispose();}
        String id=UUID.randomUUID()+".jpg";Files.createDirectories(filesRoot());Path path=filesRoot().resolve(id);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){public void afterCompletion(int status){if(status==STATUS_ROLLED_BACK)deletePromoFile(path);}});
        if(!javax.imageio.ImageIO.write(output,"jpg",path.toFile()))throw new java.io.IOException("No se pudo guardar la imagen.");
        return id;
    }
    private static final Set<String> PROGRAMS=Set.of("Primaria","Secundaria","COAR","Preuniversitario","Dirimencia");
    private Map<String,String> programImages(){
        Map<String,String> photos=new HashMap<>();
        for(var row:db.queryForList("SELECT key,value FROM settings WHERE site='' AND key GLOB 'PROGRAM_IMAGE:*'")){
            String program=txt(row.get("key")).substring("PROGRAM_IMAGE:".length()), id=txt(row.get("value"));
            if(PROGRAMS.contains(program)&&id.matches("[a-f0-9-]{36}[.]jpg")&&Files.isRegularFile(filesRoot().resolve(id),LinkOption.NOFOLLOW_LINKS))
                photos.put(program,"/api/public/program-image/"+id);
        }
        return photos;
    }
    @GetMapping("/public/program-image/{id}")
    public ResponseEntity<Resource> programImage(@PathVariable String id){
        if(!programImages().containsValue("/api/public/program-image/"+id))return ResponseEntity.notFound().build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options","nosniff")
            .contentType(MediaType.IMAGE_JPEG).body(new FileSystemResource(filesRoot().resolve(id)));
    }
    @PostMapping("/program-images/{name}") @Transactional(rollbackFor=Exception.class)
    public Map<String,String> updateProgramImage(@PathVariable String name,HttpServletRequest req,@RequestParam("file") MultipartFile file) throws java.io.IOException{
        var u=actor(req,true);AuthService.role(u,AccessRules.ADMIN);
        if(!PROGRAMS.contains(name))bad("Modalidad inválida.");
        return replaceImage(name,storeImage(file),u);
    }
    @DeleteMapping("/program-images/{name}") @Transactional
    public Map<String,String> resetProgramImage(@PathVariable String name,HttpServletRequest req){
        var u=actor(req,true);AuthService.role(u,AccessRules.ADMIN);
        if(!PROGRAMS.contains(name))bad("Modalidad inválida.");
        return replaceImage(name,"",u);
    }
    private Map<String,String> replaceImage(String name,String id,Map<String,Object> u){
        String key="PROGRAM_IMAGE:"+name;
        var old=db.queryForList("SELECT value FROM settings WHERE key=? AND site=''",String.class,key);
        if(id.isEmpty())db.update("DELETE FROM settings WHERE key=? AND site=''",key);
        else db.update("INSERT INTO settings(key,site,value) VALUES (?,'',?) ON CONFLICT(key,site) DO UPDATE SET value=excluded.value",key,id);
        for(String prior:old)if(prior.matches("[a-f0-9-]{36}[.]jpg"))
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){public void afterCommit(){deletePromoFile(filesRoot().resolve(prior));}});
        audit(u,"",id.isEmpty()?"RESTAURAR_FOTO_PROGRAMA":"PUBLICAR_FOTO_PROGRAMA",name,id);
        return programImages();
    }
    @GetMapping("/public/presentation")
    public Map<String,Object> presentation(){
        var ids=new ArrayList<>(promos().keySet());
        Collections.shuffle(ids);
        return Map.of("video",ids.isEmpty()?"":ids.getFirst(),"videos",ids,"images",coverImages(),"programImages",programImages(),
            "fees",db.queryForList("SELECT site,substr(key,5) AS program,value FROM settings WHERE key LIKE 'FEE:%'"),
            "templates",db.queryForList("SELECT site,key AS name,value FROM settings WHERE key LIKE 'WEEK:%'"));
    }
    @GetMapping("/public/promo")
    public ResponseEntity<Resource> promoStream(@RequestParam(value="v",required=false) String id){
        var published=promos();
        if(id==null)id=published.keySet().stream().findFirst().orElse("");
        if(!published.containsKey(id))return ResponseEntity.notFound().build();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).header("X-Content-Type-Options","nosniff")
            .contentType(MediaType.parseMediaType("video/mp4")).body(new FileSystemResource(filesRoot().resolve(id)));
    }
    @GetMapping("/promotion")
    public List<Map<String,Object>> listPromos(HttpServletRequest req) throws java.io.IOException {
        AuthService.role(actor(req,false),AccessRules.ADMIN);
        var result=new ArrayList<Map<String,Object>>();
        for(var entry:promos().entrySet())result.add(Map.of("id",entry.getKey(),"name",entry.getValue(),"bytes",Files.size(filesRoot().resolve(entry.getKey()))));
        return result;
    }
    @PostMapping("/promotion") @Transactional(rollbackFor=Exception.class)
    public Map<String,Object> uploadPromo(HttpServletRequest req,@RequestParam("file") MultipartFile file)throws java.io.IOException{
        var user=actor(req,true);AuthService.role(user,AccessRules.ADMIN);
        if(file.getSize()>100L*1024*1024||file.getSize()<32)bad("Selecciona un video MP4 de hasta 100 MB.");
        try(var in=file.getInputStream()){
            byte[] header=in.readNBytes(12);
            if(header.length<12||!"ftyp".equals(new String(header,4,4,StandardCharsets.US_ASCII)))bad("Archivo MP4 inválido.");
        }
        String id=UUID.randomUUID()+".mp4";
        String name=txt(file.getOriginalFilename()).replaceAll("[\\p{Cntrl}]"," ");
        if(name.isBlank())name="Video institucional.mp4";
        if(name.length()>180)name=name.substring(0,180);
        Files.createDirectories(filesRoot());
        Path path=filesRoot().resolve(id);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
            public void afterCompletion(int status){if(status==STATUS_ROLLED_BACK)deletePromoFile(path);}
        });
        try(var in=file.getInputStream()){Files.copy(in,path);}
        db.update("INSERT INTO settings(key,site,value) VALUES (?,'',?)","PROMO_VIDEO:"+id,name);
        audit(user,"","PUBLICAR_VIDEO","portada",id);
        return Map.of("ok",true,"id",id);
    }
    @DeleteMapping("/promotion/{id}") @Transactional
    public Map<String,Object> removePromo(HttpServletRequest req,@PathVariable String id){
        var user=actor(req,true);AuthService.role(user,AccessRules.ADMIN);
        if(!promos().containsKey(id))fail(HttpStatus.NOT_FOUND,"Video no encontrado.");
        db.update("DELETE FROM settings WHERE site='' AND (key=? OR (key='PROMO_MP4' AND value=?))","PROMO_VIDEO:"+id,id);
        audit(user,"","RETIRAR_VIDEO","portada",id);
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
            public void afterCommit(){deletePromoFile(filesRoot().resolve(id));}
        });
        return Map.of("ok",true);
    }
    private void deletePromoFile(Path path){
        try{Files.deleteIfExists(path);}catch(java.io.IOException ignored){System.getLogger("PreU").log(System.Logger.Level.WARNING,"No se pudo retirar el archivo de video");}
    }
    @PutMapping("/program-fees") @Transactional
    public Map<String,Object> updateFees(HttpServletRequest request,@RequestBody Map<String,Object> p){
        var user=actor(request,true);
        AuthService.role(user,AccessRules.ADMIN);
        String site=required(p,"site",12),mode=required(p,"mode",30);
        if(!Set.of("PUNO","JULIACA").contains(site)||!Set.of("Primaria","Secundaria","Preuniversitario","COAR","Dirimencia").contains(mode))
            bad("Sede o modalidad inválida.");
        String key="FEE:"+mode;
        if(Boolean.TRUE.equals(p.get("restore"))){
            db.update("DELETE FROM settings WHERE key=? AND site=?",key,site);
            audit(user,site,"RESTAURAR_TARIFAS",mode,"Folleto");
        }else{
            var parts=new ArrayList<String>();
            for(var field:List.of("registration","monthly","cycle")){
                if(!p.containsKey(field))bad("Falta un campo de la tarifa.");
                parts.add(p.get(field)==null?"":String.valueOf(integer(p.get(field),field.equals("monthly")?1:0,100_000_000)));
            }
            var value=String.join(",",parts);
            db.update("INSERT INTO settings(key,site,value) VALUES (?,?,?) ON CONFLICT(key,site) DO UPDATE SET value=excluded.value",key,site,value);
            audit(user,site,"EDITAR_TARIFAS",mode,"Matrícula, mensualidad y ciclo en céntimos · "+value);
        }
        return Map.of("ok",true);
    }

    @PutMapping("/week-config") @Transactional
    public Map<String,Object> weekConfig(HttpServletRequest req,@RequestBody Map<String,Object> p){
        var user=actor(req,true);AuthService.role(user,AccessRules.ADMIN);
        String site=required(p,"site",12),mode=required(p,"mode",30);
        if(!Set.of("PUNO","JULIACA").contains(site)||!Set.of("Primaria","Secundaria","Preuniversitario","COAR","Dirimencia").contains(mode))bad("Sede o modalidad inválida.");
        int start=integer(p.get("start"),7,10),end=integer(p.get("end"),12,13);
        String am=required(p,"am",5),pm=required(p,"pm",5);
        if(!am.matches("[0-4]+")||!pm.matches("[0-4]+"))bad("Selecciona días de clase.");
        if("Preuniversitario".equals(mode))pm="01234";
        String value=start+","+end+","+am+","+pm;
        db.update("INSERT OR REPLACE INTO settings(key,site,value) VALUES (?,?,?)","WEEK:"+mode,site,value);
        audit(user,site,"CONFIGURAR_HORARIO",mode,value);
        return Map.of("ok",true);
    }
}
