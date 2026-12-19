package pe.preu.javaapp;

import org.springframework.jdbc.core.JdbcTemplate;

final class PortalNotices {
    private PortalNotices() {}

    static void student(JdbcTemplate db,Object studentId,String title,String body,String at){
        db.update("""
                INSERT INTO notices(user_id,title,body,at)
                SELECT id,?,?,? FROM users WHERE student_id=? AND role='ESTUDIANTE' AND state='ACTIVO'
                """,title,body,at,studentId);
    }

    static void examPublished(JdbcTemplate db,long examId,String title,String at){
        db.update("""
                INSERT INTO notices(user_id,title,body,at)
                SELECT DISTINCT u.id,'Resultados de simulacro disponibles',?,?
                FROM exams x JOIN exam_submissions sub ON sub.exam_id=x.id
                JOIN enrollments e ON e.student_id=sub.student_id AND e.cycle_id=x.cycle_id AND e.classroom_id=x.classroom_id
                JOIN students s ON s.id=e.student_id
                JOIN users u ON u.student_id=e.student_id AND u.role='ESTUDIANTE' AND u.state='ACTIVO'
                WHERE x.id=? AND e.status='VALIDADA' AND e.revoked=0 AND s.archived_at IS NULL
                """,title+" · Consulta Mis simulacros y meta.",at,examId);
    }
}
