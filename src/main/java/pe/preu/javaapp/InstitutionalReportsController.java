package pe.preu.javaapp;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class InstitutionalReportsController {
    private final JdbcTemplate db;
    private final AuthService auth;

    InstitutionalReportsController(JdbcTemplate db,AuthService auth){
        this.db=db;
        this.auth=auth;
    }

    @GetMapping("/notices")
    public List<Map<String,Object>> notices(HttpServletRequest req){
        var actor=auth.current(req,false);
        return db.queryForList("""
                SELECT id,title,body,read,at FROM notices
                WHERE user_id=? ORDER BY read,id DESC LIMIT 100
                """,actor.get("id"));
    }

    @PostMapping("/notices/{id}/read")
    public Map<String,Object> markRead(@PathVariable long id,HttpServletRequest req){
        var actor=auth.current(req,true);
        int updated=db.update("UPDATE notices SET read=1 WHERE user_id=? AND id=?",actor.get("id"),id);
        if(updated!=1)throw new ApiProblem(HttpStatus.NOT_FOUND,"Aviso inexistente.");
        return Map.of("id",id,"read",true);
    }

    @GetMapping("/reports/operations")
    public List<Map<String,Object>> operations(@RequestParam String from,@RequestParam String to,
            @RequestParam(defaultValue="") String site,HttpServletRequest req){
        var actor=auth.current(req,false);
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String scope=AuthService.scope(actor,site.strip());
        LocalDate start=date(from),end=date(to);
        if(start.isAfter(end))throw new ApiProblem(HttpStatus.BAD_REQUEST,"La fecha inicial debe ser anterior o igual a la final.");
        if(end.isAfter(LocalDate.now(ZoneId.of("America/Lima"))))throw new ApiProblem(HttpStatus.BAD_REQUEST,"La fecha final no puede ser futura.");
        return db.queryForList("""
                WITH bounds AS (SELECT ? AS start_day,? AS end_day)
                SELECT site.code AS sede,
                  (SELECT COUNT(*) FROM enrollments e JOIN cycles c ON c.id=e.cycle_id
                   WHERE c.site=site.code AND SUBSTR(e.validated_at,1,10) BETWEEN b.start_day AND b.end_day
                     AND e.status='VALIDADA' AND e.revoked=0) AS matriculas_validadas,
                  (SELECT COALESCE(SUM(p.amount_cents),0) FROM payments p
                   JOIN enrollments e ON e.id=p.enrollment_id JOIN cycles c ON c.id=e.cycle_id
                   WHERE c.site=site.code AND SUBSTR(p.at,1,10) BETWEEN b.start_day AND b.end_day
                     AND p.voided=0) AS ingresos_registrados_cents,
                  (SELECT COUNT(*) FROM cash_closures cc
                   WHERE cc.site=site.code AND cc.day BETWEEN b.start_day AND b.end_day) AS cierres_de_caja,
                  (SELECT COUNT(*) FROM attendance a WHERE a.site=site.code AND a.action='ENTRADA'
                   AND a.day BETWEEN b.start_day AND b.end_day) AS entradas,
                  (SELECT COUNT(*) FROM attendance_absences f WHERE f.site=site.code
                   AND f.day BETWEEN b.start_day AND b.end_day
                   AND NOT EXISTS(SELECT 1 FROM attendance_justifications j
                     WHERE j.enrollment_id=f.enrollment_id AND j.day=f.day AND j.status='RECTIFICADA')) AS faltas_vigentes,
                  (SELECT COUNT(*) FROM exams x WHERE x.site=site.code AND x.status='PUBLICADO'
                   AND SUBSTR(x.published_at,1,10) BETWEEN b.start_day AND b.end_day) AS simulacros_publicados
                FROM sites site CROSS JOIN bounds b WHERE (?='' OR site.code=?) ORDER BY site.code
                """,start.toString(),end.toString(),scope,scope);
    }

    @GetMapping(value="/reports/operations.csv",produces="text/csv")
    public ResponseEntity<byte[]> export(@RequestParam String from,@RequestParam String to,
            @RequestParam(defaultValue="") String site,HttpServletRequest req){
        var data=operations(from,to,site,req);
        StringBuilder csv=new StringBuilder("\uFEFF");
        ExamController.appendCsvRow(csv,List.of("Desde","Hasta","Sede","Matrículas validadas","Ingresos (PEN)","Cierres de caja","Entradas","Faltas vigentes","Simulacros publicados"));
        for(var row:data){
            var amount=java.math.BigDecimal.valueOf(((Number)row.get("ingresos_registrados_cents")).longValue(),2);
            ExamController.appendCsvRow(csv,List.of(from,to,row.get("sede"),row.get("matriculas_validadas"),amount,
                    row.get("cierres_de_caja"),row.get("entradas"),row.get("faltas_vigentes"),row.get("simulacros_publicados")));
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION,"attachment; filename=reporte-operativo.csv")
                .contentType(new MediaType("text","csv",StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static LocalDate date(String value){
        try{return LocalDate.parse(value);}
        catch(DateTimeParseException invalid){throw new ApiProblem(HttpStatus.BAD_REQUEST,"Indica una fecha válida.");}
    }
}
