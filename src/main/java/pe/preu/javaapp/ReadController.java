package pe.preu.javaapp;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.util.*;

/** Consultas sobre el SQLite institucional. Estas rutas no modifican expedientes ni finanzas. */
@RestController
@RequestMapping("/api")
public class ReadController {
    private final JdbcTemplate jdbc;
    private final AuthService auth;
    ReadController(JdbcTemplate jdbc,AuthService auth) {this.jdbc=jdbc;this.auth=auth;}
    private static String str(Object o) {return Objects.toString(o,"");}
    private static int bounded(int n) {return Math.min(Math.max(n,1),150);}
    private static void requireRead(Map<String,Object> u,String section) {
        if(!AccessRules.canRead(str(u.get("role")),section))
           throw new ApiProblem(HttpStatus.FORBIDDEN,"No tienes permiso de consulta en este módulo.");
    }
    private static void deny(String detail) {throw new ApiProblem(HttpStatus.FORBIDDEN,detail);}
    private static long id(Object x) {return AuthService.num(x);}
    private static String queryFilter(String site) { return site.isBlank()?"":" AND site=?"; }
    private List<Map<String,Object>> list(String sql,List<Object> args) {return jdbc.queryForList(sql,args.toArray());}

    @GetMapping("/health")
    public Map<String,Object> health() {return Map.of("ok",true,"app","SIGE PreU Java","version","1.0.0-RC11","database","sqlite","runtime","java21","status","CANDIDATA_A_LANZAMIENTO");}

    @GetMapping("/migration/coverage")
    public Map<String,Object> coverage(HttpServletRequest req) {
        var u=auth.current(req,false);
        AuthService.role(u,AccessRules.ADMIN);
        return Map.of("verified_scope","Lectura, autenticación, configuración inicial y operaciones básicas migradas",
           "migrated",List.of("auth/login","auth/logout","auth/change-password","me","sites","students","enrollments","payments","attendance","cycles","classrooms","teachers","schedules","audit","dashboard","role-menus"),
           "missing",List.of("simulacros y ponderaciones oficiales","boletas docentes","carga de materiales","copias y restauración","registros completos de pago","constancias y comprobantes PDF","interfaz funcional equivalente a 5.13.7"),
           "note","Núcleo Java independiente; todavía no sustituye todo el sistema institucional.");
    }
    @GetMapping("/role-menus")
    public Map<String,Object> menus(HttpServletRequest req) {
        var u=auth.current(req,false);
        var menus=AccessRules.MENUS.getOrDefault(str(u.get("role")),List.of());
        return Map.of("role",u.get("role"),"menu_count",menus.size(),"menus",menus,"notice","Menús disponibles para el rol actual.");
    }
    @GetMapping("/sites")
    public List<Map<String,Object>> sites(HttpServletRequest req) {
        var u=auth.current(req,false);
        String s=AuthService.scope(u,"");
        return s.isEmpty()?list("SELECT code,name,address,whatsapp FROM sites ORDER BY name",List.of())
             :list("SELECT code,name,address,whatsapp FROM sites WHERE code=? ORDER BY name",List.of(s));
    }
    @GetMapping("/students")
    public List<Map<String,Object>> students(HttpServletRequest req,@RequestParam(defaultValue="") String site,
               @RequestParam(defaultValue="") String search,@RequestParam(defaultValue="100") int limit) {
        var u=auth.current(req,false);requireRead(u,"students");
        List<Object> args=new ArrayList<>();
        StringBuilder q=new StringBuilder("SELECT id,code,dni,first_name,last_name,phone,guardian,area,site,created_at,professional_career,target_university,admission_area,guardian_phone,guardian_relationship,address,birth_date,education_level,academic_grade,graduation_school,graduation_year FROM students WHERE archived_at IS NULL");
        if(AccessRules.ESTUDIANTE.equals(u.get("role"))) {q.append(" AND id=?");args.add(id(u.get("student_id")));}
        else {
            String s=AuthService.scope(u,site);if(!s.isEmpty()){q.append(" AND site=?");args.add(s);}
            if(!search.isBlank()){q.append(" AND (code LIKE ? OR dni LIKE ? OR first_name LIKE ? OR last_name LIKE ?)");String v="%"+search.strip().substring(0,Math.min(80,search.strip().length()))+"%";for(int i=0;i<4;i++)args.add(v);}
        }
        q.append(" ORDER BY id DESC LIMIT ?");args.add(bounded(limit));return list(q.toString(),args);
    }
    @GetMapping("/student-enrollment-desk")
    @org.springframework.transaction.annotation.Transactional(readOnly=true)
    public List<Map<String,Object>> studentEnrollmentDesk(HttpServletRequest req){
        var user=auth.current(req,false);
        AuthService.role(user,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String site=AuthService.scope(user,"");
        var rows=jdbc.queryForList("""
            WITH paid AS (
              SELECT enrollment_id,SUM(CASE WHEN kind='MATRICULA' THEN amount_cents ELSE 0 END) registration_paid,
              SUM(CASE WHEN kind LIKE 'MENSUALIDAD_MES_%' THEN amount_cents ELSE 0 END) monthly_paid
              FROM payments WHERE voided=0 GROUP BY enrollment_id
            )
            SELECT e.id enrollment_id,s.id student_id,s.code,s.dni,s.first_name,s.last_name,s.site,
              c.name cycle,c.id cycle_id,c.status cycle_status,c.start_date,c.end_date,e.created_at,e.status,e.revoked,
              COALESCE(NULLIF(e.created_role,''),u.role) created_role,e.validation_note,e.discount_percent,e.discount_reason,COALESCE(e.enrollment_fee_cents,0) enrollment_fee_cents,
              e.fee_cents,e.base_fee_cents,COALESCE(p.registration_paid,0) registration_paid_cents,
              COALESCE(p.monthly_paid,0) monthly_paid_cents
            FROM enrollments e JOIN students s ON s.id=e.student_id JOIN cycles c ON c.id=e.cycle_id
            LEFT JOIN paid p ON p.enrollment_id=e.id JOIN users u ON u.id=e.created_by
            WHERE s.archived_at IS NULL AND c.site=s.site AND (?='' OR s.site=?)
            ORDER BY e.id DESC
            """,site,site);
        var periods=jdbc.queryForList("""
            SELECT b.enrollment_id,b.month_number,b.amount_cents,b.paid_cents FROM billing_periods b
            JOIN enrollments e ON e.id=b.enrollment_id JOIN students s ON s.id=e.student_id
            WHERE s.archived_at IS NULL AND (?='' OR s.site=?) ORDER BY b.month_number
            """,site,site);
        var covered=new HashMap<Long,Integer>();
        for(var b:periods){
            long eid=id(b.get("enrollment_id"));int n=(int)id(b.get("month_number"));
            if(n==covered.getOrDefault(eid,0)+1 && id(b.get("paid_cents"))>=id(b.get("amount_cents")))covered.put(eid,n);
        }
        var today=java.time.LocalDate.now(java.time.ZoneId.of("America/Lima"));
        for(var row:rows){
            var start=java.time.LocalDate.parse(str(row.get("created_at")).substring(0,10));
            var end=java.time.LocalDate.parse(str(row.get("end_date")));
            var begins=java.time.LocalDate.parse(str(row.get("start_date")));
            if(start.isBefore(begins))start=begins;
            var until=start.withDayOfMonth(1).plusMonths(covered.getOrDefault(id(row.get("enrollment_id")),0)).minusDays(1);
            if(until.isAfter(end))until=end;
            long days=java.time.temporal.ChronoUnit.DAYS.between(today,until);
            String state;
            if(!"VALIDADA".equals(row.get("status")))state="NO HABILITADA";
            else if(id(row.get("revoked"))!=0)state="REVOCADA";
            else if("CERRADO".equals(row.get("cycle_status"))||today.isAfter(end))state="VENCIDA";
            else if(!"ACTIVO".equals(row.get("cycle_status")))state="CICLO NO ACTIVO";
            else if(today.isBefore(begins))state="POR INICIAR";
            else if(days<0)state="VENCIDA";
            else if(days<=7)state="POR VENCER";
            else state="VIGENTE";
            row.put("access_status",state);row.put("valid_until",until.toString());row.put("days_remaining",days);
        }
        return rows;
    }

    @GetMapping("/balances")
    public List<Map<String,Object>> balances(HttpServletRequest req){
        var user=auth.current(req,false);
        AuthService.role(user,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String site=AuthService.scope(user,"");
        return balances(site,0);
    }
    @GetMapping("/student/balances")
    public List<Map<String,Object>> mine(HttpServletRequest req){
        var user=auth.current(req,false);
        AuthService.role(user,AccessRules.ESTUDIANTE);
        long student=id(user.get("student_id"));
        if(student<1)deny("Falta el vínculo con tu expediente.");
        return balances(AuthService.scope(user,""),student);
    }
    // Calcula meses ya iniciados aunque todavía no exista el primer abono. No crea movimientos.
    private List<Map<String,Object>> balances(String site,long student){
        String today=java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).toString();
        return jdbc.queryForList(BALANCE_SQL+"""
            SELECT enrollment_id,month_number,amount_cents,paid_cents,scholarship,site,code,first_name,last_name,
                   cycle,cycle_id,cycle_status,modality,due FROM balances
            ORDER BY last_name COLLATE NOCASE,first_name COLLATE NOCASE,enrollment_id,month_number
            """,today,site,site,student,student,0,0,0);
    }

    // Una sola regla de vencimiento para tesorería, estudiantes y centro de mando.
    static final String BALANCE_SQL = """
            WITH RECURSIVE base AS (
              SELECT e.id,e.cycle_id,c.status AS cycle_status,e.student_id,e.enrollment_fee_cents,e.base_fee_cents,e.plan,c.name cycle,c.modality,c.payment_due,
                     s.site,s.code,s.first_name,s.last_name,
                     date(max(c.start_date,substr(e.created_at,1,10)),'start of month') first_month,
                     date(min(c.end_date,?),'start of month') last_month
              FROM enrollments e JOIN students s ON s.id=e.student_id JOIN cycles c ON c.id=e.cycle_id
              WHERE e.status='VALIDADA' AND e.revoked=0 AND s.archived_at IS NULL AND c.site=s.site
                AND (?='' OR s.site=?) AND (?=0 OR e.student_id=?)
                AND (?=0 OR (c.status='ACTIVO' AND (?=0 OR c.id=?)))
            ), months(n) AS (SELECT 1 UNION ALL SELECT n+1 FROM months WHERE n<60),
            concepts AS (
              SELECT b.enrollment_id,b.month_number,b.amount_cents,b.paid_cents,b.scholarship FROM billing_periods b JOIN base z ON z.id=b.enrollment_id
              UNION ALL
              SELECT z.id,n,z.base_fee_cents,0,0 FROM base z CROSS JOIN months
              WHERE n>1 AND z.plan='MENSUALIDAD' AND z.base_fee_cents>0
                AND date(z.first_month,'+'||(n-1)||' months')<=z.last_month
                AND NOT EXISTS(SELECT 1 FROM billing_periods b WHERE b.enrollment_id=z.id AND b.month_number=n)
              UNION ALL
              SELECT z.id,0,z.enrollment_fee_cents,COALESCE(p.total,0),0 FROM base z
              LEFT JOIN (SELECT enrollment_id,SUM(amount_cents) total FROM payments
                         WHERE voided=0 AND kind='MATRICULA' GROUP BY enrollment_id) p ON p.enrollment_id=z.id
              WHERE z.enrollment_fee_cents>0
            )
            , balances AS (SELECT b.*,z.student_id,z.cycle_id,z.cycle_status,z.site,z.code,z.first_name,z.last_name,z.cycle,z.modality,
                CASE WHEN b.month_number=1 THEN z.payment_due WHEN b.month_number>1
                  THEN date(z.first_month,'+'||(b.month_number-1)||' months') END AS due
            FROM concepts b JOIN base z ON z.id=b.enrollment_id
            )
            """;

    @GetMapping("/roster")
    public List<Map<String,Object>> roster(HttpServletRequest req){
        var user=auth.current(req,false);
        AuthService.role(user,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String scope=AuthService.scope(user,"");
        if(scope.isBlank()&&!AccessRules.ADMIN.equals(user.get("role")))deny("Falta la sede.");
        return jdbc.queryForList("""
            SELECT e.id AS matricula_id,s.code AS codigo,s.last_name AS apellidos,s.first_name AS nombres,s.site AS sede,
                   c.id AS ciclo_id,c.name AS ciclo,c.status AS estado_ciclo,c.modality AS modalidad,
                   COALESCE(NULLIF(trim(e.area),''),trim(e.admission_area),'') AS area,
                   CASE WHEN c.modality IN ('Primaria','Secundaria') AND (e.grade_snapshot IS NOT NULL OR s.education_level=c.modality)
                        AND CAST(COALESCE(e.grade_snapshot,s.academic_grade) AS INTEGER)>0 THEN COALESCE(e.grade_snapshot,s.academic_grade)||'.º' ELSE '' END AS grado,
                   r.name AS salon,r.shift AS turno
            FROM enrollments e JOIN students s ON e.student_id=s.id JOIN cycles c ON c.id=e.cycle_id
            JOIN classrooms r ON r.id=e.classroom_id
            WHERE e.status='VALIDADA' AND e.revoked=0 AND s.archived_at IS NULL
            AND s.site=c.site AND r.site=s.site AND (?='' OR s.site=?)
            ORDER BY s.last_name COLLATE NOCASE,s.first_name COLLATE NOCASE,e.id
            """,scope,scope);
    }

    record ExportSelection(List<Long> ids, String area) {}

    @PostMapping("/roster/excel")
    public org.springframework.http.ResponseEntity<byte[]> exportRoster(HttpServletRequest req,
            @RequestBody ExportSelection selection) throws java.io.IOException {
        var user=auth.current(req,true);
        AuthService.role(user,AccessRules.ADMIN,AccessRules.SECRETARIA);
        if(selection.ids()==null || selection.ids().isEmpty())
            throw new ApiProblem(HttpStatus.BAD_REQUEST,"Selecciona matrículas para descargar.");
        var ids=new HashSet<>(selection.ids());
        String selectedArea=str(selection.area());
        // El navegador solo selecciona filas. Los datos y la sede se verifican de nuevo en el servidor.
        var rows=roster(req).stream()
                .filter(row->ids.contains(id(row.get("matricula_id"))))
                .filter(row->selectedArea.isEmpty() || selectedArea.equals(RosterWorkbook.area(row)))
                .toList();
        if(rows.size()!=ids.size())
            throw new ApiProblem(HttpStatus.CONFLICT,"La selección cambió. Actualiza el padrón antes de descargar.");
        var day=java.time.LocalDate.now(java.time.ZoneId.of("America/Lima"));
        byte[] file=RosterWorkbook.create(rows,day);
        String origin=rows.stream().map(r->str(r.get("sede"))).distinct().count()==1?str(rows.getFirst().get("sede")):"";
        AuditTrail.record(jdbc,user,origin,"EXPORTAR_MATRICULADOS","excel",
                rows.size()+" matrículas · "+(selectedArea.isBlank()?"Todas las áreas":selectedArea));
        return org.springframework.http.ResponseEntity.ok()
            .header("Content-Type","application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
            .header("Content-Disposition","attachment; filename=Matriculados-PreU-"+day+".xlsx")
            .header("Cache-Control","no-store").body(file);
    }

    @GetMapping("/academic-overview")
    @org.springframework.transaction.annotation.Transactional
    public Map<String,Object> overview(HttpServletRequest req,@RequestParam(defaultValue="") String site,
                                        @RequestParam(defaultValue="0") long cycle) {
        var user=auth.current(req,false);
        AuthService.role(user,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String scope=AuthService.scope(user,site);
        if(!Set.of("","PUNO","JULIACA").contains(scope))deny("Sede no disponible.");
        var cycles=jdbc.queryForList("""
            SELECT id, name, site, modality FROM cycles WHERE status='ACTIVO' AND (?='' OR site=?)
            ORDER BY start_date DESC,id DESC
            """,scope,scope);
        if(cycle!=0 && cycles.stream().noneMatch(c->id(c.get("id"))==cycle))deny("Ciclo no disponible.");
        Object[] args={scope,scope,cycle,cycle};
        String validated="""
            FROM enrollments e JOIN students s ON e.student_id=s.id JOIN cycles c ON c.id=e.cycle_id
            WHERE e.status='VALIDADA' AND e.revoked=0 AND s.archived_at IS NULL AND s.site=c.site
              AND c.status='ACTIVO' AND (?='' OR c.site=?) AND (?=0 OR c.id=?)
            """;
        var trend=jdbc.queryForList("SELECT month,COUNT(*) AS total FROM ("+
            "SELECT substr(MIN(e.created_at),1,7) AS month "+validated+
            " GROUP BY s.id) GROUP BY month ORDER BY month",args);
        var areas=jdbc.queryForList("""
            SELECT COALESCE(NULLIF(trim(e.area),''),NULLIF(trim(e.admission_area),''),'Sin área') AS category,
                   COUNT(*) AS total
            """+validated+" GROUP BY category ORDER BY total DESC,category",args);
        // Un salón físico puede participar en varios ciclos. Cada ciclo administra sus propias plazas.
        var rooms=jdbc.queryForList("""
            WITH counts AS (
              SELECT e.cycle_id,e.classroom_id,
                     SUM(CASE WHEN e.status='VALIDADA' THEN 1 ELSE 0 END) AS confirmed,
                     SUM(CASE WHEN e.status='PENDIENTE DE VALIDACIÓN' THEN 1 ELSE 0 END) AS pending
              FROM enrollments e JOIN classrooms room ON room.id=e.classroom_id
              WHERE e.revoked=0 AND (?='' OR room.site=?)
              GROUP BY e.cycle_id,e.classroom_id
            )
            SELECT r.id,r.name,r.site,r.shift,r.modality,r.capacity,c.id cycle_id,c.name cycle,
                   COALESCE(b.confirmed,0) confirmed,COALESCE(b.pending,0) pending
            FROM classrooms r
            LEFT JOIN cycles c ON c.site=r.site AND c.modality=r.modality AND c.status='ACTIVO'
            LEFT JOIN counts b ON b.cycle_id=c.id AND b.classroom_id=r.id
            WHERE r.active=1 AND (?='' OR r.site=?) AND (?=0 OR c.id=?)
            ORDER BY r.site,r.name,c.id
            """,scope,scope,scope,scope,cycle,cycle);
        var now=java.time.ZonedDateTime.now(java.time.ZoneId.of("America/Lima"));
        var result=new LinkedHashMap<String,Object>();
        result.put("cycles",cycles);
        result.put("rooms",rooms);
        result.put("trend",trend);
        result.put("areas",areas);
        result.put("instant",now.toOffsetDateTime().toString());
        result.put("metrics",CommandMetrics.read(jdbc,scope,cycle,now.toLocalDate()));
        return result;
    }

    @GetMapping("/enrollments")
    public List<Map<String,Object>> enrollments(HttpServletRequest req,@RequestParam(defaultValue="") String site,@RequestParam(defaultValue="100") int limit) {
        var u=auth.current(req,false);requireRead(u,"enrollments");
        return enrollmentRows(u,site,limit,0,"","");
    }

    public record EnrollmentFilter(String search,String document,long before) {}

    @PostMapping("/enrollments/search")
    public List<Map<String,Object>> enrollmentHistory(HttpServletRequest req,@RequestBody EnrollmentFilter filter) {
        var u=auth.current(req,true);
        AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA,AccessRules.AUXILIAR);
        String search=str(filter.search()).strip();
        if(search.length()>100||filter.before()<0)throw new ApiProblem(HttpStatus.BAD_REQUEST,"Revisa los filtros.");
        // El registro 26 permite detectar otra página sin calcular todos los resultados.
        return enrollmentRows(u,"",26,filter.before(),search,str(filter.document()));
    }

    private List<Map<String,Object>> enrollmentRows(Map<String,Object> u,String site,int limit,long before,String search,String document) {
        StringBuilder q=new StringBuilder("SELECT e.id,e.requirements_dni,e.requirements_photos,EXISTS(SELECT 1 FROM portraits f WHERE f.enrollment_id=e.id) AS digital_photo,e.student_id,e.cycle_id,e.classroom_id,e.plan,e.fee_cents,COALESCE(e.enrollment_fee_cents,0) AS enrollment_fee_cents,COALESCE(e.enrollment_fee_cents,0)-(SELECT COALESCE(SUM(p.amount_cents),0) FROM payments p WHERE p.enrollment_id=e.id AND p.kind='MATRICULA' AND p.voided=0) AS registration_balance_cents,e.status,e.created_at,e.created_by,e.validated_by,e.validated_at,e.revoked,e.created_role,e.validation_note,CASE WHEN e.status='RECHAZADA' AND length(e.validation_note)>0 THEN 'OBSERVADA' ELSE e.status END AS display_status,s.code AS student_code,s.first_name,s.last_name,s.site,r.shift,r.name AS room,c.name AS cycle,c.modality,e.target_university,e.admission_area,e.area,e.professional_career FROM enrollments e JOIN students s ON s.id=e.student_id JOIN classrooms r ON r.id=e.classroom_id JOIN cycles c ON c.id=e.cycle_id WHERE s.archived_at IS NULL");
        List<Object> a=new ArrayList<>();String r=str(u.get("role"));
        if(r.equals(AccessRules.ESTUDIANTE)){q.append(" AND e.student_id=?");a.add(id(u.get("student_id")));}
        else if(r.equals(AccessRules.AUXILIAR)){q.append(" AND e.created_by=? AND s.site=?");a.add(id(u.get("id")));a.add(str(u.get("site")));}
        else {String s=AuthService.scope(u,site);if(!s.isBlank()){q.append(" AND s.site=?");a.add(s);}}
        if(before>0){q.append(" AND e.id<?");a.add(before);}
        if(!search.isBlank()){
            q.append(" AND (instr(lower(s.code),lower(?))>0 OR instr(lower(s.first_name||' '||s.last_name),lower(?))>0 OR instr(lower(s.last_name||' '||s.first_name),lower(?))>0 OR s.dni=?)");
            a.addAll(Collections.nCopies(4,search));
        }
        q.append(switch(document){
            case "" -> "";
            case "DNI" -> " AND e.revoked=0 AND e.requirements_dni=0";
            case "FOTO" -> " AND e.revoked=0 AND e.requirements_photos=0";
            case "PENDIENTES" -> " AND e.revoked=0 AND (e.requirements_photos=0 OR e.requirements_dni=0)";
            case "COMPLETO" -> " AND e.revoked=0 AND e.requirements_photos=1 AND e.requirements_dni=1";
            default -> throw new ApiProblem(HttpStatus.BAD_REQUEST,"Filtro de documentos inválido.");
        });
        q.append(" ORDER BY e.id DESC LIMIT ?");a.add(bounded(limit));return list(q.toString(),a);
    }
    @GetMapping("/payments")
    public List<Map<String,Object>> payments(HttpServletRequest req,@RequestParam(defaultValue="") String site,@RequestParam(defaultValue="100") int limit,
            @RequestParam(defaultValue="") String search,@RequestParam(defaultValue="0") long before) {
        var u=auth.current(req,false);requireRead(u,"payments");
        StringBuilder q=new StringBuilder("SELECT p.id,p.enrollment_id,p.amount_cents,p.kind,p.reference,p.at,p.voided,s.code AS student_code,s.first_name,s.last_name,s.site FROM payments p JOIN enrollments e ON e.id=p.enrollment_id JOIN students s ON s.id=e.student_id WHERE 1=1");
        List<Object> a=new ArrayList<>();
        if(AccessRules.ESTUDIANTE.equals(u.get("role"))){q.append(" AND e.student_id=?");a.add(id(u.get("student_id")));}
        else{String s=AuthService.scope(u,site);if(!s.isBlank()){q.append(" AND s.site=?");a.add(s);}}
        if(before>0){q.append(" AND p.id<?");a.add(before);}
        if(!search.isBlank()){
            if(search.length()>120)throw new ApiProblem(HttpStatus.BAD_REQUEST,"Acorta la búsqueda a 120 caracteres.");
            q.append(" AND (instr(lower(s.first_name||' '||s.last_name||' '||s.code||' '||p.reference),lower(?))>0 OR instr(lower(s.last_name||' '||s.first_name),lower(?))>0)");
            a.add(search.strip());a.add(search.strip());
        }
        q.append(" ORDER BY p.id DESC LIMIT ?");a.add(bounded(limit));return list(q.toString(),a);
    }
    @GetMapping("/attendance")
    public List<Map<String,Object>> attendance(HttpServletRequest req,@RequestParam(defaultValue="") String site,@RequestParam(defaultValue="") String day,@RequestParam(defaultValue="100") int limit) {
        var u=auth.current(req,false);requireRead(u,"attendance");
        boolean staff=Set.of(AccessRules.SECRETARIA,AccessRules.ADMIN,AccessRules.AUXILIAR).contains(u.get("role"));
        String alerts=staff?",l.status AS notice,l.phone AS guardian_phone,l.message AS message":"";
        StringBuilder q=new StringBuilder("SELECT a.id,a.enrollment_id,a.action,a.at,a.day,a.state,a.delay_minutes,a.operator_id,a.site,a.source,s.code AS student_code,s.first_name,s.last_name"+alerts+" FROM attendance a LEFT JOIN late_alerts l ON l.attendance_id=a.id JOIN enrollments e ON e.id=a.enrollment_id JOIN students s ON s.id=e.student_id WHERE 1=1");
        List<Object> a=new ArrayList<>();
        if(AccessRules.ESTUDIANTE.equals(u.get("role"))){q.append(" AND e.student_id=?");a.add(id(u.get("student_id")));}
        else {String s=AuthService.scope(u,site);if(!s.isBlank()){q.append(" AND a.site=?");a.add(s);}}
        if(!day.isBlank()){if(!day.matches("\\d{4}-\\d{2}-\\d{2}"))throw new ApiProblem(HttpStatus.BAD_REQUEST,"Fecha inválida.");q.append(" AND a.day=?");a.add(day);}
        q.append(" ORDER BY a.id DESC LIMIT ?");a.add(Math.min(3000,Math.max(1,limit)));return list(q.toString(),a);
    }
    @GetMapping("/cycles")
    public List<Map<String,Object>> cycles(HttpServletRequest req,@RequestParam(defaultValue="") String site) {
        var u=auth.current(req,false);requireRead(u,"cycles");
        String s=AuthService.scope(u,site);
        if(AccessRules.DOCENTE.equals(u.get("role")))return list("SELECT DISTINCT c.id,c.site,c.name,c.modality,c.start_date,c.end_date,c.status FROM cycles c JOIN schedules h ON h.cycle_id=c.id WHERE h.teacher_id=? ORDER BY c.id DESC",List.of(id(u.get("teacher_id"))));
        return s.isBlank()?list("SELECT id,site,name,modality,start_date,end_date,status,cycle_group FROM cycles ORDER BY id DESC",List.of())
             :list("SELECT id,site,name,modality,start_date,end_date,status,cycle_group FROM cycles WHERE site=? ORDER BY id DESC",List.of(s));
    }
    @GetMapping("/classrooms")
    public List<Map<String,Object>> classrooms(HttpServletRequest req,@RequestParam(defaultValue="") String site) {
        var u=auth.current(req,false);requireRead(u,"classrooms");
        if(AccessRules.DOCENTE.equals(u.get("role")))return list("SELECT DISTINCT r.id,r.site,r.name,r.shift,r.modality,r.capacity FROM classrooms r JOIN schedules h ON h.classroom_id=r.id WHERE h.teacher_id=?",List.of(id(u.get("teacher_id"))));
        if(AccessRules.ESTUDIANTE.equals(u.get("role")))return list("SELECT DISTINCT r.id,r.site,r.name,r.shift,r.modality,r.capacity FROM classrooms r JOIN enrollments e ON e.classroom_id=r.id WHERE e.student_id=?",List.of(id(u.get("student_id"))));
        String s=AuthService.scope(u,site);
        return s.isBlank()?list("SELECT id,site,name,shift,modality,capacity,active FROM classrooms ORDER BY id DESC",List.of())
             :list("SELECT id,site,name,shift,modality,capacity,active FROM classrooms WHERE site=? ORDER BY id DESC",List.of(s));
    }
    @GetMapping("/teachers")
    public List<Map<String,Object>> teachers(HttpServletRequest req) {
        var u=auth.current(req,false);requireRead(u,"teachers");
        String r=str(u.get("role"));
        if(r.equals(AccessRules.DOCENTE))return list("SELECT id,code,name,level,area,courses,sites FROM teachers WHERE id=?",List.of(id(u.get("teacher_id"))));
        if(r.equals(AccessRules.ESTUDIANTE))return list("SELECT DISTINCT t.id,t.code,t.name,t.level,t.area,t.courses FROM teachers t JOIN schedules h ON h.teacher_id=t.id JOIN enrollments e ON e.classroom_id=h.classroom_id WHERE e.student_id=?",List.of(id(u.get("student_id"))));
        if(r.equals(AccessRules.AUXILIAR))return list("SELECT id,code,name,level,area,courses FROM teachers WHERE sites LIKE ? LIMIT 150",List.of("%\""+str(u.get("site"))+"\"%"));
        return r.equals(AccessRules.ADMIN)?list("SELECT id,code,name,level,area,courses,sites,rate_cents FROM teachers LIMIT 150",List.of())
             :list("SELECT id,code,name,level,area,courses,sites FROM teachers WHERE sites LIKE ? LIMIT 150",List.of("%\""+str(u.get("site"))+"\"%"));
    }
    @GetMapping("/schedules")
    public List<Map<String,Object>> schedules(HttpServletRequest req,@RequestParam(defaultValue="") String site) {
        var u=auth.current(req,false);requireRead(u,"schedules");
        StringBuilder q=new StringBuilder("SELECT h.id,h.cycle_id,c.name AS cycle,c.modality,c.start_date,c.end_date,h.audience,h.classroom_id,h.teacher_id,h.course,h.weekday,h.start_time,h.end_time,r.name AS classroom,r.shift,r.site,t.name AS teacher FROM schedules h JOIN cycles c ON c.id=h.cycle_id JOIN classrooms r ON r.id=h.classroom_id JOIN teachers t ON t.id=h.teacher_id WHERE 1=1");
        List<Object> a=new ArrayList<>();String r=str(u.get("role"));
        if(r.equals(AccessRules.DOCENTE)){q.append(" AND h.teacher_id=?");a.add(id(u.get("teacher_id")));}
        else if(r.equals(AccessRules.ESTUDIANTE)){q.append(" AND EXISTS(SELECT 1 FROM enrollments e WHERE e.classroom_id=h.classroom_id AND e.cycle_id=h.cycle_id AND e.student_id=? AND e.status='VALIDADA' AND e.revoked=0)");a.add(id(u.get("student_id")));}
        else{String s=AuthService.scope(u,site);if(!s.isBlank()){q.append(" AND r.site=?");a.add(s);}}
        q.append(" ORDER BY c.start_date DESC,h.weekday,h.start_time");return list(q.toString(),a);
    }
    @GetMapping("/audit")
    public List<Map<String,Object>> audit(HttpServletRequest req,@RequestParam(defaultValue="") String site,@RequestParam(defaultValue="") String action) {
        var u=auth.current(req,false);requireRead(u,"audit");
        String s=AuthService.scope(u,site);
        if(action.length()>70)throw new ApiProblem(HttpStatus.BAD_REQUEST,"Acción de auditoría no válida.");
        return list("""
                SELECT id,at,actor_id,actor_name,role,site,action,target,details FROM audit
                WHERE (?='' OR site=?) AND (?='' OR action=?)
                ORDER BY id DESC LIMIT 150
                """,List.of(s,s,action,action));
    }
    @GetMapping("/dashboard")
    public Map<String,Object> dashboard(HttpServletRequest req){
        var u=auth.current(req,false);String role=str(u.get("role"));
        Map<String,Object> result=new LinkedHashMap<>();
        if(role.equals(AccessRules.DOCENTE)){
            result.put("horarios_asignados",jdbc.queryForObject("SELECT COUNT(*) FROM schedules WHERE teacher_id=?",Integer.class,id(u.get("teacher_id"))));
            result.put("materiales_publicados",jdbc.queryForObject("SELECT COUNT(*) FROM materials WHERE created_by=? AND review_status='APROBADO'",Integer.class,u.get("id")));
            result.put("ejercicios_propuestos",jdbc.queryForObject("SELECT COUNT(*) FROM exercise_bank WHERE teacher_id=?",Integer.class,u.get("teacher_id")));
            return result;
        }
        if(role.equals(AccessRules.ESTUDIANTE)){
            result.put("matriculas_validadas",jdbc.queryForObject("SELECT COUNT(*) FROM enrollments WHERE student_id=? AND status='VALIDADA' AND revoked=0",Integer.class,u.get("student_id")));
            result.put("simulacros_publicados",jdbc.queryForObject("SELECT COUNT(*) FROM exams x JOIN exam_submissions sub ON sub.exam_id=x.id WHERE sub.student_id=? AND x.status='PUBLICADO'",Integer.class,u.get("student_id")));
            result.put("asistencias",jdbc.queryForObject("SELECT COUNT(*) FROM attendance a JOIN enrollments e ON e.id=a.enrollment_id WHERE e.student_id=? AND a.action='ENTRADA'",Integer.class,u.get("student_id")));
            return result;
        }
        if(role.equals(AccessRules.AUXILIAR)){
            result.put("mis_matriculas",jdbc.queryForObject("SELECT COUNT(*) FROM enrollments WHERE created_by=?",Integer.class,u.get("id")));
            result.put("mis_matriculas_pendientes",jdbc.queryForObject("SELECT COUNT(*) FROM enrollments WHERE created_by=? AND status='PENDIENTE DE VALIDACIÓN'",Integer.class,u.get("id")));
            result.put("marcaciones_hoy",jdbc.queryForObject("SELECT COUNT(*) FROM attendance WHERE operator_id=? AND day=?",Integer.class,u.get("id"),java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).toString()));
            return result;
        }
        AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String scope=AuthService.scope(u,"");boolean all=scope.isBlank();
        String s=all?"":" AND s.site=?";
        String date=java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).toString();
        result.put("estudiantes_activos",all?jdbc.queryForObject("SELECT COUNT(*) FROM students s WHERE s.archived_at IS NULL",Integer.class):jdbc.queryForObject("SELECT COUNT(*) FROM students s WHERE s.archived_at IS NULL"+s,Integer.class,scope));
        result.put("matriculas_validadas",all?jdbc.queryForObject("SELECT COUNT(*) FROM enrollments e JOIN students s ON s.id=e.student_id WHERE e.status='VALIDADA' AND e.revoked=0 AND s.archived_at IS NULL",Integer.class):jdbc.queryForObject("SELECT COUNT(*) FROM enrollments e JOIN students s ON s.id=e.student_id WHERE e.status='VALIDADA' AND e.revoked=0 AND s.archived_at IS NULL"+s,Integer.class,scope));
        result.put("matriculas_pendientes",all?jdbc.queryForObject("SELECT COUNT(*) FROM enrollments e JOIN students s ON s.id=e.student_id WHERE e.status='PENDIENTE DE VALIDACIÓN'",Integer.class):jdbc.queryForObject("SELECT COUNT(*) FROM enrollments e JOIN students s ON s.id=e.student_id WHERE e.status='PENDIENTE DE VALIDACIÓN'"+s,Integer.class,scope));
        result.put("mensualidades_sin_cubrir",balances(scope,0).stream()
            .filter(r->id(r.get("month_number"))>0&&id(r.get("paid_cents"))<id(r.get("amount_cents"))).count());
        result.put("docentes_registrados",all?jdbc.queryForObject("SELECT COUNT(*) FROM teachers",Integer.class):jdbc.queryForObject("SELECT COUNT(*) FROM teachers WHERE sites LIKE ?",Integer.class,"%\""+scope+"\"%"));
        result.put("simulacros_publicados",all?jdbc.queryForObject("SELECT COUNT(*) FROM exams WHERE status='PUBLICADO'",Integer.class):jdbc.queryForObject("SELECT COUNT(*) FROM exams WHERE status='PUBLICADO' AND site=?",Integer.class,scope));
        result.put("asistencias_hoy",all?jdbc.queryForObject("SELECT COUNT(*) FROM attendance WHERE day=? AND action='ENTRADA'",Integer.class,date):jdbc.queryForObject("SELECT COUNT(*) FROM attendance WHERE day=? AND site=? AND action='ENTRADA'",Integer.class,date,scope));
        Long cents=all?jdbc.queryForObject("SELECT COALESCE(SUM(amount_cents),0) FROM payments WHERE substr(at,1,10)=? AND voided=0",Long.class,date):jdbc.queryForObject("SELECT COALESCE(SUM(p.amount_cents),0) FROM payments p JOIN enrollments e ON e.id=p.enrollment_id JOIN students s ON s.id=e.student_id WHERE substr(p.at,1,10)=? AND p.voided=0 AND s.site=?",Long.class,date,scope);
        result.put("ingresos_hoy_soles",cents==null?0:cents/100.0);
        return result;
    }
}
