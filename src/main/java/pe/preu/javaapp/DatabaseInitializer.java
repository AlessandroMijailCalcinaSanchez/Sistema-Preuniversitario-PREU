package pe.preu.javaapp;

import jakarta.annotation.PostConstruct;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Esquema institucional SQLite. Nunca inserta cuentas ni estudiantes de demostración. */
@Component
public class DatabaseInitializer {
    private final JdbcTemplate db;
    DatabaseInitializer(JdbcTemplate db){this.db=db;}
    @PostConstruct
    public void initialize() throws Exception {
        String sql = new String(new ClassPathResource("schema-sqlite.sql").getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        for (String statement:sql.split(";\\s*(?:\\R|$)")) if(!statement.isBlank()) db.execute(statement.trim());
        // Conservar la obligación de cambio de contraseña entre reinicios.
        db.execute("CREATE TABLE IF NOT EXISTS portraits(enrollment_id INTEGER PRIMARY KEY REFERENCES enrollments(id),jpeg BLOB NOT NULL)");
        db.execute("CREATE TABLE IF NOT EXISTS late_alerts(attendance_id INTEGER PRIMARY KEY REFERENCES attendance(id),phone TEXT NOT NULL,message TEXT NOT NULL,status TEXT NOT NULL,attempts INTEGER DEFAULT 0)");
        addColumn("cycles","cycle_group","TEXT NOT NULL DEFAULT ''");
        addColumn("schedules","audience","TEXT NOT NULL DEFAULT ''");
        addColumn("schedules","published","INTEGER NOT NULL DEFAULT 0");
        db.execute("""
            CREATE TABLE IF NOT EXISTS timetable_drafts(
              cycle_id INTEGER NOT NULL REFERENCES cycles(id),classroom_id INTEGER NOT NULL REFERENCES classrooms(id),
              weekday INTEGER NOT NULL,start_time TEXT NOT NULL,end_time TEXT NOT NULL,course TEXT NOT NULL,
              PRIMARY KEY(cycle_id,classroom_id,weekday,start_time))
            """);
        // Cambios aditivos: nunca destruyen datos existentes.
        Map<String,String> studentCols=new LinkedHashMap<>();
        for(String n:List.of("guardian_phone","birth_date","guardian_relationship","education_level","target_university","admission_area","professional_career","graduation_school","graduation_year","address","academic_grade"))studentCols.put(n,"TEXT NOT NULL DEFAULT ''");
        for(var e:studentCols.entrySet())addColumn("students",e.getKey(),e.getValue());
        Map<String,String> enrollmentCols=new LinkedHashMap<>();
        for(String n:List.of("start_date","due_date","target_university","admission_area","area","professional_career"))enrollmentCols.put(n,"TEXT NOT NULL DEFAULT ''");
        for(String n:List.of("institutional_goal","personal_goal"))enrollmentCols.put(n,"REAL NOT NULL DEFAULT 0");
        for(String n:List.of("requirements_photos","requirements_dni","requirements_form"))enrollmentCols.put(n,"INTEGER NOT NULL DEFAULT 0");
        enrollmentCols.put("enrollment_fee_cents","INTEGER");enrollmentCols.put("fee_override_reason","TEXT NOT NULL DEFAULT ''");
        enrollmentCols.put("base_fee_cents","INTEGER NOT NULL DEFAULT 0");enrollmentCols.put("discount_percent","INTEGER NOT NULL DEFAULT 0");
        enrollmentCols.put("discount_reason","TEXT NOT NULL DEFAULT ''");enrollmentCols.put("discount_by","INTEGER");
        enrollmentCols.put("created_role","TEXT NOT NULL DEFAULT ''");
        for(var e:enrollmentCols.entrySet())addColumn("enrollments",e.getKey(),e.getValue());
        for(String n:List.of("created_at","last_seen","device_type"))addColumn("sessions",n,n.equals("device_type")?"TEXT NOT NULL DEFAULT 'DESKTOP'":"INTEGER NOT NULL DEFAULT 0");
        db.execute("CREATE TABLE IF NOT EXISTS billing_periods(id INTEGER PRIMARY KEY AUTOINCREMENT,enrollment_id INTEGER NOT NULL REFERENCES enrollments(id),month_number INTEGER NOT NULL CHECK(month_number BETWEEN 1 AND 60),amount_cents INTEGER NOT NULL CHECK(amount_cents>=0),paid_cents INTEGER NOT NULL DEFAULT 0 CHECK(paid_cents>=0),scholarship INTEGER NOT NULL DEFAULT 0,created_at TEXT NOT NULL,UNIQUE(enrollment_id,month_number))");
        db.execute("CREATE TABLE IF NOT EXISTS attendance_justifications(id INTEGER PRIMARY KEY AUTOINCREMENT,enrollment_id INTEGER NOT NULL REFERENCES enrollments(id),day TEXT NOT NULL,reason TEXT NOT NULL,status TEXT NOT NULL DEFAULT 'PENDIENTE',created_by INTEGER NOT NULL REFERENCES users(id),created_at TEXT NOT NULL,UNIQUE(enrollment_id,day))");
        // Migraciones aditivas R5. No se borran registros de una instalación existente.
        addColumn("students","photo_path","TEXT NOT NULL DEFAULT ''");
        addColumn("students","archived_at","TEXT");
        addColumn("attendance","delay_minutes","INTEGER NOT NULL DEFAULT 0");
        addColumn("students","archive_reason","TEXT NOT NULL DEFAULT ''");
        addColumn("enrollments","validation_note","TEXT NOT NULL DEFAULT ''");
        addColumn("enrollments","observed_at","TEXT");
        addColumn("enrollments","grade_snapshot","TEXT");
        addColumn("materials","topic","TEXT NOT NULL DEFAULT ''");
        addColumn("materials","kind","TEXT NOT NULL DEFAULT 'GUIA'");
        addColumn("materials","modality","TEXT NOT NULL DEFAULT ''");
        addColumn("materials","external_url","TEXT NOT NULL DEFAULT ''");
        addColumn("materials","site","TEXT NOT NULL DEFAULT ''");
        db.execute("CREATE TABLE IF NOT EXISTS exercise_bank(id INTEGER PRIMARY KEY AUTOINCREMENT,teacher_id INTEGER NOT NULL REFERENCES teachers(id),site TEXT NOT NULL,modality TEXT NOT NULL,area TEXT NOT NULL,course TEXT NOT NULL,statement TEXT NOT NULL,alternative_a TEXT NOT NULL,alternative_b TEXT NOT NULL,alternative_c TEXT NOT NULL,alternative_d TEXT NOT NULL,alternative_e TEXT NOT NULL,answer TEXT NOT NULL,explanation TEXT NOT NULL,created_at TEXT NOT NULL)");
        db.execute("CREATE INDEX IF NOT EXISTS idx_exercise_teacher ON exercise_bank(teacher_id,site)");
        addColumn("materials","review_status","TEXT NOT NULL DEFAULT 'APROBADO'");
        addColumn("materials","reviewed_by","INTEGER REFERENCES users(id)");
        addColumn("materials","reviewed_at","TEXT");
        addColumn("materials","review_note","TEXT");
        addColumn("materials","replaces_id","INTEGER REFERENCES materials(id)");
        db.execute("CREATE UNIQUE INDEX IF NOT EXISTS idx_material_replacement_pending ON materials(replaces_id) WHERE review_status='PENDIENTE' AND replaces_id IS NOT NULL");
        db.execute("CREATE INDEX IF NOT EXISTS idx_notices_recipient ON notices(user_id,read,id)");
        db.execute("CREATE INDEX IF NOT EXISTS idx_materials_site ON materials(site,created_by)");
        addColumn("exams","site","TEXT NOT NULL DEFAULT ''");
        addColumn("exams","modality","TEXT NOT NULL DEFAULT ''");
        addColumn("exams","area","TEXT NOT NULL DEFAULT ''");
        addColumn("exams","classroom_id","INTEGER");
        addColumn("exams","exam_type","TEXT NOT NULL DEFAULT ''");
        addColumn("exams","status","TEXT NOT NULL DEFAULT 'BORRADOR'");
        addColumn("exams","question_count","INTEGER NOT NULL DEFAULT 0");
        addColumn("exams","created_by","INTEGER");
        addColumn("users","card_name","TEXT NOT NULL DEFAULT ''");
        addColumn("users","card_picture","TEXT NOT NULL DEFAULT ''");
        addColumn("exams","announced","INTEGER NOT NULL DEFAULT 0");
        db.execute("""
            CREATE TABLE IF NOT EXISTS teacher_payments(
              id INTEGER PRIMARY KEY AUTOINCREMENT,teacher_id INTEGER NOT NULL REFERENCES teachers(id),
              site TEXT NOT NULL REFERENCES sites(code), period_from TEXT NOT NULL,period_to TEXT NOT NULL,
              paid_on TEXT NOT NULL,amount_cents INTEGER NOT NULL CHECK(amount_cents>0),
              reference TEXT NOT NULL UNIQUE COLLATE NOCASE, created_by INTEGER NOT NULL REFERENCES users(id),
              voided INTEGER NOT NULL DEFAULT 0,void_reason TEXT)
            """);
        db.execute("CREATE INDEX IF NOT EXISTS idx_teacher_payments ON teacher_payments(teacher_id,paid_on)");
        db.execute("CREATE INDEX IF NOT EXISTS idx_rc6_schedule ON schedules(cycle_id,classroom_id,weekday,teacher_id)");
        addColumn("exams","published_at","TEXT");
        db.execute("CREATE TABLE IF NOT EXISTS exam_questions(id INTEGER PRIMARY KEY AUTOINCREMENT,exam_id INTEGER NOT NULL REFERENCES exams(id),number INTEGER NOT NULL,course TEXT NOT NULL,topic TEXT NOT NULL DEFAULT '',statement TEXT NOT NULL DEFAULT '',alternative_a TEXT NOT NULL DEFAULT '',alternative_b TEXT NOT NULL DEFAULT '',alternative_c TEXT NOT NULL DEFAULT '',alternative_d TEXT NOT NULL DEFAULT '',alternative_e TEXT NOT NULL DEFAULT '',answer TEXT NOT NULL DEFAULT '',explanation TEXT NOT NULL DEFAULT '',factor REAL NOT NULL DEFAULT 1.0,annulled INTEGER NOT NULL DEFAULT 0,annul_reason TEXT NOT NULL DEFAULT '',UNIQUE(exam_id,number))");
        db.execute("CREATE TABLE IF NOT EXISTS exam_submissions(id INTEGER PRIMARY KEY AUTOINCREMENT,exam_id INTEGER NOT NULL REFERENCES exams(id),student_id INTEGER NOT NULL REFERENCES students(id),answers TEXT NOT NULL DEFAULT '',absent INTEGER NOT NULL DEFAULT 0,correct INTEGER NOT NULL DEFAULT 0,incorrect INTEGER NOT NULL DEFAULT 0,blank INTEGER NOT NULL DEFAULT 0,score REAL NOT NULL DEFAULT 0,max_score REAL NOT NULL DEFAULT 0,graded_at TEXT NOT NULL,graded_by INTEGER NOT NULL REFERENCES users(id),UNIQUE(exam_id,student_id))");
        db.execute("CREATE TABLE IF NOT EXISTS attendance_closed_days(site TEXT NOT NULL REFERENCES sites(code),day TEXT NOT NULL,closed_by INTEGER NOT NULL REFERENCES users(id),closed_at TEXT NOT NULL,PRIMARY KEY(site,day))");
        db.execute("CREATE TABLE IF NOT EXISTS attendance_absences(id INTEGER PRIMARY KEY AUTOINCREMENT,enrollment_id INTEGER NOT NULL REFERENCES enrollments(id),site TEXT NOT NULL,day TEXT NOT NULL,operator_id INTEGER NOT NULL REFERENCES users(id),created_at TEXT NOT NULL,UNIQUE(enrollment_id,day))");
        db.execute("CREATE INDEX IF NOT EXISTS idx_absences_site_day ON attendance_absences(site,day)");
        db.execute("CREATE INDEX IF NOT EXISTS idx_exams_site_status ON exams(site,status)");
        db.execute("CREATE INDEX IF NOT EXISTS idx_exam_submissions_exam ON exam_submissions(exam_id)");
        // Solo catálogos institucionales. No se generan credenciales ni cuentas.
        db.update("INSERT OR IGNORE INTO sites(code,name,address,whatsapp) VALUES ('PUNO','Sede Puno','',''),('JULIACA','Sede Juliaca','','')");
        db.execute("CREATE TABLE IF NOT EXISTS cash_closures(site TEXT NOT NULL REFERENCES sites(code),day TEXT NOT NULL,closed_by INTEGER NOT NULL REFERENCES users(id),closed_at TEXT NOT NULL,payment_count INTEGER NOT NULL,total_cents INTEGER NOT NULL,PRIMARY KEY(site,day))");
        db.execute("CREATE TABLE IF NOT EXISTS attendance_suspensions(site TEXT NOT NULL REFERENCES sites(code),day TEXT NOT NULL,reason TEXT NOT NULL,created_by INTEGER NOT NULL REFERENCES users(id),created_at TEXT NOT NULL,PRIMARY KEY(site,day))");
        addColumn("attendance_justifications","reviewed_by","INTEGER REFERENCES users(id)");
        addColumn("attendance_justifications","reviewed_at","TEXT");
        Integer contactSeeded=db.queryForObject("SELECT COUNT(*) FROM settings WHERE site='' AND key='CONTACTOS_R14'",Integer.class);
        if(contactSeeded==0){
            db.update("UPDATE sites SET address=? WHERE code='PUNO' AND TRIM(address)=''", "Jr. Lima 212, Parque Pino");
            db.update("UPDATE sites SET address=? WHERE code='JULIACA' AND TRIM(address)=''", "Jr. 2 de Mayo 322");
            db.update("UPDATE sites SET whatsapp=? WHERE code='PUNO' AND TRIM(COALESCE(whatsapp,''))=''", "51999002320");
            db.update("UPDATE sites SET whatsapp=? WHERE code='JULIACA' AND TRIM(COALESCE(whatsapp,''))=''", "51987067947");
            db.update("INSERT OR IGNORE INTO settings(site,key,value) VALUES ('','CONTACTOS_R14','1')");
        }
        addColumn("sites","office_photo","TEXT");
        db.execute("PRAGMA busy_timeout=5000");
    }
    private void addColumn(String table,String col,String ddl){
        var cols=db.queryForList("PRAGMA table_info("+table+")");
        if(cols.stream().noneMatch(x->col.equals(x.get("name"))))db.execute("ALTER TABLE "+table+" ADD COLUMN "+col+" "+ddl);
    }
}
