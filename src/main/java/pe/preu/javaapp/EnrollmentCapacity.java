package pe.preu.javaapp;

import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;

final class EnrollmentCapacity {
    private EnrollmentCapacity() {}

    static int requireVacancy(JdbcTemplate db, long cycleId, long classroomId) {
        Integer available = db.queryForObject("""
                SELECT r.capacity - (
                    SELECT COUNT(*) FROM enrollments e
                    WHERE e.classroom_id=r.id AND e.cycle_id=? AND e.revoked=0
                      AND e.status IN ('VALIDADA','PENDIENTE DE VALIDACIÓN')
                ) FROM classrooms r WHERE r.id=?
                """, Integer.class, cycleId, classroomId);
        if (available == null || available <= 0) {
            throw new ApiProblem(HttpStatus.CONFLICT, "El salón ya no tiene vacantes para este ciclo.");
        }
        return available;
    }
}
