package pe.preu.javaapp;

import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProgramAccessR29Test {
    @TempDir Path temp;
    JdbcTemplate db;
    AuthService auth;
    MockHttpServletRequest request;
    InstitutionalModulesController modules;
    InstitutionalWriteController writes;
    Map<String,Object> prices=Map.of("site","PUNO","mode","COAR","registration",5000,"monthly",20245,"cycle",25000);
    @BeforeEach void setup() throws Exception {
        db=new JdbcTemplate(new DriverManagerDataSource("jdbc:sqlite:"+temp.resolve("preu.sqlite3")));
        new DatabaseInitializer(db).initialize();
        auth=mock(AuthService.class);
        request=new MockHttpServletRequest();
        db.update("""
            INSERT INTO users(id,username,password_hash,role,site,created_at) VALUES
             (1,'prueba','x','SECRETARÍA','PUNO','2026-01-01'),
             (2,'ayudante','x','AUXILIAR','PUNO','2026-01-01'),
             (3,'otra','x','AUXILIAR','JULIACA','2026-01-01'),
             (4,'direccion','x','ADMINISTRADOR',NULL,'2026-01-01')
            """);
        Map<String,Object> actor=Map.of("id",1,"role",AccessRules.SECRETARIA,"username","prueba","site","PUNO");
        when(auth.current(request,true)).thenReturn(actor);
        when(auth.current(request,false)).thenReturn(actor);
        modules=new InstitutionalModulesController(db,auth);
        writes=new InstitutionalWriteController(db,auth,null);
    }
    @Test void feesAreScopedAndRestorable(){
        assertThrows(ApiProblem.class,()->modules.updateFees(request,prices));
        when(auth.current(request,true)).thenReturn(Map.of("id",4,"role",AccessRules.ADMIN,"username","direccion"));
        modules.updateFees(request,prices);
        assertEquals("5000,20245,25000",db.queryForObject("SELECT value FROM settings WHERE site='PUNO' AND key='FEE:COAR'",String.class));
        assertEquals(0,db.queryForObject("SELECT count(*) FROM settings WHERE site='JULIACA' AND key='FEE:COAR'",Integer.class));
        modules.updateFees(request,Map.of("site","PUNO","mode","COAR","restore",true));
        assertEquals(0,db.queryForObject("SELECT count(*) FROM settings WHERE key='FEE:COAR'",Integer.class));
    }
    @Test void secretaryCannotResetOtherSiteSelfOrAdmin(){
        for(long id:new long[]{1,3,4})assertThrows(ApiProblem.class,()->writes.resetAccount(id,Map.of(),request));
        assertEquals(2,writes.accounts(request).size());
        assertTrue(writes.accounts(request).stream().noneMatch(row->row.containsKey("password_hash")));
    }
    @Test void replacementIsHashedAndNotLogged(){
        var result=writes.resetAccount(2,Map.of("password_mode","AUTO"),request);
        String secret=result.getBody().get("temporary_password");
        String stored=db.queryForObject("SELECT password_hash FROM users WHERE id=2",String.class);
        assertNotEquals(stored,secret);
        assertTrue(CoreCrypto.verify(secret,stored));
        var audit=db.queryForList("SELECT * FROM audit WHERE action='RESTABLECER_ACCESO'");
        assertEquals(1,audit.size());
        assertFalse(audit.toString().contains(secret));
    }
    @Test void invalidConfirmationLeavesAccountIntact(){
        var invalid=Map.<String,Object>of("password_mode","MANUAL","password","ejemplo123","confirm_password","diferente");
        assertThrows(ApiProblem.class,()->writes.resetAccount(2,invalid,request));
        assertEquals("x",db.queryForObject("SELECT password_hash FROM users WHERE id=2",String.class));
    }
}
