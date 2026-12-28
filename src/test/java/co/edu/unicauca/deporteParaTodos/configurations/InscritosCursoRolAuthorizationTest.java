package co.edu.unicauca.deporteParaTodos.configurations;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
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

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IInscritosCursoServicio;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.InscritosCurso;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.InscritosCurso.CursoInfo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.InscritosCurso.Resumen;
import co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresPrimarios.adaptadorRest.api.InscritosCursoRest;

/** El listado de inscritos de un curso es solo del Coordinador: cualquier otro rol (y sin token) no llega al servicio. */
@WebMvcTest(controllers = InscritosCursoRest.class)
@Import(SecurityConfig.class)
@TestPropertySource(properties = {
        "app.jwt.secret=dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA=",
        "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=https://www.googleapis.com/oauth2/v3/certs"
})
class InscritosCursoRolAuthorizationTest {

    private static final String RUTA = "/api/v2/reportes/mensual/cursos/inscritos";

    @Autowired private MockMvc mockMvc;
    @Autowired private JwtEncoder jwtEncoder;
    @MockBean private IInscritosCursoServicio servicio;

    private String token(String rol) {
        JwtClaimsSet claims = JwtClaimsSet.builder().subject("inscritos-test@unicauca.edu.co").issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600)).claim("rol", rol).claim("perf_id", "inscritos-test").build();
        return jwtEncoder.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }

    private static InscritosCurso vacio() {
        return new InscritosCurso(new CursoInfo("Recreativo", "Natacion", "Natacion", "MIXTO"), List.of(),
                new Resumen(0, 0, 0, 0), List.of());
    }

    @Test
    void conRolDistintoAlCoordinador_retorna403_ySinTocarElServicio() throws Exception {
        for (String rol : List.of("Alumno", "Instructor", "Administrador")) {
            mockMvc.perform(get(RUTA).param("categoria", "Recreativo").param("curso", "Natacion").param("anio", "2026")
                    .param("mes", "10").header("Authorization", "Bearer " + token(rol))).andExpect(status().isForbidden());
        }
        verify(servicio, never()).inscritos(any(), any(), anyInt(), anyInt(), any(), any());
    }

    @Test
    void sinToken_retorna401() throws Exception {
        mockMvc.perform(get(RUTA).param("categoria", "Recreativo").param("curso", "Natacion").param("anio", "2026").param("mes", "10"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void conRolCoordinador_retorna200_yPasaLosParametrosAlServicio() throws Exception {
        when(servicio.inscritos(eq("Recreativo"), eq("Natacion"), eq(2026), eq(10), isNull(), isNull())).thenReturn(vacio());
        when(servicio.inscritos(eq("Recreativo"), eq("Natacion"), eq(2026), eq(10), eq(2026L), eq(1L))).thenReturn(vacio());

        mockMvc.perform(get(RUTA).param("categoria", "Recreativo").param("curso", "Natacion").param("anio", "2026").param("mes", "10")
                .header("Authorization", "Bearer " + token("Coordinador")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.curso.curso").value("Natacion"));

        mockMvc.perform(get(RUTA).param("categoria", "Recreativo").param("curso", "Natacion").param("anio", "2026").param("mes", "10")
                .param("grpAnio", "2026").param("grpIterable", "1").header("Authorization", "Bearer " + token("Coordinador")))
                .andExpect(status().isOk());
        verify(servicio).inscritos("Recreativo", "Natacion", 2026, 10, 2026L, 1L);
    }
}
