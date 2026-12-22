package pe.preu.javaapp;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.time.ZoneId;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;

@Service
public class AuthService {
    private final JdbcTemplate jdbc;
    private final Map<String,List<Long>> failures = new ConcurrentHashMap<>();
    private static final Pattern NAME = Pattern.compile("[a-z0-9._-]{3,40}");
    AuthService(JdbcTemplate jdbc) { this.jdbc=jdbc; }
    Map<String,Object> userForLogin(String name) {
        return jdbc.query("SELECT * FROM users WHERE lower(username)=? LIMIT 1", rs -> rs.next()? row(rs):null, name);
    }
    static Map<String,Object> row(java.sql.ResultSet rs) throws java.sql.SQLException {
        var md=rs.getMetaData(); Map<String,Object> r=new LinkedHashMap<>();
        for (int i=1;i<=md.getColumnCount();i++) r.put(md.getColumnLabel(i),rs.getObject(i));
        return r;
    }
    @Transactional(noRollbackFor=ApiProblem.class)
    public Map<String,Object> login(String username, String password) {
        String name = username==null?"":username.strip().toLowerCase(Locale.ROOT);
        if (!NAME.matcher(name).matches() || password==null || password.isEmpty() || password.length()>256) throw new ApiProblem(HttpStatus.UNAUTHORIZED,"Usuario o contraseña incorrectos.");
        String key = CoreCrypto.sha256(name);
        long now=System.currentTimeMillis();
        synchronized(failures) {
            failures.entrySet().removeIf(e -> e.getValue().isEmpty() || e.getValue().getLast() < now-15*60_000L);
            if (!failures.containsKey(key) && failures.size()>=10000)
                throw new ApiProblem(HttpStatus.TOO_MANY_REQUESTS,"Demasiados intentos. Inténtalo más tarde.");
            List<Long> times=failures.computeIfAbsent(key,k->new ArrayList<>());
            times.removeIf(t->now-t>15*60_000L);
            if (times.size()>=5) throw new ApiProblem(HttpStatus.TOO_MANY_REQUESTS,"Demasiados intentos. Inténtalo más tarde.");
            times.add(now);
        }
        var user=userForLogin(name);
        if(user==null || !"ACTIVO".equals(user.get("state")) || !CoreCrypto.verify(password,Objects.toString(user.get("password_hash"),""))) {
            AuditTrail.record(jdbc,Map.of(),user==null?null:user.get("site"),"LOGIN_FALLIDO",
                    user==null?"sesion":"usuario:"+user.get("id"),"Credenciales rechazadas");
            throw new ApiProblem(HttpStatus.UNAUTHORIZED,"Usuario o contraseña incorrectos.");
        }
        synchronized(failures) { failures.remove(key); }
        String token=CoreCrypto.token(40), csrf=CoreCrypto.token(24);
        long epoch=Instant.now().getEpochSecond();
        jdbc.update("DELETE FROM sessions WHERE expires<=? OR last_seen<?",epoch,epoch-1800);
        // La instalacion historica 5.12.5 incluye created_at, last_seen y device_type.
        jdbc.update("INSERT INTO sessions(token_hash,user_id,csrf,expires,created_at,last_seen,device_type) VALUES (?,?,?,?,?,?,?)",
                CoreCrypto.sha256(token), user.get("id"), csrf, epoch+36000, epoch, epoch,"DESKTOP");
        jdbc.update("UPDATE users SET last_access=? WHERE id=?", ZonedDateTime.now(ZoneId.of("America/Lima")).toString(),user.get("id"));
        audit(user,"LOGIN");
        return Map.of("token",token,"csrf",csrf,"user",safeUser(user),"must_change",isTrue(user.get("must_change")));
    }
    public Map<String,Object> current(HttpServletRequest request,boolean mutation) {
        String token=cookie(request,"preu_session");
        if(token.isBlank()) throw new ApiProblem(HttpStatus.UNAUTHORIZED,"Debes iniciar sesión.");
        var session=jdbc.query("SELECT * FROM sessions WHERE token_hash=?", rs->rs.next()?row(rs):null,CoreCrypto.sha256(token));
        long now=Instant.now().getEpochSecond();
        if(session==null || num(session.get("expires")) <= now) throw new ApiProblem(HttpStatus.UNAUTHORIZED,"Sesión vencida.");
        if (session.containsKey("last_seen") && session.get("last_seen")!=null && num(session.get("last_seen"))<now-1800) {
            jdbc.update("DELETE FROM sessions WHERE token_hash=?",CoreCrypto.sha256(token));
            throw new ApiProblem(HttpStatus.UNAUTHORIZED,"Sesión cerrada por inactividad.");
        }
        var u=jdbc.query("SELECT * FROM users WHERE id=?",rs->rs.next()?row(rs):null,session.get("user_id"));
        if(u==null || !"ACTIVO".equals(u.get("state"))) throw new ApiProblem(HttpStatus.UNAUTHORIZED,"Cuenta inactiva.");
        if (mutation && !Objects.equals(request.getHeader("X-CSRF-Token"),session.get("csrf"))) throw new ApiProblem(HttpStatus.FORBIDDEN,"Token de seguridad inválido.");
        if(isTrue(u.get("must_change")) && !request.getRequestURI().startsWith("/api/auth/") && !request.getRequestURI().equals("/api/me"))
            throw new ApiProblem(HttpStatus.FORBIDDEN,"Debes cambiar tu contraseña inicial.");
        // Las consultas periódicas del panel no equivalen a actividad del usuario.
        boolean polling=!mutation && "/api/academic-overview".equals(request.getRequestURI())
                && "1".equals(request.getParameter("background"));
        if (!polling && session.containsKey("last_seen") && session.get("last_seen")!=null && now-num(session.get("last_seen"))>60)
            jdbc.update("UPDATE sessions SET last_seen=? WHERE token_hash=?",now,CoreCrypto.sha256(token));
        Map<String,Object> out=new LinkedHashMap<>(u);
        out.put("csrf",session.get("csrf"));
        return out;
    }
    @Transactional
    public void logout(HttpServletRequest request, Map<String,Object> user) {
        jdbc.update("DELETE FROM sessions WHERE token_hash=?",CoreCrypto.sha256(cookie(request,"preu_session")));
        audit(user,"LOGOUT");
    }
    @Transactional
    public void changePassword(Map<String,Object> user, String old, String replacement, HttpServletRequest req) {
        if(old==null || !CoreCrypto.verify(old,Objects.toString(user.get("password_hash"),""))) throw new ApiProblem(HttpStatus.FORBIDDEN,"Contraseña anterior incorrecta.");
        if(!PasswordPolicy.isValid(replacement)) throw new ApiProblem(HttpStatus.BAD_REQUEST,"La nueva contraseña debe tener entre 6 y 128 caracteres. Se aceptan números, letras o símbolos sin combinarlos.");
        if(replacement.equalsIgnoreCase(Objects.toString(user.get("username"),""))) throw new ApiProblem(HttpStatus.BAD_REQUEST,"La contraseña debe ser distinta del usuario.");
        if(old.equals(replacement)) throw new ApiProblem(HttpStatus.BAD_REQUEST,"La nueva contraseña debe ser distinta de la actual.");
        jdbc.update("UPDATE users SET password_hash=?,must_change=0 WHERE id=?",CoreCrypto.hashPassword(replacement),user.get("id"));
        jdbc.update("DELETE FROM sessions WHERE user_id=? AND token_hash<>?",user.get("id"),CoreCrypto.sha256(cookie(req,"preu_session")));
        audit(user,"CAMBIO_CONTRASEÑA");
    }
    private void audit(Map<String,Object> user, String action) {
        AuditTrail.record(jdbc,user,user.get("site"),action,"sesion","");
    }
    public static Map<String,Object> safeUser(Map<String,Object> u) {
        Map<String,Object> m=new LinkedHashMap<>();
        for(String k:List.of("id","username","role","site","student_id","teacher_id","state","must_change","created_at","last_access")) m.put(k,u.get(k));
        return m;
    }
    public static boolean isTrue(Object o) {return o instanceof Number n?n.intValue()!=0:Boolean.TRUE.equals(o);}
    public static long num(Object o) {return o instanceof Number n?n.longValue():Long.parseLong(Objects.toString(o,"0"));}
    public static String cookie(HttpServletRequest req,String name) {
        if(req.getCookies()!=null) for(Cookie c:req.getCookies()) if(name.equals(c.getName())) return c.getValue();
        return "";
    }
    public static void role(Map<String,Object> u,String... roles) {
        for(String r:roles)if(r.equals(u.get("role")))return;
        throw new ApiProblem(HttpStatus.FORBIDDEN,"No tienes permiso para esta operación.");
    }
    public static String scope(Map<String,Object> u,String selected) {
        if(AccessRules.ADMIN.equals(u.get("role"))) return selected==null?"":selected;
        String own=Objects.toString(u.get("site"),"");
        if(own.isBlank()) throw new ApiProblem(HttpStatus.FORBIDDEN,"Cuenta sin sede habilitada para consultas generales.");
        if(selected!=null && !selected.isBlank() && !selected.equals(own)) throw new ApiProblem(HttpStatus.FORBIDDEN,"Operación fuera de tu sede.");
        return own;
    }
}
