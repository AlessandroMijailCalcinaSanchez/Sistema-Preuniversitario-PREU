package pe.preu.javaapp;

import org.springframework.jdbc.core.JdbcTemplate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Map;

final class AuditTrail {
    private AuditTrail() {}

    static void record(JdbcTemplate db, Map<String,Object> actor, Object site, String action, String target, String details) {
        db.update("""
                INSERT INTO audit(at,actor_id,actor_name,role,site,action,target,details)
                VALUES (?,?,?,?,?,?,?,?)
                """,ZonedDateTime.now(ZoneId.of("America/Lima")).toString(),
                actor.get("id"),actor.getOrDefault("username","Sin identificar"),
                actor.getOrDefault("role","ANÓNIMO"),site,action,target,details);
    }
}
