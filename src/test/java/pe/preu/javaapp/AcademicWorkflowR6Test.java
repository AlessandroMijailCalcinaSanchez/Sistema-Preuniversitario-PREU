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

    private Map<String,Object> selection(int cycle) {
        return Map.of("site","PUNO","dni","00000001","cycle_id",cycle,"classroom_id",1,"shift","MAÑANA");
    }

    @Test void checkingDoesNotReserveAndRejectsAnotherSite() {
        var controller=new InstitutionalWriteController(db,auth,null);
        assertEquals(Map.of("seats",1,"existing",false),controller.checkEnrollment(selection(1),request));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM students",Integer.class));
        assertEquals(0,db.queryForObject("SELECT COUNT(*) FROM enrollments",Integer.class));
        var other=new java.util.HashMap<>(selection(1));
        other.put("site","JULIACA");
        assertEquals(403,assertThrows(ApiProblem.class,()->controller.checkEnrollment(other,request)).status.value());
        enroll(1,1,day);
        db.update("UPDATE students SET site='JULIACA'");
        assertEquals(403,assertThrows(ApiProblem.class,()->controller.checkEnrollment(selection(2),request)).status.value());
    }

    @Test void duplicateIsBlockedBeforePersonalDataAndOnlyInItsCycle() {
        var controller=new InstitutionalWriteController(db,auth,null);
        enroll(1,1,day);
        var error=assertThrows(ApiProblem.class,()->controller.checkEnrollment(selection(1),request));
        assertTrue(error.getMessage().contains("Ya hay una matrícula"));
        var student=controller.checkEnrollment(selection(2),request);
        assertEquals(true,student.get("existing"));
        assertEquals("Alumno",student.get("first_name"));
        assertFalse(student.containsKey("address"));
        db.update("UPDATE students SET archived_at='2025-01-01'");
        assertThrows(ApiProblem.class,()->controller.checkEnrollment(selection(2),request));
    }

    @Test void assistantsCannotFetchProfilesAndTeachersCannotCheck() {
        var controller=new InstitutionalWriteController(db,auth,null);
        enroll(1,1,day);
        when(auth.current(request,true)).thenReturn(Map.of("role",AccessRules.AUXILIAR,"site","PUNO"));
        assertEquals(Map.of("existing",true,"seats",1),controller.checkEnrollment(selection(2),request));
        for(String role:java.util.List.of(AccessRules.DOCENTE,AccessRules.ESTUDIANTE)){
            when(auth.current(request,true)).thenReturn(Map.of("role",role,"site","PUNO"));
            assertEquals(403,assertThrows(ApiProblem.class,()->controller.checkEnrollment(selection(2),request)).status.value());
        }
    }

    @Test void lateChangesAndWrongIdentityAreRejected() throws Exception {
        var controller=new InstitutionalWriteController(db,auth,new AcademicCatalog(new com.fasterxml.jackson.databind.ObjectMapper()));
        var data=new java.util.HashMap<>(selection(2));
        data.putAll(Map.of("expected_existing",false,"first_name","Otro","last_name","Nombre","monthly_cents",100));
        assertEquals(false,controller.checkEnrollment(data,request).get("existing"));
        enroll(1,1,day);
        assertTrue(assertThrows(ApiProblem.class,()->controller.enroll(data,request)).getMessage().contains("cambió"));
        data.put("expected_existing",true);
        assertTrue(assertThrows(ApiProblem.class,()->controller.enroll(data,request)).getMessage().contains("coinciden"));
        assertEquals(1,db.queryForObject("SELECT COUNT(*) FROM enrollments",Integer.class));
    }

    @Test void documentSearchIsScopedAndPagesDoNotOverlap() {
        var reader=new ReadController(db,auth);
        for(int i=1;i<=29;i++)enroll(i,1,day);
        db.update("UPDATE students SET site='JULIACA' WHERE id=29");
        db.update("UPDATE enrollments SET requirements_dni=1,requirements_photos=1 WHERE student_id=27");
        db.update("UPDATE enrollments SET revoked=1,status='ANULADA' WHERE student_id=28");
        var first=reader.enrollmentHistory(request,new ReadController.EnrollmentFilter("alumno","PENDIENTES",0));
        assertEquals(26,first.size());
        long cursor=((Number)first.get(24).get("id")).longValue();
        var last=reader.enrollmentHistory(request,new ReadController.EnrollmentFilter("","DNI",cursor));
        assertEquals(1,last.size());
        assertEquals(first.get(25),last.get(0));
        assertEquals(1,reader.enrollmentHistory(request,new ReadController.EnrollmentFilter("00000027","COMPLETO",0)).size());
        assertTrue(reader.enrollmentHistory(request,new ReadController.EnrollmentFilter("00000029","",0)).isEmpty());
        when(auth.current(request,true)).thenReturn(Map.of("id",2,"role",AccessRules.AUXILIAR,"site","PUNO"));
        assertTrue(reader.enrollmentHistory(request,new ReadController.EnrollmentFilter("","",0)).isEmpty());
    }
}
