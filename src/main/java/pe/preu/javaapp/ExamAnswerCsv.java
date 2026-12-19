package pe.preu.javaapp;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

final class ExamAnswerCsv {
    static final long MAX_BYTES = 512 * 1024;
    private static final Set<String> ANSWERS = Set.of("A", "B", "C", "D", "E", "-");

    record Row(int line, String code, boolean absent, String[] answers) {}

    private ExamAnswerCsv() {}

    static String[] headers(int questions) {
        String[] headers = new String[questions + 2];
        headers[0] = "codigo";
        headers[1] = "estado";
        for (int i = 0; i < questions; i++) headers[i + 2] = "P" + (i + 1);
        return headers;
    }

    static boolean validAnswer(String answer) {
        return ANSWERS.contains(answer);
    }

    static List<Row> parse(String csv, int questions, int maxRows) {
        String[] lines = csv.replaceFirst("^\uFEFF", "").split("\\R", -1);
        String separator = lines[0].contains(";") ? ";" : ",";
        String[] header = cells(lines[0], separator);
        String[] expected = headers(questions);
        if (header.length != expected.length) {
            throw error(1, "usa la plantilla de este simulacro con " + questions + " preguntas.");
        }
        for (int i = 0; i < expected.length; i++) {
            if (!expected[i].equalsIgnoreCase(header[i])) throw error(1, "se esperaba la columna " + expected[i] + ".");
        }

        var rows = new ArrayList<Row>();
        var codes = new HashSet<String>();
        for (int index = 1; index < lines.length; index++) {
            if (lines[index].isBlank()) continue;
            int line = index + 1;
            String[] values = cells(lines[index], separator);
            if (values.length != expected.length) throw error(line, "número incorrecto de columnas.");
            if (rows.size() >= maxRows) throw error(line, "el archivo supera la cantidad de participantes.");
            String code = values[0].toUpperCase(Locale.ROOT);
            if (code.isBlank() || !codes.add(code)) throw error(line, "código vacío o duplicado.");
            String state = values[1].toUpperCase(Locale.ROOT);
            boolean absent = "AUSENTE".equals(state);
            if (!absent && !"PRESENTE".equals(state)) throw error(line, "usa PRESENTE o AUSENTE.");
            String[] answers = new String[absent ? 0 : questions];
            for (int i = 0; i < questions; i++) {
                String answer = values[i + 2].toUpperCase(Locale.ROOT);
                if (absent) {
                    if (!answer.isEmpty()) throw error(line, "una ausencia debe dejar vacías las respuestas.");
                } else {
                    if (!validAnswer(answer)) throw error(line, "P" + (i + 1) + " requiere A–E o - para una respuesta en blanco.");
                    answers[i] = answer;
                }
            }
            rows.add(new Row(line, code, absent, answers));
        }
        if (rows.isEmpty()) throw error(2, "agrega al menos una fila de respuestas o una ausencia.");
        return rows;
    }

    private static String[] cells(String line, String separator) {
        String[] cells = line.split(separator, -1);
        for (int i = 0; i < cells.length; i++) {
            String value = cells[i].strip();
            if (value.length() >= 2 && value.startsWith("\"") && value.endsWith("\"")) {
                value = value.substring(1, value.length() - 1).strip();
            }
            cells[i] = value;
        }
        return cells;
    }

    private static IllegalArgumentException error(int line, String message) {
        return new IllegalArgumentException("Fila " + line + ": " + message);
    }
}
