package pe.preu.javaapp;

import java.util.List;
import java.util.Map;

/** Contratos de acceso. Cualquier denegacion prevalece sobre navegacion visual. */
public final class AccessRules {
    public static final String ADMIN = "ADMINISTRADOR", SECRETARIA = "SECRETARÍA", AUXILIAR = "AUXILIAR", DOCENTE = "DOCENTE", ESTUDIANTE = "ESTUDIANTE";
    private AccessRules() {}
    public static boolean canRead(String role, String section) {
        return switch (section) {
            case "students" -> role.equals(ADMIN) || role.equals(SECRETARIA) || role.equals(ESTUDIANTE);
            case "enrollments" -> role.equals(ADMIN) || role.equals(SECRETARIA) || role.equals(AUXILIAR) || role.equals(ESTUDIANTE);
            case "payments" -> role.equals(ADMIN) || role.equals(SECRETARIA) || role.equals(ESTUDIANTE);
            case "attendance" -> role.equals(ADMIN) || role.equals(SECRETARIA) || role.equals(AUXILIAR) || role.equals(ESTUDIANTE);
            case "audit" -> role.equals(ADMIN) || role.equals(SECRETARIA);
            case "teachers", "cycles", "classrooms", "schedules" -> true;
            default -> false;
        };
    }
    public static boolean canMarkAttendance(String role) { return SECRETARIA.equals(role) || AUXILIAR.equals(role); }
    public static boolean canValidateAuxEnrollment(String role) { return SECRETARIA.equals(role); }
    public static boolean scopeMatches(String role, String ownSite, String requestedSite) {
        return ADMIN.equals(role) || (requestedSite != null && requestedSite.equals(ownSite));
    }
    public static final Map<String,List<String>> MENUS = Map.of(
       ADMIN, List.of("Centro de mando","Estudiantes y validación","Nueva matrícula","Matriculados","Exportar Excel","Becas","Finanzas","Pagos a docentes","Reportes","Salones y vacantes","Ciclos académicos","Horarios","Asignar cursos","Plana docente","Gestión de simulacros","Biblioteca virtual","Auditoría en vivo","Usuarios y accesos","Portada","Configuración de sedes","Respaldos"),
       SECRETARIA, List.of("Centro de mando","Estudiantes y validación","Nueva matrícula","Matriculados","Exportar Excel","Escanear QR / Asistencia","Deudas y vigencia","Pagos","Comprobantes","Cierre de caja","Reportes","Salones y vacantes","Ciclos académicos","Horarios","Asignar cursos","Plana docente","Gestión de simulacros","Biblioteca virtual","Auditoría en vivo","Usuarios y accesos","Configuración de sedes"),
       AUXILIAR, List.of("Asistencia en vivo","Escanear QR / Asistencia","Asistencia y alertas","Horarios por salón","Matrícula y seguimiento","Mi carné QR auxiliar"),
       DOCENTE, List.of("Mi horario semanal","Rendimiento de mis alumnos","Pagos quincenales (15d)","Historial de pagos","Subir material didáctico","Ejercicios de simulacro","Mi carné QR docente"),
       ESTUDIANTE, List.of("Inicio y vigencia","Mi progreso","Historial de notas","Calendario de exámenes","Mis simulacros y meta","Material didáctico","Mi horario semanal","Mis mensualidades","Mi carné digital QR","Mi información")
    );
}
