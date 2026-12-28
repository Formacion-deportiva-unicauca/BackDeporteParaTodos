package co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresPrimarios.adaptadorRest.api;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IResumenReporteServicio;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor;
import co.edu.unicauca.deporteParaTodos.infraestructura.logs.PeticionLogger;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;

/** Resumen mensual por deporte e instructor: solo el Coordinador (cualquier otro rol recibe 403). Cifras agregadas, sin datos personales. */
@RestController
@RequestMapping("api/v2/reportes")
public class ResumenReporteRest {

    private static final Logger LOGGER = LoggerFactory.getLogger(ResumenReporteRest.class);

    private final IResumenReporteServicio servicio;

    public ResumenReporteRest(IResumenReporteServicio servicio) {
        this.servicio = servicio;
    }

    @Operation(summary = "Resumen mensual por deporte e instructor: cursos ofertados, inscritos, atenciones y asistentes, con subtotales por deporte y totales")
    @PreAuthorize("hasAuthority('Coordinador')")
    @GetMapping("mensual/resumen-deporte-instructor")
    public ResponseEntity<ResumenDeporteInstructor> resumen(
            @Parameter(description = "Anio, por ejemplo 2026") @RequestParam("anio") int anio,
            @Parameter(description = "Mes, de 1 a 12") @RequestParam("mes") int mes,
            @RequestParam(required = false) String disciplina,
            @Parameter(description = "Modalidad (categoria del curso), sin importar mayusculas") @RequestParam(required = false) String modalidad,
            @Parameter(description = "ESTUDIANTE, FUNCIONARIO o MIXTO") @RequestParam(required = false) String publico,
            @Parameter(description = "M o F") @RequestParam(required = false) String genero,
            @Parameter(description = "Facultad: quedan fuera administrativos y contratistas, que no tienen facultad registrada")
            @RequestParam(required = false) String facultad,
            @Parameter(description = "Categoria del curso (identifica un curso puntual junto con curso; siempre los dos juntos)")
            @RequestParam(required = false) String categoria,
            @Parameter(description = "Nombre del curso (identifica un curso puntual junto con categoria; siempre los dos juntos)")
            @RequestParam(required = false) String curso,
            @Parameter(description = "Nombre del programa academico del alumno") @RequestParam(required = false) String programa) {
        PeticionLogger.log(LOGGER, "GET", "/api/v2/reportes/mensual/resumen-deporte-instructor", "anio=" + anio + ", mes=" + mes
                + ", disciplina=" + disciplina + ", modalidad=" + modalidad + ", publico=" + publico + ", genero=" + genero
                + ", facultad=" + facultad + ", categoria=" + categoria + ", curso=" + curso + ", programa=" + programa);
        return ResponseEntity.ok(servicio.resumenDeporteInstructor(anio, mes, disciplina, modalidad, publico, genero, facultad,
                categoria, curso, programa));
    }
}
