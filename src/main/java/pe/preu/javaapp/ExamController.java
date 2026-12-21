package pe.preu.javaapp;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.math.*;
import java.sql.Statement;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import org.springframework.web.multipart.MultipartFile;
import java.time.*;
import java.util.*;

/** Gestión de simulacros físicos. Resultados reales por pregunta; no inventar respuestas. */
@RestController
@RequestMapping("/api/exams")
public class ExamController {
    private final JdbcTemplate db;private final AuthService auth;
    ExamController(JdbcTemplate db,AuthService auth){this.db=db;this.auth=auth;}
    private static String s(Object x){return Objects.toString(x,"").strip();}
    private static void bad(String m){throw new ApiProblem(HttpStatus.BAD_REQUEST,m);}
    private static void conflict(String m){throw new ApiProblem(HttpStatus.CONFLICT,m);}
    private static void forbidden(String m){throw new ApiProblem(HttpStatus.FORBIDDEN,m);}
    private static long id(Object x){try{return Long.parseLong(s(x));}catch(Exception e){bad("Identificador inválido");return -1;}}
    private static int n(Object x,int min,int max){long v=id(x);if(v<min||v>max)bad("Cantidad fuera de rango");return (int)v;}
    private static String require(Map<String,Object> p,String key,int max){String val=s(p.get(key));if(val.isEmpty()||val.length()>max)bad("Campo inválido: "+key);return val;}
    private static String now(){return ZonedDateTime.now(ZoneId.of("America/Lima")).toString();}
    private Map<String,Object> one(String sql,Object...args){return db.query(sql,rs->rs.next()?AuthService.row(rs):null,args);}
    private long insert(String sql,Object...args){var holder=new GeneratedKeyHolder();db.update(c->{var ps=c.prepareStatement(sql,Statement.RETURN_GENERATED_KEYS);for(int i=0;i<args.length;i++)ps.setObject(i+1,args[i]);return ps;},holder);return Objects.requireNonNull(holder.getKey()).longValue();}
    private Map<String,Object> manager(HttpServletRequest req,boolean mutation){var u=auth.current(req,mutation);AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);return u;}
    private Map<String,Object> exam(long eid,HttpServletRequest req,boolean mutation){
        var e=one("SELECT * FROM exams WHERE id=?",eid);if(e==null)throw new ApiProblem(HttpStatus.NOT_FOUND,"Simulacro inexistente");
        var u=auth.current(req,mutation);
        if(AccessRules.ESTUDIANTE.equals(u.get("role"))){
            if(!"PUBLICADO".equals(e.get("status")))forbidden("El simulacro no se ha publicado.");
            Integer count=db.queryForObject("SELECT COUNT(*) FROM enrollments WHERE student_id=? AND cycle_id=? AND classroom_id=? AND status='VALIDADA' AND revoked=0",Integer.class,u.get("student_id"),e.get("cycle_id"),e.get("classroom_id"));
            if(count==null||count==0)forbidden("Simulacro fuera de tu ciclo y salón.");
        }else{AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);AuthService.scope(u,s(e.get("site")));}
        return e;
    }
    private void audit(Map<String,Object> actor,Object site,String action,long examId,String details){
        AuditTrail.record(db,actor,site,action,"simulacro:"+examId,details);
    }

    @GetMapping
    public List<Map<String,Object>> list(HttpServletRequest req){
        var u=auth.current(req,false);
        if(AccessRules.ESTUDIANTE.equals(u.get("role")))return db.queryForList("SELECT DISTINCT x.id,x.title,x.exam_date,x.modality,x.area,x.exam_type,x.question_count,x.max_score,x.status FROM exams x JOIN enrollments e ON e.cycle_id=x.cycle_id AND e.classroom_id=x.classroom_id WHERE e.student_id=? AND e.status='VALIDADA' AND e.revoked=0 AND x.status='PUBLICADO' ORDER BY x.exam_date DESC LIMIT 120",u.get("student_id"));
        AuthService.role(u,AccessRules.ADMIN,AccessRules.SECRETARIA);
        String place=AuthService.scope(u,"");
        return place.isBlank()?db.queryForList("SELECT id,cycle_id,classroom_id,title,exam_date,modality,area,exam_type,question_count,max_score,status,site,announced FROM exams WHERE question_count>0 ORDER BY id DESC LIMIT 150"):
             db.queryForList("SELECT id,cycle_id,classroom_id,title,exam_date,modality,area,exam_type,question_count,max_score,status,site,announced FROM exams WHERE site=? AND question_count>0 ORDER BY id DESC LIMIT 150",place);
    }
    @PostMapping @Transactional
    public Map<String,Object> create(@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=manager(req,true);
        long cycleId=id(p.get("cycle_id")),roomId=id(p.get("classroom_id"));
        var c=one("SELECT * FROM cycles WHERE id=?",cycleId);var r=one("SELECT * FROM classrooms WHERE id=?",roomId);
        if(c==null||r==null||!s(c.get("site")).equals(s(r.get("site")))||!s(c.get("modality")).equals(s(r.get("modality"))))bad("El ciclo y salón deben coincidir en sede y modalidad.");
        String place=s(c.get("site"));AuthService.scope(u,place);
        String modality=s(c.get("modality"));boolean una="Preuniversitario".equalsIgnoreCase(modality);
        int maximum=una||"Dirimencia".equalsIgnoreCase(modality)?60:30;
        int count=n(p.get("question_count"),1,maximum);
        String area=require(p,"area",70),examType=require(p,"exam_type",2).toUpperCase(Locale.ROOT);
        if(!Set.of("S","Q","R","T").contains(examType))bad("Tipo válido: S, Q, R o T. No se asume equivalencia por área.");
        String date=require(p,"exam_date",10);try{LocalDate.parse(date);}catch(Exception x){bad("Fecha inválida");}
        if(date.compareTo(s(c.get("start_date")))<0||date.compareTo(s(c.get("end_date")))>0)
            bad("La fecha debe estar dentro del ciclo de "+modality+".");
        List<Una2026.Slot> slots;
        try{slots=una?Una2026.allocate(area,count):new ArrayList<>();}catch(IllegalArgumentException x){bad(x.getMessage());return Map.of();}
        if(!una)for(int i=1;i<=count;i++)slots.add(new Una2026.Slot(i,"General",BigDecimal.ONE));
        BigDecimal maxScore=Una2026.maximum(slots);
        long newId=insert("INSERT INTO exams(cycle_id,title,exam_date,max_score,site,modality,area,classroom_id,exam_type,status,question_count,created_by) VALUES (?,?,?,?,?,?,?,?,?,'BORRADOR',?,?)",
          cycleId,require(p,"title",140),date,maxScore.doubleValue(),place,modality,area,roomId,examType,count,u.get("id"));
        for(var slot:slots)db.update("INSERT INTO exam_questions(exam_id,number,course,factor) VALUES (?,?,?,?)",newId,slot.number(),slot.course(),slot.factor().doubleValue());
        audit(u,place,"CREAR_SIMULACRO",newId,"");
        return Map.of("id",newId,"questions",count,"max_score",maxScore,"status","BORRADOR","official_una",una);
    }
    @GetMapping("/{id}/questions")
    public List<Map<String,Object>> questions(@PathVariable long id,HttpServletRequest req){
        var e=exam(id,req,false);var u=auth.current(req,false);
        String sql="SELECT number,course,topic,statement,alternative_a,alternative_b,alternative_c,alternative_d,alternative_e,answer,explanation,factor,annulled FROM exam_questions WHERE exam_id=? ORDER BY number";
        var rows=db.queryForList(sql,id);
        if(AccessRules.ESTUDIANTE.equals(u.get("role"))){
            var answer=one("SELECT absent,answers FROM exam_submissions WHERE exam_id=? AND student_id=?",id,u.get("student_id"));
            if(answer==null)forbidden("Todavía no existe una evaluación tuya para este simulacro.");
            boolean absent = AuthService.isTrue(answer.get("absent"));
            String[] saved = s(answer.get("answers")).split(",", -1);
            boolean hasAnswers = !absent && saved.length == rows.size();
            for (int i = 0; i < rows.size(); i++) {
                var row = rows.get(i);
                String selected = hasAnswers ? saved[i] : "";
                boolean valid = Set.of("A","B","C","D","E","-").contains(selected);
                row.put("mi_respuesta", valid ? selected : "");
                row.put("mi_resultado", absent ? "AUSENTE" : !valid ? "SIN REGISTRO"
                        : AuthService.isTrue(row.get("annulled")) ? "ANULADA"
                        : "-".equals(selected) ? "EN BLANCO"
                        : selected.equals(row.get("answer")) ? "CORRECTA" : "INCORRECTA");
            }
        }
        return rows;
    }
    @PutMapping("/{id}/questions/{number}") @Transactional
    public Map<String,Object> updateQuestion(@PathVariable long id,@PathVariable int number,@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=manager(req,true);var exam=exam(id,req,true);
        if(!"BORRADOR".equals(exam.get("status")))conflict("No se editan preguntas de un examen publicado.");
        String answer=require(p,"answer",1).toUpperCase(Locale.ROOT);
        if(!Set.of("A","B","C","D","E").contains(answer))bad("Clave debe ser A, B, C, D o E.");
        String statement=require(p,"statement",5000),a=require(p,"A",1000),b=require(p,"B",1000),c=require(p,"C",1000),d=require(p,"D",1000),e=require(p,"E",1000);
        String resolution=s(p.get("explanation")),topic=s(p.get("topic"));if(resolution.length()>6000||topic.length()>120)bad("Texto demasiado largo.");
        int updated=db.update("UPDATE exam_questions SET topic=?,statement=?,alternative_a=?,alternative_b=?,alternative_c=?,alternative_d=?,alternative_e=?,answer=?,explanation=? WHERE exam_id=? AND number=? AND annulled=0",
          topic,statement,a,b,c,d,e,answer,resolution,id,number);
        if(updated!=1)bad("Número de pregunta inexistente o anulado.");
        recalculateSubmissions(id, allQuestions(id), exam);
        audit(u,exam.get("site"),"EDITAR_PREGUNTA",id,"Pregunta "+number);return Map.of("number",number,"saved",true);
    }
    private List<Map<String,Object>> allQuestions(long id){return db.queryForList("SELECT * FROM exam_questions WHERE exam_id=? ORDER BY number",id);}
    private static String[] normalizeAnswers(Object provided,int count){
        if(!(provided instanceof List<?>))bad("Debes registrar respuestas individuales.");
        List<?> list=(List<?>)provided;
        if(list.size()!=count)bad("Debe registrar una respuesta por pregunta; usa '-' para respuestas en blanco.");
        String[] answers=new String[count];
        for(int i=0;i<count;i++){
            String entry=s(list.get(i)).toUpperCase(Locale.ROOT);if(entry.isEmpty())entry="-";
            if(!ExamAnswerCsv.validAnswer(entry))bad("Respuesta inválida en pregunta "+(i+1));
            answers[i]=entry;
        }
        return answers;
    }
    private record Score(int correct,int incorrect,int blank,BigDecimal points,BigDecimal maximum) {}
    private static Score score(String[] answers,List<Map<String,Object>> questions,boolean officialUna){
        BigDecimal points=BigDecimal.ZERO,maximum=BigDecimal.ZERO;int correct=0,incorrect=0,blank=0;
        for(int i=0;i<questions.size();i++){
            var q=questions.get(i);BigDecimal factor=new BigDecimal(s(q.get("factor")));
            BigDecimal full=factor.multiply(BigDecimal.TEN);maximum=maximum.add(full);
            if(AuthService.isTrue(q.get("annulled"))){points=points.add(full);correct++;continue;}
            String selected=answers[i];
            if(selected.equals("-")){blank++;if(officialUna)points=points.add(factor.multiply(BigDecimal.valueOf(2)));}
            else if(selected.equalsIgnoreCase(s(q.get("answer")))){correct++;points=points.add(full);}
            else incorrect++;
        }
        return new Score(correct,incorrect,blank,points,maximum);
    }
    private void complete(List<Map<String,Object>> questions){
        for(var q:questions){if(s(q.get("statement")).isBlank()||s(q.get("answer")).isBlank()||s(q.get("alternative_a")).isBlank()||s(q.get("alternative_b")).isBlank()||s(q.get("alternative_c")).isBlank()||s(q.get("alternative_d")).isBlank()||s(q.get("alternative_e")).isBlank())
            conflict("Completa el enunciado, las 5 alternativas y la clave de la pregunta "+q.get("number"));}
    }
    @PostMapping("/{id}/grade") @Transactional
    public Map<String,Object> grade(@PathVariable long id,@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=manager(req,true);var ex=exam(id,req,true);var questions=allQuestions(id);
        if(!"BORRADOR".equals(ex.get("status")))conflict("Para corregir calificaciones publicadas debe existir una revisión autorizada.");
        long studentId=ExamController.id(p.get("student_id"));
        var student=one("SELECT s.id FROM students s JOIN enrollments e ON e.student_id=s.id WHERE s.id=? AND e.cycle_id=? AND e.classroom_id=? AND e.status='VALIDADA' AND e.revoked=0 AND s.archived_at IS NULL",studentId,ex.get("cycle_id"),ex.get("classroom_id"));
        if(student==null)forbidden("Estudiante no elegible para este simulacro.");
        boolean absent=Boolean.TRUE.equals(p.get("absent"));
        String serialized="";Score result;
        if(absent){result=new Score(0,0,0,BigDecimal.ZERO,new BigDecimal(s(ex.get("max_score"))));}
        else{
            complete(questions);
            String[] answers=normalizeAnswers(p.get("answers"),questions.size());serialized=String.join(",",answers);
            result=score(answers,questions,"Preuniversitario".equalsIgnoreCase(s(ex.get("modality"))));
        }
        saveGrade(id, studentId, serialized, absent, result, u.get("id"), true);
        audit(u,ex.get("site"),"CALIFICAR_SIMULACRO",id,"Estudiante "+studentId);
        return Map.of("student_id",studentId,"absent",absent,"correct",result.correct,"incorrect",result.incorrect,"blank",result.blank,"score",result.points,"max_score",result.maximum);
    }

    private void saveGrade(long examId,long studentId,String answers,boolean absent,Score result,Object operator,boolean replaceExisting) {
        String insert="""
                INSERT INTO exam_submissions(exam_id,student_id,answers,absent,correct,incorrect,blank,score,max_score,graded_at,graded_by)
                VALUES (?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT(exam_id,student_id)
                """;
        String onConflict=replaceExisting?"""
                DO UPDATE SET answers=excluded.answers,absent=excluded.absent,
                  correct=excluded.correct,incorrect=excluded.incorrect,blank=excluded.blank,
                  score=excluded.score,max_score=excluded.max_score,
                  graded_at=excluded.graded_at,graded_by=excluded.graded_by
                """:"DO NOTHING";
        int changed=db.update(insert+onConflict,examId,studentId,answers,absent?1:0,
                result.correct(),result.incorrect(),result.blank(),result.points().doubleValue(),
                result.maximum().doubleValue(),now(),operator);
        if(changed!=1)conflict("Un participante ya tiene un resultado. Actualiza el padrón y vuelve a intentarlo.");
    }

    @GetMapping(value="/{id}/answers-template.csv", produces="text/csv")
    public ResponseEntity<byte[]> answersTemplate(@PathVariable long id,HttpServletRequest req){
        manager(req,false);
        var exam=exam(id,req,false);
        requireDraft(exam);
        String[] headers=ExamAnswerCsv.headers(allQuestions(id).size());
        StringBuilder csv=new StringBuilder("\uFEFF");
        appendCsvRow(csv,Arrays.asList(headers));
        for(var student:participants(id,exam)){
            if(!"PENDIENTE".equals(student.get("estado")))continue;
            var cells=new ArrayList<String>(Collections.nCopies(headers.length,""));
            cells.set(0,s(student.get("code")));
            cells.set(1,"PRESENTE");
            appendCsvRow(csv,cells);
        }
        return csvResponse("respuestas-simulacro-"+id+".csv",csv);
    }

    @PostMapping(value="/{id}/answers-import", consumes=MediaType.MULTIPART_FORM_DATA_VALUE)
    @Transactional
    public Map<String,Object> importAnswers(@PathVariable long id,@RequestParam("file") MultipartFile file,HttpServletRequest req){
        var actor=manager(req,true);
        var exam=exam(id,req,true);
        requireDraft(exam);
        if(file.isEmpty()||file.getSize()>ExamAnswerCsv.MAX_BYTES)bad("Adjunta un CSV UTF-8 de hasta 512 KB.");
        var questions=allQuestions(id);
        var roster=new HashMap<String,Map<String,Object>>();
        for(var student:participants(id,exam)){
            roster.put(s(student.get("code")).toUpperCase(Locale.ROOT),student);
        }
        List<ExamAnswerCsv.Row> rows;
        try{
            String content=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(file.getBytes())).toString();
            rows=ExamAnswerCsv.parse(content,questions.size(),roster.size());
        }catch(IOException failure){
            throw new ApiProblem(HttpStatus.BAD_REQUEST,"No se pudo leer el archivo. Guárdalo como CSV UTF-8.");
        }catch(IllegalArgumentException failure){
            throw new ApiProblem(HttpStatus.BAD_REQUEST,failure.getMessage());
        }

        for(var row:rows){
            var student=roster.get(row.code());
            if(student==null)bad("Fila "+row.line()+": el código no pertenece al padrón del simulacro.");
            if(!"PENDIENTE".equals(student.get("estado")))conflict("Fila "+row.line()+": el estudiante ya tiene un resultado. Usa la corrección individual.");
        }
        if(rows.stream().anyMatch(row -> !row.absent()))complete(questions);
        boolean officialUna="Preuniversitario".equalsIgnoreCase(s(exam.get("modality")));
        int absent=0;
        for(var row:rows){
            Score result;
            if(row.absent()){
                absent++;
                result=new Score(0,0,0,BigDecimal.ZERO,new BigDecimal(s(exam.get("max_score"))));
            }else{
                result=score(row.answers(),questions,officialUna);
            }
            saveGrade(id,id(roster.get(row.code()).get("student_id")),String.join(",",row.answers()),row.absent(),result,actor.get("id"),false);
        }
        audit(actor,exam.get("site"),"IMPORTAR_RESPUESTAS_SIMULACRO",id,rows.size()+" registros importados");
        return Map.of("imported",rows.size(),"absent",absent,"graded",rows.size()-absent);
    }

    private static void requireDraft(Map<String,Object> exam){
        if(!"BORRADOR".equals(exam.get("status")))conflict("Esta operación requiere un simulacro en borrador.");
    }

    @GetMapping("/{id}/participants")
    public List<Map<String,Object>> participants(@PathVariable long id,HttpServletRequest req) {
        manager(req,false);
        return participants(id, exam(id,req,false));
    }

    private List<Map<String,Object>> participants(long id, Map<String,Object> exam) {
        return db.queryForList("""
                SELECT s.id AS student_id, s.code, s.first_name, s.last_name,
                       CASE WHEN sub.id IS NULL THEN 'PENDIENTE'
                            WHEN sub.absent=1 THEN 'AUSENTE' ELSE 'CALIFICADO' END AS estado
                FROM enrollments e JOIN students s ON s.id=e.student_id
                LEFT JOIN exam_submissions sub ON sub.student_id=s.id AND sub.exam_id=?
                WHERE e.cycle_id=? AND e.classroom_id=? AND e.status='VALIDADA'
                  AND e.revoked=0 AND s.archived_at IS NULL
                ORDER BY s.last_name COLLATE NOCASE, s.first_name COLLATE NOCASE, s.code
                """, id, exam.get("cycle_id"), exam.get("classroom_id"));
    }

    @GetMapping("/{id}/validation")
    public Map<String,Object> validation(@PathVariable long id,HttpServletRequest req){
        manager(req,false);
        var participants = participants(id, exam(id,req,false));
        int eligible = participants.size();
        long pending = participants.stream().filter(row -> "PENDIENTE".equals(row.get("estado"))).count();
        long completed = eligible - pending;
        long absent = participants.stream().filter(row -> "AUSENTE".equals(row.get("estado"))).count();
        long missing=allQuestions(id).stream().filter(q->s(q.get("statement")).isBlank()||s(q.get("answer")).isBlank()).count();
        return Map.of("eligible",eligible,"graded_or_absent",completed,"absent",absent,"pending",pending,"incomplete_questions",missing,"publishable",eligible>0&&eligible==completed&&missing==0);
    }
    @PostMapping("/{id}/publish") @Transactional
    public Map<String,Object> publish(@PathVariable long id,HttpServletRequest req){
        var u=manager(req,true);var ex=exam(id,req,true);
        if(!"BORRADOR".equals(ex.get("status")))conflict("El simulacro no está en borrador.");
        var questions=allQuestions(id);complete(questions);
        var status=validation(id,req);
        if(!Boolean.TRUE.equals(status.get("publishable")))conflict("No se puede publicar: faltan evaluaciones, ausencias o preguntas completas.");
        recalculateSubmissions(id, questions, ex);
        db.update("UPDATE exams SET status='PUBLICADO',published_at=? WHERE id=?",now(),id);
        PortalNotices.examPublished(db,id,s(ex.get("title")),now());
        audit(u,ex.get("site"),"PUBLICAR_SIMULACRO",id,"");
        return Map.of("id",id,"published",true,"evaluated",status.get("eligible"));
    }
    @PostMapping("/{id}/questions/{number}/annul") @Transactional
    public Map<String,Object> annul(@PathVariable long id,@PathVariable int number,@RequestBody Map<String,Object> p,HttpServletRequest req){
        var u=manager(req,true);AuthService.role(u,AccessRules.ADMIN);var ex=exam(id,req,true);
        String reason=require(p,"reason",500);
        if(db.update("UPDATE exam_questions SET annulled=1,annul_reason=? WHERE exam_id=? AND number=? AND annulled=0",reason,id,number)!=1)conflict("Pregunta inexistente o ya anulada.");
        recalculateSubmissions(id, allQuestions(id), ex);
        audit(u,ex.get("site"),"ANULAR_PREGUNTA",id,"Pregunta "+number+": "+reason);return Map.of("number",number,"annulled",true,"rankings_recalculated",true);
    }

    private void recalculateSubmissions(long examId, List<Map<String,Object>> questions, Map<String,Object> exam) {
        boolean officialUna = "Preuniversitario".equalsIgnoreCase(s(exam.get("modality")));
        for (var submission : db.queryForList("SELECT id,answers FROM exam_submissions WHERE exam_id=? AND absent=0", examId)) {
            String[] answers = s(submission.get("answers")).split(",", -1);
            if (answers.length != questions.size() || Arrays.stream(answers).anyMatch(a -> !ExamAnswerCsv.validAnswer(a))) {
                conflict("La evaluación " + submission.get("id") + " requiere volver a registrar sus respuestas antes de recalificar.");
            }
            Score result = score(answers, questions, officialUna);
            db.update("UPDATE exam_submissions SET correct=?,incorrect=?,blank=?,score=?,max_score=? WHERE id=?",
                    result.correct, result.incorrect, result.blank, result.points.doubleValue(), result.maximum.doubleValue(), submission.get("id"));
        }
    }
    private List<Map<String,Object>> resultRows(long id){return db.queryForList("SELECT sub.student_id,sub.absent,sub.correct,sub.incorrect,sub.blank,sub.score,sub.max_score,s.code,s.first_name,s.last_name FROM exam_submissions sub JOIN students s ON s.id=sub.student_id WHERE sub.exam_id=? ORDER BY sub.score DESC,sub.correct DESC,s.last_name COLLATE NOCASE,s.first_name COLLATE NOCASE,s.code",id);}
    @GetMapping("/{id}/ranking")
    public List<Map<String,Object>> ranking(@PathVariable long id,HttpServletRequest req){
        var ex=exam(id,req,false);var u=auth.current(req,false);
        var ranked = rankedResults(id);
        if(AccessRules.ESTUDIANTE.equals(u.get("role")))return ranked.stream().filter(r->id(u.get("student_id"))==id(r.get("student_id"))).toList();
        return ranked;
    }

    private List<Map<String,Object>> rankedResults(long id) {
        List<Map<String,Object>> ranked=new ArrayList<>();int rank=0;
        for(var r:resultRows(id)){
            Map<String,Object> row=new LinkedHashMap<>(r);
            if(!AuthService.isTrue(r.get("absent")))row.put("puesto",++rank);
            else row.put("puesto","AUSENTE");
            ranked.add(row);
        }
        return ranked;
    }

    @GetMapping("/{id}/course-report")
    public Map<String,Object> courseReport(@PathVariable long id,HttpServletRequest req){
        manager(req,false);
        var exam=exam(id,req,false);
        var questions=allQuestions(id);
        complete(questions);
        var groups=new LinkedHashMap<String,List<Integer>>();
        for(int index=0;index<questions.size();index++){
            groups.computeIfAbsent(s(questions.get(index).get("course")),ignored -> new ArrayList<>()).add(index);
        }
        var available=db.queryForList("""
                SELECT sub.answers FROM exam_submissions sub
                JOIN enrollments e ON e.student_id=sub.student_id
                JOIN students s ON s.id=e.student_id
                WHERE sub.exam_id=? AND sub.absent=0 AND e.cycle_id=? AND e.classroom_id=?
                  AND e.status='VALIDADA' AND e.revoked=0 AND s.archived_at IS NULL
                """,id,exam.get("cycle_id"),exam.get("classroom_id"));
        var responses=new ArrayList<String[]>();
        for(var submission:available){
            String[] answers=s(submission.get("answers")).split(",",-1);
            if(answers.length==questions.size()&&Arrays.stream(answers).allMatch(ExamAnswerCsv::validAnswer)){
                responses.add(answers);
            }
        }

        boolean officialUna="Preuniversitario".equalsIgnoreCase(s(exam.get("modality")));
        var report=new ArrayList<Map<String,Object>>();
        for(var group:groups.entrySet()){
            var indices=group.getValue();
            var courseQuestions=indices.stream().map(questions::get).toList();
            int correct=0,wrong=0,blank=0;
            BigDecimal points=BigDecimal.ZERO;
            BigDecimal maximum=courseQuestions.stream()
                    .map(question -> new BigDecimal(s(question.get("factor"))).multiply(BigDecimal.TEN))
                    .reduce(BigDecimal.ZERO,BigDecimal::add);
            for(var answers:responses){
                String[] subset=indices.stream().map(index -> answers[index]).toArray(String[]::new);
                var result=score(subset,courseQuestions,officialUna);
                correct+=result.correct();
                wrong+=result.incorrect();
                blank+=result.blank();
                points=points.add(result.points());
            }
            Object average=responses.isEmpty()?"—":points.divide(BigDecimal.valueOf(responses.size()),3,RoundingMode.HALF_UP);
            var row=new LinkedHashMap<String,Object>();
            row.put("curso",group.getKey());
            row.put("preguntas",indices.size());
            row.put("aciertos",correct);
            row.put("errores",wrong);
            row.put("en_blanco",blank);
            row.put("puntaje_promedio",average);
            row.put("puntaje_máximo",maximum);
            report.add(row);
        }
        return Map.of("courses",report,"graded",responses.size(),"without_detail",available.size()-responses.size());
    }

    @GetMapping(value="/{id}/ranking.csv", produces="text/csv")
    public ResponseEntity<byte[]> exportRanking(@PathVariable long id, HttpServletRequest req) {
        manager(req,false);
        var exam = exam(id,req,false);
        if (!"PUBLICADO".equals(exam.get("status"))) conflict("Publica los resultados antes de descargar el ranking.");
        StringBuilder csv = new StringBuilder("\uFEFF");
        appendCsvRow(csv, List.of("Puesto","Código","Apellidos","Nombres","Estado","Aciertos","Errores","En blanco","Puntaje","Puntaje máximo"));
        for (var row : rankedResults(id)) {
            boolean absent = AuthService.isTrue(row.get("absent"));
            var values = new ArrayList<>(List.of(row.get("puesto"), row.get("code"), row.get("last_name"),
                    row.get("first_name"), absent ? "AUSENTE" : "CALIFICADO"));
            for (String key : List.of("correct","incorrect","blank","score","max_score")) {
                values.add(absent ? "" : Objects.toString(row.get(key), ""));
            }
            appendCsvRow(csv, values);
        }
        return csvResponse("ranking-simulacro-"+id+".csv",csv);
    }

    private static ResponseEntity<byte[]> csvResponse(String filename,StringBuilder csv) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename="+filename)
                .contentType(new MediaType("text","csv",StandardCharsets.UTF_8))
                .body(csv.toString().getBytes(StandardCharsets.UTF_8));
    }

    static void appendCsvRow(StringBuilder csv, List<?> cells) {
        StringJoiner row = new StringJoiner(",");
        for (Object cell : cells) {
            String value = Objects.toString(cell, "");
            String trimmed = value.stripLeading();
            if ((!trimmed.isEmpty() && "=+-@".indexOf(trimmed.charAt(0)) >= 0)
                    || value.startsWith("\t") || value.startsWith("\r") || value.startsWith("\n")) {
                value = "'" + value;
            }
            row.add("\"" + value.replace("\"","\"\"") + "\"");
        }
        csv.append(row).append("\r\n");
    }

    @GetMapping("/my-results")
    public List<Map<String,Object>> myResults(HttpServletRequest req){
        var u=auth.current(req,false);AuthService.role(u,AccessRules.ESTUDIANTE);
        return db.queryForList("SELECT x.id AS exam_id,x.title,x.exam_date,x.area,x.modality,x.max_score,sub.absent,sub.correct,sub.incorrect,sub.blank,sub.score FROM exams x JOIN exam_submissions sub ON sub.exam_id=x.id JOIN enrollments e ON e.cycle_id=x.cycle_id AND e.classroom_id=x.classroom_id WHERE sub.student_id=? AND e.student_id=? AND e.status='VALIDADA' AND e.revoked=0 AND x.status='PUBLICADO' ORDER BY x.exam_date DESC LIMIT 100",u.get("student_id"),u.get("student_id"));
    }
}
