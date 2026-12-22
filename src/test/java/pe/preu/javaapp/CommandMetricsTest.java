package pe.preu.javaapp;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CommandMetricsTest {
    @TempDir Path directory;
    JdbcTemplate db;
    final LocalDate date=LocalDate.of(2026,12,21);

    @BeforeEach void prepare() throws Exception {
        db=new JdbcTemplate(new DriverManagerDataSource("jdbc:sqlite:"+directory.resolve("test.sqlite3")));
        new DatabaseInitializer(db).initialize();
        db.update("INSERT INTO users(username,password_hash,role,site,created_at) VALUES('prueba','prueba','SECRETARÍA','PUNO','2026-12-01')");
        for(int id=1;id<=2;id++){
            String site=id==1?"PUNO":"JULIACA";
            db.update("INSERT INTO cycles(site,name,modality,start_date,end_date,payment_due,status,created_at) VALUES (?,'Verano','COAR','2026-12-01','2027-02-01','2026-12-15','ACTIVO','2026-12-01')",site);
            db.update("INSERT INTO classrooms(site,name,capacity,shift,modality) VALUES (?,'Salón A',35,'MAÑANA','COAR')",site);
            db.update("INSERT INTO students(id,code,dni,first_name,last_name,phone,site,created_at) VALUES (?,?,?,'Alumno','Prueba','',?,'2026-12-01')",id,"ST"+id,"0000000"+id,site);
            db.update("INSERT INTO enrollments(student_id,cycle_id,classroom_id,plan,fee_cents,status,created_at,created_by) VALUES (?,?,?,'MENSUALIDAD',15000,'VALIDADA','2026-12-01',1)",id,id,id);
            db.update("INSERT INTO billing_periods(enrollment_id,month_number,amount_cents,paid_cents,created_at) VALUES(?,1,15000,3500,'2026-12-01')",id);
        }
    }

    @SuppressWarnings("unchecked")
    List<Map<String,Object>> rows(String group){
        return (List<Map<String,Object>>)CommandMetrics.read(db,"PUNO",1,date).get(group);
    }

    @Test void balancesUseDatesAndExcludeVoids(){
        db.update("INSERT INTO payments(enrollment_id,amount_cents,kind,reference,at,created_by,voided) VALUES(1,3500,'MENSUALIDAD_MES_1','A','2026-12-21',1,0),(1,2000,'MENSUALIDAD_MES_1','B','2026-12-21',1,1)");
        assertEquals(3500,rows("week").getFirst().get("cents"));
        assertEquals(11500,rows("debts").getFirst().get("cents"));
        db.update("UPDATE cycles SET payment_due='2026-12-21' WHERE id=1");
        assertTrue(rows("debts").isEmpty());
        db.update("UPDATE cycles SET status='CERRADO' WHERE id=1");
        assertTrue(rows("week").isEmpty());
    }

    @Test void attendanceAndResultsUseIndependentCounts(){
        db.update("INSERT INTO attendance(enrollment_id,action,at,day,state,operator_id,site,source,request_id) VALUES(1,'ENTRADA','2026-12-21T08:15:00','2026-12-21','TARDANZA',1,'PUNO','QR','in'),(1,'SALIDA','2026-12-21T10:00:00','2026-12-21','SALIDA',1,'PUNO','QR','out')");
        assertEquals(1,rows("week").getFirst().get("entries"));
        assertEquals("Tardanza",rows("attendance").getFirst().get("state"));
        for(int id=1;id<=3;id++){
            db.update("INSERT INTO exams(id,title,cycle_id,classroom_id,site,exam_date,modality,status,max_score,question_count) VALUES (?,'Simulacro',1,1,'PUNO','2026-12-21','COAR',?,3000,60)",id,id==3?"BORRADOR":"PUBLICADO");
            db.update("INSERT INTO exam_submissions(exam_id,student_id,graded_at,graded_by,absent,score,max_score) VALUES(?,1,'2026-12-21',1,?,2400,3000)",id,id==2?1:0);
        }
        var grades=rows("exams");
        assertEquals(2,grades.size());
        assertEquals(0,grades.getFirst().get("papers"));
        assertEquals(80d,((Number)grades.getLast().get("points")).doubleValue(),.001);
        db.update("UPDATE enrollments SET revoked=1 WHERE id=1");
        assertTrue(rows("attendance").isEmpty());
        assertTrue(rows("debts").isEmpty());
    }

    @Test void secretaryCannotExpandScope(){
        var request=new MockHttpServletRequest();
        var auth=mock(AuthService.class);
        when(auth.current(request,false)).thenReturn(Map.of("role",AccessRules.SECRETARIA,"site","PUNO"));
        var controller=new ReadController(db,auth);
        assertThrows(ApiProblem.class,()->controller.overview(request,"JULIACA",0));
        assertThrows(ApiProblem.class,()->controller.overview(request,"",2));
        assertFalse(controller.overview(request,"",0).toString().contains("JULIACA"));
    }
}
