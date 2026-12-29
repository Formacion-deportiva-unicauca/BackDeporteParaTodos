package co.edu.unicauca.deporteParaTodos.configurations;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IResumenReporteServicio;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor;
import co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresPrimarios.adaptadorRest.api.ResumenReporteRest;

/** El resumen por deporte e instructor es solo del Coordinador: cualquier otro rol (y sin token) no llega al servicio. */
@WebMvcTest(controllers = ResumenReporteRest.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA=",
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=https://www.googleapis.com/oauth2/v3/certs"
})
class ResumenReporteRolAuthorizationTest {

    private static final String RUTA = "/api/v2/reportes/mensual/resumen-deporte-instructor";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtEncoder jwtEncoder;
    @MockBean private IResumenReporteServicio servicio;

    private String token(String rol) {
        JwtClaimsSet claims = JwtClaimsSet.builder().subject("resumen-test@unicauca.edu.co").issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600)).claim("rol", rol).claim("perf_id", "resumen-test").build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static ResumenDeporteInstructor vacio() {
        return new ResumenDeporteInstructor(2026, 10, null, List.of(), List.of(), null, null, List.of(), List.of(), null);
    }

    @Test
    void conRolDistintoAlCoordinador_retorna403_ySinTocarElServicio() throws Exception {
        for (String rol : List.of("Alumno", "Instructor", "Administrador")) {
            mockMvc.perform(get(RUTA).param("anio", "2026").param("mes", "10").header("Authorization", "Bearer " + token(rol)))
                    .andExpect(status().isForbidden());
        }
        verify(servicio, never()).resumenDeporteInstructor(anyInt(), anyInt(), any(), any(), any(), any(), any(), any(), any(), any());
    }

    @Test
    void sinToken_retorna401() throws Exception {
        mockMvc.perform(get(RUTA).param("anio", "2026").param("mes", "10")).andExpect(status().isUnauthorized());
    }

    @Test
    void conRolCoordinador_retorna200_yPasaLosFiltrosAlServicio() throws Exception {
        when(servicio.resumenDeporteInstructor(anyInt(), anyInt(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull(), isNull()))
                .thenReturn(vacio());
        when(servicio.resumenDeporteInstructor(2026, 10, "Voleibol", "Semillero", "MIXTO", "F", "Ingenieria", "Recreativo", "Natacion",
                "Ingenieria de Sistemas")).thenReturn(vacio());

        mockMvc.perform(get(RUTA).param("anio", "2026").param("mes", "10").header("Authorization", "Bearer " + token("Coordinador")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.anio").value(2026)).andExpect(jsonPath("$.filas.length()").value(0));

        mockMvc.perform(get(RUTA).param("anio", "2026").param("mes", "10").param("disciplina", "Voleibol").param("modalidad", "Semillero")
                .param("publico", "MIXTO").param("genero", "F").param("facultad", "Ingenieria").param("categoria", "Recreativo")
                .param("curso", "Natacion").param("programa", "Ingenieria de Sistemas")
                .header("Authorization", "Bearer " + token("Coordinador"))).andExpect(status().isOk());
        verify(servicio).resumenDeporteInstructor(2026, 10, "Voleibol", "Semillero", "MIXTO", "F", "Ingenieria", "Recreativo", "Natacion",
                "Ingenieria de Sistemas");
    }
}
