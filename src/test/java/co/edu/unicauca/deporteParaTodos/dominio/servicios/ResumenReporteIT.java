package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
 * Resumen por deporte e instructor contra la base real de pruebas, con datos 100% ficticios creados aqui. Se aisla de otras pruebas con
 * un deporte unico y el anio 2018. Resultados conocidos de antemano (mayo de 2018, deporte unico con dos cursos):
 *
 *   Instructor I1: grupos A1 y A2 del curso A y B1 del curso B -> 2 cursos ofertados (3 grupos).
 *   Instructor I2: grupo B2 del curso B -> 1 curso ofertado.
 *   Personas: P1 (M, Estudiante), P2 (F, Estudiante), P3 (F, Docente), P4 (M, Administrativo), P5 (M, Contratista, solo inscrito).
 *   Inscritos: A1 = P1, P2, P3; A2 = P1, P4; B1 = P5; B2 = P1, P2.
 *   Asistencias PRESENTE: A1 clase 1 = P1, P2 (P3 ausente; clase dictada por I2); A1 clase 2 = P1, P3; A2 = P1, P4; B2 = P1, P2.
 *   Fila I1: inscritos 4H+2M=6, atenciones 4H+2M=6, asistentes (P1,P4 | P2,P3) 2H+2M=4.
 *   Fila I2: inscritos 1H+1M=2, atenciones 1H+1M=2, asistentes 1H+1M=2 (P1 cuenta otra vez, ahora con I2).
 *   Subtotal del deporte: 3 cursos, asistentes 3H+3M=6 (suma de filas). Clases de otro instructor: 1.
 *
 *   Ademas, en un SEGUNDO deporte (deporteB), I1 tambien dicta el curso C con una sola fila: P1 vuelve a asistir (unica persona).
 *   Fila (deporteB, I1): 1 curso, inscritos 1H, atenciones 1H, asistentes 1H (P1).
 *   porInstructor de I1 (ambos deportes): cursosOfertados 2+1=3, inscritos 7 (5H+2M), atenciones 7 (5H+2M), pero asistentes = 4
 *   (P1,P2,P3,P4 — P1 NO se cuenta dos veces), mientras que la suma por deporte de I1 SI la cuenta dos veces (4+1=5).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@AutoConfigureMockMvc
@SpringBootTest(properties = {"app.jwt.secret=dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA="})
class ResumenReporteIT {

    private static final String SECRETO = "dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA=";
    private static final String RUTA = "/api/v2/reportes/mensual/resumen-deporte-instructor";
    private static final int ANIO = 2018;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;

    private String s;
    private String deporte;
    private String deporteB;
    private String categoria;
    private String cursoA;
    private String cursoB;
    private String cursoC;
    private String idI1;
    private String idI2;
    private String programa1;

    @BeforeAll
    void sembrar() {
        s = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        deporte = "ResIT-Dep-" + s;
        deporteB = "ResIT-DepB-" + s;
        categoria = "resit" + s;
        cursoA = "ResIT-A-" + s;
        cursoB = "ResIT-B-" + s;
        cursoC = "ResIT-C-" + s;
        idI1 = "res-it-" + s + "-i1";
        idI2 = "res-it-" + s + "-i2";

        jdbc.update("INSERT INTO tbl_deporte (META_ELIMINADO, DEPT_NOMBRE) VALUES (0, ?)", deporte);
        jdbc.update("INSERT INTO tbl_deporte (META_ELIMINADO, DEPT_NOMBRE) VALUES (0, ?)", deporteB);
        jdbc.update("INSERT INTO tbl_categoria_curso (META_ELIMINADO, CAT_TITULO, CAT_DESCRIPCION) VALUES (0, ?, 'IT')", categoria);
        curso(cursoA, deporte);
        curso(cursoB, deporte);
        curso(cursoC, deporteB);

        instructor(idI1, "Instructor Ficticio Uno");
        instructor(idI2, "Instructor Ficticio Dos");
        grupo(cursoA, 1, idI1);
        grupo(cursoA, 2, idI1);   // segundo grupo del mismo curso y del mismo instructor: el curso se cuenta una vez
        grupo(cursoB, 1, idI1);
        grupo(cursoB, 2, idI2);
        grupo(cursoC, 1, idI1);   // I1 tambien dicta en un SEGUNDO deporte: porInstructor debe juntar ambos sin duplicar asistentes

        persona("p1", "M", "Estudiante");
        persona("p2", "F", "Estudiante");
        persona("p3", "F", "Docente");
        persona("p4", "M", "Administrativo");
        persona("p5", "M", "Contratista");

        for (String p : new String[] {"p1", "p2", "p3"}) {
            inscripcion(p, cursoA, 1);
        }
        inscripcion("p1", cursoA, 2);
        inscripcion("p4", cursoA, 2);
        inscripcion("p5", cursoB, 1);
        inscripcion("p1", cursoB, 2);
        inscripcion("p2", cursoB, 2);
        inscripcion("p1", cursoC, 1);   // P1 tambien se inscribe en el segundo deporte, con el mismo instructor I1

        programa1 = "ResIT-Prog-" + s;
        jdbc.update("INSERT INTO tbl_programa (META_ELIMINADO, PRG_NOMBRE) VALUES (0, ?)", programa1);
        for (String p : new String[] {"p1", "p2"}) {
            jdbc.update("INSERT INTO tbl_intermedia_alumno_programa (META_ELIMINADO, PERF_ID, PRG_NOMBRE) VALUES (0, ?, ?)",
                    "res-it-" + s + "-" + p, programa1);
        }

        long a1c1 = clase(cursoA, 1, "2018-05-04", idI2);    // la dicta I2, pero el grupo es de I1
        asistencia("p1", a1c1, "PRESENTE");
        asistencia("p2", a1c1, "PRESENTE");
        asistencia("p3", a1c1, "AUSENTE");
        long a1c2 = clase(cursoA, 1, "2018-05-11", idI1);
        asistencia("p1", a1c2, "PRESENTE");
        asistencia("p3", a1c2, "PRESENTE");
        long a2c1 = clase(cursoA, 2, "2018-05-12", null);
        asistencia("p1", a2c1, "PRESENTE");
        asistencia("p4", a2c1, "PRESENTE");
        long b2c1 = clase(cursoB, 2, "2018-05-13", idI2);
        asistencia("p1", b2c1, "PRESENTE");
        asistencia("p2", b2c1, "PRESENTE");
        long c1c1 = clase(cursoC, 1, "2018-05-14", idI1);
        asistencia("p1", c1c1, "PRESENTE");   // P1 asiste al segundo deporte, de nuevo con I1: no debe contarse dos veces en porInstructor
    }

    @Test
    void filasPorInstructor_cifrasExactas() throws Exception {
        consultar("").andExpect(status().isOk())
                .andExpect(jsonPath("$.filas.length()").value(2))
                .andExpect(jsonPath("$.filas[0].deporte").value(deporte))
                .andExpect(jsonPath("$.filas[0].instructor").value("Instructor Ficticio Dos"))
                .andExpect(jsonPath("$.filas[0].cursosOfertados").value(1))
                .andExpect(jsonPath("$.filas[0].inscritos.hombres").value(1))
                .andExpect(jsonPath("$.filas[0].inscritos.mujeres").value(1))
                .andExpect(jsonPath("$.filas[0].inscritos.total").value(2))
                .andExpect(jsonPath("$.filas[0].atenciones.total").value(2))
                .andExpect(jsonPath("$.filas[0].asistentes.hombres").value(1))
                .andExpect(jsonPath("$.filas[0].asistentes.mujeres").value(1))
                .andExpect(jsonPath("$.filas[0].asistentes.total").value(2))
                .andExpect(jsonPath("$.filas[1].instructor").value("Instructor Ficticio Uno"))
                .andExpect(jsonPath("$.filas[1].cursosOfertados").value(2))
                .andExpect(jsonPath("$.filas[1].inscritos.hombres").value(4))
                .andExpect(jsonPath("$.filas[1].inscritos.mujeres").value(2))
                .andExpect(jsonPath("$.filas[1].inscritos.total").value(6))
                .andExpect(jsonPath("$.filas[1].atenciones.hombres").value(4))
                .andExpect(jsonPath("$.filas[1].atenciones.mujeres").value(2))
                .andExpect(jsonPath("$.filas[1].atenciones.total").value(6))
                .andExpect(jsonPath("$.filas[1].asistentes.hombres").value(2))
                .andExpect(jsonPath("$.filas[1].asistentes.mujeres").value(2))
                .andExpect(jsonPath("$.filas[1].asistentes.total").value(4));
    }

    @Test
    void asistentes_sonPersonasDistintas_yMasculinoMasFemeninoSumanElTotal() throws Exception {
        // I1: P1 asiste a tres clases (dos grupos) y cuenta UNA vez; las atenciones (6) son mas que los asistentes (4).
        String json = consultar("").andReturn().getResponse().getContentAsString();
        com.fasterxml.jackson.databind.JsonNode fila = new com.fasterxml.jackson.databind.ObjectMapper().readTree(json).get("filas").get(1);
        long atenciones = fila.get("atenciones").get("total").asLong();
        long asistentes = fila.get("asistentes").get("total").asLong();
        assertEquals(6, atenciones);
        assertEquals(4, asistentes);
        assertEquals(asistentes, fila.get("asistentes").get("hombres").asLong() + fila.get("asistentes").get("mujeres").asLong());
        long porVinculo = 0;
        for (com.fasterxml.jackson.databind.JsonNode v : fila.get("porVinculo")) {
            porVinculo += v.get("asistentes").asLong();
        }
        assertEquals(asistentes, porVinculo);
    }

    @Test
    void personaConDosInstructores_cuentaUnaVezEnCadaFila_yElSubtotalEsLaSumaDeLasFilas() throws Exception {
        consultar("").andExpect(status().isOk())
                .andExpect(jsonPath("$.filas[0].porVinculo[0].vinculo").value("Estudiante"))
                .andExpect(jsonPath("$.filas[0].porVinculo[0].asistentes").value(2))     // P1 y P2 con I2
                .andExpect(jsonPath("$.filas[1].porVinculo[0].asistentes").value(2))     // P1 y P2 con I1 (P1 ya contada con I2)
                .andExpect(jsonPath("$.subtotalesPorDeporte.length()").value(1))
                .andExpect(jsonPath("$.subtotalesPorDeporte[0].deporte").value(deporte))
                .andExpect(jsonPath("$.subtotalesPorDeporte[0].cursosOfertados").value(3))
                .andExpect(jsonPath("$.subtotalesPorDeporte[0].asistentes.hombres").value(3))
                .andExpect(jsonPath("$.subtotalesPorDeporte[0].asistentes.mujeres").value(3))
                .andExpect(jsonPath("$.subtotalesPorDeporte[0].asistentes.total").value(6))
                .andExpect(jsonPath("$.totales.asistentes.total").value(6))
                .andExpect(jsonPath("$.totales.inscritos.total").value(8))
                .andExpect(jsonPath("$.totales.atenciones.total").value(8))
                .andExpect(jsonPath("$.totales.cursosOfertados").value(3));
    }

    @Test
    void cursosOfertados_cuentaCursosYNoGrupos() throws Exception {
        // I1 tiene 3 grupos pero 2 cursos; ademas el curso B esta con dos instructores y cuenta en cada fila.
        consultar("").andExpect(jsonPath("$.filas[1].cursosOfertados").value(2));
        // Un mes fuera del periodo de los grupos (los grupos van del 2018-01-01 al 2018-12-31): antes de la creacion no hay oferta.
        mockMvc.perform(get(RUTA).param("anio", "2017").param("mes", "12").param("disciplina", deporte)
                .header("Authorization", "Bearer " + jwt("Coordinador"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.filas.length()").value(0));
        // Y despues del fin de los grupos y de las inscripciones tampoco queda nada (no contamina otros meses).
        mockMvc.perform(get(RUTA).param("anio", "2019").param("mes", "1").param("disciplina", deporte)
                .header("Authorization", "Bearer " + jwt("Coordinador"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.filas.length()").value(0));
    }

    @Test
    void porVinculoInscritos_yClasesDeOtroInstructor() throws Exception {
        consultar("").andExpect(status().isOk())
                .andExpect(jsonPath("$.filas[1].porVinculo[0].inscritos").value(3))   // Estudiante: P1, P2, P1
                .andExpect(jsonPath("$.filas[1].porVinculo[1].inscritos").value(1))   // Docente: P3
                .andExpect(jsonPath("$.filas[1].porVinculo[2].inscritos").value(1))   // Administrativo: P4
                .andExpect(jsonPath("$.filas[1].porVinculo[3].inscritos").value(1))   // Contratista: P5
                .andExpect(jsonPath("$.calidad.clasesDeOtroInstructor").value(1))
                .andExpect(jsonPath("$.noDisponible[0]").value("familiares"));
    }

    @Test
    void noExponeIdentificadoresNiCorreosDelInstructor() throws Exception {
        String json = consultar("").andReturn().getResponse().getContentAsString();
        assertFalse(json.contains(idI1), "el identificador del instructor no debe salir");
        assertFalse(json.contains(idI2), "el identificador del instructor no debe salir");
        assertFalse(json.contains("@"), "ningun correo debe salir");
        assertFalse(json.contains("instructorId"));
    }

    @Test
    void porInstructor_agrupaVariosDeportesDelMismoInstructor_yDedupeAsistentes() throws Exception {
        // Sin filtro de disciplina para ver los DOS deportes de I1 a la vez (este archivo es el unico que usa el anio 2018, asi que no
        // hay contaminacion de otras pruebas).
        String json = mockMvc.perform(get(RUTA + "?anio=2018&mes=5").header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        com.fasterxml.jackson.databind.JsonNode raiz = new com.fasterxml.jackson.databind.ObjectMapper().readTree(json);

        com.fasterxml.jackson.databind.JsonNode uno = null;
        for (com.fasterxml.jackson.databind.JsonNode i : raiz.get("porInstructor")) {
            if (i.get("instructor").asText().equals("Instructor Ficticio Uno")) {
                uno = i;
            }
        }
        assertEquals(3, uno.get("cursosOfertados").asLong());   // 2 (deporte) + 1 (deporteB)
        assertEquals(7, uno.get("inscritos").get("total").asLong());   // 6 + 1
        assertEquals(7, uno.get("atenciones").get("total").asLong());   // 6 + 1
        assertEquals(4, uno.get("asistentes").get("total").asLong());   // P1,P2,P3,P4: P1 asiste en los dos deportes pero cuenta una vez

        long sumaAsistentesPorDeporte = 0;
        java.util.Set<String> deportesDeUno = new java.util.HashSet<>();
        for (com.fasterxml.jackson.databind.JsonNode d : uno.get("deportes")) {
            deportesDeUno.add(d.get("deporte").asText());
            sumaAsistentesPorDeporte += d.get("asistentes").get("total").asLong();
        }
        assertEquals(java.util.Set.of(deporte, deporteB), deportesDeUno);
        assertEquals(5, sumaAsistentesPorDeporte);   // 4 + 1: la suma por deporte SI cuenta a P1 dos veces

        // totalGeneralPorInstructor usa la misma semantica que totales (suma de filas, aqui las filas son por instructor): I1(4) + I2(2).
        assertEquals(6, raiz.get("totalGeneralPorInstructor").get("asistentes").get("total").asLong());
        // totales (el campo historico) suma por deporte+instructor y cuenta a P1 una vez por cada una de sus 3 filas.
        assertEquals(7, raiz.get("totales").get("asistentes").get("total").asLong());
    }

    @Test
    void filtroDeGenero_afectaPersonasPeroNoLaOferta() throws Exception {
        consultar("&genero=F").andExpect(status().isOk())
                .andExpect(jsonPath("$.filas[1].inscritos.hombres").value(0))
                .andExpect(jsonPath("$.filas[1].inscritos.mujeres").value(2))
                .andExpect(jsonPath("$.filas[1].asistentes.total").value(2))
                .andExpect(jsonPath("$.filas[1].cursosOfertados").value(2));
    }

    @Test
    void mesSinDatos_devuelveEstructuraVacia() throws Exception {
        mockMvc.perform(get(RUTA).param("anio", "2018").param("mes", "7").param("disciplina", deporte + "-no-existe")
                .header("Authorization", "Bearer " + jwt("Coordinador"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.filas.length()").value(0))
                .andExpect(jsonPath("$.subtotalesPorDeporte.length()").value(0))
                .andExpect(jsonPath("$.totales.asistentes.total").value(0))
                .andExpect(jsonPath("$.totales.porVinculo.length()").value(4));
    }

    @Test
    void soloElCoordinador_yParametrosInvalidos() throws Exception {
        for (String rol : new String[] {"Alumno", "Instructor", "Administrador"}) {
            mockMvc.perform(get(RUTA + "?anio=2018&mes=5").header("Authorization", "Bearer " + jwt(rol))).andExpect(status().isForbidden());
        }
        mockMvc.perform(get(RUTA + "?anio=2018&mes=5")).andExpect(status().isUnauthorized());
        mockMvc.perform(get(RUTA + "?anio=2018&mes=13").header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void filtroCursoPuntual_categoriaYCurso_narrowAInstructorDeEseCurso() throws Exception {
        // Solo I1 dicta cursoA (I2 solo dicta cursoB): el filtro deja un unico curso ofertado (los dos grupos de A son del mismo curso).
        consultar("&categoria=" + categoria + "&curso=" + cursoA)
                .andExpect(status().isOk()).andExpect(jsonPath("$.filas.length()").value(1))
                .andExpect(jsonPath("$.filas[0].instructor").value("Instructor Ficticio Uno"))
                .andExpect(jsonPath("$.filas[0].cursosOfertados").value(1))
                .andExpect(jsonPath("$.filtros.categoriaCurso").value(categoria))
                .andExpect(jsonPath("$.filtros.curso").value(cursoA));
    }

    @Test
    void filtroCursoPuntual_soloUnoDeCategoriaOCurso_esInvalido() throws Exception {
        mockMvc.perform(get(RUTA).param("anio", "2018").param("mes", "5").param("categoria", categoria)
                .header("Authorization", "Bearer " + jwt("Coordinador"))).andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get(RUTA).param("anio", "2018").param("mes", "5").param("curso", cursoA)
                .header("Authorization", "Bearer " + jwt("Coordinador"))).andExpect(status().isUnprocessableEntity());
    }

    @Test
    void filtroPrograma_reduceLasPersonasPeroNoLaOferta() throws Exception {
        // p1 y p2 solamente (p3,p4,p5 quedan fuera); la oferta de cursos no depende de la persona.
        consultar("&programa=" + java.net.URLEncoder.encode(programa1, java.nio.charset.StandardCharsets.UTF_8))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totales.inscritos.total").value(5))
                .andExpect(jsonPath("$.totales.atenciones.total").value(6))
                .andExpect(jsonPath("$.filas.length()").value(2));
    }

    @Test
    void inyeccionEnLosFiltrosDeTexto_noAlteraElResultado() throws Exception {
        // Filtros de curso: no queda ninguna fila.
        for (String nombre : new String[] {"disciplina", "modalidad"}) {
            mockMvc.perform(get(RUTA).param("anio", "2018").param("mes", "5").param(nombre, "x' OR '1'='1")
                    .header("Authorization", "Bearer " + jwt("Coordinador"))).andExpect(status().isOk())
                    .andExpect(jsonPath("$.filas.length()").value(0));
        }
        // Filtro de persona: nadie coincide (la oferta de cursos no depende de la persona, por eso pueden quedar filas con ceros).
        mockMvc.perform(get(RUTA).param("anio", "2018").param("mes", "5").param("facultad", "x' OR '1'='1")
                .header("Authorization", "Bearer " + jwt("Coordinador"))).andExpect(status().isOk())
                .andExpect(jsonPath("$.totales.inscritos.total").value(0))
                .andExpect(jsonPath("$.totales.asistentes.total").value(0));
    }

    // ── Ayudas ────────────────────────────────────────────────────────────────

    private ResultActions consultar(String extra) throws Exception {
        return mockMvc.perform(get(RUTA + "?anio=2018&mes=5&disciplina=" + deporte + extra).header("Authorization", "Bearer " + jwt("Coordinador")));
    }

    private void curso(String nombre, String deporteDelCurso) {
        jdbc.update("INSERT INTO tbl_curso (META_ELIMINADO, CUR_NOMBRE, DEPT_NOMBRE, CAT_TITULO, CUR_DESCRIPCION, CUR_PUBLICO) VALUES (0, ?, ?, ?, 'IT', 'MIXTO')",
                nombre, deporteDelCurso, categoria);
    }

    private void instructor(String id, String nombre) {
        jdbc.update("INSERT INTO tbl_perfil (META_ELIMINADO, PERF_ID, PERF_NOMBRE, PERF_CORREO, PERF_TIPOID, PERF_SEXO) VALUES (0, ?, ?, ?, 'CC', 'M')",
                id, nombre, id + "@it.unicauca.edu.co");
        jdbc.update("INSERT INTO tbl_instructor (META_ELIMINADO, PERF_ID) VALUES (0, ?)", id);
    }

    private void grupo(String curso, int iterable, String instructor) {
        jdbc.update("INSERT INTO tbl_grupo (META_ELIMINADO, GRP_ANIO, GRP_ITERABLE, CUR_NOMBRE, CAT_TITULO, GRP_CUPOS, GRP_FECHACREACION, GRP_FECHA_FINALIZACION, PERF_ID) "
                + "VALUES (0, ?, ?, ?, ?, 30, '2018-01-01', '2018-12-31', ?)", ANIO, iterable, curso, categoria, instructor);
    }

    private void persona(String clave, String sexo, String vinculo) {
        String id = "res-it-" + s + "-" + clave;
        jdbc.update("INSERT INTO tbl_perfil (META_ELIMINADO, PERF_ID, PERF_NOMBRE, PERF_CORREO, PERF_TIPOID, PERF_SEXO) VALUES (0, ?, ?, ?, 'CC', ?)",
                id, "Persona " + clave, id + "@it.unicauca.edu.co", sexo);
        jdbc.update("INSERT INTO tbl_alumno (META_ELIMINADO, PERF_ID, ALM_TIPO) VALUES (0, ?, ?)", id, vinculo);
    }

    private void inscripcion(String persona, String curso, int iterable) {
        jdbc.update("INSERT INTO tbl_inscripcion (META_ELIMINADO, INSCR_FECHAINSCRIPCION, INSCR_FECHADESVINCULACION, INSCR_ESTADO, GRP_ANIO, GRP_ITERABLE, CUR_NOMBRE, CAT_TITULO, PERF_ID) "
                + "VALUES (0, ?, ?, 'INSCRITO', ?, ?, ?, ?, ?)", Timestamp.valueOf("2018-04-01 08:00:00"), Timestamp.valueOf("2018-06-15 08:00:00"), ANIO, iterable, curso, categoria,
                "res-it-" + s + "-" + persona);
    }

    private long clase(String curso, int iterable, String fecha, String instructor) {
        KeyHolder llave = new GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO tbl_clase (META_ELIMINADO, CLS_FECHA, CLS_DURACION_HORAS, CLS_DURACION_MINUTOS, GRP_ANIO, GRP_ITERABLE, CUR_NOMBRE, CAT_TITULO, "
                            + "CLS_ASISTENCIA_CONFIRMADA_EN, PERF_ID) VALUES (0, ?, 1, 30, ?, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
            ps.setDate(1, java.sql.Date.valueOf(fecha));
            ps.setInt(2, ANIO);
            ps.setInt(3, iterable);
            ps.setString(4, curso);
            ps.setString(5, categoria);
            ps.setTimestamp(6, Timestamp.valueOf(fecha + " 20:00:00"));
            ps.setString(7, instructor);
            return ps;
        }, llave);
        return llave.getKey().longValue();
    }

    private void asistencia(String persona, long clase, String estado) {
        jdbc.update("INSERT INTO tbl_asistencia (META_ELIMINADO, PERF_ID, CLS_CODIGO, ASI_ESTADO) VALUES (0, ?, ?, ?)",
                "res-it-" + s + "-" + persona, clase, estado);
    }

    private static String jwt(String rol) {
        SecretKey clave = new SecretKeySpec(Base64.getDecoder().decode(SECRETO), "HmacSHA256");
        NimbusJwtEncoder codificador = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(new OctetSequenceKey.Builder(clave).build())));
        JwtClaimsSet claims = JwtClaimsSet.builder().subject("resumen-it@it.unicauca.edu.co").issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600)).claim("rol", rol).claim("perf_id", "resumen-it").build();
        return codificador.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
