package pe.preu.javaapp;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.regex.Pattern;

/** Sin cuentas predeterminadas: configuración inicial manual, únicamente desde el propio equipo. */
@RestController
@RequestMapping("/api/setup")
public class FirstSetupController {
    private final JdbcTemplate db;
    FirstSetupController(JdbcTemplate db){this.db=db;}
    @GetMapping("/status")
    public Map<String,Object> status(HttpServletRequest req){
        boolean available=totalUsers()==0;
        return Map.of("initial_setup_required",available,"local_only",true,"can_setup_here",available && local(req),"demo_accounts",0);
    }
    private int totalUsers(){return db.queryForObject("SELECT COUNT(*) FROM users",Integer.class);}
    static boolean local(HttpServletRequest req){String ip=req.getRemoteAddr();return "127.0.0.1".equals(ip)||"0:0:0:0:0:0:0:1".equals(ip)||"::1".equals(ip);}
    @PostMapping("/initialize")
    @Transactional
    public synchronized Map<String,Object> initialize(@RequestBody Map<String,Object> body, HttpServletRequest req){
        if(!local(req))throw new ApiProblem(HttpStatus.FORBIDDEN,"La configuración inicial solo está disponible en esta computadora.");
        String origin=req.getHeader("Origin");
        if(origin!=null&&!origin.matches("^https?://(127\\.0\\.0\\.1|localhost)(:\\d+)?$"))throw new ApiProblem(HttpStatus.FORBIDDEN,"Origen no autorizado.");
        if(totalUsers()!=0)throw new ApiProblem(HttpStatus.CONFLICT,"La configuración inicial ya está completa.");
        String username=Objects.toString(body.get("username"),"").strip().toLowerCase(Locale.ROOT);
        String password=Objects.toString(body.get("password"),"");
        String confirm=Objects.toString(body.get("confirm_password"),"");
        if(!Pattern.matches("[a-z][a-z0-9._-]{3,31}",username))throw new ApiProblem(HttpStatus.BAD_REQUEST,"El usuario debe empezar con una letra y tener 4 a 32 caracteres.");
        if(!PasswordPolicy.isValid(password))throw new ApiProblem(HttpStatus.BAD_REQUEST,"La contraseña debe tener entre 6 y 128 caracteres. Puedes usar solo números, solo letras, solo símbolos o combinarlos.");
        if(password.equalsIgnoreCase(username))throw new ApiProblem(HttpStatus.BAD_REQUEST,"Por seguridad, la contraseña debe ser distinta del nombre de usuario.");
        if(!password.equals(confirm))throw new ApiProblem(HttpStatus.BAD_REQUEST,"Las contraseñas no coinciden.");
        String at=ZonedDateTime.now(ZoneId.of("America/Lima")).toString();
        db.update("INSERT INTO users(username,password_hash,role,site,state,must_change,created_at) VALUES (?,?, 'ADMINISTRADOR',NULL,'ACTIVO',0,?)",username,CoreCrypto.hashPassword(password),at);
        Long id=db.queryForObject("SELECT id FROM users WHERE username=?",Long.class,username);
        AuditTrail.record(db,Map.of("id",id,"username",username,"role",AccessRules.ADMIN),null,
                "CONFIGURACION_INICIAL","usuario:"+id,"Creación del primer Administrador General");
        return Map.of("ok",true,"message","Administrador creado por el operador. Ahora inicia sesión.");
    }
}
