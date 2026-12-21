package pe.preu.javaapp;

import java.nio.file.*;
import java.util.*;
import java.io.IOException;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/backups")
public class BackupController {
    private final JdbcTemplate db;
    private final AuthService auth;
    BackupController(JdbcTemplate db,AuthService auth){this.db=db;this.auth=auth;}
    private Map<String,Object> admin(HttpServletRequest req,boolean write){
        var u=auth.current(req,write);AuthService.role(u,AccessRules.ADMIN);return u;
    }
    private static Map<String,Path> available() throws IOException {
        Map<String,Path> out=new TreeMap<>(Comparator.reverseOrder());
        Path root=DataFolderLock.directory().resolveSibling("respaldos");
        if(Files.isSymbolicLink(root))return out;
        for(Path dir:List.of(root,root.resolve("automaticos"))){
            if(!Files.isDirectory(dir,LinkOption.NOFOLLOW_LINKS))continue;
            String pattern=dir.equals(root)?"SIGE-PreU-[0-9]{8}-[0-9]{6}-[a-f0-9]{8}":"SIGE-AUTO-[0-9]{4}-[0-9]{2}-[0-9]{2}";
            try(var stream=Files.list(dir)){
                stream.filter(path->path.getFileName().toString().matches(pattern)&&Files.isDirectory(path,LinkOption.NOFOLLOW_LINKS))
                    .forEach(path->out.put(path.getFileName().toString(),path));
            }
        }
        return out;
    }
    @GetMapping
    public Set<String> list(HttpServletRequest req) throws IOException {
        admin(req,false);return available().keySet();
    }
    @PostMapping
    public Map<String,String> create(HttpServletRequest req) throws Exception {
        var u=admin(req,true);String name=DataMaintenance.manualSnapshot();
        AuditTrail.record(db,u,"","CREAR_RESPALDO",name,"Verificado");
        return Map.of("name",name);
    }
    @PostMapping("/verify")
    public Map<String,Boolean> verify(@RequestBody Map<String,String> p,HttpServletRequest req) throws Exception {
        var u=admin(req,true);
        Path selected=available().get(Objects.toString(p.get("name"),""));
        if(selected==null)throw new ApiProblem(HttpStatus.BAD_REQUEST,"Selecciona una copia existente.");
        try{DataMaintenance.check(selected);}
        catch(Exception ex){
            AuditTrail.record(db,u,"","RESPALDO_CON_ERRORES",p.get("name"),"");
            throw new ApiProblem(HttpStatus.CONFLICT,"Falló la comprobación de integridad. Conserva las demás copias.");
        }
        AuditTrail.record(db,u,"","VERIFICAR_RESPALDO",p.get("name"),"Íntegro");
        return Map.of("ok",true);
    }
}
