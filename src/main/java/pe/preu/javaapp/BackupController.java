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
    private final AutomaticBackups automatic;
    BackupController(JdbcTemplate db,AuthService auth,AutomaticBackups automatic){
        this.db=db;this.auth=auth;this.automatic=automatic;
    }
    private Map<String,Object> admin(HttpServletRequest req,boolean write){
        var u=auth.current(req,write);AuthService.role(u,AccessRules.ADMIN);return u;
    }
    private static Map<String,Path> available() throws IOException {
        Map<String,Path> out=new TreeMap<>(Comparator.reverseOrder());
        Path root=VolumeStorage.backups(DataFolderLock.directory());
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
    @GetMapping("/status")
    public Map<String,Object> status(HttpServletRequest req) throws IOException {
        admin(req,false);
        Path data=DataFolderLock.directory();
        var store=Files.getFileStore(data);
        long free=store.getUsableSpace(),total=store.getTotalSpace();
        var copies=new ArrayList<Map<String,Object>>();
        for (var entry:available().entrySet()){
            String name=entry.getKey();
            copies.add(Map.of("name",name,"automatic",name.startsWith("SIGE-AUTO-"),
                    "created",Files.getLastModifiedTime(entry.getValue(),LinkOption.NOFOLLOW_LINKS).toMillis()));
        }
        copies.sort(Comparator.comparingLong((Map<String,Object> row)->(Long)row.get("created")).reversed());
        String storage=VolumeStorage.railway()?(VolumeStorage.mounted(data)?"railway":"unconfirmed"):"local";
        String state=automatic.state();
        if ("verified".equals(state) && copies.stream().noneMatch(r->r.get("name").equals("SIGE-AUTO-"+DataMaintenance.todayInLima())))
            state="missing";
        return Map.of("storage",storage,"automatic",state,"free",free,"total",total,
                "low",free<Math.max(total/10,32L*1024*1024),"copies",copies);
    }

    @PostMapping
    public Map<String,String> create(HttpServletRequest req) throws Exception {
        var u=admin(req,true);
        String name;
        try {name=DataMaintenance.manualSnapshot();}
        catch(FileSystemException e) {
            throw new ApiProblem(HttpStatus.INSUFFICIENT_STORAGE,"No se pudo guardar la copia. Comprueba los permisos y deja 32 MiB libres además del tamaño de los datos.");
        }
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
            automatic.failedCheck(selected.getFileName().toString());
            AuditTrail.record(db,u,"","RESPALDO_CON_ERRORES",p.get("name"),"");
            throw new ApiProblem(HttpStatus.CONFLICT,"Falló la comprobación de integridad. Conserva las demás copias.");
        }
        AuditTrail.record(db,u,"","VERIFICAR_RESPALDO",p.get("name"),"Íntegro");
        return Map.of("ok",true);
    }
}
