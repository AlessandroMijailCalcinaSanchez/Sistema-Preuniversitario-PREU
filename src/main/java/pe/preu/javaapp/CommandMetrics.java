package pe.preu.javaapp;

import org.springframework.jdbc.core.JdbcTemplate;
import java.time.LocalDate;
import java.util.Map;

/** Todas las consultas participan en la transacción de academic-overview. */
final class CommandMetrics {
    private CommandMetrics() {}

    // Comparte con Asistencia en vivo la distinción entre sin marcar, ausente y sin clase.
    static final String ATTENDANCE = """
                   CASE WHEN a.state IN ('TARDE','TARDANZA') THEN 'Tardanza'
                     WHEN a.id IS NOT NULL THEN 'Puntual'
                     WHEN j.status='RECTIFICADA' THEN 'Justificada'
                     WHEN f.id IS NOT NULL THEN 'Ausente'
                     WHEN EXISTS(SELECT 1 FROM attendance_suspensions su WHERE su.site=s.site AND su.day=?) THEN 'Suspendida'
                     WHEN EXISTS(SELECT 1 FROM schedules h WHERE h.cycle_id=c.id AND h.classroom_id=r.id
                          AND h.weekday=? AND (h.audience='' OR h.audience=e.area OR h.audience=e.grade_snapshot||'.º'))
                       THEN 'Sin marcar' ELSE 'Sin clase' END AS state
            FROM enrollments e JOIN students s ON s.id=e.student_id JOIN cycles c ON c.id=e.cycle_id
            JOIN classrooms r ON r.id=e.classroom_id
            LEFT JOIN attendance a ON a.enrollment_id=e.id AND a.day=? AND a.action='ENTRADA' AND a.site=s.site
            LEFT JOIN attendance_absences f ON f.enrollment_id=e.id AND f.day=? AND f.site=s.site
            LEFT JOIN attendance_justifications j ON j.enrollment_id=e.id AND j.day=?
            WHERE e.status='VALIDADA' AND e.revoked=0 AND c.status='ACTIVO' AND s.archived_at IS NULL
              AND (?='' OR s.site=?) AND (?=0 OR c.id=?) AND r.site=s.site AND c.site=s.site AND ? BETWEEN c.start_date AND c.end_date
              AND substr(e.created_at,1,10)<=? AND COALESCE(substr(NULLIF(e.validated_at,''),1,10),'')<=?
              AND COALESCE(substr(e.start_date,1,10),'')<=?
            """;

    static Object[] attendanceArgs(LocalDate today,String site,long cycle) {
        String d=today.toString();
        return new Object[]{d,today.getDayOfWeek().getValue()-1,d,d,d,site,site,cycle,cycle,d,d,d,d};
    }

    private static final String SCOPE = """
            WITH selected AS (
                SELECT e.id,e.student_id,e.cycle_id,e.classroom_id,e.status,c.site
                FROM enrollments e JOIN students s ON s.id=e.student_id JOIN cycles c ON c.id=e.cycle_id
                WHERE e.revoked=0 AND s.archived_at IS NULL AND s.site=c.site AND c.status='ACTIVO'
                  AND (?='' OR c.site=?) AND (?=0 OR c.id=?)
            )
            """;

    static Map<String,Object> read(JdbcTemplate db,String site,long cycle,LocalDate today) {
        String day=today.toString(),start=today.minusDays(6).toString();
        Object[] args={site,site,cycle,cycle};
        var totals=db.queryForList(SCOPE+"""
            SELECT site,COUNT(DISTINCT CASE WHEN status='VALIDADA' THEN student_id END) students,
                   SUM(status='VALIDADA') confirmed, SUM(status='PENDIENTE DE VALIDACIÓN') pending
            FROM selected GROUP BY site ORDER BY site
            """,args);
        var attendance=db.queryForList("SELECT site,room,room_id,cycle,state,COUNT(*) total FROM (SELECT s.site,r.name room,r.id room_id,c.name cycle,c.id cycle_id,"+
                ATTENDANCE+") GROUP BY site,room_id,cycle_id,state ORDER BY site,room,cycle_id,state",attendanceArgs(today,site,cycle));
        var week=db.queryForList(SCOPE+"""
            , movements AS (
                SELECT a.site,a.day,1 entries,a.state IN ('TARDE','TARDANZA') late,0 cents
                FROM attendance a JOIN selected e ON e.id=a.enrollment_id AND e.site=a.site
                WHERE e.status='VALIDADA' AND a.action='ENTRADA' AND a.day BETWEEN ? AND ?
                UNION ALL
                SELECT e.site,substr(p.at,1,10),0,0,p.amount_cents
                FROM payments p JOIN selected e ON e.id=p.enrollment_id
                WHERE p.voided=0 AND substr(p.at,1,10) BETWEEN ? AND ?
            )
            SELECT site,day,SUM(entries) entries,SUM(late) late,SUM(cents) cents
            FROM movements GROUP BY site,day ORDER BY day,site
            """,site,site,cycle,cycle,start,day,start,day);
        var debts=db.queryForList(ReadController.BALANCE_SQL+"""
            SELECT site,cycle_id,cycle,modality,COUNT(DISTINCT student_id) students,COUNT(*) bills,
                   MIN(due) oldest,SUM(amount_cents-paid_cents) cents
            FROM balances WHERE due IS NOT NULL AND due<>'' AND due<? AND amount_cents>paid_cents
            GROUP BY site,cycle_id ORDER BY cents DESC,site,cycle_id
            """,day,site,site,0,0,1,cycle,cycle,day);
        var exams=db.queryForList(SCOPE+"""
            , grades AS (
                SELECT b.exam_id,COUNT(*) papers,SUM(100.0*b.score/b.max_score) points
                FROM exam_submissions b JOIN exams x ON x.id=b.exam_id
                JOIN selected e ON e.student_id=b.student_id AND e.cycle_id=x.cycle_id AND e.site=x.site
                  AND (x.classroom_id IS NULL OR e.classroom_id=x.classroom_id)
                WHERE e.status='VALIDADA' AND x.status='PUBLICADO' AND b.absent=0 AND b.max_score>0
                GROUP BY b.exam_id
            )
            SELECT x.site,x.id,x.exam_date,x.title,x.modality,COALESCE(g.papers,0) papers,COALESCE(g.points,0) points
            FROM exams x JOIN cycles c ON c.id=x.cycle_id AND c.site=x.site LEFT JOIN grades g ON g.exam_id=x.id
            WHERE x.status='PUBLICADO' AND c.status='ACTIVO' AND (?='' OR x.site=?) AND (?=0 OR c.id=?)
            ORDER BY x.exam_date DESC,x.id DESC
            """,site,site,cycle,cycle,site,site,cycle,cycle);
        return Map.of("totals",totals,"attendance",attendance,"week",week,"debts",debts,"exams",exams);
    }
}
