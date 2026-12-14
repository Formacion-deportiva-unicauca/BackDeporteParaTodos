package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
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
import com.nimbusds.jose.jwk.source.JWKSource;
import com.nimbusds.jose.proc.SecurityContext;

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.ICategoriaCursoServicio;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.ICursoServicio;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IImagenServicio;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IInstructorServicio;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.NoExisteExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.YaExisteElementoExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Categoria;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Curso;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.EstadoCurso;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.EstadoInscripciones;
import co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresPrimarios.adaptadorRest.DTOs.ImagenDto;
import co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresPrimarios.adaptadorRest.DTOs.PerfilDto;

/**
 * Lineas deportivas por instructor (V5), BD MySQL real y HTTP con MockMvc.
 * Solo datos ficticios.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "app.jwt.secret=dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA="
})
class LineasInstructorIT {

    private static final String CATEGORIA = "Deportes";
    private static final String CURSO = "LineasIT";
    private static final String DEPORTE_SEED = "Natación";

    @Autowired
    private IInstructorServicio instructorServicio;

    @Autowired
    private ICategoriaCursoServicio categoriaCursoServicio;

    @Autowired
    private ICursoServicio cursoServicio;

    @Autowired
    private IImagenServicio imagenServicio;

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    private Integer imagenId;

    @BeforeAll
    void crearFixtures() {
        ImagenDto imagenDto = new ImagenDto();
        imagenDto.setNombre("imagen-lineas-it.png");
        imagenDto.setTipoArchivo("image/png");
        imagenDto.setDatosBase64(Base64.getEncoder().encodeToString(new byte[] {3, 3, 3}));
        imagenId = imagenServicio.insertarImagen(imagenDto).getId();

        try {
            categoriaCursoServicio.obtenerCategoriaCursoPorId(CATEGORIA);
        } catch (NoExisteExcepcion e) {
            Categoria categoria = new Categoria();
            categoria.setTitulo(CATEGORIA);
            categoria.setDescripcion("Categoria de prueba para LineasIT");
            categoria.setImagen(imagenId);
            categoria.setEliminado(0);
            categoriaCursoServicio.insertarCategoria(categoria);
        }

        try {
            Curso curso = new Curso();
            curso.setNombre(CURSO);
            curso.setCategoriaCurso(CATEGORIA);
            curso.setDescripcion("Curso de prueba para LineasIT");
            curso.setImagenId(imagenId);
            curso.setDeporte(DEPORTE_SEED);
            curso.setEstadoCurso(EstadoCurso.ACTIVO);
            curso.setEstadoInscripciones(EstadoInscripciones.ABIERTO);
            cursoServicio.insertarCurso(curso);
        } catch (YaExisteElementoExcepcion e) {
            // Ya existe de una corrida anterior contra BD persistente; se reutiliza.
        }
    }

    private String buildJwt(String rol, String perfId) {
        byte[] keyBytes = Base64.getDecoder().decode("dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA=");
        SecretKey key = new SecretKeySpec(keyBytes, "HmacSHA256");
        JWKSource<SecurityContext> source = new ImmutableJWKSet<>(new JWKSet(new OctetSequenceKey.Builder(key).build()));
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject(perfId + "@it.unicauca.edu.co")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(3600))
                .claim("rol", rol)
                .claim("perf_id", perfId)
                .build();
        return new NimbusJwtEncoder(source)
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private String coordinador() {
        return "Bearer " + buildJwt("Coordinador", "coord-it");
    }

    private String sufijo() {
        return UUID.randomUUID().toString().substring(0, 8);
    }

    private String cuerpoRegistro(String id, String lineasJson) {
        return "{\"id\":\"" + id + "\",\"nombre\":\"Instructor Ficticio\",\"correo\":\"" + id
                + "@example.com\",\"tipoId\":\"CC\",\"sexo\":\"F\",\"tipoAlumno\":\"Docente\""
                + (lineasJson == null ? "" : ",\"lineas\":" + lineasJson) + "}";
    }

    private String registrar(String lineasJson) throws Exception {
        String id = "lineas-it-" + sufijo();
        mockMvc.perform(post("/api/v2/RegistroPerfilInstructor").contentType("application/json")
                .content(cuerpoRegistro(id, lineasJson)).header("Authorization", coordinador()))
                .andExpect(status().is2xxSuccessful());
        return id;
    }

    private ResultActions editar(String id, String nombre, String lineasJson) throws Exception {
        String body = "{\"nombre\":\"" + nombre + "\",\"correo\":\"" + id + "@example.com\""
                + (lineasJson == null ? "" : ",\"lineas\":" + lineasJson) + "}";
        return mockMvc.perform(put("/api/v2/instructor/" + id).contentType("application/json")
                .content(body).header("Authorization", coordinador()));
    }

    private List<String> lineasEnBd(String id) {
        return jdbc.queryForList(
                "SELECT DEPT_NOMBRE FROM tbl_instructor_deporte WHERE PERF_ID = ? ORDER BY DEPT_NOMBRE", String.class, id);
    }

    @Test
    void v5_dejaElCatalogoConTildes_tenisDeMesaYSinPingPong() {
        // La comparacion en Java si distingue tildes (la de la BD no).
        List<String> catalogo = jdbc.queryForList("SELECT DEPT_NOMBRE FROM tbl_deporte WHERE META_ELIMINADO = 0",
                String.class);
        for (String linea : List.of("Actividad Física Musicalizada", "Ajedrez", "Atletismo", "Baloncesto", "Fútbol",
                "Futsal", "Judo", "Natación", "Pesas", "Ritmos Latinos", "Taekwondo", "Tenis", "Tenis de mesa",
                "Voleibol")) {
            assertTrue(catalogo.contains(linea), "falta la linea " + linea);
        }
        assertFalse(catalogo.contains("Ping pong"));
    }

    @Test
    void crearLinea_quedaGuardadaYActiva() throws Exception {
        String linea = "Linea LineasIT " + sufijo();
        mockMvc.perform(post("/api/v2/deportes").contentType("application/json")
                .content("{\"nombre\":\"" + linea + "\"}").header("Authorization", coordinador()))
                .andExpect(status().is2xxSuccessful());

        assertEquals(0, jdbc.queryForObject("SELECT META_ELIMINADO FROM tbl_deporte WHERE DEPT_NOMBRE = ?",
                Integer.class, linea));
        jdbc.update("DELETE FROM tbl_deporte WHERE DEPT_NOMBRE = ?", linea);
    }

    @Test
    void registrar_guardaLasLineasComoEstanEnElCatalogo_sinRepetidas() throws Exception {
        String id = registrar("[\"natacion\",\"Judo\",\"Natación\"]");

        assertEquals(List.of("Judo", "Natación"), lineasEnBd(id));
        mockMvc.perform(get("/api/v2/instructores").header("Authorization", coordinador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id=='" + id + "')].lineas[*]", contains("Judo", "Natación")));
    }

    @Test
    void registrar_sinLineas_seAceptaYQuedaSinLinea() throws Exception {
        String id = registrar(null);

        mockMvc.perform(get("/api/v2/instructor").param("idInstructor", id).header("Authorization", coordinador()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lineas", empty()));
    }

    @Test
    void registrar_conLineaInexistente_da422YNoCreaElInstructor() throws Exception {
        String id = "lineas-it-" + sufijo();
        mockMvc.perform(post("/api/v2/RegistroPerfilInstructor").contentType("application/json")
                .content(cuerpoRegistro(id, "[\"Judo\",\"No existe\"]")).header("Authorization", coordinador()))
                .andExpect(status().isUnprocessableEntity());

        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM tbl_instructor WHERE PERF_ID = ?", Integer.class, id));
    }

    @Test
    void editar_sinElCampoConserva_conListaReemplaza_conListaVaciaBorra() throws Exception {
        String id = registrar("[\"Judo\"]");

        editar(id, "Otro Nombre", null).andExpect(status().isOk()).andExpect(jsonPath("$.lineas", contains("Judo")));
        assertEquals(List.of("Judo"), lineasEnBd(id));

        editar(id, "Otro Nombre", "[\"Ajedrez\",\"Pesas\"]").andExpect(status().isOk())
                .andExpect(jsonPath("$.lineas", contains("Ajedrez", "Pesas")));
        assertEquals(List.of("Ajedrez", "Pesas"), lineasEnBd(id));

        editar(id, "Otro Nombre", "[]").andExpect(status().isOk()).andExpect(jsonPath("$.lineas", empty()));
        assertEquals(List.of(), lineasEnBd(id));
    }

    @Test
    void editar_conLineaInexistente_da422YNoCambiaNada() throws Exception {
        String id = registrar("[\"Judo\"]");

        editar(id, "Nombre Que No Debe Quedar", "[\"No existe\"]").andExpect(status().isUnprocessableEntity());

        assertEquals(List.of("Judo"), lineasEnBd(id));
        assertEquals("Instructor Ficticio",
                jdbc.queryForObject("SELECT PERF_NOMBRE FROM tbl_perfil WHERE PERF_ID = ?", String.class, id));
    }

    // Regla blanda: la linea no restringe la asignacion en el backend.
    @Test
    void postGrupo_conInstructorDeOtraLinea_seAcepta() throws Exception {
        String id = registrar("[\"Judo\"]");
        String body = "{\"categoria\":\"" + CATEGORIA + "\",\"curso\":\"" + CURSO
                + "\",\"imagenGrupo\":" + imagenId + ",\"cupos\":5,\"idInstructor\":\"" + id + "\","
                + "\"fechaCreacion\":\"" + LocalDate.now() + "\","
                + "\"fechaIncripcionCierre\":\"" + LocalDate.now().plusYears(1) + "\"}";

        mockMvc.perform(post("/api/v2/grupo").contentType("application/json").content(body)
                .header("Authorization", coordinador()))
                .andExpect(status().is2xxSuccessful());
    }
}
