package pe.preu.javaapp;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.util.*;

@RestController
@RequestMapping("/api")
public class AuthController {
    private final AuthService auth;
    AuthController(AuthService auth) {this.auth=auth;}
    @PostMapping("/auth/login")
    public Map<String,Object> login(@RequestBody Map<String,Object> body,HttpServletResponse response,HttpServletRequest request) {
        Map<String,Object> responseData=new LinkedHashMap<>(auth.login(str(body.get("username")),str(body.get("password"))));
        String session=(String)responseData.remove("token");
        boolean https=request.isSecure() || "1".equals(System.getenv("PREU_HTTPS"));
        ResponseCookie cookie=ResponseCookie.from("preu_session",session)
            .httpOnly(true).secure(https).sameSite("Strict").path("/").maxAge(36000).build();
        response.addHeader(HttpHeaders.SET_COOKIE,cookie.toString());
        response.setHeader(HttpHeaders.CACHE_CONTROL,"no-store");
        return responseData;
    }
    @GetMapping("/me")
    public Map<String,Object> me(HttpServletRequest req) {
        var u=auth.current(req,false);
        return Map.of("user",AuthService.safeUser(u),"csrf",u.get("csrf"),"must_change",AuthService.isTrue(u.get("must_change")));
    }
    @PostMapping("/auth/logout")
    public Map<String,Object> logout(HttpServletRequest req,HttpServletResponse resp) {
        var user=auth.current(req,true);
        auth.logout(req,user);
        resp.addHeader(HttpHeaders.SET_COOKIE,ResponseCookie.from("preu_session","")
           .httpOnly(true).secure(req.isSecure() || "1".equals(System.getenv("PREU_HTTPS"))).sameSite("Strict").path("/").maxAge(0).build().toString());
        return Map.of("message","Sesión cerrada.");
    }
    @PostMapping("/auth/change-password")
    public Map<String,Object> change(@RequestBody Map<String,Object> p, HttpServletRequest req) {
        var u=auth.current(req,true);
        auth.changePassword(u,str(p.get("old")),str(p.get("new")),req);
        return Map.of("message","Contraseña cambiada. Las otras sesiones han sido revocadas.");
    }
    private static String str(Object v){return v==null?"":v.toString();}
}
