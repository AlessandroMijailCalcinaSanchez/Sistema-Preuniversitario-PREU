package pe.preu.javaapp;

import org.springframework.web.bind.annotation.*;
import org.springframework.jdbc.core.JdbcTemplate;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;

@RestController
@RequestMapping("/api")
public class ReadinessController {
  private final JdbcTemplate db;private final AuthService auth;
  ReadinessController(JdbcTemplate db,AuthService auth){this.db=db;this.auth=auth;}
  @GetMapping("/readiness")
  public Map<String,Object> readiness(HttpServletRequest req){
    Map<String,Object> u=auth.current(req,false);AuthService.role(u,AccessRules.ADMIN);
    List<String> required=List.of("sites","students","users","sessions","enrollments","payments","attendance","cycles","classrooms","audit");
    List<String> missing=new ArrayList<>();
    for(String table:required){
      Integer count=db.queryForObject("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name=?",Integer.class,table);
      if(count==null||count==0)missing.add(table);
    }
    boolean integrity = db.queryForList("PRAGMA quick_check(1)",String.class).equals(List.of("ok"));
    boolean references = db.queryForList("PRAGMA foreign_key_check").isEmpty();
    return Map.of("ready_for_reads",missing.isEmpty() && integrity && references,"missing_tables",missing,
      "sqlite_integrity",integrity,"foreign_keys_valid",references,"writes_migrated",true,
      "production_certified",false,"message","Diagnóstico de base de datos; no sustituye las pruebas de aceptación institucional.");
  }
}
