package pe.preu.javaapp;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.sql.Statement;
import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.*;

/** Primera capa de escritura transaccional, sin datos ficticios ni cuentas por defecto. */
@RestController
@RequestMapping("/api")
public class InstitutionalWriteController {
    private static final Set<String> CLASSROOM_SHIFTS = Set.of("MAÑANA", "TARDE", "COMPLETO");
    private final JdbcTemplate db; private final AuthService auth;
    private final AcademicCatalog catalog;
    InstitutionalWriteController(JdbcTemplate db,AuthService auth,AcademicCatalog catalog){
        this.db=db;this.auth=auth;this.catalog=catalog;
    }
    private static String s(Map<String,Object> m,String key){return Objects.toString(m.get(key),"").strip();}
    private static String nonempty(Map<String,Object> m,String key,int max){String v=s(m,key);if(v.isBlank()||v.length()>max)bad("Campo obligatorio inválido: "+key);return v;}
    private static int integer(Map<String,Object> m,String key,int min,int max){int v;try{v=Integer.parseInt(s(m,key));}catch(Exception e){bad("Número inválido: "+key);return 0;}if(v<min||v>max)bad("Fuera de rango: "+key);return v;}
    private static void bad(String text){throw new ApiProblem(HttpStatus.BAD_REQUEST,text);}
    private static void conflict(String text){throw new ApiProblem(HttpStatus.CONFLICT,text);}
    private static long ident(Object n){return AuthService.num(n);}
    private static String now(){return ZonedDateTime.now(ZoneId.of("America/Lima")).toString();}
    private static String today(){return LocalDate.now(ZoneId.of("America/Lima")).toString();}
    private Map<String,Object> user(HttpServletRequest req){return auth.current(req,true);}
    private Map<String,Object> one(String sql,Object...args){return db.query(sql,rs->rs.next()?AuthService.row(rs):null,args);}
    private long insert(String sql,Object...args){
        GeneratedKeyHolder key=new GeneratedKeyHolder();
        db.update(c->{var st=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);for(int i=0;i<args.length;i++)st.setObject(i+1,args[i]);return st;},key);
        if(key.getKey()==null)throw new IllegalStateException("El motor de datos no devolvió el identificador generado.");
        return key.getKey().longValue();
    }
    private String site(Map<String,Object> u,String requested){return AuthService.scope(u,requested);}
    private void audit(Map<String,Object> actor,Object operationSite,String action,String target){
        AuditTrail.record(db,actor,operationSite,action,target,"");
    }
    @PostMapping("/cycles") @Transactional
    public Map<String,Object> createCycle(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=user(req);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String place=site(u,s(p,"site"));if(place.isEmpty())bad("Selecciona sede.");
        String start=nonempty(p,"start_date",10);
        String due=p.containsKey("payment_due")?nonempty(p,"payment_due",10):start;
        try{LocalDate.parse(start);LocalDate.parse(due);}catch(java.time.DateTimeException ex){bad("Revisa la fecha de inicio.");}
        var supported=Set.of("Primaria","Secundaria","COAR","Preuniversitario","Dirimencia");
        var selected=new LinkedHashSet<String>();
        if(p.containsKey("modalities")){
            if(!(p.get("modalities") instanceof List<?> items)||items.isEmpty())
                throw new ApiProblem(HttpStatus.BAD_REQUEST,"Selecciona al menos una modalidad.");
            for(Object item:items)selected.add(Objects.toString(item,"").strip());
        }else selected.add(nonempty(p,"modality",64));
        if(!supported.containsAll(selected))bad("Revisa las modalidades seleccionadas.");
        String name=s(p,"name").isEmpty()?"Ciclo "+start:nonempty(p,"name",90),group=UUID.randomUUID().toString();
        var ids=new ArrayList<Long>();
        for(String modality:selected){
            String field=Set.of("Primaria","Secundaria","COAR").contains(modality)?"end_school":"end_admission";
            String end=(p.containsKey("end_school")||p.containsKey("end_admission"))?s(p,field):s(p,"end_date");
            try{
                if(!end.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")||!start.matches("[0-9]{4}-[0-9]{2}-[0-9]{2}")||
                    LocalDate.parse(start).getYear()<1||LocalDate.parse(end).isBefore(LocalDate.parse(start)))
                    bad("El fin de "+modality+" debe ser igual o posterior al inicio.");
            }catch(java.time.DateTimeException ex){bad("Revisa la fecha final para "+modality+".");}
            if(one("SELECT id FROM cycles WHERE site=? AND name=? COLLATE NOCASE AND modality=? AND start_date=? AND end_date=? AND status='ACTIVO'",
                    place,name,modality,start,end)!=null)conflict("El ciclo ya existe para "+modality+".");
            long id=insert("""
                INSERT INTO cycles(site,name,modality,start_date,end_date,payment_due,status,created_at,cycle_group)
                VALUES (?,?,?,?,?,?,'ACTIVO',?,?)
                """,place,name,modality,start,end,due,now(),group);
            ids.add(id);
            audit(u,place,"CREAR_CICLO","ciclo:"+id);
        }
        return Map.of("id",ids.getFirst(),"ids",ids,"status","ACTIVO","cycle_group",group);
    }
    @PostMapping("/cycles/{id}/end") @Transactional
    public Map<String,Object> correctEnd(@PathVariable long id,@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=user(req);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);
        var anchor=one("SELECT * FROM cycles WHERE id=?",id);
        if(anchor==null)throw new ApiProblem(HttpStatus.NOT_FOUND,"Ciclo inexistente.");
        String place=site(u,s(anchor,"site")),end=nonempty(p,"end_date",10),group=s(anchor,"cycle_group");
        try{
            var date=LocalDate.parse(end);
            if(date.isBefore(LocalDate.parse(s(anchor,"start_date"))))bad("El final no puede ser anterior al inicio.");
        }catch(java.time.DateTimeException ex){bad("Elige una fecha final válida.");}
        var school=Set.of("Primaria","Secundaria","COAR");
        var rows=group.isBlank()?List.of(anchor):db.queryForList("SELECT * FROM cycles WHERE cycle_group=? AND site=?",group,place);
        var changed=new ArrayList<Long>();
        for(var c:rows){
            if(school.contains(s(c,"modality"))!=school.contains(s(anchor,"modality")))continue;
            if(!"ACTIVO".equals(s(c,"status")))conflict("No se puede cambiar un grupo cerrado.");
            if(!s(c,"end_date").equals(s(p,"previous")))conflict("Las fechas cambiaron. Actualiza la lista antes de continuar.");
            long key=ident(c.get("id"));
            if(one("SELECT id FROM exams WHERE cycle_id=? AND exam_date>? LIMIT 1",key,end)!=null||
               one("SELECT a.id FROM attendance a JOIN enrollments e ON e.id=a.enrollment_id WHERE e.cycle_id=? AND a.day>? LIMIT 1",key,end)!=null||
               one("SELECT f.id FROM attendance_absences f JOIN enrollments e ON e.id=f.enrollment_id WHERE e.cycle_id=? AND f.day>? LIMIT 1",key,end)!=null||
               one("SELECT id FROM enrollments WHERE cycle_id=? AND revoked=0 AND substr(created_at,1,10)>? LIMIT 1",key,end)!=null)
                conflict("Hay matrículas, simulacros o asistencias posteriores en "+s(c,"modality")+". Revisa la fecha.");
            if(one("SELECT id FROM cycles WHERE id<>? AND site=? AND name=? COLLATE NOCASE AND modality=? AND start_date=? AND end_date=? AND status='ACTIVO'",
                key,place,c.get("name"),c.get("modality"),c.get("start_date"),end)!=null)
                conflict("Ya existe otro ciclo con esas fechas.");
            db.update("UPDATE cycles SET end_date=? WHERE id=?",end,key);
            changed.add(key);
            AuditTrail.record(db,u,place,"CAMBIAR_FIN_CICLO","ciclo:"+key,s(c,"end_date")+" a "+end);
        }
        return Map.of("ids",changed,"end_date",end);
    }
    @PostMapping("/classrooms") @Transactional
    public Map<String,Object> createClassroom(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=user(req);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String place=site(u,s(p,"site"));if(place.isEmpty())bad("Selecciona sede.");
        String shift=s(p,"shift").toUpperCase(Locale.ROOT);
        if(!CLASSROOM_SHIFTS.contains(shift))bad("Selecciona Mañana, Tarde o Completo.");
        long id=insert("INSERT INTO classrooms(site,name,capacity,shift,modality,active) VALUES (?,?,?,?,?,1)",place,nonempty(p,"name",64),integer(p,"capacity",1,500),shift,nonempty(p,"modality",64));
        audit(u,place,"CREAR_SALON","salon:"+id);return Map.of("id",id,"site",place);
    }
    private static boolean authorizedRegistrar(String r){return Set.of(AccessRules.ADMIN,AccessRules.SECRETARIA,AccessRules.AUXILIAR).contains(r);}
    @GetMapping("/public/programs")
    public List<AcademicCatalog.University> publicPrograms(){
        return catalog.universities();
    }

    @GetMapping("/enrollments/catalog")
    public Map<String,Object> enrollmentCatalog(HttpServletRequest req){
        var actor=auth.current(req,false);
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA,AccessRules.AUXILIAR);
        return Map.of("universities",catalog.universities(),"institutionalAreas",AcademicCatalog.INSTITUTIONAL_AREAS);
    }
    private static boolean sameName(String a,String b){
        return java.text.Normalizer.normalize(a,java.text.Normalizer.Form.NFC).replaceAll("\\s+"," ")
            .equalsIgnoreCase(java.text.Normalizer.normalize(b,java.text.Normalizer.Form.NFC).replaceAll("\\s+"," "));
    }

    private record Selection(long cycleId,long roomId,String shift,int seats,Map<String,Object> student) {}

    // La consulta previa no reserva un cupo. La misma comprobación se repite al escribir.
    private Selection checkSelection(Map<String,Object> p,String place,String dni){
        long cycleId=integer(p,"cycle_id",1,1_000_000_000),roomId=integer(p,"classroom_id",1,1_000_000_000);
        var cycle=one("SELECT * FROM cycles WHERE id=?",cycleId);var room=one("SELECT * FROM classrooms WHERE id=?",roomId);
        if(cycle==null||room==null||!place.equals(cycle.get("site"))||!place.equals(room.get("site"))||!
           Objects.equals(cycle.get("modality"),room.get("modality"))||!"ACTIVO".equals(cycle.get("status"))||!AuthService.isTrue(room.get("active")))bad("El ciclo y el salón deben estar activos y pertenecer a la misma sede y modalidad.");
        if(LocalDate.parse(s(cycle,"end_date")).isBefore(LocalDate.now(ZoneId.of("America/Lima"))))bad("El ciclo ya terminó para esta modalidad.");
        String shift=s(room,"shift").toUpperCase(Locale.ROOT);
        if(!s(p,"shift").isEmpty()&&(!CLASSROOM_SHIFTS.contains(s(p,"shift"))||!shift.equals(s(p,"shift"))))
            bad("El salón no corresponde al turno seleccionado.");
        var student=one("SELECT * FROM students WHERE dni=?",dni);
        if(student!=null){
            if(!place.equals(student.get("site")))throw new ApiProblem(HttpStatus.FORBIDDEN,"DNI no disponible para esta sede. Consulta con Administración.");
            if(student.get("archived_at")!=null)conflict("El expediente está archivado. Solicita su restauración a Administración.");
            if(one("SELECT id FROM enrollments WHERE student_id=? AND cycle_id=?",student.get("id"),cycleId)!=null)
                conflict("Ya hay una matrícula para este DNI en el ciclo. Revisa Seguimiento antes de continuar.");
        }
        return new Selection(cycleId,roomId,shift,EnrollmentCapacity.requireVacancy(db,cycleId,roomId),student);
    }

    @PostMapping("/enrollments/check")
    public Map<String,Object> checkEnrollment(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var actor=user(req);
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA,AccessRules.AUXILIAR);
        String place=site(actor,s(p,"site")),dni=s(p,"dni");
        if(!dni.matches("[0-9]{8}"))bad("El DNI debe tener 8 dígitos.");
        var selection=checkSelection(p,place,dni);
        var student=selection.student();
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("seats",selection.seats());
        result.put("existing",student!=null);
        if(student!=null&&AccessRules.canRead(s(actor,"role"),"students")){
            for(String key:List.of("first_name","last_name","education_level","academic_grade"))
                result.put(key,s(student,key));
            result.put("account",one("SELECT id FROM users WHERE student_id=?",student.get("id"))!=null);
        }
        return result;
    }

    @PostMapping("/enrollments") @Transactional
    public Map<String,Object> enroll(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var actor=user(req);String role=s(actor,"role");if(!authorizedRegistrar(role))throw new ApiProblem(HttpStatus.FORBIDDEN,"Este rol no puede matricular.");
        String place=site(actor,s(p,"site"));if(place.isBlank())bad("Indica la sede.");
        String dni=nonempty(p,"dni",8),first=nonempty(p,"first_name",90),last=nonempty(p,"last_name",90);
        if(!dni.matches("[0-9]{8}"))bad("DNI debe tener 8 dígitos.");
        String phone=s(p,"phone");if(!phone.isBlank()&&!phone.matches("[0-9]{9}"))bad("Teléfono debe tener 9 dígitos.");
        String birth=s(p,"birth_date"),level=s(p,"education_level"),grade=s(p,"academic_grade");
        LocalDate today=LocalDate.now(ZoneId.of("America/Lima"));
        if(!birth.isEmpty()){
            try{
                if(LocalDate.parse(birth).isAfter(today))bad("La fecha de nacimiento debe ser anterior o igual a hoy.");
            }catch(java.time.format.DateTimeParseException ex){bad("Fecha de nacimiento inválida.");}
        }
        if(!s(p,"graduation_year").isEmpty())integer(p,"graduation_year",1900,today.getYear());
        if(!Set.of("","Primaria","Secundaria","Egresado").contains(level))bad("Nivel de estudios inválido.");
        if(!grade.isEmpty())integer(p,"academic_grade",1,switch(level){case "Primaria" -> 6;case "Secundaria" -> 5;default -> 0;});
        if(!s(p,"guardian_phone").isBlank()&&!s(p,"guardian_phone").matches("[0-9]{9}"))bad("El celular del apoderado debe tener 9 dígitos.");
        var choice=catalog.select(s(p,"target_university"),s(p,"admission_area"),s(p,"area"),
                s(p,"professional_career"));
        var selection=checkSelection(p,place,dni);
        long cycleId=selection.cycleId(),roomId=selection.roomId();
        String shift=selection.shift();
        var existing=selection.student();
        if(p.containsKey("expected_existing")&&!Objects.equals(p.get("expected_existing"),existing!=null))
            conflict("El expediente cambió mientras completabas la ficha. Vuelve a comprobar el DNI.");
        int base=integer(p,"monthly_cents",1,100_000_000);
        int discount=s(p,"discount_percent").isBlank()?0:integer(p,"discount_percent",0,100);
        int registration=p.containsKey("enrollment_fee_cents")?integer(p,"enrollment_fee_cents",0,100_000_000):0;
        int firstAmount=(int)Math.round((long)base*(100-discount)/100.0);
        String reason=discount==0?"":s(p,"discount_reason");if(discount>0&&reason.isBlank())bad("Registra motivo de la beca.");
        long studentId;String code;
        if(existing!=null){
            if(!sameName(first,s(existing,"first_name"))||!sameName(last,s(existing,"last_name")))
                conflict("El nombre o los apellidos no coinciden con el DNI. Revisa el expediente con Secretaría.");
            studentId=ident(existing.get("id"));code=Objects.toString(existing.get("code"));
        }else{
            code="PREU-"+CoreCrypto.token(7).replace("-", "A").replace("_","B").toUpperCase(Locale.ROOT);
            studentId=insert("INSERT INTO students(code,dni,first_name,last_name,phone,guardian,area,site,created_at,professional_career,guardian_phone,address,target_university,admission_area) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    code,dni,first,last,phone,s(p,"guardian"),choice.institutionalArea(),place,now(),choice.career(),
                    s(p,"guardian_phone"),s(p,"address"),choice.university(),choice.admissionArea());
        }
        boolean pendingUpdate=existing!=null&&role.equals(AccessRules.AUXILIAR);
        for(String field:List.of("birth_date","guardian_relationship","graduation_school","graduation_year","guardian_phone","address","guardian","phone")){
            if(!s(p,field).isBlank()&&(!pendingUpdate||s(existing,field).isBlank()))db.update("UPDATE students SET "+field+"=? WHERE id=?",s(p,field),studentId);
        }
        if(!level.isEmpty()&&(!pendingUpdate||s(existing,"education_level").isBlank()))db.update("UPDATE students SET education_level=?,academic_grade=? WHERE id=?",level,grade,studentId);
        String status=role.equals(AccessRules.AUXILIAR)?"PENDIENTE DE VALIDACIÓN":"VALIDADA";
        String time=now();long uid=ident(actor.get("id"));
        long eid=insert("INSERT INTO enrollments(student_id,cycle_id,classroom_id,plan,fee_cents,status,created_at,created_by,validated_by,validated_at,base_fee_cents,discount_percent,discount_reason,discount_by,created_role,target_university,admission_area,area,professional_career,enrollment_fee_cents) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
          studentId,cycleId,roomId,"MENSUALIDAD",firstAmount,status,time,uid,status.equals("VALIDADA")?uid:null,status.equals("VALIDADA")?time:null,base,discount,reason,discount>0?uid:null,role,
          choice.university(),choice.admissionArea(),choice.institutionalArea(),choice.career(),registration);
        db.update("UPDATE enrollments SET grade_snapshot=? WHERE id=?",grade,eid);
        String portrait=s(p,"portrait");
        boolean paper=Boolean.TRUE.equals(p.get("paper_photo"));
        boolean dniCopy=Boolean.TRUE.equals(p.get("dni_copy"));
        if(!portrait.isBlank()){
            byte[] image=decodePortrait(portrait);
            db.update("INSERT INTO portraits(enrollment_id,jpeg) VALUES (?,?)",eid,image);
            if(status.equals("VALIDADA"))db.update("UPDATE students SET photo_path='' WHERE id=?",studentId);
        }
        db.update("UPDATE enrollments SET requirements_dni=?,requirements_photos=? WHERE id=?",dniCopy?1:0,paper?1:0,eid);
        db.update("INSERT INTO billing_periods(enrollment_id,month_number,amount_cents,paid_cents,scholarship,created_at) VALUES (?,?,?,?,?,?)",eid,1,firstAmount,0,discount,time);
        Map<String,Object> result=new LinkedHashMap<>();result.put("id",eid);result.put("student_id",studentId);result.put("student_code",code);result.put("status",status);result.put("first_month_cents",firstAmount);result.put("subsequent_month_cents",base);
        result.put("shift",shift);
        result.put("enrollment_fee_cents",registration);
        result.put("initial_total_cents",registration+firstAmount);
        if(status.equals("VALIDADA")){
            if(existing!=null)applyAcademicChoice(studentId,choice.university(),choice.admissionArea(),choice.institutionalArea(),choice.career());
            result.putAll(provisionStudentAccount(studentId,code,p));
            PortalNotices.student(db,studentId,"Matrícula confirmada","Tu matrícula ya está validada. Consulta tu horario en el portal.",time);
        }
        AuditTrail.record(db,actor,place,"NUEVA_MATRICULA","matricula:"+eid,"Turno: "+shift+", matrícula (céntimos): "+registration+", mes 1: "+firstAmount+", beca: "+discount+"%");
        return result;
    }
    @PostMapping("/enrollments/{id}/documents") @Transactional
    public Map<String,Object> confirmDocument(@PathVariable long id,@RequestBody Map<String,Object> body,HttpServletRequest req){
        var actor=user(req);
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
        var row=one("SELECT s.site FROM enrollments e JOIN students s ON s.id=e.student_id WHERE e.id=? AND e.revoked=0",id);
        if(row==null)throw new ApiProblem(HttpStatus.NOT_FOUND,"Matrícula no disponible.");
        String place=site(actor,s(row,"site"));
        String document=s(body,"document");
        String field=switch(document){
            case "DNI" -> "requirements_dni";
            case "FOTO" -> "requirements_photos";
            default -> throw new ApiProblem(HttpStatus.BAD_REQUEST,"Documento inválido.");
        };
        if(db.update("UPDATE enrollments SET "+field+"=1 WHERE id=? AND "+field+"=0",id)!=1)
            conflict("Ya se registró la presentación del documento.");
        audit(actor,place,"RECIBIR_"+document,"matricula:"+id);
        return Map.of("id",id,"document",document);
    }
    private static byte[] decodePortrait(String value){
        try{
            if(value.length()>600000)bad("La fotografía supera el tamaño permitido.");
            byte[] bytes=Base64.getDecoder().decode(value);
            try(var input=new javax.imageio.stream.MemoryCacheImageInputStream(new java.io.ByteArrayInputStream(bytes))){
                var reader=javax.imageio.ImageIO.getImageReadersByFormatName("JPEG").next();
                try{
                    reader.setInput(input);
                    if(reader.getWidth(0)!=450||reader.getHeight(0)!=600)bad("Revisa el formato de carné.");
                    var out=new java.io.ByteArrayOutputStream();
                    javax.imageio.ImageIO.write(reader.read(0),"jpeg",out);
                    return out.toByteArray();
                }finally{reader.dispose();}
            }
        }catch(java.io.IOException|IllegalArgumentException ex){
            throw new ApiProblem(HttpStatus.BAD_REQUEST,"Vuelve a seleccionar la fotografía del carné.");
        }
    }
    private void applyAcademicChoice(long studentId,String university,String admissionArea,String area,String career){
        if(!university.isBlank()){
            db.update("UPDATE students SET target_university=?,admission_area=?,area=?,professional_career=? WHERE id=?",
                    university,admissionArea,area,career,studentId);
        }else if(!area.isBlank()){
            db.update("UPDATE students SET area=? WHERE id=? AND target_university=''",area,studentId);
        }
    }
    private Map<String,Object> provisionStudentAccount(long id,String code,Map<String,Object> p){
        var existing=one("SELECT id,username FROM users WHERE student_id=?",id);
        if(existing!=null)return Map.of("existing_account",true,"username",existing.get("username"));
        String username=accountName(p,code);
        String generated=initialPassword(p,username);
        long uid=insert("INSERT INTO users(username,password_hash,role,site,student_id,state,must_change,created_at) SELECT ?,?,'ESTUDIANTE',site,?,'ACTIVO',1,? FROM students WHERE id=?",
          username,CoreCrypto.hashPassword(generated),id,now(),id);
        db.update("INSERT INTO cards(id,user_id,student_id,created_at) VALUES (?,?,?,?)",UUID.randomUUID().toString().replace("-",""),uid,id,now());
        // Solo una vez en la respuesta; nunca en auditoría, panel, ni base de datos en texto claro.
        return Map.of("username",username,"temporary_password",generated,"account_created",true);
    }
    @PostMapping("/enrollments/{id}/validate") @Transactional
    public Map<String,Object> validate(@PathVariable long id,HttpServletRequest req){
        var u=user(req);AuthService.role(u,AccessRules.SECRETARIA);
        var e=one("SELECT e.*,s.site,s.code FROM enrollments e JOIN students s ON s.id=e.student_id WHERE e.id=?",id);
        if(e==null)throw new ApiProblem(HttpStatus.NOT_FOUND,"Matrícula no encontrada.");
        site(u,Objects.toString(e.get("site"),""));
        if(!"PENDIENTE DE VALIDACIÓN".equals(e.get("status")))conflict("Esta matrícula ya no está pendiente.");
        String createdRole=Objects.toString(e.get("created_role"),"");
        if(createdRole.isBlank()){
            var maker=one("SELECT role FROM users WHERE id=?",e.get("created_by"));
            createdRole=maker==null?"":Objects.toString(maker.get("role"),"");
        }
        if(!AccessRules.AUXILIAR.equals(createdRole))throw new ApiProblem(HttpStatus.FORBIDDEN,"Solo se validan matrículas del Auxiliar.");
        int updated=db.update("UPDATE enrollments SET status='VALIDADA',validated_by=?,validated_at=? WHERE id=? AND status='PENDIENTE DE VALIDACIÓN'",u.get("id"),now(),id);
        if(updated!=1)conflict("La matrícula fue procesada por otra persona.");
        db.update("UPDATE students SET photo_path='' WHERE id=? AND EXISTS(SELECT 1 FROM portraits WHERE enrollment_id=?)",e.get("student_id"),id);
        applyAcademicChoice(ident(e.get("student_id")),s(e,"target_university"),s(e,"admission_area"),s(e,"area"),s(e,"professional_career"));
        var response=new LinkedHashMap<String,Object>();response.put("id",id);response.put("status","VALIDADA");
        response.putAll(provisionStudentAccount(ident(e.get("student_id")),Objects.toString(e.get("code")),Map.of()));
        PortalNotices.student(db,e.get("student_id"),"Matrícula confirmada","Tu matrícula ya está validada. Consulta tu horario en el portal.",now());
        audit(u,e.get("site"),"VALIDAR_MATRICULA","matricula:"+id);return response;
    }
    @GetMapping("/accounts")
    public List<Map<String,Object>> accounts(HttpServletRequest req){
        var actor=auth.current(req,false);
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String scope=site(actor,"");
        return db.queryForList("""
                SELECT u.id,u.username,u.role,u.site,u.state,u.must_change,u.last_access,u.created_at,
                       COALESCE(NULLIF(u.card_name,''),t.name,s.first_name || ' ' || s.last_name,'') AS person
                FROM users u LEFT JOIN students s ON u.student_id=s.id
                LEFT JOIN teachers t ON u.teacher_id=t.id
                WHERE u.deleted_at IS NULL AND (?='' OR (u.site=? AND u.role<>'ADMINISTRADOR'))
                ORDER BY u.username COLLATE NOCASE
                """,scope,scope);
    }

    @PostMapping("/accounts/{id}/reset-password") @Transactional
    public org.springframework.http.ResponseEntity<Map<String,String>> resetAccount(
            @PathVariable long id,@RequestBody Map<String,Object> p,HttpServletRequest request){
        var actor=user(request);
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
        var target=one("SELECT id,username,role,site,state FROM users WHERE id=? AND deleted_at IS NULL",id);
        boolean admin=AccessRules.ADMIN.equals(actor.get("role"));
        if(target==null || id==ident(actor.get("id")) || (!admin &&
            (!site(actor,"").equals(target.get("site")) ||
            !Set.of(AccessRules.ESTUDIANTE,AccessRules.DOCENTE,AccessRules.AUXILIAR).contains(target.get("role")))))
            throw new ApiProblem(HttpStatus.FORBIDDEN,"Cuenta fuera de tu autorización.");
        if(!"ACTIVO".equals(target.get("state")))conflict("Cuenta inactiva.");
        String username=s(target,"username");
        String replacement=initialPassword(p,username);
        db.update("UPDATE users SET password_hash=?,must_change=? WHERE id=?",CoreCrypto.hashPassword(replacement),
            1,id);
        db.update("DELETE FROM sessions WHERE user_id=?",id);
        audit(actor,target.get("site"),"RESTABLECER_ACCESO","usuario:"+id);
        return org.springframework.http.ResponseEntity.ok().cacheControl(org.springframework.http.CacheControl.noStore())
            .body(Map.of("username",username,"temporary_password",replacement));
    }

    private String accountName(Map<String,Object> p,String fallback){
        String username=s(p,"username").toLowerCase(Locale.ROOT);
        if(username.isEmpty())return fallback.toLowerCase(Locale.ROOT);
        if(!username.matches("[a-z][a-z0-9._-]{3,39}"))bad("Usuario inválido. Usa de 4 a 40 caracteres y empieza con una letra.");
        if(one("SELECT id FROM users WHERE lower(username)=?",username)!=null)conflict("El usuario ya existe.");
        return username;
    }

    private static String initialPassword(Map<String,Object> p,String username){
        String mode=s(p,"password_mode");
        if(mode.isEmpty()||mode.equals("AUTO"))return CoreCrypto.token(21);
        if(!mode.equals("MANUAL"))bad("Selecciona cómo crear la contraseña.");
        String password=Objects.toString(p.get("password"),"");
        if(!PasswordPolicy.isValid(password)||password.equalsIgnoreCase(username))
            bad("Usa de 6 a 128 caracteres y una contraseña distinta al usuario.");
        if(!password.equals(p.get("confirm_password")))bad("Las contraseñas no coinciden.");
        return password;
    }

    @PostMapping("/staff") @Transactional
    public Map<String,Object> staff(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=user(req);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String role=nonempty(p,"role",32);
        if(!Set.of(AccessRules.ADMIN,AccessRules.SECRETARIA,AccessRules.AUXILIAR).contains(role) || (!AccessRules.ADMIN.equals(u.get("role"))&&AccessRules.ADMIN.equals(role)))
            throw new ApiProblem(HttpStatus.FORBIDDEN,"Rol no autorizado para creación de cuenta.");
        String place=role.equals(AccessRules.ADMIN)?null:site(u,s(p,"site"));
        if(!role.equals(AccessRules.ADMIN)&&place.isBlank())bad("Selecciona la sede.");
        String username=nonempty(p,"username",40).toLowerCase(Locale.ROOT);
        if(!username.matches("[a-z][a-z0-9._-]{3,39}"))bad("Usuario inválido.");
        if(place!=null&&!Set.of("PUNO","JULIACA").contains(place))bad("Sede inválida.");
        if(one("SELECT id FROM users WHERE lower(username)=?",username)!=null)conflict("El usuario ya existe.");
        String password=initialPassword(p,username);
        long id=insert("INSERT INTO users(username,password_hash,role,site,state,must_change,created_at) VALUES (?,?,?,?,'ACTIVO',?,?)",username,CoreCrypto.hashPassword(password),role,place,1,now());
        audit(u,place,"CREAR_USUARIO","usuario:"+id);
        return Map.of("id",id,"username",username,"temporary_password",password,"role",role);
    }
    @PutMapping("/teachers/{id}/subjects") @Transactional
    public Map<String,Object> updateSubjects(@PathVariable long id,@RequestBody Map<String,Object> p,HttpServletRequest request){
        var actor=user(request);
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String place=site(actor,nonempty(p,"site",12));
        var teacher=one("SELECT sites FROM teachers WHERE id=?",id);
        if(!Set.of("PUNO","JULIACA").contains(place)||teacher==null)
            throw new ApiProblem(HttpStatus.FORBIDDEN,"Docente fuera de la sede.");
        String locations=s(teacher,"sites").replace(" ","");
        String quoted="\""+place+"\"";
        if(!locations.contains(quoted)||(!AccessRules.ADMIN.equals(actor.get("role"))&&!locations.equals("["+quoted+"]")))
            throw new ApiProblem(HttpStatus.FORBIDDEN,"La ficha compartida requiere autorización de Administración.");
        String level=s(p,"level"),area=s(p,"area"),courses=s(p,"courses");
        if(level.length()>100||area.length()>200||courses.length()>400)
            bad("Revisa la longitud del nivel, las áreas y los cursos.");
        db.update("UPDATE teachers SET level=?,area=?,courses=? WHERE id=?",level,area,courses,id);
        audit(actor,place,"ACTUALIZAR_CURSOS_DOCENTE","docente:"+id);
        return Map.of("ok",true);
    }

    @PostMapping("/teachers") @Transactional
    public Map<String,Object> createTeacher(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var actor=user(req);AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String place=site(actor,s(p,"site"));if(place.isBlank())bad("Selecciona sede.");
        String name=nonempty(p,"name",130),dni=nonempty(p,"dni",8);
        if(!dni.matches("[0-9]{8}"))bad("DNI debe tener ocho dígitos.");
        if(one("SELECT id FROM teachers WHERE dni=?",dni)!=null)conflict("Docente ya registrado.");
        String code="DOC-"+CoreCrypto.token(6).replace("-","A").replace("_","B").toUpperCase(Locale.ROOT);
        String username=accountName(p,code);
        String phone=s(p,"phone");if(!phone.isBlank()&&!phone.matches("[0-9]{9}"))bad("Teléfono debe tener nueve dígitos.");
        long teacherId=insert("INSERT INTO teachers(code,name,dni,phone,level,area,courses,sites,rate_cents,created_at) VALUES (?,?,?,?,?,?,?,?,?,?)",
             code,name,dni,phone,s(p,"level"),s(p,"area"),s(p,"courses"),"[\""+place+"\"]",integer(p,"rate_cents",0,100_000_000),now());
        String temporary=initialPassword(p,username);
        long userId=insert("INSERT INTO users(username,password_hash,role,site,teacher_id,state,must_change,created_at) VALUES (?,?,'DOCENTE',?,?,'ACTIVO',1,?)",
             username,CoreCrypto.hashPassword(temporary),place,teacherId,now());
        db.update("INSERT INTO cards(id,user_id,teacher_id,created_at) VALUES (?,?,?,?)",UUID.randomUUID().toString().replace("-",""),userId,teacherId,now());
        audit(actor,place,"CREAR_DOCENTE","docente:"+teacherId);
        return Map.of("id",teacherId,"username",username,"temporary_password",temporary);
    }
    @PostMapping("/students/{id}/reset-password") @Transactional
    public Map<String,Object> resetStudentPassword(@PathVariable long id,HttpServletRequest req){
        var u=user(req);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);
        var student=one("SELECT s.site,v.id AS user_id,v.username FROM students s JOIN users v ON v.student_id=s.id WHERE s.id=?",id);
        if(student==null)throw new ApiProblem(HttpStatus.NOT_FOUND,"No se encontró una cuenta estudiantil.");
        site(u,Objects.toString(student.get("site"),""));
        String password=CoreCrypto.token(21);
        db.update("UPDATE users SET password_hash=?,must_change=1 WHERE id=?",CoreCrypto.hashPassword(password),student.get("user_id"));
        db.update("DELETE FROM sessions WHERE user_id=?",student.get("user_id"));
        audit(u,student.get("site"),"REINICIAR_CLAVE","estudiante:"+id);
        return Map.of("username",student.get("username"),"temporary_password",password,"message","Contraseña nueva; se muestra una sola vez.");
    }
    @PostMapping("/payments/record") @Transactional
    public Map<String,Object> recordPayment(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=user(req);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);
        long eid=integer(p,"enrollment_id",1,1_000_000_000);
        String concept=s(p,"kind");
        if(!Set.of("","MENSUALIDAD","MATRICULA").contains(concept))bad("Concepto de cobro inválido.");
        boolean registration="MATRICULA".equals(concept);
        int month=registration?0:integer(p,"month_number",1,60);
        int amount=integer(p,"amount_cents",1,100_000_000);
        String reference=nonempty(p,"reference",100);
        var e=one("SELECT e.*,s.site FROM enrollments e JOIN students s ON s.id=e.student_id WHERE e.id=?",eid);
        if(e==null)throw new ApiProblem(HttpStatus.NOT_FOUND,"Matrícula no encontrada.");
        String place=site(u,Objects.toString(e.get("site"),""));
        if(one("SELECT site FROM cash_closures WHERE site=? AND day=?",place,today())!=null)conflict("La caja de hoy ya fue cerrada.");
        if(!"VALIDADA".equals(e.get("status"))||AuthService.isTrue(e.get("revoked")))conflict("Solo se aceptan pagos de matrículas validadas y vigentes.");
        long due;
        if(registration){
            long paid=db.queryForObject("SELECT COALESCE(SUM(amount_cents),0) FROM payments WHERE enrollment_id=? AND kind='MATRICULA' AND voided=0",Long.class,eid);
            due=ident(e.get("enrollment_fee_cents"))-paid;
            if(amount>due)conflict("El importe supera el saldo de matrícula.");
        }else{
            var period=one("SELECT * FROM billing_periods WHERE enrollment_id=? AND month_number=?",eid,month);
            if(period==null){
                var prev=one("SELECT amount_cents,paid_cents FROM billing_periods WHERE enrollment_id=? AND month_number=?",eid,month-1);
                if(prev==null||ident(prev.get("amount_cents"))>ident(prev.get("paid_cents")))conflict("Primero completa la mensualidad anterior.");
                int regular=(int)ident(e.get("base_fee_cents"));
                if(regular<=0)bad("No está definida una mensualidad normal para esta matrícula.");
                db.update("INSERT INTO billing_periods(enrollment_id,month_number,amount_cents,paid_cents,scholarship,created_at) VALUES (?,?,?,?,0,?)",eid,month,regular,0,now());
                period=one("SELECT * FROM billing_periods WHERE enrollment_id=? AND month_number=?",eid,month);
            }
            due=ident(period.get("amount_cents"))-ident(period.get("paid_cents"));
            if(amount>due||due<=0)conflict("Importe superior al saldo pendiente de esta mensualidad.");
        }
        if(one("SELECT id FROM payments WHERE reference=?",reference)!=null)conflict("Referencia de pago duplicada.");
        long pid=insert("INSERT INTO payments(enrollment_id,amount_cents,kind,reference,at,created_by,voided) VALUES (?,?,?,?,?,?,0)",eid,amount,registration?"MATRICULA":"MENSUALIDAD_MES_"+month,reference,now(),u.get("id"));
        if(!registration)db.update("UPDATE billing_periods SET paid_cents=paid_cents+? WHERE enrollment_id=? AND month_number=?",amount,eid,month);
        PortalNotices.student(db,e.get("student_id"),"Pago registrado","Consulta el pago con referencia "+reference+" en tu portal.",now());
        audit(u,place,"REGISTRO_PAGO","pago:"+pid);
        return Map.of("payment_id",pid,"month_number",month,"paid_cents",amount,"remaining_cents",due-amount);
    }
    @PostMapping("/payments/{id}/void") @Transactional
    public Map<String,Object> voidPayment(@PathVariable long id,@RequestBody Map<String,Object> p,HttpServletRequest req) {
        var actor=user(req);AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String reason=nonempty(p,"reason",500);
        var payment=one("SELECT p.*,e.student_id,s.site FROM payments p JOIN enrollments e ON e.id=p.enrollment_id JOIN students s ON s.id=e.student_id WHERE p.id=?",id);
        if(payment==null)throw new ApiProblem(HttpStatus.NOT_FOUND,"Pago no encontrado.");
        site(actor,Objects.toString(payment.get("site"),""));
        if(AuthService.isTrue(payment.get("voided")))conflict("El pago ya fue anulado.");
        String kind=Objects.toString(payment.get("kind"),"");
        boolean registration="MATRICULA".equals(kind);
        if(!registration&&!kind.startsWith("MENSUALIDAD_MES_"))conflict("Este tipo de pago requiere revisión administrativa.");
        int month=0;
        if(!registration)try{month=Integer.parseInt(kind.substring("MENSUALIDAD_MES_".length()));}catch(Exception ex){conflict("No se puede identificar la mensualidad.");return Map.of();}
        int updated=db.update("UPDATE payments SET voided=1 WHERE id=? AND voided=0",id);
        if(updated!=1)conflict("El pago fue procesado en otra operación.");
        long amount=ident(payment.get("amount_cents"));
        int adjusted=registration?1:db.update("UPDATE billing_periods SET paid_cents=paid_cents-? WHERE enrollment_id=? AND month_number=? AND paid_cents>=?",
                amount,payment.get("enrollment_id"),month,amount);
        if(adjusted!=1)conflict("No se encontró una mensualidad conciliada para este pago.");
        PortalNotices.student(db,payment.get("student_id"),"Pago anulado","Consulta el estado de tus pagos en el portal.",now());
        AuditTrail.record(db,actor,payment.get("site"),"ANULAR_PAGO","pago:"+id,reason);
        return Map.of("id",id,"voided",true,"amount_cents",amount);
    }

    @GetMapping("/cash/closures")
    public List<Map<String,Object>> cashClosures(HttpServletRequest req){
        var actor=auth.current(req,false);
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String place=site(actor,"");
        String query="SELECT site,day,payment_count,total_cents,closed_at FROM cash_closures";
        String order=" ORDER BY day DESC,site LIMIT 90";
        return place.isBlank()?db.queryForList(query+order):db.queryForList(query+" WHERE site=?"+order,place);
    }

    @PostMapping("/cash/close") @Transactional
    public Map<String,Object> closeCash(@RequestBody Map<String,Object> p,HttpServletRequest req) {
        var actor=user(req);AuthService.role(actor,AccessRules.SECRETARIA);
        String place=site(actor,s(p,"site"));
        if(place.isBlank())bad("La cuenta no tiene sede.");
        String day=today();
        if(!Boolean.TRUE.equals(p.get("confirm")))bad("Confirma el cierre diario de caja.");
        if(one("SELECT site FROM cash_closures WHERE site=? AND day=?",place,day)!=null)conflict("La caja ya está cerrada.");
        Map<String,Object> totals=one("SELECT COUNT(*) payment_count,COALESCE(SUM(amount_cents),0) total_cents FROM payments p JOIN enrollments e ON e.id=p.enrollment_id JOIN students s ON s.id=e.student_id WHERE s.site=? AND substr(p.at,1,10)=? AND p.voided=0",place,day);
        db.update("INSERT INTO cash_closures(site,day,closed_by,closed_at,payment_count,total_cents) VALUES (?,?,?,?,?,?)",
                place,day,actor.get("id"),now(),ident(totals.get("payment_count")),ident(totals.get("total_cents")));
        audit(actor,place,"CIERRE_CAJA","caja:"+place+":"+day);
        return Map.of("site",place,"day",day,"payment_count",totals.get("payment_count"),"total_cents",totals.get("total_cents"),"closed",true);
    }

    @PostMapping("/attendance/manual") @Transactional
    public Map<String,Object> mark(@RequestBody Map<String,Object> p,HttpServletRequest req){
        return recordAttendance(p,req,"MANUAL");
    }

    @Transactional
    public Map<String,Object> markQr(String code,String action,HttpServletRequest req){
        return recordAttendance(Map.of("student_code",code,"action",action),req,"QR");
    }

    private Map<String,Object> recordAttendance(Map<String,Object> p,HttpServletRequest req,String source){
        var u=user(req);AuthService.role(u,AccessRules.SECRETARIA,AccessRules.AUXILIAR);
        String code=nonempty(p,"student_code",48),action=nonempty(p,"action",12).toUpperCase(Locale.ROOT);
        if(!Set.of("ENTRADA","SALIDA").contains(action))bad("Acción debe ser ENTRADA o SALIDA.");
        String place=Objects.toString(u.get("site"),"");
        var e=one("SELECT e.id,e.status,e.revoked,e.cycle_id,e.classroom_id,e.created_at,s.code,s.site,s.first_name,s.guardian_phone FROM enrollments e JOIN students s ON s.id=e.student_id JOIN cycles c ON c.id=e.cycle_id WHERE s.code=? AND s.site=? AND s.archived_at IS NULL AND e.revoked=0 AND e.status='VALIDADA' AND c.status='ACTIVO' AND ? BETWEEN c.start_date AND c.end_date ORDER BY e.id DESC LIMIT 1",code,place,LocalDate.now(ZoneId.of("America/Lima")).toString());
        if(e==null||!"VALIDADA".equals(e.get("status"))||AuthService.isTrue(e.get("revoked")))throw new ApiProblem(HttpStatus.FORBIDDEN,"Matrícula no habilitada para asistencia.");
        var cycle=one("SELECT status,start_date,end_date FROM cycles WHERE id=?",e.get("cycle_id"));
        if(cycle==null||!"ACTIVO".equals(cycle.get("status"))||LocalDate.parse(Objects.toString(cycle.get("end_date"))).isBefore(LocalDate.now(ZoneId.of("America/Lima"))))
            throw new ApiProblem(HttpStatus.FORBIDDEN,"Ciclo académico no vigente.");
        var stamp=ZonedDateTime.now(ZoneId.of("America/Lima"));
        LocalDate date=stamp.toLocalDate();
        String day=date.toString();
        long eid=ident(e.get("id"));
        if(one("SELECT site FROM attendance_suspensions WHERE site=? AND day=?",place,day)!=null)conflict("Las clases de la sede están suspendidas hoy.");
        Integer closure=db.queryForObject("SELECT COUNT(*) FROM attendance_closed_days WHERE site=? AND day=?",Integer.class,place,day);
        if(closure!=null&&closure>0)conflict("Asistencia del día cerrada por el personal autorizado.");
        LocalDate enrolled=LocalDate.parse(Objects.toString(e.get("created_at")).substring(0,10));
        var begins=LocalDate.parse(s(cycle,"start_date"));if(enrolled.isBefore(begins))enrolled=begins;
        int period=(int)Math.max(1,1+ChronoUnit.MONTHS.between(enrolled.withDayOfMonth(1), LocalDate.now(ZoneId.of("America/Lima")).withDayOfMonth(1)));
        var billed=one("SELECT amount_cents,paid_cents FROM billing_periods WHERE enrollment_id=? AND month_number=?",eid,period);
        if(billed==null||ident(billed.get("paid_cents"))<ident(billed.get("amount_cents")))
            throw new ApiProblem(HttpStatus.FORBIDDEN,"Mensualidad correspondiente pendiente o vencida.");
        if(one("SELECT id FROM attendance WHERE enrollment_id=? AND day=? AND action=?",eid,day,action)!=null)conflict("La marcación ya está registrada.");
        if(action.equals("SALIDA")&&one("SELECT id FROM attendance WHERE enrollment_id=? AND day=? AND action='ENTRADA'",eid,day)==null)conflict("No se puede registrar salida sin entrada previa.");
        String markState="SALIDA";int delay=0;
        if(action.equals("ENTRADA")){
            String tolerance=db.query("SELECT value FROM settings WHERE key='ATTENDANCE_TOLERANCE' AND site=?",rs->rs.next()?rs.getString(1):null,place);
            String[] parts=tolerance==null?new String[]{"08:00","10","30"}:tolerance.split("\\|",-1);
            if(parts.length!=3)parts=new String[]{"08:00","10","30"};
            try{
                var current=stamp.toLocalTime();
                String firstClass=db.queryForObject("""
                        SELECT MIN(start_time) FROM schedules
                        WHERE cycle_id=? AND classroom_id=? AND weekday=?
                        """,String.class,e.get("cycle_id"),e.get("classroom_id"),date.getDayOfWeek().getValue()-1);
                var base=LocalTime.parse(firstClass==null?parts[0]:firstClass);
                delay=(int)Math.max(0,java.time.Duration.between(base,current).toMinutes());
                int punctual=Integer.parseInt(parts[1]),late=Integer.parseInt(parts[2]);
                markState=delay<=punctual?"PUNTUAL":delay<=late?"TARDANZA":"TARDE";
            }catch(Exception badConfig){throw new ApiProblem(HttpStatus.INTERNAL_SERVER_ERROR,"Configura nuevamente las tolerancias de la sede.");}
        }
        long id=insert("INSERT INTO attendance(enrollment_id,action,at,day,state,operator_id,site,source,request_id,delay_minutes) VALUES (?,?,?,?,?,?,?,?,?,?)",
           eid,action,stamp.toString(),day,markState,u.get("id"),place,source,UUID.randomUUID().toString(),delay);
        if(markState.equals("TARDANZA")||markState.equals("TARDE")){
            String phone=s(e,"guardian_phone");
            String message="Academia PreU · "+place+". "+s(e,"first_name")+" registró su ingreso el "+day+" a las "+
                    stamp.format(java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss"))+" (hora de Perú), "+delay+
                    " minutos después de la hora de inicio."+(markState.equals("TARDE")?" Superó el límite de tardanza.":"");
            db.update("INSERT INTO late_alerts(attendance_id,phone,message,status) VALUES (?,?,?,?)",id,phone,message,
                    !phone.matches("9[0-9]{8}")?"SIN CONTACTO":LateNotifier.enabled()?"EN COLA":"PENDIENTE");
        }
        AuditTrail.record(db,u,place,"ASISTENCIA_"+source,"marcacion:"+id,action+" · Matrícula "+eid);return Map.of("id",id,"action",action,"student_code",code,"day",day,"at",stamp.toString(),"state",markState,"delay_minutes",delay);
    }
}
