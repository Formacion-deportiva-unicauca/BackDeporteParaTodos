package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

/**
 * GET /api/v2/reportes/mensual/cursos/inscritos (test de integracion, BD MySQL real, por HTTP con JWT).
 *
 * Curso con dos grupos en 2021-06: grupo 1 (P1 sin programa, P2 con programa) y grupo 2 (P3). Solo P1 y P2 tienen
 * atenciones en el mes (P3 no asiste a ninguna clase). Los correos y cedulas son ficticios, propios de esta corrida.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@AutoConfigureMockMvc
@SpringBootTest(properties = {"app.jwt.secret=dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA="})
class InscritosCursoIT {

    private static final String SECRETO = "dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA=";
    private static final String RUTA = "/api/v2/reportes/mensual/cursos/inscritos";
    private static final int ANIO = 2021;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;

    private String s;
    private String categoria;
    private String curso;
    private String programa1;

    @BeforeAll
    void sembrar() {
        s = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        categoria = "insit" + s;
        curso = "InsIT-A-" + s;
        programa1 = "InsIT-Prog-" + s;

        jdbc.update("INSERT INTO tbl_categoria_curso (META_ELIMINADO, CAT_TITULO, CAT_DESCRIPCION) VALUES (0, ?, 'IT')", categoria);
        jdbc.update("INSERT INTO tbl_curso (META_ELIMINADO, CUR_NOMBRE, DEPT_NOMBRE, CAT_TITULO, CUR_DESCRIPCION, CUR_PUBLICO) "
                + "VALUES (0, ?, 'Natacion', ?, 'IT', 'MIXTO')", curso, categoria);
        grupo(1);
        grupo(2);
        horario(1, "LUNES", "16:00", "17:00");
        horario(1, "MIERCOLES", "16:00", "17:00");

        jdbc.update("INSERT INTO tbl_programa (META_ELIMINADO, PRG_NOMBRE) VALUES (0, ?)", programa1);

        persona("p1", "Zoe Ficticia", "M", "Estudiante", null);
        persona("p2", "Ana Ficticia", "F", "Estudiante", programa1);
        persona("p3", "Beto Ficticio", "M", "Docente", null);

        inscripcion("p1", 1);
        inscripcion("p2", 1);
        inscripcion("p3", 2);

        long c1 = clase(1, "2021-06-07");
        asistencia("p1", c1);
        asistencia("p2", c1);
        long c2 = clase(1, "2021-06-09");
        asistencia("p1", c2);
        // Grupo 2: dos clases propias; p3 asiste a ambas. Las clases del grupo 2 no cuentan para las personas del grupo 1 y viceversa.
        asistencia("p3", clase(2, "2021-06-08"));
        asistencia("p3", clase(2, "2021-06-10"));
    }

    // ── Cifras exactas ────────────────────────────────────────────────────────

    @Test
    void cursoConDosGrupos_sinFiltro_traeTodasLasPersonas() throws Exception {
        consultar("").andExpect(status().isOk())
                .andExpect(jsonPath("$.curso.categoria").value(categoria))
                .andExpect(jsonPath("$.curso.curso").value(curso))
                .andExpect(jsonPath("$.curso.deporte").value("Natacion"))
                .andExpect(jsonPath("$.curso.publico").value("MIXTO"))
                .andExpect(jsonPath("$.grupos.length()").value(2))
                .andExpect(jsonPath("$.grupos[0].grpIterable").value(1))
                .andExpect(jsonPath("$.grupos[0].nombre").value("Grupo A"))
                .andExpect(jsonPath("$.grupos[0].horario").value("Lunes y miércoles 4:00 p.\u00A0m."))
                .andExpect(jsonPath("$.grupos[1].grpIterable").value(2))
                .andExpect(jsonPath("$.grupos[1].nombre").value("Grupo B"))
                .andExpect(jsonPath("$.grupos[1].horario").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.resumen.inscritos").value(3))
                .andExpect(jsonPath("$.resumen.hombres").value(2))
                .andExpect(jsonPath("$.resumen.mujeres").value(1))
                .andExpect(jsonPath("$.resumen.atenciones").value(5))
                .andExpect(jsonPath("$.personas.length()").value(3))
                // orden por nombreCompleto sin distinguir mayusculas/tildes: Ana, Beto, Zoe
                .andExpect(jsonPath("$.personas[0].nombreCompleto").value("Ana Ficticia"))
                .andExpect(jsonPath("$.personas[0].programa").value(programa1))
                .andExpect(jsonPath("$.personas[0].vinculo").value("Estudiante"))
                .andExpect(jsonPath("$.personas[0].grupo").value("Grupo A"))
                .andExpect(jsonPath("$.personas[0].atenciones").value(1))
                .andExpect(jsonPath("$.personas[1].nombreCompleto").value("Beto Ficticio"))
                .andExpect(jsonPath("$.personas[1].programa").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.personas[1].grupo").value("Grupo B"))
                .andExpect(jsonPath("$.personas[1].atenciones").value(2))
                .andExpect(jsonPath("$.personas[2].nombreCompleto").value("Zoe Ficticia"))
                .andExpect(jsonPath("$.personas[2].programa").value(org.hamcrest.Matchers.nullValue()))
                .andExpect(jsonPath("$.personas[2].grupo").value("Grupo A"))
                .andExpect(jsonPath("$.personas[2].atenciones").value(2));
    }

    @Test
    void filtroPorGrupo_dejaSoloEseGrupo() throws Exception {
        consultar("&grpAnio=" + ANIO + "&grpIterable=2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumen.inscritos").value(1))
                .andExpect(jsonPath("$.resumen.atenciones").value(2))
                .andExpect(jsonPath("$.personas.length()").value(1))
                .andExpect(jsonPath("$.personas[0].nombreCompleto").value("Beto Ficticio"))
                .andExpect(jsonPath("$.personas[0].grupo").value("Grupo B"))
                .andExpect(jsonPath("$.personas[0].atenciones").value(2))
                .andExpect(jsonPath("$.personas[0].vinculo").value("Docente"));
    }

    @Test
    void filtroPorGrupo1_noMezclaLasAtencionesDelGrupo2() throws Exception {
        consultar("&grpAnio=" + ANIO + "&grpIterable=1")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumen.inscritos").value(2))
                .andExpect(jsonPath("$.resumen.atenciones").value(3))
                .andExpect(jsonPath("$.personas.length()").value(2))
                .andExpect(jsonPath("$.personas[0].grupo").value("Grupo A"))
                .andExpect(jsonPath("$.personas[1].grupo").value("Grupo A"));
    }

    @Test
    void mesSinInscritos_personasVaciaYResumenEnCero() throws Exception {
        mockMvc.perform(get(RUTA).param("categoria", categoria).param("curso", curso).param("anio", "2021").param("mes", "1")
                .header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.personas.length()").value(0))
                .andExpect(jsonPath("$.resumen.inscritos").value(0))
                .andExpect(jsonPath("$.resumen.atenciones").value(0))
                .andExpect(jsonPath("$.resumen.hombres").value(0))
                .andExpect(jsonPath("$.resumen.mujeres").value(0))
                // el curso y los grupos (para el selector) existen igual, aunque el mes no tenga inscritos.
                .andExpect(jsonPath("$.grupos.length()").value(2));
    }

    @Test
    void personaSinPrograma_devuelveProgramaNulo() throws Exception {
        consultar("").andExpect(jsonPath("$.personas[2].nombreCompleto").value("Zoe Ficticia"))
                .andExpect(jsonPath("$.personas[2].programa").value(org.hamcrest.Matchers.nullValue()));
    }

    @Test
    void cursoInexistente_404() throws Exception {
        mockMvc.perform(get(RUTA).param("categoria", "categoria-inexistente-" + s).param("curso", "curso-inexistente-" + s)
                .param("anio", "2021").param("mes", "6").header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isNotFound());
    }

    @Test
    void grupoQueNoPerteneceAlCurso_404() throws Exception {
        consultar("&grpAnio=" + ANIO + "&grpIterable=99").andExpect(status().isNotFound());
    }

    @Test
    void soloElCoordinador() throws Exception {
        for (String rol : new String[] {"Alumno", "Instructor", "Administrador"}) {
            consultarComo(rol).andExpect(status().isForbidden());
        }
        mockMvc.perform(get(RUTA).param("categoria", categoria).param("curso", curso).param("anio", "2021").param("mes", "6"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void laRespuestaNoContieneCedulaNiCorreo() throws Exception {
        String json = consultar("").andReturn().getResponse().getContentAsString();
        assertFalse(json.contains("@"), "ningun correo debe salir");
        assertFalse(json.contains("it.unicauca.edu.co"));
        for (String clave : new String[] {"p1", "p2", "p3"}) {
            assertFalse(json.contains("ins-it-" + s + "-" + clave), "el PERF_ID (identificador interno) no debe salir");
        }
        assertFalse(json.toLowerCase(java.util.Locale.ROOT).contains("cedula"));
        assertFalse(json.contains("\"sexo\""), "el sexo no se expone por persona, solo se usa para contar en el resumen");
        assertTrue(json.contains("Ana Ficticia"), "sanity check: la respuesta si trae el nombre");
    }

    // ── Ayudas ────────────────────────────────────────────────────────────────

    private ResultActions consultar(String extra) throws Exception {
        return mockMvc.perform(get(RUTA + "?categoria=" + categoria + "&curso=" + curso + "&anio=2021&mes=6" + extra)
                .header("Authorization", "Bearer " + jwt("Coordinador")));
    }

    private ResultActions consultarComo(String rol) throws Exception {
        return mockMvc.perform(get(RUTA).param("categoria", categoria).param("curso", curso).param("anio", "2021").param("mes", "6")
                .header("Authorization", "Bearer " + jwt(rol)));
    }

    private void grupo(int iterable) {
        jdbc.update("INSERT INTO tbl_grupo (META_ELIMINADO, GRP_ANIO, GRP_ITERABLE, CUR_NOMBRE, CAT_TITULO, GRP_CUPOS, GRP_FECHACREACION) "
                + "VALUES (0, ?, ?, ?, ?, 30, '2021-01-01')", ANIO, iterable, curso, categoria);
    }

    private void horario(int iterable, String dia, String inicio, String fin) {
        jdbc.update("INSERT INTO tbl_horario (META_ELIMINADO, CAT_TITULO, CUR_NOMBRE, GRP_ANIO, GRP_ITERABLE, HR_DIA, HR_HORAINICIO, HR_HORAFIN, HR_ESCENARIO) "
                + "VALUES (0, ?, ?, ?, ?, ?, ?, ?, 'Por definir')", categoria, curso, ANIO, iterable, dia, inicio, fin);
    }

    private void persona(String clave, String nombre, String sexo, String vinculo, String programa) {
        String id = "ins-it-" + s + "-" + clave;
        jdbc.update("INSERT INTO tbl_perfil (META_ELIMINADO, PERF_ID, PERF_NOMBRE, PERF_CORREO, PERF_TIPOID, PERF_SEXO) VALUES (0, ?, ?, ?, 'CC', ?)",
                id, nombre, id + "@it.unicauca.edu.co", sexo);
        jdbc.update("INSERT INTO tbl_alumno (META_ELIMINADO, PERF_ID, ALM_TIPO) VALUES (0, ?, ?)", id, vinculo);
        if (programa != null) {
            jdbc.update("INSERT INTO tbl_intermedia_alumno_programa (META_ELIMINADO, PERF_ID, PRG_NOMBRE) VALUES (0, ?, ?)", id, programa);
        }
    }

    private void inscripcion(String persona, int iterable) {
        jdbc.update("INSERT INTO tbl_inscripcion (META_ELIMINADO, INSCR_FECHAINSCRIPCION, INSCR_FECHADESVINCULACION, INSCR_ESTADO, "
                + "GRP_ANIO, GRP_ITERABLE, CUR_NOMBRE, CAT_TITULO, PERF_ID) VALUES (0, ?, NULL, 'INSCRITO', ?, ?, ?, ?, ?)",
                Timestamp.valueOf("2021-05-01 08:00:00"), ANIO, iterable, curso, categoria, "ins-it-" + s + "-" + persona);
    }

    private long clase(int iterable, String fecha) {
        KeyHolder llave = new GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO tbl_clase (META_ELIMINADO, CLS_FECHA, CLS_DURACION_HORAS, CLS_DURACION_MINUTOS, GRP_ANIO, GRP_ITERABLE, "
                            + "CUR_NOMBRE, CAT_TITULO, CLS_ASISTENCIA_CONFIRMADA_EN) VALUES (0, ?, 1, 0, ?, ?, ?, ?, ?)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setDate(1, java.sql.Date.valueOf(fecha));
            ps.setInt(2, ANIO);
            ps.setInt(3, iterable);
            ps.setString(4, curso);
            ps.setString(5, categoria);
            ps.setTimestamp(6, Timestamp.valueOf(fecha + " 20:00:00"));
            return ps;
        }, llave);
        return llave.getKey().longValue();
    }

    private void asistencia(String persona, long clase) {
        jdbc.update("INSERT INTO tbl_asistencia (META_ELIMINADO, PERF_ID, CLS_CODIGO, ASI_ESTADO) VALUES (0, ?, ?, 'PRESENTE')",
                "ins-it-" + s + "-" + persona, clase);
    }

    private static String jwt(String rol) {
        SecretKey clave = new SecretKeySpec(Base64.getDecoder().decode(SECRETO), "HmacSHA256");
        NimbusJwtEncoder codificador = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(new OctetSequenceKey.Builder(clave).build())));
        JwtClaimsSet claims = JwtClaimsSet.builder().subject("inscritos-it@it.unicauca.edu.co").issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600)).claim("rol", rol).claim("perf_id", "inscritos-it").build();
        return codificador.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
