package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
 * GET /api/v2/reportes/mensual (test de integracion, BD MySQL real, por HTTP con JWT).
 *
 * Los datos se siembran directo con SQL en marzo de 2020 y bajo una modalidad unica por corrida, asi las cifras esperadas son
 * exactas aunque la BD tenga datos de otras pruebas. Resultados conocidos de antemano (mes = 2020-03, curso A mixto de Futbol,
 * curso B para estudiantes de Natacion):
 *
 *   Inscritos del mes: A = 2 hombres (E1, AD1) y 2 mujeres (E2, D1); B = 1 hombre (E1)  -> 5 inscripciones, 4 personas.
 *       (C1 en lista de espera, X inscrito en abril y W desvinculado en febrero NO cuentan; AD1 se desvinculo el 10 de marzo: si cuenta.)
 *   Atenciones del mes: A = 6 H + 3 M; B = 1 H  -> 10 atenciones, 6 personas distintas.
 *       (ausentes, clases de febrero y abril, asistencia o clase eliminada, grupo eliminado, categorias ignoradas NO cuentan.)
 *   Calidad: 1 clase sin confirmar (la del 16; la del 23 tiene novedad), 2 atenciones sin inscripcion (C1 en espera y Z sin fila).
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@AutoConfigureMockMvc
@SpringBootTest(properties = {"app.jwt.secret=dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA="})
class ReporteMensualIT {

    private static final String SECRETO = "dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA=";
    private static final int ANIO = 2020;

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;

    private String s;                 // sufijo unico de la corrida
    private String categoria;         // titulo guardado (minuscula, con espacio al final)
    private String modalidad;         // ya normalizada
    private String cursoA;
    private String cursoB;
    private String facultad1;
    private String facultad2;
    private String categoria2;        // categoria propia de cursoC, para A1/A2/A4 (no afecta las pruebas de arriba)
    private String cursoC;            // mismo deporte que cursoA (Futbol), categoria distinta
    private String programa1;
    private String programa3;
    private String modalidadV;        // categoria propia de cursoV/cursoW (inscritos por vinculo)
    private String cursoV;            // las cuatro vinculaciones
    private String cursoW;            // solo estudiantes; mismo deporte que cursoV
    private String programaV;

    @BeforeAll
    void sembrar() {
        s = UUID.randomUUID().toString().replace("-", "").substring(0, 8);
        categoria = "itmod" + s + " ";
        modalidad = "Itmod" + s;
        cursoA = "RepIT-A-" + s;
        cursoB = "RepIT-B-" + s;
        facultad1 = "RepIT-Fac1-" + s;
        facultad2 = "RepIT-Fac2-" + s;
        String categoriaEliminada = "itelim" + s;

        jdbc.update("INSERT INTO tbl_categoria_curso (META_ELIMINADO, CAT_TITULO, CAT_DESCRIPCION) VALUES (0, ?, 'IT')", categoria);
        jdbc.update("INSERT INTO tbl_categoria_curso (META_ELIMINADO, CAT_TITULO, CAT_DESCRIPCION) VALUES (1, ?, 'IT')", categoriaEliminada);
        jdbc.update("INSERT IGNORE INTO tbl_categoria_curso (META_ELIMINADO, CAT_TITULO, CAT_DESCRIPCION) VALUES (0, 'Representativa institucional', 'IT')");
        curso(cursoA, "Futbol", categoria, "MIXTO");
        curso(cursoB, "Natacion", categoria, "ESTUDIANTE");
        String cursoEliminado = "RepIT-E-" + s;
        String cursoIgnorado = "RepIT-I-" + s;
        curso(cursoEliminado, "Futbol", categoriaEliminada, "MIXTO");
        curso(cursoIgnorado, "Futbol", "Representativa institucional", "MIXTO");

        grupo(categoria, cursoA, 1, 0);
        grupo(categoria, cursoA, 2, 1);   // grupo ELIMINADO
        grupo(categoria, cursoB, 1, 0);
        grupo(categoriaEliminada, cursoEliminado, 1, 0);
        grupo("Representativa institucional", cursoIgnorado, 1, 0);

        jdbc.update("INSERT INTO tbl_facultad (META_ELIMINADO, FAC_NOMBRE) VALUES (0, ?)", facultad1);
        jdbc.update("INSERT INTO tbl_facultad (META_ELIMINADO, FAC_NOMBRE) VALUES (0, ?)", facultad2);
        programa1 = "RepIT-Prog1-" + s;
        jdbc.update("INSERT INTO tbl_programa (META_ELIMINADO, PRG_NOMBRE, FAC_NOMBRE) VALUES (0, ?, ?)", programa1, facultad1);
        jdbc.update("INSERT INTO tbl_programa (META_ELIMINADO, PRG_NOMBRE, FAC_NOMBRE) VALUES (0, ?, ?)", "RepIT-Prog2-" + s, facultad2);

        persona("e1", "M", "Estudiante", programa1);
        persona("e2", "F", "Estudiante", programa1);
        persona("d1", "F", "Docente", "RepIT-Prog2-" + s);
        // E1 tambien pertenece a un segundo programa (ningun otro lo tiene): para probar que no se cuenta dos veces (A2).
        programa3 = "RepIT-Prog3-" + s;
        jdbc.update("INSERT INTO tbl_programa (META_ELIMINADO, PRG_NOMBRE) VALUES (0, ?)", programa3);
        jdbc.update("INSERT INTO tbl_intermedia_alumno_programa (META_ELIMINADO, PERF_ID, PRG_NOMBRE) VALUES (0, ?, ?)",
                "rep-it-" + s + "-e1", programa3);
        persona("ad1", "M", "Administrativo", null);
        persona("c1", "M", "Contratista", null);
        persona("z", "M", "Estudiante", null);
        persona("x", "F", "Estudiante", null);
        persona("w", "M", "Estudiante", null);

        // cursoC: mismo deporte que cursoA (Futbol) pero otra categoria -- no afecta ninguna prueba de arriba, que filtran
        // por "modalidad" (= categoria). Solo aparece en pruebas que no filtran por modalidad (A1/A2/A4).
        categoria2 = "itmod2" + s + " ";
        cursoC = "RepIT-C-" + s;
        jdbc.update("INSERT INTO tbl_categoria_curso (META_ELIMINADO, CAT_TITULO, CAT_DESCRIPCION) VALUES (0, ?, 'IT')", categoria2);
        curso(cursoC, "Futbol", categoria2, "MIXTO");
        grupo(categoria2, cursoC, 1, 0);
        inscripcion("e2", categoria2, cursoC, 1, "INSCRITO", "2020-02-01 08:00:00", null);
        asistencia("e2", clase(categoria2, cursoC, 1, "2020-03-04", 0, true), "PRESENTE", 0);

        // Inscripciones
        inscripcion("e1", categoria, cursoA, 1, "INSCRITO", "2020-02-01 08:00:00", null);
        inscripcion("e2", categoria, cursoA, 1, "INSCRITO", "2020-02-01 08:00:00", null);
        inscripcion("d1", categoria, cursoA, 1, "INSCRITO", "2020-02-01 08:00:00", null);
        inscripcion("ad1", categoria, cursoA, 1, "INSCRITO", "2020-01-10 08:00:00", "2020-03-10 10:00:00");
        inscripcion("c1", categoria, cursoA, 1, "EN_ESPERA", "2020-02-05 08:00:00", null);
        inscripcion("x", categoria, cursoA, 1, "INSCRITO", "2020-04-02 08:00:00", null);
        inscripcion("w", categoria, cursoA, 1, "INSCRITO", "2020-01-05 08:00:00", "2020-02-20 08:00:00");
        inscripcion("e1", categoria, cursoB, 1, "INSCRITO", "2020-02-15 08:00:00", null);

        // Clases y asistencia del curso A, grupo 1
        long feb29 = clase(categoria, cursoA, 1, "2020-02-29", 0, true);
        asistencia("d1", feb29, "PRESENTE", 0);
        long c0302 = clase(categoria, cursoA, 1, "2020-03-02", 0, true);
        asistencia("e1", c0302, "PRESENTE", 0);
        asistencia("e2", c0302, "PRESENTE", 0);
        asistencia("d1", c0302, "AUSENTE", 0);
        asistencia("ad1", c0302, "PRESENTE", 0);
        asistencia("c1", c0302, "PRESENTE", 0);
        long c0309 = clase(categoria, cursoA, 1, "2020-03-09", 0, true);
        asistencia("e1", c0309, "PRESENTE", 0);
        asistencia("e2", c0309, "AUSENTE", 0);
        asistencia("d1", c0309, "PRESENTE", 0);
        asistencia("z", c0309, "PRESENTE", 0);
        long c0310 = clase(categoria, cursoA, 1, "2020-03-10", 1, true);   // clase ELIMINADA
        asistencia("e1", c0310, "PRESENTE", 0);
        long c0316 = clase(categoria, cursoA, 1, "2020-03-16", 0, false);  // sin confirmar
        asistencia("e1", c0316, "PRESENTE", 0);
        asistencia("e2", c0316, "PRESENTE", 1);                            // asistencia ELIMINADA
        long c0323 = clase(categoria, cursoA, 1, "2020-03-23", 0, false);  // sin confirmar, pero con novedad (no se dicto)
        jdbc.update("INSERT INTO tbl_novedad_clase (CAT_TITULO, CUR_NOMBRE, GRP_ANIO, GRP_ITERABLE, NOV_FECHA, NOV_MOTIVO, NOV_USUARIO_CREADOR, NOV_FECHA_CREACION, META_ELIMINADO) "
                + "VALUES (?, ?, 2020, 1, '2020-03-23', 'CLIMA', 'it', NOW(), 0)", categoria, cursoA);
        long c0331 = clase(categoria, cursoA, 1, "2020-03-31", 0, true);
        asistencia("d1", c0331, "PRESENTE", 0);
        long c0401 = clase(categoria, cursoA, 1, "2020-04-01", 0, true);
        asistencia("d1", c0401, "PRESENTE", 0);
        // Grupo eliminado, categoria eliminada y categoria ignorada: no cuentan
        asistencia("e1", clase(categoria, cursoA, 2, "2020-03-05", 0, true), "PRESENTE", 0);
        asistencia("e1", clase(categoriaEliminada, cursoEliminado, 1, "2020-03-05", 0, true), "PRESENTE", 0);
        asistencia("e1", clase("Representativa institucional", cursoIgnorado, 1, "2020-03-05", 0, true), "PRESENTE", 0);
        // Curso B
        asistencia("e1", clase(categoria, cursoB, 1, "2020-03-03", 0, true), "PRESENTE", 0);
        sembrarVinculos();
    }

    /** Curso con las cuatro vinculaciones y otro del mismo deporte con solo estudiantes (una persona esta en ambos). */
    private void sembrarVinculos() {
        String categoriaV = "itvin" + s + " ";
        modalidadV = "Itvin" + s;
        cursoV = "RepIT-V-" + s;
        cursoW = "RepIT-W-" + s;
        programaV = "RepIT-ProgV-" + s;
        jdbc.update("INSERT INTO tbl_categoria_curso (META_ELIMINADO, CAT_TITULO, CAT_DESCRIPCION) VALUES (0, ?, 'IT')", categoriaV);
        jdbc.update("INSERT INTO tbl_programa (META_ELIMINADO, PRG_NOMBRE, FAC_NOMBRE) VALUES (0, ?, ?)", programaV, facultad1);
        curso(cursoV, "Voleibol", categoriaV, "MIXTO");
        curso(cursoW, "Voleibol", categoriaV, "MIXTO");
        grupo(categoriaV, cursoV, 1, 0);
        grupo(categoriaV, cursoW, 1, 0);
        persona("v1", "F", "Estudiante", programaV);
        persona("v2", "M", "Docente", null);
        persona("v3", "M", "Administrativo", null);
        persona("v4", "F", "Contratista", null);
        persona("v5", "M", "Estudiante", programaV);
        for (String p : new String[] {"v1", "v2", "v3", "v4"}) {
            inscripcion(p, categoriaV, cursoV, 1, "INSCRITO", "2020-02-01 08:00:00", null);
        }
        inscripcion("v1", categoriaV, cursoW, 1, "INSCRITO", "2020-02-01 08:00:00", null);
        inscripcion("v5", categoriaV, cursoW, 1, "INSCRITO", "2020-02-01 08:00:00", null);
    }

    // ── Cifras exactas ────────────────────────────────────────────────────────

    @Test
    void mensual_cifrasExactas_porCurso_totales_vinculo_calidad() throws Exception {
        consultar("").andExpect(status().isOk())
                .andExpect(jsonPath("$.anio").value(2020)).andExpect(jsonPath("$.mes").value(3))
                .andExpect(jsonPath("$.filas.length()").value(2))
                .andExpect(jsonPath("$.filas[0].modalidad").value(modalidad))
                .andExpect(jsonPath("$.filas[0].curso").value(cursoA))
                .andExpect(jsonPath("$.filas[0].disciplina").value("Futbol"))
                .andExpect(jsonPath("$.filas[0].publico").value("MIXTO"))
                .andExpect(jsonPath("$.filas[0].inscritosHombres").value(2))
                .andExpect(jsonPath("$.filas[0].inscritosMujeres").value(2))
                .andExpect(jsonPath("$.filas[0].inscritosTotal").value(4))
                .andExpect(jsonPath("$.filas[0].atencionesHombres").value(6))
                .andExpect(jsonPath("$.filas[0].atencionesMujeres").value(3))
                .andExpect(jsonPath("$.filas[0].atencionesTotal").value(9))
                .andExpect(jsonPath("$.filas[1].curso").value(cursoB))
                .andExpect(jsonPath("$.filas[1].publico").value("ESTUDIANTE"))
                .andExpect(jsonPath("$.filas[1].inscritosHombres").value(1))
                .andExpect(jsonPath("$.filas[1].inscritosMujeres").value(0))
                .andExpect(jsonPath("$.filas[1].atencionesHombres").value(1))
                .andExpect(jsonPath("$.filas[1].atencionesMujeres").value(0))
                // Conciliacion: totales = suma de filas
                .andExpect(jsonPath("$.totales.inscritosTotal").value(5))
                .andExpect(jsonPath("$.totales.inscritosHombres").value(3))
                .andExpect(jsonPath("$.totales.inscritosMujeres").value(2))
                .andExpect(jsonPath("$.totales.atencionesTotal").value(10))
                .andExpect(jsonPath("$.totales.atencionesHombres").value(7))
                .andExpect(jsonPath("$.totales.atencionesMujeres").value(3))
                // Personas distintas: consulta separada (E1 cuenta una vez aunque este en dos cursos y asista 4 veces)
                .andExpect(jsonPath("$.totales.personasDistintasInscritas").value(4))
                .andExpect(jsonPath("$.totales.personasDistintasAtendidas").value(6))
                // Por vinculo
                .andExpect(jsonPath("$.porVinculo[0].vinculo").value("Estudiante"))
                .andExpect(jsonPath("$.porVinculo[0].inscritos").value(3))
                .andExpect(jsonPath("$.porVinculo[0].atenciones").value(6))
                .andExpect(jsonPath("$.porVinculo[1].vinculo").value("Docente"))
                .andExpect(jsonPath("$.porVinculo[1].inscritos").value(1))
                .andExpect(jsonPath("$.porVinculo[1].atenciones").value(2))
                .andExpect(jsonPath("$.porVinculo[2].vinculo").value("Administrativo"))
                .andExpect(jsonPath("$.porVinculo[2].inscritos").value(1))
                .andExpect(jsonPath("$.porVinculo[2].atenciones").value(1))
                .andExpect(jsonPath("$.porVinculo[3].vinculo").value("Contratista"))
                .andExpect(jsonPath("$.porVinculo[3].inscritos").value(0))
                .andExpect(jsonPath("$.porVinculo[3].atenciones").value(1))
                // Calidad
                .andExpect(jsonPath("$.calidad.clasesSinConfirmar").value(1))
                .andExpect(jsonPath("$.calidad.atencionesSinInscripcion").value(2));
    }

    @Test
    void mensual_lasModalidadesSeNormalizan_yElFiltroNoDistingueMayusculasNiEspacios() throws Exception {
        for (String escrito : new String[] {modalidad, modalidad.toUpperCase(), "  " + modalidad.toLowerCase() + " "}) {
            conParametro("modalidad", escrito)
                    .andExpect(status().isOk()).andExpect(jsonPath("$.totales.atencionesTotal").value(10))
                    .andExpect(jsonPath("$.filtros.modalidad").value(modalidad));
        }
    }

    // ── Filtros combinables ───────────────────────────────────────────────────

    @Test
    void filtroGenero_F() throws Exception {
        consultar("&genero=F").andExpect(jsonPath("$.totales.atencionesTotal").value(3))
                .andExpect(jsonPath("$.totales.atencionesHombres").value(0))
                .andExpect(jsonPath("$.totales.inscritosTotal").value(2));
    }

    @Test
    void filtroVinculoFuncionarios_esDocenteMasAdministrativoMasContratista() throws Exception {
        consultar("&vinculo=Funcionarios").andExpect(jsonPath("$.totales.atencionesTotal").value(4))
                .andExpect(jsonPath("$.totales.inscritosTotal").value(2))
                .andExpect(jsonPath("$.porVinculo.length()").value(3));
    }

    @Test
    void agruparFuncionarios_unePorVinculo_ySinCambiarLosTotales() throws Exception {
        consultar("&agruparFuncionarios=true")
                .andExpect(jsonPath("$.porVinculo.length()").value(2))
                .andExpect(jsonPath("$.porVinculo[1].vinculo").value("Funcionarios"))
                .andExpect(jsonPath("$.porVinculo[1].atenciones").value(4))
                .andExpect(jsonPath("$.porVinculo[1].inscritos").value(2))
                .andExpect(jsonPath("$.totales.atencionesTotal").value(10));
    }

    @Test
    void filtroFacultad_dejaFueraAdministrativosYContratistas_yNoDuplicaPersonas() throws Exception {
        consultar("&facultad=" + java.net.URLEncoder.encode(facultad1, java.nio.charset.StandardCharsets.UTF_8))
                .andExpect(jsonPath("$.totales.atencionesTotal").value(5))      // E1 x4 + E2 x1
                .andExpect(jsonPath("$.totales.inscritosTotal").value(3))       // E1 en A y B + E2
                .andExpect(jsonPath("$.porVinculo[2].atenciones").value(0))
                .andExpect(jsonPath("$.porVinculo[3].atenciones").value(0));
        consultar("&facultad=" + java.net.URLEncoder.encode(facultad2, java.nio.charset.StandardCharsets.UTF_8))
                .andExpect(jsonPath("$.totales.atencionesTotal").value(2));     // solo D1
    }

    @Test
    void filtroPublicoYDisciplina_seleccionanElCurso() throws Exception {
        consultar("&publico=ESTUDIANTE").andExpect(jsonPath("$.filas.length()").value(1))
                .andExpect(jsonPath("$.filas[0].curso").value(cursoB)).andExpect(jsonPath("$.totales.atencionesTotal").value(1));
        consultar("&publico=MIXTO").andExpect(jsonPath("$.filas.length()").value(1))
                .andExpect(jsonPath("$.filas[0].curso").value(cursoA));
        consultar("&disciplina=Natacion").andExpect(jsonPath("$.filas.length()").value(1))
                .andExpect(jsonPath("$.filas[0].curso").value(cursoB));
    }

    @Test
    void filtrosCombinados() throws Exception {
        consultar("&publico=MIXTO&genero=M&vinculo=Estudiante,Administrativo")
                .andExpect(jsonPath("$.totales.atencionesTotal").value(5))   // E1 x3 + Z + AD1 (curso A, hombres)
                .andExpect(jsonPath("$.totales.inscritosTotal").value(2));   // E1 y AD1 en A
    }

    // ── Casos borde ───────────────────────────────────────────────────────────

    @Test
    void mesSinDatos_devuelveCeros_noError() throws Exception {
        consulta("&anio=2019&mes=1").andExpect(status().isOk())
                .andExpect(jsonPath("$.filas.length()").value(0))
                .andExpect(jsonPath("$.totales.atencionesTotal").value(0))
                .andExpect(jsonPath("$.totales.inscritosTotal").value(0))
                .andExpect(jsonPath("$.totales.personasDistintasAtendidas").value(0))
                .andExpect(jsonPath("$.calidad.clasesSinConfirmar").value(0))
                .andExpect(jsonPath("$.porVinculo.length()").value(4));
    }

    @Test
    void categoriaIgnoradaYCategoriaEliminada_noAparecenNiConFiltroExplicito() throws Exception {
        conParametro("modalidad", "Representativa institucional")
                .andExpect(jsonPath("$.filas.length()").value(0)).andExpect(jsonPath("$.totales.atencionesTotal").value(0));
        conParametro("modalidad", "itelim" + s).andExpect(jsonPath("$.filas.length()").value(0));
        // Y sin filtro de modalidad (marzo de 2020) esas dos categorias no aparecen entre las filas: lo cubre sinFiltroDeModalidad_concilia.
    }

    @Test
    void sinFiltroDeModalidad_concilia_yTraeNuestrosCursos() throws Exception {
        String json = mockMvc.perform(get("/api/v2/reportes/mensual?anio=2020&mes=3").header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        com.fasterxml.jackson.databind.JsonNode r = new com.fasterxml.jackson.databind.ObjectMapper().readTree(json);
        long inscritos = 0;
        long atenciones = 0;
        boolean estaA = false;
        for (com.fasterxml.jackson.databind.JsonNode f : r.get("filas")) {
            inscritos += f.get("inscritosTotal").asLong();
            atenciones += f.get("atencionesTotal").asLong();
            estaA |= cursoA.equals(f.get("curso").asText());
        }
        assertTrue(estaA);
        assertEquals(inscritos, r.get("totales").get("inscritosTotal").asLong());
        assertEquals(atenciones, r.get("totales").get("atencionesTotal").asLong());
        long porVinculoAtenciones = 0;
        for (com.fasterxml.jackson.databind.JsonNode v : r.get("porVinculo")) {
            porVinculoAtenciones += v.get("atenciones").asLong();
        }
        assertEquals(atenciones, porVinculoAtenciones);
        assertFalse(json.contains("Representativa") || json.contains("itelim"));
    }

    // ── Filtro por curso puntual (A1) ────────────────────────────────────────

    @Test
    void filtroCursoPuntual_categoriaYCurso_traeSoloEseCurso() throws Exception {
        conCursoPuntual(categoria, cursoA)
                .andExpect(status().isOk()).andExpect(jsonPath("$.filas.length()").value(1))
                .andExpect(jsonPath("$.filas[0].curso").value(cursoA))
                .andExpect(jsonPath("$.filtros.categoriaCurso").value(categoria.trim()))
                .andExpect(jsonPath("$.filtros.curso").value(cursoA));
    }

    @Test
    void filtroCursoPuntual_queNoExiste_daResultadoVacio_200() throws Exception {
        conCursoPuntual(categoria, "curso-inexistente-" + s)
                .andExpect(status().isOk()).andExpect(jsonPath("$.filas.length()").value(0));
    }

    @Test
    void filtroCursoPuntual_soloUnoDeCategoriaOCurso_esInvalido() throws Exception {
        conParametro("categoria", categoria).andExpect(status().isUnprocessableEntity());
        conParametro("curso", cursoA).andExpect(status().isUnprocessableEntity());
    }

    // ── Filtro por programa (A2) ──────────────────────────────────────────────

    @Test
    void filtroPrograma_esEquivalenteAlFiltroDeFacultadDeEsasPersonas() throws Exception {
        // E1 y E2 (unicas personas de programa1 en el curso A/B de esta corrida) dan el mismo resultado que facultad1.
        consultar("&programa=" + java.net.URLEncoder.encode(programa1, java.nio.charset.StandardCharsets.UTF_8))
                .andExpect(jsonPath("$.totales.atencionesTotal").value(5)).andExpect(jsonPath("$.totales.inscritosTotal").value(3));
    }

    @Test
    void filtroPrograma_personaConDosProgramas_cuentaUnaVezNoDosVeces() throws Exception {
        // programa3 es solo de E1 (que ademas tiene programa1): si el filtro duplicara por EXISTS mal hecho, estas cifras
        // saldrian al doble. E1 solo (sin AD1/D1): inscrito en A y B = 2; atenciones en A (x3) y B (x1) = 4.
        consultar("&programa=" + java.net.URLEncoder.encode(programa3, java.nio.charset.StandardCharsets.UTF_8))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totales.inscritosTotal").value(2))
                .andExpect(jsonPath("$.totales.atencionesTotal").value(4))
                .andExpect(jsonPath("$.totales.personasDistintasInscritas").value(1))
                .andExpect(jsonPath("$.totales.personasDistintasAtendidas").value(1));
    }

    // ── Detalle por deporte (A4) ─────────────────────────────────────────────

    @Test
    void detallePorDeporte_agrupaPorDeporte_conSubtotalYPersonasDistintasNoAditivo() throws Exception {
        // Sin filtro de modalidad, pero acotado por programa1 (solo E1/E2 de esta corrida): cursoA y cursoC comparten deporte
        // Futbol; cursoB es Natacion. E2 esta inscrita y asiste en cursoA y en cursoC (mismo deporte, dos cursos).
        String json = mockMvc.perform(get("/api/v2/reportes/mensual").param("anio", "2020").param("mes", "3")
                .param("programa", programa1).header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        com.fasterxml.jackson.databind.JsonNode r = new com.fasterxml.jackson.databind.ObjectMapper().readTree(json);

        com.fasterxml.jackson.databind.JsonNode futbol = null;
        com.fasterxml.jackson.databind.JsonNode natacion = null;
        for (com.fasterxml.jackson.databind.JsonNode d : r.get("detallePorDeporte")) {
            if ("Futbol".equals(d.get("deporte").asText())) {
                futbol = d;
            } else if ("Natacion".equals(d.get("deporte").asText())) {
                natacion = d;
            }
        }
        assertTrue(futbol != null && natacion != null, "deben existir los grupos Futbol y Natacion");
        assertEquals(2, futbol.get("cursos").size());
        assertEquals(3, futbol.get("subtotal").get("inscritos").get("total").asLong(), "cursoA (E1+E2=2) + cursoC (E2=1)");
        assertEquals(2, futbol.get("subtotal").get("personasDistintasInscritas").asLong(), "E1 y E2, aunque E2 este en dos cursos");
        assertEquals(5, futbol.get("subtotal").get("atenciones").get("total").asLong(), "cursoA (E1x3+E2x1=4) + cursoC (E2x1=1)");
        assertEquals(2, futbol.get("subtotal").get("personasDistintasAtendidas").asLong());

        assertEquals(1, natacion.get("cursos").size());
        assertEquals(1, natacion.get("subtotal").get("inscritos").get("total").asLong());
        assertEquals(1, natacion.get("subtotal").get("personasDistintasInscritas").asLong());

        com.fasterxml.jackson.databind.JsonNode totalGeneral = r.get("totalGeneral");
        assertEquals(4, totalGeneral.get("inscritos").get("total").asLong(), "3 (Futbol) + 1 (Natacion)");
        assertEquals(6, totalGeneral.get("atenciones").get("total").asLong(), "5 (Futbol) + 1 (Natacion)");
        assertEquals(2, totalGeneral.get("personasDistintasInscritas").asLong(), "E1 y E2: no es la suma de los subtotales (2+1)");
        assertEquals(2, totalGeneral.get("personasDistintasAtendidas").asLong());
    }

    // ── Inscritos por vinculo en detallePorDeporte ───────────────────────────

    private com.fasterxml.jackson.databind.JsonNode leer(ResultActions r) throws Exception {
        return new com.fasterxml.jackson.databind.ObjectMapper()
                .readTree(r.andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8));
    }

    /** Devuelve "Estudiante=2,Docente=1,..." en el orden en que viene, para comparar contenido y orden de una vez. */
    private static String vinculos(com.fasterxml.jackson.databind.JsonNode lista) {
        StringBuilder sb = new StringBuilder();
        for (com.fasterxml.jackson.databind.JsonNode v : lista) {
            sb.append(sb.length() == 0 ? "" : ",").append(v.get("vinculo").asText()).append("=").append(v.get("inscritos").asLong());
        }
        return sb.toString();
    }

    private static long suma(com.fasterxml.jackson.databind.JsonNode lista) {
        long t = 0;
        for (com.fasterxml.jackson.databind.JsonNode v : lista) {
            t += v.get("inscritos").asLong();
        }
        return t;
    }

    private static com.fasterxml.jackson.databind.JsonNode cursoDe(com.fasterxml.jackson.databind.JsonNode r, String curso) {
        for (com.fasterxml.jackson.databind.JsonNode d : r.get("detallePorDeporte")) {
            for (com.fasterxml.jackson.databind.JsonNode c : d.get("cursos")) {
                if (curso.equals(c.get("curso").asText())) {
                    return c;
                }
            }
        }
        throw new AssertionError("no esta el curso " + curso);
    }

    /** En cada fila, subtotal y total general, la suma de inscritosPorVinculo es inscritos.total. */
    private static void verificarQueSumaElTotal(com.fasterxml.jackson.databind.JsonNode r) {
        for (com.fasterxml.jackson.databind.JsonNode d : r.get("detallePorDeporte")) {
            for (com.fasterxml.jackson.databind.JsonNode c : d.get("cursos")) {
                assertEquals(c.get("inscritos").get("total").asLong(), suma(c.get("inscritosPorVinculo")), c.get("curso").asText());
            }
            assertEquals(d.get("subtotal").get("inscritos").get("total").asLong(), suma(d.get("subtotal").get("inscritosPorVinculo")));
        }
        assertEquals(r.get("totalGeneral").get("inscritos").get("total").asLong(), suma(r.get("totalGeneral").get("inscritosPorVinculo")));
    }

    @Test
    void inscritosPorVinculo_cursoConLosCuatroVinculos_yCursoConUnSoloVinculo_conCerosEnLosDemas() throws Exception {
        com.fasterxml.jackson.databind.JsonNode r = leer(consulta("&modalidad=" + modalidadV));
        assertEquals("Estudiante=1,Docente=1,Administrativo=1,Contratista=1", vinculos(cursoDe(r, cursoV).get("inscritosPorVinculo")));
        assertEquals("Estudiante=2,Docente=0,Administrativo=0,Contratista=0", vinculos(cursoDe(r, cursoW).get("inscritosPorVinculo")));
        verificarQueSumaElTotal(r);
    }

    @Test
    void inscritosPorVinculo_subtotalEsLaSumaDeLasFilas_conUnaPersonaEnDosCursosDelMismoDeporte() throws Exception {
        com.fasterxml.jackson.databind.JsonNode r = leer(consulta("&modalidad=" + modalidadV));
        com.fasterxml.jackson.databind.JsonNode voleibol = r.get("detallePorDeporte").get(0);
        assertEquals("Voleibol", voleibol.get("deporte").asText());
        // v1 (Estudiante) esta en los dos cursos y cuenta en cada uno: 1+2 estudiantes.
        assertEquals("Estudiante=3,Docente=1,Administrativo=1,Contratista=1", vinculos(voleibol.get("subtotal").get("inscritosPorVinculo")));
        assertEquals(6, voleibol.get("subtotal").get("inscritos").get("total").asLong());
        assertEquals(5, voleibol.get("subtotal").get("personasDistintasInscritas").asLong(), "pero son 5 personas distintas");
        assertEquals("Estudiante=3,Docente=1,Administrativo=1,Contratista=1", vinculos(r.get("totalGeneral").get("inscritosPorVinculo")));
        verificarQueSumaElTotal(r);
    }

    @Test
    void inscritosPorVinculo_agruparFuncionarios_dejaEstudianteYFuncionarios() throws Exception {
        com.fasterxml.jackson.databind.JsonNode r = leer(consulta("&modalidad=" + modalidadV + "&agruparFuncionarios=true"));
        assertEquals("Estudiante=1,Funcionarios=3", vinculos(cursoDe(r, cursoV).get("inscritosPorVinculo")));
        assertEquals("Estudiante=2,Funcionarios=0", vinculos(cursoDe(r, cursoW).get("inscritosPorVinculo")));
        assertEquals("Estudiante=3,Funcionarios=3", vinculos(r.get("detallePorDeporte").get(0).get("subtotal").get("inscritosPorVinculo")));
        assertEquals("Estudiante=3,Funcionarios=3", vinculos(r.get("totalGeneral").get("inscritosPorVinculo")));
        verificarQueSumaElTotal(r);
    }

    @Test
    void inscritosPorVinculo_conFiltroVinculoYGenero_siguenFuncionandoYSiguenSumandoElTotal() throws Exception {
        // Docente + Administrativo, solo hombres: v2 y v3 en cursoV. Las columnas siguen siendo las cuatro.
        com.fasterxml.jackson.databind.JsonNode r = leer(consulta("&modalidad=" + modalidadV + "&vinculo=Docente&vinculo=Administrativo&genero=M"));
        assertEquals("Estudiante=0,Docente=1,Administrativo=1,Contratista=0", vinculos(cursoDe(r, cursoV).get("inscritosPorVinculo")));
        assertEquals(1, r.get("detallePorDeporte").size());
        assertEquals(1, r.get("detallePorDeporte").get(0).get("cursos").size(), "cursoW no tiene docentes ni administrativos");
        assertEquals(2, r.get("totalGeneral").get("inscritos").get("total").asLong());
        verificarQueSumaElTotal(r);
    }

    @Test
    void inscritosPorVinculo_conFiltroDeProgramaYFacultad_soloLosEstudiantesDeEsePrograma() throws Exception {
        com.fasterxml.jackson.databind.JsonNode r = leer(consulta("&modalidad=" + modalidadV + "&programa=" + programaV));
        assertEquals("Estudiante=1,Docente=0,Administrativo=0,Contratista=0", vinculos(cursoDe(r, cursoV).get("inscritosPorVinculo")));
        assertEquals("Estudiante=2,Docente=0,Administrativo=0,Contratista=0", vinculos(cursoDe(r, cursoW).get("inscritosPorVinculo")));
        verificarQueSumaElTotal(r);
        com.fasterxml.jackson.databind.JsonNode porFacultad = leer(consulta("&modalidad=" + modalidadV + "&facultad="
                + java.net.URLEncoder.encode(facultad1, java.nio.charset.StandardCharsets.UTF_8) + "&genero=F"));
        assertEquals("Estudiante=1,Docente=0,Administrativo=0,Contratista=0", vinculos(cursoDe(porFacultad, cursoV).get("inscritosPorVinculo")));
        assertEquals(2, porFacultad.get("totalGeneral").get("inscritos").get("total").asLong(), "v1 esta inscrita en los dos cursos");
        assertEquals("Estudiante=1,Docente=0,Administrativo=0,Contratista=0", vinculos(cursoDe(porFacultad, cursoW).get("inscritosPorVinculo")));
        verificarQueSumaElTotal(porFacultad);
    }

    @Test
    void detallePorDeporte_sinDato_siempreEnCero_porqueElEsquemaNoAdmiteOtroSexo() throws Exception {
        // tbl_perfil.PERF_SEXO es NOT NULL con CHECK IN ('M','F') (V1__esquema_base.sql): sinDato nunca puede ser > 0 en la
        // practica; el calculo (probado a nivel unitario con datos simulados) queda listo por si el esquema cambia algun dia.
        conCursoPuntual(categoria2, cursoC)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.detallePorDeporte.length()").value(1))
                .andExpect(jsonPath("$.detallePorDeporte[0].deporte").value("Futbol"))
                .andExpect(jsonPath("$.detallePorDeporte[0].cursos[0].inscritos.mujeres").value(1))
                .andExpect(jsonPath("$.detallePorDeporte[0].cursos[0].inscritos.sinDato").value(0))
                .andExpect(jsonPath("$.detallePorDeporte[0].cursos[0].inscritos.total").value(1))
                .andExpect(jsonPath("$.totalGeneral.inscritos.sinDato").value(0))
                .andExpect(jsonPath("$.totalGeneral.atenciones.sinDato").value(0));
    }

    @Test
    void opciones_primerMesConDatos_modalidadesNormalizadas_yFacultades() throws Exception {
        String json = mockMvc.perform(get("/api/v2/reportes/mensual/opciones").header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isOk()).andReturn().getResponse().getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        com.fasterxml.jackson.databind.JsonNode o = new com.fasterxml.jackson.databind.ObjectMapper().readTree(json);
        assertTrue(o.get("primerMes").asText().compareTo("2020-01") <= 0, "primer mes con datos: " + o.get("primerMes"));
        assertTrue(json.contains("\"" + modalidad + "\""));
        assertFalse(json.contains("Representativa") || json.contains("Itelim") || json.contains("itelim"));
        assertTrue(json.contains(facultad1));
        assertTrue(json.contains("F\u00fatbol"));
        assertTrue(json.contains("\"Estudiante\"") && json.contains("\"MIXTO\""));
    }

    // ── Inyeccion SQL: el texto del usuario es un valor, nunca parte de la consulta ────────────────────────

    @Test
    void inyeccionEnLosFiltrosDeTexto_noAlteraElResultado() throws Exception {
        for (String nombre : new String[] {"facultad", "disciplina", "modalidad"}) {
            for (String carga : new String[] {"x' OR '1'='1", "x' OR 1=1 -- ", "x'; DROP TABLE tbl_clase; -- ", "%' OR '%'='"}) {
                conParametro(nombre, carga).andExpect(status().isOk())
                        .andExpect(jsonPath("$.filas.length()").value(0))
                        .andExpect(jsonPath("$.totales.atencionesTotal").value(0))
                        .andExpect(jsonPath("$.totales.inscritosTotal").value(0));
            }
        }
        // Valores con formato cerrado (genero, publico, vinculo) se rechazan antes de llegar a la base.
        for (String nombre : new String[] {"genero", "publico", "vinculo"}) {
            conParametro(nombre, "x' OR '1'='1").andExpect(status().isUnprocessableEntity());
        }
        // Y la base sigue intacta: el reporte normal da las mismas cifras de siempre.
        consultar("").andExpect(status().isOk()).andExpect(jsonPath("$.totales.atencionesTotal").value(10));
    }

    // ── Seguridad por HTTP ────────────────────────────────────────────────────

    @Test
    void soloElCoordinador() throws Exception {
        for (String rol : new String[] {"Alumno", "Instructor", "Administrador"}) {
            mockMvc.perform(get("/api/v2/reportes/mensual?anio=2020&mes=3").header("Authorization", "Bearer " + jwt(rol)))
                    .andExpect(status().isForbidden());
        }
        mockMvc.perform(get("/api/v2/reportes/mensual?anio=2020&mes=3")).andExpect(status().isUnauthorized());
    }

    @Test
    void parametrosInvalidos_422() throws Exception {
        mockMvc.perform(get("/api/v2/reportes/mensual?anio=2020&mes=13").header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isUnprocessableEntity());
        mockMvc.perform(get("/api/v2/reportes/mensual?anio=2020&mes=3&genero=X").header("Authorization", "Bearer " + jwt("Coordinador")))
                .andExpect(status().isUnprocessableEntity());
    }

    // ── Ayudas ────────────────────────────────────────────────────────────────

    /** Marzo de 2020 con la modalidad unica de esta corrida mas los filtros extra (cadena de consulta). */
    private ResultActions consultar(String extra) throws Exception {
        return consulta("&modalidad=" + modalidad + extra);
    }

    /** Marzo de 2020 con UN parametro enviado tal cual (con espacios), via .param(): evita el doble codificado de la URL. */
    private ResultActions conParametro(String nombre, String valor) throws Exception {
        return mockMvc.perform(get("/api/v2/reportes/mensual").param("anio", "2020").param("mes", "3").param(nombre, valor)
                .header("Authorization", "Bearer " + jwt("Coordinador")));
    }

    private ResultActions consulta(String extra) throws Exception {
        String base = extra.contains("anio=") ? "/api/v2/reportes/mensual?" + extra.substring(1) : "/api/v2/reportes/mensual?anio=2020&mes=3" + extra;
        return mockMvc.perform(get(base).header("Authorization", "Bearer " + jwt("Coordinador")));
    }

    /**
     * Marzo de 2020 filtrado por un curso puntual (categoria+curso), via .param(): a diferencia de un URI crudo (get(String)),
     * .param() envia el valor tal cual (con espacios incluidos) sin depender de como MockMvc decodifique la URL.
     */
    private ResultActions conCursoPuntual(String categoriaCurso, String curso) throws Exception {
        return mockMvc.perform(get("/api/v2/reportes/mensual").param("anio", "2020").param("mes", "3")
                .param("categoria", categoriaCurso).param("curso", curso).header("Authorization", "Bearer " + jwt("Coordinador")));
    }

    private void curso(String nombre, String deporte, String cat, String publico) {
        jdbc.update("INSERT INTO tbl_curso (META_ELIMINADO, CUR_NOMBRE, DEPT_NOMBRE, CAT_TITULO, CUR_DESCRIPCION, CUR_PUBLICO) VALUES (0, ?, ?, ?, 'IT', ?)",
                nombre, deporte, cat, publico);
    }

    private void grupo(String cat, String curso, int iterable, int eliminado) {
        jdbc.update("INSERT INTO tbl_grupo (META_ELIMINADO, GRP_ANIO, GRP_ITERABLE, CUR_NOMBRE, CAT_TITULO, GRP_CUPOS, GRP_FECHACREACION) "
                + "VALUES (?, ?, ?, ?, ?, 30, '2020-01-01')", eliminado, ANIO, iterable, curso, cat);
    }

    private void persona(String clave, String sexo, String vinculo, String programa) {
        String id = "rep-it-" + s + "-" + clave;
        jdbc.update("INSERT INTO tbl_perfil (META_ELIMINADO, PERF_ID, PERF_NOMBRE, PERF_CORREO, PERF_TIPOID, PERF_SEXO) VALUES (0, ?, ?, ?, 'CC', ?)",
                id, "Persona " + clave, id + "@it.unicauca.edu.co", sexo);
        jdbc.update("INSERT INTO tbl_alumno (META_ELIMINADO, PERF_ID, ALM_TIPO) VALUES (0, ?, ?)", id, vinculo);
        if (programa != null) {
            jdbc.update("INSERT INTO tbl_intermedia_alumno_programa (META_ELIMINADO, PERF_ID, PRG_NOMBRE) VALUES (0, ?, ?)", id, programa);
        }
    }

    private void inscripcion(String persona, String cat, String curso, int iterable, String estado, String fecha, String desvinculacion) {
        jdbc.update("INSERT INTO tbl_inscripcion (META_ELIMINADO, INSCR_FECHAINSCRIPCION, INSCR_FECHADESVINCULACION, INSCR_ESTADO, GRP_ANIO, GRP_ITERABLE, CUR_NOMBRE, CAT_TITULO, PERF_ID) "
                + "VALUES (0, ?, ?, ?, ?, ?, ?, ?, ?)", Timestamp.valueOf(fecha), desvinculacion == null ? null : Timestamp.valueOf(desvinculacion),
                estado, ANIO, iterable, curso, cat, "rep-it-" + s + "-" + persona);
    }

    private long clase(String cat, String curso, int iterable, String fecha, int eliminado, boolean confirmada) {
        KeyHolder llave = new GeneratedKeyHolder();
        jdbc.update(con -> {
            java.sql.PreparedStatement ps = con.prepareStatement(
                    "INSERT INTO tbl_clase (META_ELIMINADO, CLS_FECHA, CLS_DURACION_HORAS, CLS_DURACION_MINUTOS, GRP_ANIO, GRP_ITERABLE, CUR_NOMBRE, CAT_TITULO, CLS_ASISTENCIA_CONFIRMADA_EN) "
                            + "VALUES (?, ?, 1, 30, ?, ?, ?, ?, ?)", Statement.RETURN_GENERATED_KEYS);
            ps.setInt(1, eliminado);
            ps.setDate(2, java.sql.Date.valueOf(fecha));
            ps.setInt(3, ANIO);
            ps.setInt(4, iterable);
            ps.setString(5, curso);
            ps.setString(6, cat);
            ps.setTimestamp(7, confirmada ? Timestamp.valueOf(fecha + " 20:00:00") : null);
            return ps;
        }, llave);
        return llave.getKey().longValue();
    }

    private void asistencia(String persona, long clase, String estado, int eliminado) {
        jdbc.update("INSERT INTO tbl_asistencia (META_ELIMINADO, PERF_ID, CLS_CODIGO, ASI_ESTADO) VALUES (?, ?, ?, ?)",
                eliminado, "rep-it-" + s + "-" + persona, clase, estado);
    }

    private static String jwt(String rol) {
        SecretKey clave = new SecretKeySpec(Base64.getDecoder().decode(SECRETO), "HmacSHA256");
        NimbusJwtEncoder codificador = new NimbusJwtEncoder(new ImmutableJWKSet<>(new JWKSet(new OctetSequenceKey.Builder(clave).build())));
        JwtClaimsSet claims = JwtClaimsSet.builder().subject("reporte-it@it.unicauca.edu.co").issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(600)).claim("rol", rol).claim("perf_id", "reporte-it").build();
        return codificador.encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims)).getTokenValue();
    }
}
