package pe.preu.javaapp;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.Map;

@Component
@EnableScheduling
public class LateNotifier {
    private static final String endpoint=System.getenv("PREU_WHATSAPP_URL");
    private static final String token=System.getenv("PREU_WHATSAPP_TOKEN");
    private final JdbcTemplate db;
    private final ObjectMapper json;
    private final HttpClient client=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();

    LateNotifier(JdbcTemplate db,ObjectMapper json){
        this.db=db;
        this.json=json;
    }

    static boolean enabled(){
        return endpoint!=null && endpoint.startsWith("https://") && token!=null && !token.isBlank();
    }

    @Scheduled(fixedDelay=10000,initialDelay=5000)
    public void dispatch(){
        if(!enabled())return;
        var rows=db.queryForList("""
            SELECT l.*,a.request_id FROM late_alerts l JOIN attendance a ON a.id=l.attendance_id
            WHERE l.status='EN COLA' ORDER BY l.attempts,l.attendance_id LIMIT 20
            """);
        for(var row:rows){
            String status=((Number)row.get("attempts")).intValue()>=2?"REVISAR":"EN COLA";
            try{
                var payload=Map.of("to","51"+row.get("phone"),"message",row.get("message"),"id",row.get("request_id"));
                var request=HttpRequest.newBuilder(URI.create(endpoint)).timeout(Duration.ofSeconds(8))
                    .header("Authorization","Bearer "+token).header("Content-Type","application/json")
                    .header("Idempotency-Key",row.get("request_id").toString())
                    .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(payload))).build();
                int code=client.send(request,HttpResponse.BodyHandlers.discarding()).statusCode();
                if(code>=200&&code<300)status="ACEPTADO POR PROVEEDOR";
            }catch(InterruptedException ex){
                Thread.currentThread().interrupt();
                return;
            }catch(java.io.IOException|IllegalArgumentException ex){
                // Se conserva el aviso para reintento sin registrar teléfonos ni credenciales en el log.
            }
            db.update("UPDATE late_alerts SET attempts=attempts+1,status=? WHERE attendance_id=?",status,row.get("attendance_id"));
        }
    }
}
