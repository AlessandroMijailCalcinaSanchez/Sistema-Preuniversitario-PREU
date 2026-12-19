package pe.preu.javaapp;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.core.io.ClassPathResource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.util.List;

@Component
final class AcademicCatalog {
    static final List<String> INSTITUTIONAL_AREAS = List.of("Ingenierías", "Biomédicas", "Sociales");
    static final String WITHOUT_CAREER = "Sin carrera";

    record University(String code, String name, List<Area> areas) {}
    record Area(String name, String institutionalArea, List<String> careers) {}
    record Choice(String university, String admissionArea, String institutionalArea, String career) {}

    private final List<University> universities;

    AcademicCatalog(ObjectMapper mapper) throws IOException {
        try (var input = new ClassPathResource("admission-catalog.json").getInputStream()) {
            universities = mapper.readValue(input, new TypeReference<>() {});
        }
    }

    List<University> universities() {
        return universities;
    }

    Choice select(String universityCode, String admissionArea, String institutionalArea, String career) {
        String selectedCareer = career.isBlank() ? WITHOUT_CAREER : career;
        if (universityCode.isBlank()) {
            if (!admissionArea.isBlank() || !WITHOUT_CAREER.equals(selectedCareer)) {
                throw invalid("Selecciona la universidad antes de indicar el área de admisión o la carrera.");
            }
            if (!institutionalArea.isBlank() && !INSTITUTIONAL_AREAS.contains(institutionalArea)) {
                throw invalid("Selecciona un área de preparación válida.");
            }
            return new Choice("", "", institutionalArea, selectedCareer);
        }

        University university = universities.stream().filter(item -> item.code().equals(universityCode))
                .findFirst().orElseThrow(() -> invalid("Selecciona una universidad del catálogo."));
        Area area = university.areas().stream().filter(item -> item.name().equals(admissionArea))
                .findFirst().orElseThrow(() -> invalid("Selecciona un área de admisión de la universidad elegida."));
        if (!WITHOUT_CAREER.equals(selectedCareer) && !area.careers().contains(selectedCareer)) {
            throw invalid("La carrera debe pertenecer al área de admisión y a la universidad seleccionadas.");
        }
        return new Choice(university.name(), area.name(), area.institutionalArea(), selectedCareer);
    }

    private static ApiProblem invalid(String message) {
        return new ApiProblem(HttpStatus.BAD_REQUEST, message);
    }
}
