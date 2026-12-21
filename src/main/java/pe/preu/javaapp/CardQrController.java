package pe.preu.javaapp;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;
import java.io.ByteArrayOutputStream;
import java.nio.file.*;
import java.security.*;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.util.*;
import java.nio.charset.StandardCharsets;

/** Códigos QR firmados: no registrar asistencias desde un QR alterado o revocado. */
@RestController
@RequestMapping("/api")
public class CardQrController {
    private final JdbcTemplate db;private final AuthService auth;private final byte[] key;
    private static byte[] loadKey() throws Exception {
        String root=System.getenv("PREU_DATA_DIR");if(root==null||root.isBlank())root="datos";
        Path file=Path.of(root).toAbsolutePath().normalize().resolve("qr-signing.key");Files.createDirectories(file.getParent());
        if(!Files.exists(file)){
            byte[] seed=new byte[32];new SecureRandom().nextBytes(seed);
            try{Files.write(file,seed,StandardOpenOption.CREATE_NEW);}catch(FileAlreadyExistsException ignored){}
        }
        byte[] secret=Files.readAllBytes(file);if(secret.length!=32)throw new IllegalStateException("Clave QR dañada; restaura la copia de seguridad.");return secret;
    }
    private byte[] signature(String message){
        try{Mac mac=Mac.getInstance("HmacSHA256");mac.init(new SecretKeySpec(key,"HmacSHA256"));return mac.doFinal(message.getBytes(StandardCharsets.UTF_8));}
        catch(Exception e){throw new IllegalStateException("Error de firma QR",e);}
    }
    String sign(String payload){String data=Base64.getUrlEncoder().withoutPadding().encodeToString(payload.getBytes(StandardCharsets.UTF_8));String sign=Base64.getUrlEncoder().withoutPadding().encodeToString(signature(data));return "PREU1."+data+"."+sign;}
    String verify(String token){
        String[] parts=Objects.toString(token,"").split("\\.");if(parts.length!=3||!"PREU1".equals(parts[0]))return null;
        try{byte[] given=Base64.getUrlDecoder().decode(parts[2]);if(!MessageDigest.isEqual(given,signature(parts[1])))return null;
           String payload=new String(Base64.getUrlDecoder().decode(parts[1]),StandardCharsets.UTF_8);
           if(payload.length()>220||!payload.matches("STUDENT:[a-f0-9]{32}:[A-Z0-9-]{3,60}"))return null;
           return payload;
        }catch(Exception ignored){return null;}
    }
    private Map<String,Object> card(long id){return db.query("SELECT c.id,c.revoked,s.id student_id,s.code,s.first_name,s.last_name,s.site,s.archived_at FROM cards c JOIN students s ON s.id=c.student_id WHERE s.id=? ORDER BY c.created_at DESC LIMIT 1",rs->rs.next()?AuthService.row(rs):null,id);}
    private Map<String,Object> allowed(long id,HttpServletRequest req){
        var u=auth.current(req,false);String role=Objects.toString(u.get("role"));
        if(AccessRules.ESTUDIANTE.equals(role)){if(AuthService.num(u.get("student_id"))!=id)throw new ApiProblem(HttpStatus.FORBIDDEN,"Solo tu carné.");}
        else {AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);String place=db.query("SELECT site FROM students WHERE id=?",rs->rs.next()?rs.getString(1):null,id);if(place!=null)AuthService.scope(u,place);}
        var c=card(id);if(c==null||AuthService.isTrue(c.get("revoked"))||c.get("archived_at")!=null)throw new ApiProblem(HttpStatus.NOT_FOUND,"Carné inexistente, archivado o revocado.");
        return c;
    }
    @GetMapping("/cards/students/{id}")
    public Map<String,Object> studentCard(@PathVariable long id,HttpServletRequest req){
        var c=allowed(id,req);
        String today=java.time.LocalDate.now(java.time.ZoneId.of("America/Lima")).toString();
        var result=new LinkedHashMap<String,Object>();
        result.put("code",c.get("code"));result.put("name",c.get("first_name")+" "+c.get("last_name"));
        result.put("site",c.get("site"));result.put("role",AccessRules.ESTUDIANTE);
        result.put("qr_url","/api/cards/students/"+id+"/qr.png");result.put("photo_url","/api/students/"+id+"/photo");
        var enrolled=db.queryForList("""
            SELECT c.name AS cycle,c.modality,c.start_date,c.end_date,r.name AS room,r.shift,e.grade_snapshot,e.area
            FROM enrollments e JOIN cycles c ON c.id=e.cycle_id JOIN classrooms r ON r.id=e.classroom_id
            WHERE e.student_id=? AND e.status='VALIDADA' AND e.revoked=0 AND c.status='ACTIVO' AND c.end_date>=?
            ORDER BY CASE WHEN c.start_date<=? THEN 0 ELSE 1 END,e.id DESC LIMIT 1
            """,id,today,today);
        if(!enrolled.isEmpty())result.putAll(enrolled.getFirst());
        return result;
    }
    @GetMapping(value="/cards/students/{id}/qr.png",produces=MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> studentQr(@PathVariable long id,HttpServletRequest req) throws Exception {
        var c=allowed(id,req);
        String value=sign("STUDENT:"+c.get("id")+":"+c.get("code"));
        var hints=Map.of(EncodeHintType.MARGIN,2,EncodeHintType.CHARACTER_SET,"UTF-8");
        var matrix=new QRCodeWriter().encode(value,BarcodeFormat.QR_CODE,400,400,hints);
        var output=new ByteArrayOutputStream();MatrixToImageWriter.writeToStream(matrix,"PNG",output);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(output.toByteArray());
    }
    @GetMapping("/cards/my")
    public Map<String,Object> personalCard(HttpServletRequest req){
        var u=auth.current(req,false);String role=Objects.toString(u.get("role"));
        AuthService.role(u,AccessRules.DOCENTE,AccessRules.AUXILIAR,AccessRules.ESTUDIANTE);
        if(AccessRules.ESTUDIANTE.equals(role)){
            return studentCard(AuthService.num(u.get("student_id")),req);
        }
        var row=db.queryForMap("""
            SELECT COALESCE(NULLIF(u.card_name,''),t.name,u.username) AS name,
                COALESCE(t.code,printf('AUX-%05d',u.id)) AS code,u.site,u.role,t.courses,
                CASE WHEN u.card_picture<>'' THEN '/api/cards/my/photo' ELSE '' END AS photo_url
            FROM users u LEFT JOIN teachers t ON t.id=u.teacher_id WHERE u.id=?
            """,u.get("id"));
        row.put("qr_url","/api/cards/my/qr.png");
        row.put("purpose","Identificación del personal. Este QR no registra asistencia de estudiantes.");
        return row;
    }
    @GetMapping(value="/cards/my/qr.png",produces=MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> staffQr(HttpServletRequest req) throws Exception {
        var u=auth.current(req,false);AuthService.role(u,AccessRules.DOCENTE,AccessRules.AUXILIAR);
        String value=sign("STAFF:"+u.get("id")+":"+u.get("username")+":"+u.get("role")+":"+u.get("site"));
        var matrix=new QRCodeWriter().encode(value,BarcodeFormat.QR_CODE,360,360,Map.of(EncodeHintType.MARGIN,2));
        var out=new ByteArrayOutputStream();MatrixToImageWriter.writeToStream(matrix,"PNG",out);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(out.toByteArray());
    }
    @GetMapping(value="/cards/my/credential.png",produces=MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> credential(HttpServletRequest req) throws Exception {
        var u=auth.current(req,false);
        var data=personalCard(req);
        boolean student=AccessRules.ESTUDIANTE.equals(u.get("role"));
        long id=AuthService.num(u.get("student_id"));
        byte[] qr=student?studentQr(id,req).getBody():staffQr(req).getBody();
        byte[] photo=null;
        if(student){
            try{photo=media.studentPhoto(id,req).getBody();}
            catch(ApiProblem missing){if(missing.status.value()!=404)throw missing;}
        }else if(!Objects.toString(data.get("photo_url"),"").isBlank()){
            var resource=media.staffPhoto(req).getBody();
            if(resource!=null)try(var stream=resource.getInputStream()){photo=stream.readAllBytes();}
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(IdentityCard.render(data,photo,qr));
    }
    @PostMapping("/attendance/scan")
    public Map<String,Object> scan(@RequestBody Map<String,Object> data,HttpServletRequest req){
        var u=auth.current(req,true);AuthService.role(u,AccessRules.SECRETARIA,AccessRules.AUXILIAR);
        String token=Objects.toString(data.get("qr"),"");String payload=verify(token);
        if(payload==null)throw new ApiProblem(HttpStatus.BAD_REQUEST,"QR firmado inválido. Usa el código manual del alumno si corresponde.");
        String[] segments=payload.split(":");String cardId=segments[1];String studentCode=segments[2];
        Integer active=db.queryForObject("SELECT COUNT(*) FROM cards c JOIN students s ON s.id=c.student_id WHERE c.id=? AND c.revoked=0 AND s.code=? AND s.site=? AND s.archived_at IS NULL",Integer.class,cardId,studentCode,u.get("site"));
        if(active==null||active==0)throw new ApiProblem(HttpStatus.FORBIDDEN,"Carné revocado o ajeno a la sede.");
        // Las reglas de mensualidad, orden entrada/salida y matrícula se comprueban en mark.
        return manual.markQr(studentCode,Objects.toString(data.get("action"),"ENTRADA"),req);
    }
    private final InstitutionalModulesController media;
    private final InstitutionalWriteController manual;
    CardQrController(JdbcTemplate db,AuthService auth,InstitutionalWriteController manual,InstitutionalModulesController media) throws Exception {this.media=media;this.db=db;this.auth=auth;this.manual=manual;this.key=loadKey();}
}
