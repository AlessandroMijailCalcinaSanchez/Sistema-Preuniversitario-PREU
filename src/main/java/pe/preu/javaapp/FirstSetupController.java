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

/** Sin cuentas predeterminadas: configuración inicial manual, desde el equipo local o mediante clave privada en la nube. */
@RestController
@RequestMapping("/api/setup")
public class FirstSetupController {
    private final JdbcTemplate db;
    private final String token=System.getenv("PREU_SETUP_TOKEN");
    private final boolean cloud="1".equals(System.getenv("PREU_HTTPS")) || "0.0.0.0".equals(System.getenv("PREU_BIND_ADDRESS"));
    private boolean tokenEnabled(){return cloud && "1".equals(System.getenv("PREU_HTTPS")) && token!=null && token.matches("[a-fA-F0-9]{64}");}
    static boolean matchesToken(String expected,String supplied){return expected!=null && expected.matches("[a-fA-F0-9]{64}") && supplied!=null && java.security.MessageDigest.isEqual(expected.getBytes(java.nio.charset.StandardCharsets.UTF_8),supplied.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    private final org.springframework.context.ApplicationEventPublisher events;
    FirstSetupController(JdbcTemplate db, org.springframework.context.ApplicationEventPublisher events){
        this.db=db; this.events=events;
    }
    @GetMapping("/status")
    public Map<String,Object> status(HttpServletRequest req){
        boolean available=totalUsers()==0;
        return Map.of("initial_setup_required",available,"local_only",!cloud,"token_required",cloud,"can_setup_here",available && (cloud ? tokenEnabled() : local(req)),"demo_accounts",0);
    }
    private int totalUsers(){return db.queryForObject("SELECT COUNT(*) FROM users",Integer.class);}
    static boolean local(HttpServletRequest req){String ip=req.getRemoteAddr();return "127.0.0.1".equals(ip)||"0:0:0:0:0:0:0:1".equals(ip)||"::1".equals(ip);}
    @PostMapping("/initialize")
    @Transactional
    public synchronized Map<String,Object> initialize(@RequestBody Map<String,Object> body, HttpServletRequest req){
        if(totalUsers()!=0)throw new ApiProblem(HttpStatus.CONFLICT,"La configuración inicial ya está completa.");
        if(cloud){
            if(!tokenEnabled() || !matchesToken(token,Objects.toString(body.get("setup_token"),"")))
                throw new ApiProblem(HttpStatus.FORBIDDEN,"Clave de instalación incorrecta o instalación no habilitada.");
        }else{
            if(!local(req))throw new ApiProblem(HttpStatus.FORBIDDEN,"La configuración inicial solo está disponible en esta computadora.");
            String origin=req.getHeader("Origin");
            if(origin!=null&&!origin.matches("^https?://(127\\.0\\.0\\.1|localhost)(:\\d+)?$"))throw new ApiProblem(HttpStatus.FORBIDDEN,"Origen no autorizado.");
        }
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
        events.publishEvent(new AutomaticBackups.Installed());
        return Map.of("ok",true,"message","Administrador creado por el operador. Ahora inicia sesión.");
    }
}
