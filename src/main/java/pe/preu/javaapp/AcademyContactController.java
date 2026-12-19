package pe.preu.javaapp;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;

import java.util.ArrayList;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

@RestController
@RequestMapping("/api")
public class AcademyContactController {
    private final JdbcTemplate db;
    private final AuthService auth;

    AcademyContactController(JdbcTemplate db,AuthService auth) {
        this.db=db;
        this.auth=auth;
    }

    @GetMapping("/public/academy")
    public Map<String,Object> academy() {
        var sites=db.queryForList("""
                SELECT code,name,address,whatsapp,
                    CASE WHEN office_photo IS NOT NULL THEN '/api/public/academy/'||code||'/photo' END AS office_photo_url
                FROM sites
                WHERE code IN ('PUNO','JULIACA') ORDER BY CASE code WHEN 'PUNO' THEN 1 ELSE 2 END
                """);
        return Map.of("sites",sites);
    }

    @PutMapping("/sites/{code}/contact") @Transactional
    public Map<String,Object> updateContact(@PathVariable String code,@RequestBody Map<String,Object> body,
                                            HttpServletRequest request) {
        var actor=editor(request,code);
        String address=Objects.toString(body.get("address"),"").strip();
        String phone=normalizePhone(Objects.toString(body.get("whatsapp"),""));
        if(address.length()>200){
            throw new ApiProblem(HttpStatus.BAD_REQUEST,"La dirección admite hasta 200 caracteres.");
        }
        var before=db.queryForMap("SELECT address,whatsapp FROM sites WHERE code=?",code);
        var changes=new ArrayList<String>();
        if(!Objects.equals(address,before.get("address")))changes.add("dirección");
        if(!Objects.equals(phone,Objects.toString(before.get("whatsapp"),"")))changes.add("WhatsApp");
        if(!changes.isEmpty()){
            db.update("UPDATE sites SET address=?,whatsapp=? WHERE code=?",address,phone,code);
            AuditTrail.record(db,actor,code,"ACTUALIZAR_CONTACTO_SEDE","sede:"+code,
                    "Campos actualizados: "+String.join(", ",changes));
        }
        return Map.of("code",code,"address",address,"whatsapp",phone);
    }

    @PostMapping(value="/sites/{code}/photo",consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional(rollbackFor=IOException.class)
    public Map<String,Object> publishOfficePhoto(@PathVariable String code,@RequestParam("file") MultipartFile file,
                                                 HttpServletRequest request) throws IOException {
        var actor=editor(request,code);
        String extension=photoType(file);
        Path folder=officePhotos();
        Files.createDirectories(folder);
        String stored=UUID.randomUUID()+"."+extension;
        Path destination=folder.resolve(stored);
        try(var input=file.getInputStream()){
            Files.copy(input,destination);
            db.update("UPDATE sites SET office_photo=? WHERE code=?",stored,code);
            AuditTrail.record(db,actor,code,"PUBLICAR_FOTO_SEDE","sede:"+code,"Foto de oficina actualizada");
            if(TransactionSynchronizationManager.isSynchronizationActive()){
                TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization(){
                    @Override public void afterCompletion(int status){
                        if(status!=STATUS_COMMITTED){
                            try{Files.deleteIfExists(destination);}catch(IOException error){
                                System.getLogger(AcademyContactController.class.getName())
                                        .log(System.Logger.Level.WARNING,"No se pudo limpiar una foto sin publicar.",error);
                            }
                        }
                    }
                });
            }
        }catch(RuntimeException | IOException error){
            Files.deleteIfExists(destination);
            throw error;
        }
        return Map.of("code",code,"office_photo_url","/api/public/academy/"+code+"/photo");
    }

    @GetMapping("/public/academy/{code}/photo")
    public ResponseEntity<Resource> officePhoto(@PathVariable String code) throws IOException {
        requireSite(code);
        String stored=db.queryForObject("SELECT office_photo FROM sites WHERE code=?",String.class,code);
        if(stored==null||!stored.matches("[0-9a-f-]{36}[.](jpg|png)")){
            throw new ApiProblem(HttpStatus.NOT_FOUND,"La oficina no tiene una foto publicada.");
        }
        Path file=officePhotos().resolve(stored);
        if(!Files.isRegularFile(file,LinkOption.NOFOLLOW_LINKS)){
            throw new ApiProblem(HttpStatus.NOT_FOUND,"La foto no está disponible.");
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header("X-Content-Type-Options","nosniff")
                .contentType(stored.endsWith(".png")?MediaType.IMAGE_PNG:MediaType.IMAGE_JPEG)
                .contentLength(Files.size(file)).body(new FileSystemResource(file));
    }

    private Map<String,Object> editor(HttpServletRequest request,String code){
        var actor=auth.current(request,true);
        AuthService.role(actor,AccessRules.ADMIN,AccessRules.SECRETARIA);
        requireSite(code);
        AuthService.scope(actor,code);
        return actor;
    }

    private static void requireSite(String code){
        if(!Set.of("PUNO","JULIACA").contains(code)){
            throw new ApiProblem(HttpStatus.NOT_FOUND,"Sede inexistente.");
        }
    }

    private static Path officePhotos(){
        String configured=System.getenv("PREU_DATA_DIR");
        return Path.of(configured==null||configured.isBlank()?"datos":configured)
                .toAbsolutePath().normalize().resolve("oficinas");
    }

    private static String photoType(MultipartFile file) throws IOException {
        if(file.isEmpty()||file.getSize()>8L*1024*1024){
            throw new ApiProblem(HttpStatus.BAD_REQUEST,"Selecciona una foto JPG o PNG de hasta 8 MB.");
        }
        try(var raw=file.getInputStream();var input=ImageIO.createImageInputStream(raw)){
            if(input!=null){
                var readers=ImageIO.getImageReaders(input);
                if(readers.hasNext()){
                    var reader=readers.next();
                    try{
                        reader.setInput(input);
                        String format=reader.getFormatName();
                        if((format.equalsIgnoreCase("jpeg")||format.equalsIgnoreCase("png"))
                                && (long)reader.getWidth(0)*reader.getHeight(0)<=30_000_000L){
                            reader.read(0);
                            return format.equalsIgnoreCase("png")?"png":"jpg";
                        }
                    }finally{reader.dispose();}
                }
            }
        }catch(javax.imageio.IIOException invalid){
            throw new ApiProblem(HttpStatus.BAD_REQUEST,"La foto parece dañada o incompleta.");
        }
        throw new ApiProblem(HttpStatus.BAD_REQUEST,"Usa un JPG o PNG de hasta 30 megapíxeles.");
    }

    private static String normalizePhone(String input){
        String phone=input.strip().replaceAll("[() .-]","");
        if(phone.startsWith("+"))phone=phone.substring(1);
        if(phone.matches("9[0-9]{8}"))phone="51"+phone;
        if(!phone.isEmpty()&&!phone.matches("519[0-9]{8}")){
            throw new ApiProblem(HttpStatus.BAD_REQUEST,"Escribe un celular peruano de 9 dígitos, con prefijo +51 opcional.");
        }
        return phone;
    }
}
