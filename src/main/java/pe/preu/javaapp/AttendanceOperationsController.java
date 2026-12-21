package pe.preu.javaapp;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.*;
import java.util.*;

/** Cierre diario idempotente y tolerancias de asistencia por sede. */
@RestController
@RequestMapping("/api/attendance")
public class AttendanceOperationsController {
    private final JdbcTemplate db;private final AuthService auth;
    AttendanceOperationsController(JdbcTemplate db,AuthService auth){this.db=db;this.auth=auth;}
    private static String now(){return ZonedDateTime.now(ZoneId.of("America/Lima")).toString();}
    private static String str(Object v){return Objects.toString(v,"").strip();}
    private static void bad(String m){throw new ApiProblem(HttpStatus.BAD_REQUEST,m);}
    public Map<String,Object> tolerance(String site){
        String value=db.query("SELECT value FROM settings WHERE key='ATTENDANCE_TOLERANCE' AND site=?",rs->rs.next()?rs.getString(1):null,site);
        if(value==null)return Map.of("base_time","08:00","on_time_minutes",10,"late_minutes",30,"configured",false);
        String[] parts=value.split("\\|",-1);
        if(parts.length!=3)return Map.of("base_time","08:00","on_time_minutes",10,"late_minutes",30,"configured",false);
        try{return Map.of("base_time",parts[0],"on_time_minutes",Integer.parseInt(parts[1]),"late_minutes",Integer.parseInt(parts[2]),"configured",true);}
        catch(Exception x){return Map.of("base_time","08:00","on_time_minutes",10,"late_minutes",30,"configured",false);}
    }
    @GetMapping("/tolerances")
    public Map<String,Object> tolerance(HttpServletRequest req){
        var u=auth.current(req,false);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA,AccessRules.AUXILIAR);
        String place=AuthService.scope(u,"");
        if(place.isBlank())return Map.of("message","Elige sede para consultar tolerancias");
        return tolerance(place);
    }
    @PutMapping("/tolerances") @Transactional
    public Map<String,Object> updateTolerance(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=auth.current(req,true);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String place=AuthService.scope(u,str(p.get("site")));if(place.isBlank())bad("Indica sede.");
        String time=str(p.get("base_time"));try{LocalTime.parse(time);}catch(Exception e){bad("Hora inválida, utiliza HH:mm.");}
        int onTime,late;
        try{onTime=Integer.parseInt(str(p.get("on_time_minutes")));late=Integer.parseInt(str(p.get("late_minutes")));}catch(Exception e){bad("Tolerancias inválidas.");return Map.of();}
        if(onTime<0||onTime>90||late<onTime||late>240)bad("Tolerancia fuera de rango.");
        db.update("INSERT INTO settings(key,site,value) VALUES ('ATTENDANCE_TOLERANCE',?,?) ON CONFLICT(key,site) DO UPDATE SET value=excluded.value",place,time+"|"+onTime+"|"+late);
        db.update("INSERT INTO audit(at,actor_id,actor_name,role,site,action,target,details) VALUES (?,?,?,?,?,'ACTUALIZAR_TOLERANCIAS','asistencia','{}')",now(),u.get("id"),u.get("username"),u.get("role"),place);
        return Map.of("site",place,"base_time",time,"on_time_minutes",onTime,"late_minutes",late);
    }
    @GetMapping("/absences")
    public List<Map<String,Object>> absences(HttpServletRequest req){
        var actor=auth.current(req,false);
        String select="""
                SELECT f.id,f.day,f.site,s.code,s.first_name,s.last_name,r.name AS classroom,
                       COALESCE(j.status,'SIN SOLICITUD') AS revision
                FROM attendance_absences f JOIN enrollments e ON e.id=f.enrollment_id
                JOIN students s ON s.id=e.student_id JOIN classrooms r ON r.id=e.classroom_id
                LEFT JOIN attendance_justifications j ON j.enrollment_id=f.enrollment_id AND j.day=f.day
                """;
        String order=" ORDER BY f.day DESC,f.id DESC LIMIT 150";
        if(AccessRules.ESTUDIANTE.equals(actor.get("role"))) {
            return db.queryForList(select+" WHERE e.student_id=?"+order,actor.get("student_id"));
        }
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA,AccessRules.AUXILIAR);
        String site=AuthService.scope(actor,"");
        select=select.replace("AS revision","AS revision,j.reason AS motivo");
        return site.isBlank()?db.queryForList(select+order):db.queryForList(select+" WHERE f.site=?"+order,site);
    }

    @PostMapping("/absences/{id}/review-request") @Transactional
    public Map<String,Object> requestReview(@PathVariable long id,@RequestBody Map<String,Object> body,HttpServletRequest req){
        var actor=auth.current(req,true);
        AuthService.role(actor,AccessRules.AUXILIAR,AccessRules.SECRETARIA);
        var absence=findAbsence(id,actor);
        int inserted=db.update("""
                INSERT INTO attendance_justifications(enrollment_id,day,reason,status,created_by,created_at)
                VALUES (?,?,?,'PENDIENTE',?,?) ON CONFLICT(enrollment_id,day) DO NOTHING
                """,absence.get("enrollment_id"),absence.get("day"),reason(body),actor.get("id"),now());
        if(inserted!=1)throw new ApiProblem(HttpStatus.CONFLICT,"Esta falta ya tiene una solicitud.");
        audit(actor,"SOLICITAR_RECTIFICACION","falta:"+id,str(absence.get("site")));
        return Map.of("revision","PENDIENTE");
    }

    @PostMapping("/absences/{id}/review") @Transactional
    public Map<String,Object> review(@PathVariable long id,@RequestBody Map<String,Object> body,HttpServletRequest req){
        var actor=auth.current(req,true);
        AuthService.role(actor,AccessRules.SECRETARIA);
        var absence=findAbsence(id,actor);
        String decision=str(body.get("decision"));
        if(!Set.of("RECTIFICADA","RECHAZADA").contains(decision))bad("Selecciona una decisión válida.");
        int changed=db.update("""
                UPDATE attendance_justifications SET status=?,reviewed_by=?,reviewed_at=?
                WHERE enrollment_id=? AND day=? AND status='PENDIENTE'
                """,decision,actor.get("id"),now(),absence.get("enrollment_id"),absence.get("day"));
        if(changed!=1)throw new ApiProblem(HttpStatus.CONFLICT,"No hay una solicitud pendiente para esta falta.");
        audit(actor,"REVISAR_RECTIFICACION","falta:"+id+" · "+decision,str(absence.get("site")));
        return Map.of("revision",decision);
    }

    private Map<String,Object> findAbsence(long id,Map<String,Object> actor){
        var rows=db.queryForList("SELECT enrollment_id,day,site FROM attendance_absences WHERE id=?",id);
        if(rows.isEmpty())throw new ApiProblem(HttpStatus.NOT_FOUND,"Falta inexistente.");
        var absence=rows.getFirst();
        AuthService.scope(actor,str(absence.get("site")));
        return absence;
    }

    @GetMapping("/suspensions")
    public List<Map<String,Object>> suspensions(HttpServletRequest req){
        var actor=auth.current(req,false);
        AuthService.role(actor,AccessRules.SECRETARIA,AccessRules.AUXILIAR);
        return db.queryForList("SELECT day,reason FROM attendance_suspensions WHERE site=? ORDER BY day DESC LIMIT 60",AuthService.scope(actor,""));
    }

    @PostMapping("/suspensions") @Transactional
    public Map<String,Object> suspend(@RequestBody Map<String,Object> body,HttpServletRequest req){
        var actor=auth.current(req,true);
        AuthService.role(actor,AccessRules.SECRETARIA);
        String site=AuthService.scope(actor,"");
        String day=str(body.get("day"));
        try{day=LocalDate.parse(day).toString();}catch(java.time.format.DateTimeParseException invalid){bad("Fecha inválida.");}
        int changed=db.update("""
                INSERT INTO attendance_suspensions(site,day,reason,created_by,created_at)
                SELECT ?,?,?,?,?
                WHERE NOT EXISTS(SELECT 1 FROM attendance_closed_days WHERE site=? AND day=?)
                  AND NOT EXISTS(SELECT 1 FROM attendance WHERE site=? AND day=?)
                ON CONFLICT(site,day) DO NOTHING
                """,site,day,reason(body),actor.get("id"),now(),site,day,site,day);
        if(changed!=1)throw new ApiProblem(HttpStatus.CONFLICT,"La fecha ya está suspendida, cerrada o tiene marcaciones.");
        audit(actor,"SUSPENDER_CLASES","dia:"+day,site);
        return Map.of("day",day,"site",site);
    }

    private static String reason(Map<String,Object> body){
        String reason=str(body.get("reason"));
        if(reason.isBlank()||reason.length()>500)bad("Indica un motivo de 1 a 500 caracteres.");
        return reason;
    }

    private void audit(Map<String,Object> actor,String action,String target,String site){
        db.update("INSERT INTO audit(at,actor_id,actor_name,role,site,action,target,details) VALUES (?,?,?,?,?,?,?,'{}')",
                now(),actor.get("id"),actor.get("username"),actor.get("role"),site,action,target);
    }
    @PostMapping("/close") @Transactional
    public Map<String,Object> close(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=auth.current(req,true);AuthService.role(u,AccessRules.SECRETARIA,AccessRules.AUXILIAR);
        if(!Boolean.TRUE.equals(p.get("confirm")))bad("Confirma expresamente el cierre diario.");
        String day=str(p.get("day"));LocalDate date;try{date=LocalDate.parse(day);}catch(Exception e){bad("Fecha inválida.");return Map.of();}
        if(date.isAfter(LocalDate.now(ZoneId.of("America/Lima"))))bad("No puedes cerrar un día futuro.");
        if(date.isBefore(LocalDate.now(ZoneId.of("America/Lima")).minusDays(31)))bad("Cierre demasiado antiguo. Requiere revisión administrativa.");
        String site=str(u.get("site"));if(site.isBlank())bad("La cuenta no tiene sede.");
        Integer closed=db.queryForObject("SELECT COUNT(*) FROM attendance_closed_days WHERE site=? AND day=?",Integer.class,site,day);
        if(closed!=null&&closed!=0)throw new ApiProblem(HttpStatus.CONFLICT,"Ese día ya está cerrado.");
        int weekday=date.getDayOfWeek().getValue()-1;
        List<Long> enrolled = db.queryForList("""
                SELECT DISTINCT e.id FROM enrollments e
                JOIN students s ON s.id=e.student_id
                JOIN cycles c ON c.id=e.cycle_id
                JOIN schedules h ON h.classroom_id=e.classroom_id AND h.cycle_id=e.cycle_id
                WHERE s.site=? AND h.weekday=? AND (h.audience='' OR h.audience=e.area OR h.audience=e.grade_snapshot||'.º') AND e.status='VALIDADA' AND e.revoked=0
                  AND s.archived_at IS NULL AND c.status='ACTIVO' AND ? BETWEEN c.start_date AND c.end_date
                  AND substr(e.created_at,1,10)<=?
                  AND COALESCE(substr(NULLIF(e.validated_at,''),1,10),substr(e.created_at,1,10))<=?
                  AND (NULLIF(e.start_date,'') IS NULL OR substr(e.start_date,1,10)<=?)
                  AND NOT EXISTS (SELECT 1 FROM attendance_suspensions x WHERE x.site=s.site AND x.day=?)
                  AND NOT EXISTS (SELECT 1 FROM attendance a
                      WHERE a.enrollment_id=e.id AND a.day=? AND a.action='ENTRADA')
                """, Long.class, site, weekday, day, day, day, day, day, day);
        db.update("INSERT INTO attendance_closed_days(site,day,closed_by,closed_at) VALUES (?,?,?,?)",site,day,u.get("id"),now());
        int added=0;
        for(long eid:enrolled){
            int inserted=db.update("INSERT OR IGNORE INTO attendance_absences(enrollment_id,site,day,operator_id,created_at) VALUES (?,?,?,?,?)",eid,site,day,u.get("id"),now());
            if(inserted==1){
                Long studentId=db.queryForObject("SELECT student_id FROM enrollments WHERE id=?",Long.class,eid);
                PortalNotices.student(db,studentId,"Inasistencia registrada","Revisa tu asistencia del "+day+" en el portal.",now());
                added++;
            }
        }
        db.update("INSERT INTO audit(at,actor_id,actor_name,role,site,action,target,details) VALUES (?,?,?,?,?,'CIERRE_ASISTENCIA',?,'{}')",now(),u.get("id"),u.get("username"),u.get("role"),site,"dia:"+day);
        return Map.of("site",site,"day",day,"absences_created",added,"closed",true);
    }
}
