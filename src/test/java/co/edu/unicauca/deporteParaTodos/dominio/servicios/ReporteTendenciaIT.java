package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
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

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.nimbusds.jose.jwk.JWKSet;
import com.nimbusds.jose.jwk.OctetSequenceKey;
import com.nimbusds.jose.jwk.source.ImmutableJWKSet;

/**
 * GET /api/v2/reportes/mensual/tendencia (test de integracion, BD MySQL real, por HTTP con JWT).
 *
 * Serie de 5 meses (2024-02 a 2024-06), con un mes (abril) sin ningun dato:
 *   Febrero: E1 (M, Estudiante) inscrito y con 1 atencion.
 *   Marzo: E2 (F, Estudiante) inscrita y con 1 atencion.
 *   Abril: nadie inscrito, ninguna atencion (el hueco de la serie).
 *   Mayo: E3 (M, Docente) inscrito y con 1 atencion.
 *   Junio: E3 (sigue vigente, sin desvincular) + E4 (F, Estudiante) inscritos, cada uno con 1 atencion.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@AutoConfigureMockMvc
@SpringBootTest(properties = {"app.jwt.secret=dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA="})
class ReporteTendenciaIT {

    private static final String SECRETO = "dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA=";
    private static final int ANIO = 2024;
    private static final String RUTA = "/api/v2/reportes/mensual/tendencia";

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;

    private String s;
    private String categoria;
    private String modalidad;
    private String cursoA;
    private String facultad1;
    private String programa1;

    @BeforeAll
    void sembrar() {
        s = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        categoria = "ittend" + s + " ";
        modalidad = "Ittend" + s;
        cursoA = "RepTend-A-" + s;
        facultad1 = "RepTend-Fac1-" + s;
        programa1 = "RepTend-Prog1-" + s;

        jdbc.update("INSERT INTO tbl_categoria_curso (META_ELIMINADO, CAT_TITULO, CAT_DESCRIPCION) VALUES (0, ?, 'IT')", categoria);
        curso(cursoA, "Voleibol", categoria, "MIXTO");
        grupo(cursoA, 1);

        jdbc.update("INSERT INTO tbl_facultad (META_ELIMINADO, FAC_NOMBRE) VALUES (0, ?)", facultad1);
        jdbc.update("INSERT INTO tbl_programa (META_ELIMINADO, PRG_NOMBRE, FAC_NOMBRE) VALUES (0, ?, ?)", programa1, facultad1);

        persona("e1", "M", "Estudiante", programa1);
        persona("e2", "F", "Estudiante", programa1);
        persona("e3", "M", "Docente", null);
        persona("e4", "F", "Estudiante", null);

        // Febrero: E1 vigente solo en febrero (se desvincula el 20, antes de marzo).
        inscripcion("e1", "2024-02-01 08:00:00", "2024-02-20 10:00:00");
        asistencia("e1", clase("2024-02-10"), "PRESENTE");

        // Marzo: E2 vigente solo en marzo (se desvincula el 31, antes de abril).
        inscripcion("e2", "2024-03-05 08:00:00", "2024-03-31 10:00:00");
        asistencia("e2", clase("2024-03-15"), "PRESENTE");

        // Abril: nadie (el hueco de la serie).

        // Mayo y junio: E3 vigente desde mayo, sin desvincular (sigue vigente en junio).
        inscripcion("e3", "2024-05-10 08:00:00", null);
        asistencia("e3", clase("2024-05-20"), "PRESENTE");
        asistencia("e3", clase("2024-06-05"), "PRESENTE");

        // Junio: E4 vigente solo en junio.
        inscripcion("e4", "2024-06-01 08:00:00", null);
        asistencia("e4", clase("2024-06-10"), "PRESENTE");
    }

    // ── Serie con huecos y cifras exactas ────────────────────────────────────

    @Test
    void serieDeSeisMeses_conHueco_traeTodosLosMesesYElHuecoSaleEnCeros() throws Exception {
        JsonNode r = leer(consulta("&anio=2024&mes=6&meses=6"));
        assertEquals(6, r.get("meses").size());
        // Enero (sin datos: fuera del rango sembrado) y abril (el hueco) deben salir en cero.
        JsonNode enero = mesDe(r, 2024, 1);
        JsonNode abril = mesDe(r, 2024, 4);
        for (JsonNode m : new JsonNode[] {enero, abril}) {
            assertEquals(0, m.get("inscritos").get("total").asLong());
            assertEquals(0, m.get("atenciones").get("total").asLong());
            assertEquals(0, m.get("personasDistintasInscritas").asLong());
            assertEquals(0, m.get("personasDistintasAtendidas").asLong());
        }
        JsonNode febrero = mesDe(r, 2024, 2);
        assertEquals(1, febrero.get("inscritos").get("hombres").asLong());
        assertEquals(1, febrero.get("inscritos").get("total").asLong());
        assertEquals(1, febrero.get("atenciones").get("hombres").asLong());
        assertEquals(1, febrero.get("personasDistintasInscritas").asLong());
        assertEquals(1, febrero.get("personasDistintasAtendidas").asLong());

        JsonNode marzo = mesDe(r, 2024, 3);
        assertEquals(1, marzo.get("inscritos").get("mujeres").asLong());

        JsonNode junio = mesDe(r, 2024, 6);
        assertEquals(1, junio.get("inscritos").get("hombres").asLong());
        assertEquals(1, junio.get("inscritos").get("mujeres").asLong());
        assertEquals(2, junio.get("inscritos").get("total").asLong());
        assertEquals(2, junio.get("atenciones").get("total").asLong());
        assertEquals(2, junio.get("personasDistintasInscritas").asLong());
        assertEquals(2, junio.get("personasDistintasAtendidas").asLong());

        // Orden estable: del mas antiguo al mas reciente.
        int[] mesesEsperados = {1, 2, 3, 4, 5, 6};
        for (int i = 0; i < mesesEsperados.length; i++) {
            assertEquals(2024, r.get("meses").get(i).get("anio").asInt());
            assertEquals(mesesEsperados[i], r.get("meses").get(i).get("mes").asInt());
        }
    }

    @Test
    void unMesDeLaSerie_coincideExactamenteConReportesMensual() throws Exception {
        JsonNode tendencia = leer(consulta("&anio=2024&mes=6&meses=2"));   // mayo y junio
        JsonNode junioTendencia = mesDe(tendencia, 2024, 6);

        String json = mockMvc.perform(get("/api/v2/reportes/mensual").param("anio", "2024").param("mes", "6")
                .param("modalidad", modalidad).header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        JsonNode mensual = new ObjectMapper().readTree(json);

        assertEquals(mensual.get("totales").get("inscritosHombres").asLong(), junioTendencia.get("inscritos").get("hombres").asLong());
        assertEquals(mensual.get("totales").get("inscritosMujeres").asLong(), junioTendencia.get("inscritos").get("mujeres").asLong());
        assertEquals(mensual.get("totales").get("inscritosTotal").asLong(), junioTendencia.get("inscritos").get("total").asLong());
        assertEquals(mensual.get("totales").get("atencionesTotal").asLong(), junioTendencia.get("atenciones").get("total").asLong());
        assertEquals(mensual.get("totales").get("personasDistintasInscritas").asLong(), junioTendencia.get("personasDistintasInscritas").asLong());
        assertEquals(mensual.get("totales").get("personasDistintasAtendidas").asLong(), junioTendencia.get("personasDistintasAtendidas").asLong());
    }

    // ── Filtros aplicados a toda la serie ─────────────────────────────────────

    @Test
    void filtroDeGenero_seAplicaATodaLaSerie() throws Exception {
        JsonNode r = leer(consulta("&anio=2024&mes=6&meses=6&genero=F"));
        assertEquals(0, mesDe(r, 2024, 2).get("inscritos").get("total").asLong());   // E1 es hombre
        assertEquals(1, mesDe(r, 2024, 3).get("inscritos").get("total").asLong());   // E2 es mujer
        assertEquals(0, mesDe(r, 2024, 5).get("inscritos").get("total").asLong());   // E3 es hombre
        assertEquals(1, mesDe(r, 2024, 6).get("inscritos").get("total").asLong());   // solo E4 (mujer) de los dos de junio
    }

    @Test
    void filtroDeFacultad_seAplicaATodaLaSerie() throws Exception {
        // Solo E1 y E2 pertenecen a facultad1 (via programa1); E3 y E4 no tienen facultad registrada.
        JsonNode r = leer(consulta("&anio=2024&mes=6&meses=6&facultad=" + java.net.URLEncoder.encode(facultad1, java.nio.charset.StandardCharsets.UTF_8)));
        assertEquals(1, mesDe(r, 2024, 2).get("inscritos").get("total").asLong());
        assertEquals(1, mesDe(r, 2024, 3).get("inscritos").get("total").asLong());
        assertEquals(0, mesDe(r, 2024, 5).get("inscritos").get("total").asLong());
        assertEquals(0, mesDe(r, 2024, 6).get("inscritos").get("total").asLong());
    }

    // ── Cruce de anio ──────────────────────────────────────────────────────

    @Test
    void cruceDeAnio_eneroConTresMeses_incluyeNoviembreYDiciembreDelAnioAnterior() throws Exception {
        JsonNode r = leer(mockMvc.perform(get(RUTA).param("anio", "2024").param("mes", "1").param("meses", "3")
                .header("Authorization", "Bearer " + jwt("Coordinador"))));
        assertEquals(3, r.get("meses").size());
        assertEquals(2023, r.get("meses").get(0).get("anio").asInt());
        assertEquals(11, r.get("meses").get(0).get("mes").asInt());
        assertEquals(2023, r.get("meses").get(1).get("anio").asInt());
        assertEquals(12, r.get("meses").get(1).get("mes").asInt());
        assertEquals(2024, r.get("meses").get(2).get("anio").asInt());
        assertEquals(1, r.get("meses").get(2).get("mes").asInt());
    }

    // ── Limites de "meses" ─────────────────────────────────────────────────

    @Test
    void limitesDeMeses_unoYTrece_sonInvalidos_doceFunciona() throws Exception {
        mockMvc.perform(get(RUTA).param("anio", "2024").param("mes", "6").param("meses", "1")
                .header("Authorization", "Bearer " + jwt("Coordinador"))).andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get(RUTA).param("anio", "2024").param("mes", "6").param("meses", "13")
                .header("Authorization", "Bearer " + jwt("Coordinador"))).andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get(RUTA).param("anio", "2024").param("mes", "6").param("meses", "12")
                .header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.meses.length()").value(12));
    }

    @Test
    void sinParametroMeses_usaElDefectoDeSeis() throws Exception {
        mockMvc.perform(get(RUTA).param("anio", "2024").param("mes", "6").header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isOk()).andExpect(jsonPath("$.meses.length()").value(6));
    }

    // ── Seguridad por HTTP ────────────────────────────────────────────────────

    @Test
    void soloElCoordinador() throws Exception {
        for (String rol : new String[] {"Alumno", "Instructor", "Administrador"}) {
            mockMvc.perform(get(RUTA).param("anio", "2024").param("mes", "6").header("Authorization", "Bearer " + jwt(rol)))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get(RUTA).param("anio", "2024").param("mes", "6")).andExpect(status().isUnauthorized());
    }

    // ── Ayudas ────────────────────────────────────────────────────────────────

    private JsonNode leer(ResultActions r) throws Exception {
        return new ObjectMapper().readTree(r.andExpect(status().isOk()).andReturn().getResponse().getContentAsString());
    }

    private static JsonNode mesDe(JsonNode r, int anio, int mes) {
        for (JsonNode m : r.get("meses")) {
            if (m.get("anio").asInt() == anio && m.get("mes").asInt() == mes) {
                return m;
            }
        }
        throw new AssertionError("no esta el mes " + anio + "-" + mes);
    }

    private ResultActions consulta(String extra) throws Exception {
        String base = RUTA + "?modalidad=" + modalidad + extra;
        return mockMvc.perform(get(base).header("Authorization", "Bearer " + jwt("Coordinador")));
    }

    private void curso(String nombre, String deporte, String cat, String publico) {
        jdbc.update("INSERT INTO tbl_curso (META_ELIMINADO, CUR_NOMBRE, DEPT_NOMBRE, CAT_TITULO, CUR_DESCRIPCION, CUR_PUBLICO) VALUES (0, ?, ?, ?, 'IT', ?)",
                nombre, deporte, cat, publico);
    }

    private void grupo(String curso, int iterable) {
        jdbc.update("INSERT INTO tbl_grupo (META_ELIMINADO, GRP_ANIO, GRP_ITERABLE, CUR_NOMBRE, CAT_TITULO, GRP_CUPOS, GRP_FECHACREACION) "
                + "VALUES (0, ?, ?, ?, ?, 30, '2024-01-01')", ANIO, iterable, curso, categoria);
    }

    private void persona(String clave, String sexo, String vinculo, String programa) {
        String id = "rep-tend-" + s + "-" + clave;
        jdbc.update("INSERT INTO tbl_perfil (META_ELIMINADO, PERF_ID, PERF_NOMBRE, PERF_CORREO, PERF_TIPOID, PERF_SEXO) VALUES (0, ?, ?, ?, 'CC', ?)",
                id, "Persona " + clave, id + "@it.unicauca.edu.co", sexo);
        jdbc.update("INSERT INTO tbl_alumno (META_ELIMINADO, PERF_ID, ALM_TIPO) VALUES (0, ?, ?)", id, vinculo);
        if (programa != null) {
            jdbc.update("INSERT INTO tbl_intermedia_alumno_programa (META_ELIMINADO, PERF_ID, PRG_NOMBRE) VALUES (0, ?, ?)", id, programa);
        }
    }

    private void inscripcion(String persona, String fecha, String desvinculacion) {
        jdbc.update("INSERT INTO tbl_inscripcion (META_ELIMINADO, INSCR_FECHAINSCRIPCION, INSCR_FECHADESVINCULACION, INSCR_ESTADO, GRP_ANIO, GRP_ITERABLE, CUR_NOMBRE, CAT_TITULO, PERF_ID) "
                + "VALUES (0, ?, ?, 'INSCRITO', ?, 1, ?, ?, ?)", Timestamp.valueOf(fecha), desvinculacion == null ? null : Timestamp.valueOf(desvinculacion),
                ANIO, cursoA, categoria, "rep-tend-" + s + "-" + persona);
    }

    private long clase(String fecha) {
        KeyHolder llave = new GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO tbl_clase (META_ELIMINADO, CLS_FECHA, CLS_DURACION_HORAS, CLS_DURACION_MINUTOS, GRP_ANIO, GRP_ITERABLE, CUR_NOMBRE, CAT_TITULO, CLS_ASISTENCIA_CONFIRMADA_EN) "
                            + "VALUES (0, ?, 1, 30, ?, 1, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
            ps.setDate(1, java.sql.Date.valueOf(fecha));
            ps.setInt(2, ANIO);
            ps.setString(3, cursoA);
            ps.setString(4, categoria);
            ps.setTimestamp(5, Timestamp.valueOf(fecha + " 20:00:00"));
            return ps;
        }, llave);
        return llave.getKey().longValue();
    }

    private void asistencia(String persona, long clase, String estado) {
        jdbc.update("INSERT INTO tbl_asistencia (META_ELIMINADO, PERF_ID, CLS_CODIGO, ASI_ESTADO) VALUES (0, ?, ?, ?)",
                "rep-tend-" + s + "-" + persona, clase, estado);
    }

    private static String jwt(String rol) {
        SecretKey clave = new SecretKeySpec(Base64.getDecoder().decode(SECRETO), "HmacSHA256");
        NimbusJwtEncoder codificador = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(new OctetSequenceKey.Builder(clave).build())));
        JwtClaimsSet claims = JwtClaimsSet.builder().subject("reporte-tend-it@it.unicauca.edu.co").issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600)).claim("rol", rol).claim("perf_id", "reporte-tend-it").build();
        return codificador.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
