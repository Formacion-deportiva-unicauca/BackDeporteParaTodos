package co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresPrimarios.adaptadorRest.api;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IInscritosCursoServicio;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.InscritosCurso;
import co.edu.unicauca.deporteParaTodos.infraestructura.logs.PeticionLogger;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;

/** Listado de inscritos de un curso: solo el Coordinador (cualquier otro rol recibe 403). Sin datos personales sensibles. */
@RestController
@RequestMapping("api/v2/reportes")
public class InscritosCursoRest {

    private static final Logger LOGGER = LoggerFactory.getLogger(InscritosCursoRest.class);

    private final IInscritosCursoServicio servicio;

    public InscritosCursoRest(IInscritosCursoServicio servicio) {
        this.servicio = servicio;
    }

    @Operation(summary = "Inscritos de un curso puntual en un mes: curso, grupos (para el selector), resumen y personas "
            + "(sin cedula, correo, telefono ni sexo individual)")
    @PreAuthorize("hasAuthority('Coordinador')")
    @GetMapping("mensual/cursos/inscritos")
    public ResponseEntity<InscritosCurso> inscritos(
            @Parameter(description = "Categoria del curso (identifica un curso puntual junto con curso; siempre los dos juntos)")
            @RequestParam String categoria,
            @Parameter(description = "Nombre del curso (identifica un curso puntual junto con categoria; siempre los dos juntos)")
            @RequestParam String curso,
            @Parameter(description = "Anio, por ejemplo 2026") @RequestParam int anio,
            @Parameter(description = "Mes, de 1 a 12") @RequestParam int mes,
            @Parameter(description = "Anio del grupo (opcional, junto con grpIterable): si no se envia, se usan todos los grupos")
            @RequestParam(required = false) Long grpAnio,
            @Parameter(description = "Secuencial del grupo (opcional, junto con grpAnio)") @RequestParam(required = false) Long grpIterable,
            @AuthenticationPrincipal Jwt jwt) {
        String perfIdLlamador = jwt != null ? jwt.getClaimAsString("perf_id") : null;
        PeticionLogger.log(LOGGER, "GET", "/api/v2/reportes/mensual/cursos/inscritos", "usuario=" + perfIdLlamador
                + ", categoria=" + categoria + ", curso=" + curso + ", anio=" + anio + ", mes=" + mes
                + ", grpAnio=" + grpAnio + ", grpIterable=" + grpIterable);
        return ResponseEntity.ok(servicio.inscritos(categoria, curso, anio, mes, grpAnio, grpIterable));
    }
}
