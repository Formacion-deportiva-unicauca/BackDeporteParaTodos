package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Base64;
import java.util.UUID;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.hamcrest.Matchers;
import org.junit.jupiter.api.AfterAll;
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
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IGrupoServicio;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IImagenServicio;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IInscripcionServicio;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IInscripcionGateway;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IPerfilGateway;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.NoExisteExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.YaExisteElementoExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Categoria;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Curso;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.EstadoCurso;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.EstadoInscripciones;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Grupo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Inscripcion;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Perfil;
import co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresPrimarios.adaptadorRest.DTOs.ImagenDto;

/**
 * Test de integracion (BD MySQL real): el catalogo del Alumno (GET /cursosbycategoria) lista TODOS los cursos que le
 * corresponden, tengan o no grupos y esten o no abiertos, cada uno con su estadoInscripciones (ABIERTO / CERRADO /
 * SIN_GRUPOS); y el backend sigue rechazando la inscripcion a un grupo cerrado (por fecha o a mano) sin crear fila.
 * Un grupo lleno NO es un grupo cerrado: conserva la lista de espera.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@AutoConfigureMockMvc
@SpringBootTest(properties = {
        "app.jwt.secret=dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA="
})
class CatalogoAlumnoCursosIT {

    private static final String CATEGORIA = "Deportes";
    private static final String PREFIJO_CURSO = "CatalogoAlumnoCursosIT-%";
    private static final String CURSO_SIN_GRUPOS = "CatalogoAlumnoCursosIT-SinGrupos";
    private static final String CURSO_TODOS_CERRADOS = "CatalogoAlumnoCursosIT-TodosCerrados";
    private static final String CURSO_MIXTO = "CatalogoAlumnoCursosIT-Mixto";
    private static final String CURSO_LLENO = "CatalogoAlumnoCursosIT-Lleno";
    private static final String DEPORTE_SEED = "Natacion";
    private static final String INSTRUCTOR_SEED_ID = "2";

    @Autowired private ICategoriaCursoServicio categoriaCursoServicio;
    @Autowired private ICursoServicio cursoServicio;
    @Autowired private IGrupoServicio grupoServicio;
    @Autowired private IImagenServicio imagenServicio;
    @Autowired private IPerfilGateway perfilGateway;
    @Autowired private IInscripcionGateway inscripcionGateway;
    @Autowired private IInscripcionServicio inscripcionServicio;
    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private Clock clock;

    private Integer imagenId;
    private Grupo cerradoPorFecha;
    private Grupo cerradoAMano;
    private Grupo mixtoAbierto;
    private Grupo mixtoCerrado;
    private Grupo grupoLleno;

    @BeforeAll
    void crearFixtures() throws Exception {
        limpiar();

        ImagenDto imagenDto = new ImagenDto();
        imagenDto.setNombre("imagen-catalogo-alumno-it.png");
        imagenDto.setTipoArchivo("image/png");
        imagenDto.setDatosBase64(Base64.getEncoder().encodeToString(new byte[] {3, 3, 3}));
        imagenId = imagenServicio.insertarImagen(imagenDto).getId();

        try {
            categoriaCursoServicio.obtenerCategoriaCursoPorId(CATEGORIA);
        } catch (NoExisteExcepcion e) {
            Categoria categoria = new Categoria();
            categoria.setTitulo(CATEGORIA);
            categoria.setDescripcion("Categoria de prueba para CatalogoAlumnoCursosIT");
            categoria.setImagen(imagenId);
            categoria.setEliminado(0);
            categoriaCursoServicio.insertarCategoria(categoria);
        }

        LocalDate hoy = LocalDate.now(clock);

        crearCurso(CURSO_SIN_GRUPOS);

        // Todos cerrados: uno por fecha de cierre vencida y otro cerrado a mano por el Coordinador.
        crearCurso(CURSO_TODOS_CERRADOS);
        cerradoPorFecha = crearGrupo(CURSO_TODOS_CERRADOS, hoy.minusDays(1), 5);
        cerradoAMano = cerrarAMano(crearGrupo(CURSO_TODOS_CERRADOS, hoy.plusDays(30), 5));

        // Mezcla: un grupo abierto y otro cerrado por fecha.
        crearCurso(CURSO_MIXTO);
        mixtoAbierto = crearGrupo(CURSO_MIXTO, hoy.plusDays(30), 5);
        mixtoCerrado = crearGrupo(CURSO_MIXTO, hoy.minusDays(1), 5);

        // Un grupo lleno (1 cupo, ocupado) sigue abierto: quien llega queda en la lista de espera.
        crearCurso(CURSO_LLENO);
        grupoLleno = crearGrupo(CURSO_LLENO, hoy.plusDays(30), 1);
        String ocupante = "alumno-it-catalogo-ocupa-" + UUID.randomUUID().toString().substring(0, 8);
        crearAlumnoSiNoExiste(ocupante);
        inscripcionServicio.inscribir(new Inscripcion(ocupante, CATEGORIA, CURSO_LLENO,
                grupoLleno.getAnio(), grupoLleno.getIterable(), null, null, null), "coord-it", "Coordinador");
    }

    @AfterAll
    void limpiarAlTerminar() {
        limpiar();
    }

    private void limpiar() {
        jdbc.update("DELETE FROM tbl_inscripcion WHERE CAT_TITULO = ? AND CUR_NOMBRE LIKE ?", CATEGORIA, PREFIJO_CURSO);
        jdbc.update("DELETE FROM tbl_grupo WHERE CAT_TITULO = ? AND CUR_NOMBRE LIKE ?", CATEGORIA, PREFIJO_CURSO);
        jdbc.update("DELETE FROM tbl_curso WHERE cat_titulo = ? AND CUR_NOMBRE LIKE ?", CATEGORIA, PREFIJO_CURSO);
    }

    private void crearCurso(String nombre) {
        Curso curso = new Curso();
        curso.setNombre(nombre);
        curso.setCategoriaCurso(CATEGORIA);
        curso.setDescripcion("Curso de prueba para CatalogoAlumnoCursosIT");
        curso.setImagenId(imagenId);
        curso.setDeporte(DEPORTE_SEED);
        curso.setEstadoCurso(EstadoCurso.ACTIVO);
        curso.setEstadoInscripciones(EstadoInscripciones.ABIERTO);
        cursoServicio.insertarCurso(curso);
    }

    private Grupo crearGrupo(String curso, LocalDate cierre, int cupos) {
        Grupo grupo = new Grupo();
        grupo.setCategoria(CATEGORIA);
        grupo.setCurso(curso);
        grupo.setImagenGrupo(imagenId);
        grupo.setIdInstructor(INSTRUCTOR_SEED_ID);
        grupo.setCupos(cupos);
        grupo.setFechaCreacion(LocalDate.now(clock));
        grupo.setFechaIncripcionCierre(cierre);
        grupo.setPeriodo(1);
        return grupoServicio.insertarGrupo(grupo);
    }

    private Grupo cerrarAMano(Grupo grupo) throws Exception {
        mockMvc.perform(patch("/api/v2/grupo/inscripciones")
                .param("categoria", CATEGORIA)
                .param("curso", grupo.getCurso())
                .param("anio", String.valueOf(grupo.getAnio()))
                .param("iterable", String.valueOf(grupo.getIterable()))
                .param("cerradas", "true")
                .header("Authorization", "Bearer " + buildJwt("Coordinador", "coord-it")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.inscripcionesAbiertas").value(false));
        return grupo;
    }

    private void crearAlumnoSiNoExiste(String alumnoId) {
        try {
            Perfil perfil = new Perfil();
            perfil.setId(alumnoId);
            perfil.setNombre("Alumno Prueba " + alumnoId);
            perfil.setCorreo(alumnoId + "@it.unicauca.edu.co");
            perfil.setTipoId("CC");
            perfil.setSexo("M");
            perfil.setTipoAlumno("Estudiante");
            perfilGateway.registrarAlumno(perfil);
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

    private ResultActions inscribir(String alumnoId, Grupo grupo) throws Exception {
        String body = "{\"alumnoId\":\"" + alumnoId + "\",\"categoria\":\"" + CATEGORIA
                + "\",\"curso\":\"" + grupo.getCurso() + "\",\"anio\":" + grupo.getAnio()
                + ",\"iterable\":" + grupo.getIterable() + "}";
        return mockMvc.perform(post("/api/v2/inscripcion")
                .contentType("application/json")
                .content(body)
                .header("Authorization", "Bearer " + buildJwt("Alumno", alumnoId)));
    }

    private String nuevoAlumno(String prefijo) {
        String alumnoId = "alumno-it-catalogo-" + prefijo + "-" + UUID.randomUUID().toString().substring(0, 8);
        crearAlumnoSiNoExiste(alumnoId);
        return alumnoId;
    }

    private ResultActions catalogoDelAlumno(String alumnoId) throws Exception {
        return mockMvc.perform(get("/api/v2/cursosbycategoria")
                .param("prmCategoria", CATEGORIA)
                .header("Authorization", "Bearer " + buildJwt("Alumno", alumnoId)))
                .andExpect(status().isOk());
    }

    private static String estadoDe(String curso) {
        return "$[?(@.nombre=='" + curso + "')].estadoInscripciones";
    }

    @Test
    void elCatalogoDelAlumnoListaTodosLosCursos_cadaUnoConSuEstado() throws Exception {
        catalogoDelAlumno(nuevoAlumno("lista"))
                .andExpect(jsonPath(estadoDe(CURSO_SIN_GRUPOS)).value(Matchers.contains("SIN_GRUPOS")))
                .andExpect(jsonPath(estadoDe(CURSO_TODOS_CERRADOS)).value(Matchers.contains("CERRADO")))
                .andExpect(jsonPath(estadoDe(CURSO_MIXTO)).value(Matchers.contains("ABIERTO")))
                .andExpect(jsonPath(estadoDe(CURSO_LLENO)).value(Matchers.contains("ABIERTO")));
    }

    @Test
    void elCatalogoGeneralDelAlumno_tambienIncluyeLosCursosSinGruposOCerrados() throws Exception {
        mockMvc.perform(get("/api/v2/cursos")
                .header("Authorization", "Bearer " + buildJwt("Alumno", nuevoAlumno("general"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.nombre=='" + CURSO_SIN_GRUPOS + "')]").isNotEmpty())
                .andExpect(jsonPath("$[?(@.nombre=='" + CURSO_TODOS_CERRADOS + "')]").isNotEmpty());
    }

    @Test
    void inscribirseEnUnGrupoCerradoSigueRechazado_porFechaYAMano_sinCrearFila() throws Exception {
        String alumnoId = nuevoAlumno("cerrado");

        inscribir(alumnoId, cerradoPorFecha)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje").value(Matchers.containsString("cerraron el")));
        inscribir(alumnoId, cerradoAMano)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.mensaje").value(Matchers.containsString("cerradas")));

        for (Grupo g : new Grupo[] {cerradoPorFecha, cerradoAMano}) {
            assertFalse(inscripcionGateway.existeInscripcion(alumnoId, CATEGORIA, g.getCurso(), g.getAnio(), g.getIterable()),
                    "un grupo cerrado no debe dejar ninguna fila de inscripcion");
        }
    }

    @Test
    void enUnCursoMixto_elGrupoCerradoRechazaYElAbiertoAcepta() throws Exception {
        String alumnoId = nuevoAlumno("mixto");

        inscribir(alumnoId, mixtoCerrado).andExpect(status().isUnprocessableEntity());
        assertFalse(inscripcionGateway.existeInscripcion(alumnoId, CATEGORIA, mixtoCerrado.getCurso(),
                mixtoCerrado.getAnio(), mixtoCerrado.getIterable()));

        inscribir(alumnoId, mixtoAbierto).andExpect(status().isCreated());
    }

    @Test
    void unGrupoLlenoNoEsUnGrupoCerrado_quienLlegaQuedaEnListaDeEspera() throws Exception {
        inscribir(nuevoAlumno("lleno"), grupoLleno)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.estado").value("EN_ESPERA"));
    }
}
