package pe.preu.javaapp;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import java.util.Map;

@RestControllerAdvice
public class ApiErrors {
    @ExceptionHandler(org.springframework.web.multipart.MaxUploadSizeExceededException.class)
    public ResponseEntity<Map<String,Object>> uploadLimit(Exception ex) { return ResponseEntity.status(413).body(Map.of("detail","El archivo supera el límite de carga permitido (100 MB por video).")); }
    @ExceptionHandler(ApiProblem.class)
    public ResponseEntity<Map<String,Object>> known(ApiProblem ex) { return ResponseEntity.status(ex.status).body(Map.of("detail",ex.getMessage())); }
    @ExceptionHandler(org.springframework.jdbc.BadSqlGrammarException.class)
    public ResponseEntity<Map<String,Object>> sqlMismatch(Exception ex) { return ResponseEntity.status(503).body(Map.of("detail","El esquema SQLite no coincide con el de la versión Java. No se han aplicado cambios.")); }
}
