package pe.preu.javaapp;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.MockHttpServletRequest;

import java.nio.file.Path;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AcademicWorkflowR6Test {
    @TempDir Path temp;
    JdbcTemplate db;
    AuthService auth;
    MockHttpServletRequest request;
    LocalDate day;

    @BeforeEach void prepare() throws Exception {
        db = new JdbcTemplate(new DriverManagerDataSource("jdbc:sqlite:" + temp.resolve("test.sqlite3")));
        new DatabaseInitializer(db).initialize();
        auth = mock(AuthService.class);
        request = new MockHttpServletRequest();
        Map<String,Object> secretary = Map.of("id",1,"role",AccessRules.SECRETARIA,"username","prueba","site","PUNO");
        when(auth.current(request,true)).thenReturn(secretary);
        when(auth.current(request,false)).thenReturn(secretary);
        day = LocalDate.now(ZoneId.of("America/Lima")).minusDays(2);
        db.update("INSERT INTO users(username,password_hash,role,site,created_at) VALUES ('prueba','prueba','SECRETARÍA','PUNO','2026-01-01')");
        for (int i=0; i<2; i++) {
            db.update("INSERT INTO cycles(site,name,modality,start_date,end_date,payment_due,status,created_at) VALUES ('PUNO','Test','COAR',?,?,?,'ACTIVO',?)",
                    day.minusMonths(1).toString(),day.plusMonths(1).toString(),day.toString(),day.toString());
        }
        db.update("INSERT INTO classrooms(site,name,capacity,shift,modality) VALUES ('PUNO','A',1,'MAÑANA','COAR')");
    }

    private void enroll(int student, int cycle, LocalDate since) {
        db.update("INSERT INTO students(id,code,dni,first_name,last_name,phone,site,created_at) VALUES (?,?,?,'Alumno','Prueba','','PUNO',?)",
                student,"S"+student,String.format("%08d",student),since.toString());
        db.update("INSERT INTO enrollments(student_id,cycle_id,classroom_id,plan,fee_cents,status,created_at,created_by) VALUES (?,?,1,'MENSUALIDAD',0,'VALIDADA',?,1)",
                student,cycle,since.toString());
    }

    @Test void seatsAreReservedWithinOneCycle() {
        enroll(1,1,day);
        assertDoesNotThrow(() -> EnrollmentCapacity.requireVacancy(db,2,1));
        assertThrows(ApiProblem.class,() -> EnrollmentCapacity.requireVacancy(db,1,1));
        db.update("UPDATE enrollments SET status='PENDIENTE DE VALIDACIÓN'");
        assertThrows(ApiProblem.class,() -> EnrollmentCapacity.requireVacancy(db,1,1));
        db.update("UPDATE enrollments SET status='RECHAZADA'");
        assertDoesNotThrow(() -> EnrollmentCapacity.requireVacancy(db,1,1));
    }

    @Test void closeCountsOnlyStudentsEligibleOnThatDay() {
        db.update("INSERT INTO teachers(code,name,dni,phone,sites,created_at) VALUES ('D','Docente','00000009','','PUNO',?)",day.toString());
        db.update("INSERT INTO schedules(cycle_id,classroom_id,teacher_id,course,weekday,start_time,end_time) VALUES (1,1,1,'Curso',?,'07:00','08:00')",day.getDayOfWeek().getValue()-1);
        enroll(1,1,day);
        enroll(2,1,day.plusDays(1));
        enroll(3,1,day.minusDays(1));
        enroll(4,1,day.minusDays(1));
        db.update("UPDATE enrollments SET validated_at=? WHERE student_id=3",day.plusDays(1).toString());
        db.update("UPDATE enrollments SET start_date=? WHERE student_id=4",day.plusDays(1).toString());
        var attendance = new AttendanceOperationsController(db,auth);
        var body = Map.<String,Object>of("day",day.toString(),"confirm",true);
        assertEquals(1,attendance.close(body,request).get("absences_created"));
        assertEquals(1L,db.queryForObject("SELECT enrollment_id FROM attendance_absences",Long.class).longValue());
        assertThrows(ApiProblem.class,() -> attendance.close(body,request));
    }

    private ExamController prepareExam() {
        enroll(1,1,day);
        db.update("INSERT INTO exams(cycle_id,classroom_id,title,exam_date,max_score,site,modality,question_count) VALUES (1,1,'Prueba',?,10,'PUNO','COAR',1)",day.toString());
        db.update("INSERT INTO exam_questions(exam_id,number,course,statement,alternative_a,alternative_b,alternative_c,alternative_d,alternative_e,answer) VALUES (1,1,'General','Elige','A','B','C','D','E','A')");
        ExamController exams = new ExamController(db,auth);
        exams.grade(1,Map.of("student_id",1,"answers",java.util.List.of("A")),request);
        return exams;
    }

    @Test void changingKeyUpdatesScoreAndCountsBeforePublication() {
        ExamController exams = prepareExam();
        exams.updateQuestion(1,1,Map.of("statement","Elige","A","A","B","B","C","C","D","D","E","E","answer","B"),request);
        assertEquals(0,db.queryForObject("SELECT score FROM exam_submissions",Integer.class).intValue());
        assertEquals(1,db.queryForObject("SELECT incorrect FROM exam_submissions",Integer.class).intValue());
        assertEquals(0,db.queryForObject("SELECT correct FROM exam_submissions",Integer.class).intValue());
    }

    @Test void publishingRepairsAnExistingR5Draft() {
        ExamController exams = prepareExam();
        db.update("UPDATE exam_questions SET answer='B'");
        exams.publish(1,request);
        assertEquals("PUBLICADO",db.queryForObject("SELECT status FROM exams",String.class));
        assertEquals(0,db.queryForObject("SELECT score FROM exam_submissions",Integer.class).intValue());
    }

    @Test void incompleteHistoricalAnswersBlockPublication() {
        ExamController exams = prepareExam();
        db.update("UPDATE exam_submissions SET answers=''");
        assertThrows(ApiProblem.class,() -> exams.publish(1,request));
        assertEquals("BORRADOR",db.queryForObject("SELECT status FROM exams",String.class));
    }
    @Test void withdrawnStudentDoesNotCoverPendingParticipant() {
        ExamController exams = prepareExam();
        db.update("UPDATE enrollments SET revoked=1 WHERE student_id=1");
        enroll(2,1,day);
        var roster = exams.participants(1,request);
        assertEquals(1,roster.size());
        assertEquals("PENDIENTE",roster.getFirst().get("estado"));
        assertEquals(false,exams.validation(1,request).get("publishable"));
        assertThrows(ApiProblem.class,() -> exams.publish(1,request));
    }

    @Test void csvQuotesNamesAndProtectsSpreadsheetCells() {
        StringBuilder csv = new StringBuilder();
        ExamController.appendCsvRow(csv,java.util.List.of("Pérez, Ana","Ana \"Luz\"", "  =1+1", 17.5));
        assertEquals("\"Pérez, Ana\",\"Ana \"\"Luz\"\"\",\"'  =1+1\",\"17.5\"\r\n",csv.toString());
    }
}
