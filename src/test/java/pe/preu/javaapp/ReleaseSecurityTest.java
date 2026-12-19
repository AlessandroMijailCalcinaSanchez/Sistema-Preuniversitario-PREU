package pe.preu.javaapp;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import java.nio.file.Path;
import static org.junit.jupiter.api.Assertions.*;

class ReleaseSecurityTest {
    @TempDir Path temp;
    @Test void initializationPreservesPasswordChangeAndCreatesNoUsers() throws Exception {
        var db = new JdbcTemplate(new DriverManagerDataSource("jdbc:sqlite:"+temp.resolve("test.sqlite3")));
        var init = new DatabaseInitializer(db);
        init.initialize();
        assertEquals(0, db.queryForObject("SELECT COUNT(*) FROM users",Integer.class));
        db.update("INSERT INTO users(username,password_hash,role,site,must_change,created_at) VALUES ('prueba','hash','AUXILIAR','PUNO',1,'2026-01-01')");
        init.initialize();
        assertEquals(1,db.queryForObject("SELECT must_change FROM users WHERE username='prueba'",Integer.class));
    }
    @Test void securityHeadersAllowOwnCameraAndPreventFraming() throws Exception {
        var req = new MockHttpServletRequest("GET","/api/me");
        var res = new MockHttpServletResponse();
        new SecurityHeaders().doFilter(req,res,(request,response)->{});
        assertEquals("DENY",res.getHeader("X-Frame-Options"));
        assertEquals("nosniff",res.getHeader("X-Content-Type-Options"));
        assertEquals("no-store",res.getHeader("Cache-Control"));
        assertTrue(res.getHeader("Permissions-Policy").contains("camera=(self)"));
    }
}
