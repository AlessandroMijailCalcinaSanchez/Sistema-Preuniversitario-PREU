package pe.preu.javaapp;

import java.nio.file.*;
import java.time.*;
import java.util.*;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import static pe.preu.javaapp.AccessRules.*;

/** Consultas y acciones internas. Los vínculos de sede y persona se obtienen de la sesión. */
@RestController
@RequestMapping("/api")
public class OperationsRC6Controller {
    private final JdbcTemplate db;
    private final AuthService auth;
    private static final ZoneId LIMA=ZoneId.of("America/Lima");

    OperationsRC6Controller(JdbcTemplate db,AuthService auth){this.db=db;this.auth=auth;}
    private Map<String,Object> actor(HttpServletRequest req,boolean write,String... roles){
        var user=auth.current(req,write);
        AuthService.role(user,roles);
        return user;
    }
    private static ApiProblem invalid(String message){return new ApiProblem(HttpStatus.BAD_REQUEST,message);}
    private static String read(Map<String,Object> p,String key,int max){
        String value=Objects.toString(p.get(key),"").strip();
        if(value.isEmpty()||value.length()>max)throw invalid("Revisa el campo "+key+".");
        return value;
    }
    private static int number(Map<String,Object> p,String key,int min,int max){
        try{
            int n=Integer.parseInt(read(p,key,10));
            if(n>=min&&n<=max)return n;
        }catch(NumberFormatException ignored){}
        throw invalid("Valor fuera del intervalo permitido para "+key+".");
    }
    private static LocalDate date(Map<String,Object> p,String key){
        try{return LocalDate.parse(read(p,key,10));}catch(DateTimeException ex){throw invalid("Fecha inválida.");}
    }

    @GetMapping("/attendance/live")
    public Map<String,Object> live(HttpServletRequest req){
        var u=actor(req,false,AUXILIAR,SECRETARIA);
        String site=AuthService.scope(u,"");
        var today=LocalDate.now(LIMA);
        String day=today.toString();
        boolean suspended=db.queryForObject("SELECT COUNT(*) FROM attendance_suspensions WHERE site=? AND day=?",Integer.class,site,day)>0;
        boolean closed=db.queryForObject("SELECT COUNT(*) FROM attendance_closed_days WHERE site=? AND day=?",Integer.class,site,day)>0;
        var rows=db.queryForList("""
            SELECT r.name AS room,r.shift,r.id AS room_id,c.name AS cycle,c.modality,
                   s.last_name||', '||s.first_name AS student,s.code,a.at,a.delay_minutes,
                   CASE WHEN a.state IN ('TARDE','TARDANZA') THEN 'Tardanza'
                     WHEN a.id IS NOT NULL THEN 'Puntual'
                     WHEN j.status='RECTIFICADA' THEN 'Justificada'
                     WHEN f.id IS NOT NULL THEN 'Ausente'
                     WHEN ?=1 THEN 'Suspendida'
                     WHEN EXISTS(SELECT 1 FROM schedules h WHERE h.cycle_id=c.id AND h.classroom_id=r.id
                          AND h.weekday=? AND (h.audience='' OR h.audience=e.area OR h.audience=e.grade_snapshot||'.º'))
                       THEN 'Sin marcar' ELSE 'Sin clase' END AS state
            FROM enrollments e JOIN students s ON s.id=e.student_id JOIN cycles c ON c.id=e.cycle_id
            JOIN classrooms r ON r.id=e.classroom_id
            LEFT JOIN attendance a ON a.enrollment_id=e.id AND a.day=? AND a.action='ENTRADA' AND a.site=s.site
            LEFT JOIN attendance_absences f ON f.enrollment_id=e.id AND f.day=? AND f.site=s.site
            LEFT JOIN attendance_justifications j ON j.enrollment_id=e.id AND j.day=?
            WHERE e.status='VALIDADA' AND e.revoked=0 AND c.status='ACTIVO' AND s.archived_at IS NULL
              AND s.site=? AND r.site=s.site AND c.site=s.site AND ? BETWEEN c.start_date AND c.end_date
              AND substr(e.created_at,1,10)<=? AND COALESCE(substr(NULLIF(e.validated_at,''),1,10),'')<=?
              AND COALESCE(substr(e.start_date,1,10),'')<=?
            ORDER BY r.name,s.last_name,s.first_name
            """,suspended?1:0,today.getDayOfWeek().getValue()-1,day,day,day,site,day,day,day,day);
        return Map.of("rows",rows,"site",site,"day",day,"suspended",suspended,"closed",closed);
    }
    @GetMapping("/teaching/results")
    public List<Map<String,Object>> teaching(HttpServletRequest req){
        var u=actor(req,false,DOCENTE);
        return db.queryForList("""
            SELECT x.id AS exam_id,x.title,x.exam_date,x.modality,x.site,r.name AS room,r.shift,
                   s.code,s.last_name||', '||s.first_name AS student,b.score,x.max_score,b.correct,b.incorrect,b.blank,b.absent
            FROM exams x JOIN exam_submissions b ON b.exam_id=x.id
            JOIN enrollments e ON e.student_id=b.student_id AND e.classroom_id=x.classroom_id AND e.cycle_id=x.cycle_id
            JOIN students s ON s.id=b.student_id JOIN classrooms r ON r.id=x.classroom_id
            WHERE x.status='PUBLICADO' AND e.revoked=0 AND e.status='VALIDADA' AND s.archived_at IS NULL
              AND x.site=r.site AND s.site=r.site
              AND EXISTS(SELECT 1 FROM schedules h WHERE h.teacher_id=? AND h.cycle_id=x.cycle_id AND h.classroom_id=x.classroom_id
                AND (h.audience='' OR h.audience=e.area OR h.audience=e.grade_snapshot||'.º'))
            ORDER BY x.exam_date DESC,x.id DESC,s.last_name,s.first_name
            """,u.get("teacher_id"));
    }
    @PostMapping("/exams/{id}/announce") @Transactional
    public Map<String,Object> announce(@PathVariable long id,@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=actor(req,true,ADMIN,SECRETARIA);
        String site=AuthService.scope(u,"");
        if(!(p.get("visible") instanceof Boolean visible))throw invalid("Indica si deseas anunciar la fecha.");
        var found=db.queryForList("SELECT site FROM exams WHERE id=? AND status='BORRADOR' AND question_count>0 AND (?='' OR site=?)",String.class,id,site,site);
        if(found.isEmpty())throw invalid("El simulacro no está disponible para anunciar.");
        db.update("UPDATE exams SET announced=? WHERE id=?",visible?1:0,id);
        AuditTrail.record(db,u,found.getFirst(),visible?"ANUNCIAR_SIMULACRO":"RETIRAR_ANUNCIO","simulacro:"+id,"");
        return Map.of("announced",visible);
    }
    @GetMapping("/student/calendar")
    public List<Map<String,Object>> calendar(HttpServletRequest req){
        var u=actor(req,false,ESTUDIANTE);
        return db.queryForList("""
            SELECT x.title,x.exam_date,x.modality,r.name AS room,r.shift,x.site,
                CASE WHEN x.status='PUBLICADO' THEN 'Resultados publicados' ELSE 'Anunciado' END AS state
            FROM exams x JOIN enrollments e ON e.cycle_id=x.cycle_id AND e.classroom_id=x.classroom_id
            JOIN classrooms r ON r.id=e.classroom_id
            WHERE e.student_id=? AND e.status='VALIDADA' AND e.revoked=0 AND x.site=r.site
              AND (x.status='PUBLICADO' OR (x.announced=1 AND x.status='BORRADOR'))
            ORDER BY x.exam_date,x.id
            """,u.get("student_id"));
    }
    @GetMapping("/scholarships")
    public List<Map<String,Object>> scholarships(HttpServletRequest req){
        actor(req,false,ADMIN);
        return db.queryForList("""
            SELECT e.id,s.code,s.site,s.last_name||', '||s.first_name AS student,c.name AS cycle,c.modality,
               e.base_fee_cents,e.discount_percent,e.discount_reason,b.amount_cents,b.paid_cents
            FROM enrollments e JOIN students s ON s.id=e.student_id JOIN cycles c ON c.id=e.cycle_id
            JOIN billing_periods b ON b.enrollment_id=e.id AND b.month_number=1
            WHERE e.status='VALIDADA' AND e.revoked=0 AND s.archived_at IS NULL
            ORDER BY e.discount_percent DESC,e.id DESC
            """);
    }
    @PostMapping("/scholarships/{id}") @Transactional
    public Map<String,Object> grant(@PathVariable long id,@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=actor(req,true,ADMIN);
        int percent=number(p,"percent",0,100);
        String reason=read(p,"reason",240);
        var rows=db.queryForList("""
            SELECT e.base_fee_cents,e.discount_percent,s.site FROM enrollments e JOIN students s ON e.student_id=s.id
            WHERE e.id=? AND e.status='VALIDADA' AND e.revoked=0 AND s.archived_at IS NULL
            """,id);
        if(rows.isEmpty())throw invalid("Revisa el estado de la matrícula.");
        var row=rows.getFirst();
        long base=AuthService.num(row.get("base_fee_cents"));
        if(base<=0)throw invalid("Falta la mensualidad base.");
        long amount=Math.round(base*(100-percent)/100.0);
        if(db.update("UPDATE billing_periods SET amount_cents=?,scholarship=? WHERE enrollment_id=? AND month_number=1 AND paid_cents=0 AND NOT EXISTS (SELECT 1 FROM billing_periods WHERE enrollment_id=? AND paid_cents>0)",amount,percent,id,id)!=1)
            throw invalid("La matrícula no tiene un primer mes editable o ya registra mensualidades pagadas.");
        db.update("UPDATE enrollments SET discount_percent=?,discount_reason=?,discount_by=?,fee_cents=? WHERE id=?",percent,reason,u.get("id"),amount,id);
        AuditTrail.record(db,u,row.get("site"),"CAMBIAR_BECA","matricula:"+id,row.get("discount_percent")+"% a "+percent+"% · "+reason);
        return Map.of("amount_cents",amount);
    }
    @GetMapping("/teacher-payments")
    public List<Map<String,Object>> payments(HttpServletRequest req){
        var u=actor(req,false,ADMIN,DOCENTE);
        return db.queryForList("""
            SELECT p.id,t.name AS teacher,t.code,p.site,p.period_from,p.period_to,p.paid_on,p.amount_cents,p.reference,p.voided,p.void_reason
            FROM teacher_payments p JOIN teachers t ON t.id=p.teacher_id
            WHERE ?='ADMINISTRADOR' OR p.teacher_id=? ORDER BY p.paid_on DESC,p.id DESC
            """,u.get("role"),u.get("teacher_id"));
    }
    @PostMapping("/teacher-payments") @Transactional
    public Map<String,Object> register(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=actor(req,true,ADMIN);
        int tid=number(p,"teacher_id",1,Integer.MAX_VALUE), cents=number(p,"amount_cents",1,100000000);
        var from=date(p,"period_from");var to=date(p,"period_to");var paid=date(p,"paid_on");
        String site=read(p,"site",16),ref=read(p,"reference",100);
        if(from.isAfter(to)||paid.isAfter(LocalDate.now(LIMA)))throw invalid("Revisa el periodo o la fecha de pago.");
        if(db.queryForObject("SELECT COUNT(*) FROM teachers t JOIN sites s ON s.code=? WHERE t.id=? AND instr(t.sites, char(34)||s.code||char(34))>0",Integer.class,site,tid)!=1)
            throw invalid("El docente no está asignado a la sede.");
        if(db.update("INSERT INTO teacher_payments(teacher_id,site,period_from,period_to,paid_on,amount_cents,reference,created_by) VALUES(?,?,?,?,?,?,?,?) ON CONFLICT(reference) DO NOTHING",tid,site,from.toString(),to.toString(),paid.toString(),cents,ref,u.get("id"))!=1)
            throw invalid("La referencia de este pago ya existe.");
        AuditTrail.record(db,u,site,"REGISTRAR_PAGO_DOCENTE","docente:"+tid,ref+" · "+cents+" céntimos");
        return Map.of("ok",true);
    }
    @PostMapping("/teacher-payments/{id}/void") @Transactional
    public Map<String,Object> cancel(@PathVariable long id,@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=actor(req,true,ADMIN);String reason=read(p,"reason",240);
        if(db.update("UPDATE teacher_payments SET voided=1,void_reason=? WHERE id=? AND voided=0",reason,id)!=1)
            throw invalid("Pago no encontrado o ya anulado.");
        AuditTrail.record(db,u,db.queryForObject("SELECT site FROM teacher_payments WHERE id=?",String.class,id),"ANULAR_PAGO_DOCENTE","pago:"+id,reason);
        return Map.of("ok",true);
    }
}
