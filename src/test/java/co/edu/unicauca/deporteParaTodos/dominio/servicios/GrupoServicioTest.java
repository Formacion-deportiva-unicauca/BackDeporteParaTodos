package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import co.edu.unicauca.deporteParaTodos.dominio.modelo.NovedadClase;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.INovedadClaseGateway;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IClaseGateway;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.ICursoGateway;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IGrupoGateway;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IHorarioGateway;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IInscripcionGateway;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IInstructorGateway;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConteoInscripcionGrupo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Curso;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.EstadoCurso;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.EstadoInscripciones;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Grupo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Horario;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.InstructorGrupoResumen;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.FechasGrupoInvalidasExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.NoExisteExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.YaExisteElementoExcepcion;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class GrupoServicioTest {

    @Mock
    private IGrupoGateway grupoGateway;

    @Mock
    private IInscripcionGateway inscripcionGateway;

    @Mock
    private ICursoGateway cursoGateway;

    @Mock
    private IHorarioGateway horarioGateway;

    @Mock
    private CruceHorariosServicio cruceHorarios;

    @Mock
    private IInstructorGateway instructorGateway;

    @Mock
    private Clock clock;

    @Mock
    private INovedadClaseGateway novedadGateway;

    @Mock
    private IClaseGateway claseGateway;

    @InjectMocks
    private GrupoServicio grupoServicio;

    private static final LocalDate HOY_FIJO = LocalDate.of(2026, 6, 15);

    // SCRUM-185: GrupoServicio.obtenerGruposInscripcionDisponible() ahora necesita
    // "hoy" del Clock inyectado. lenient() porque la mayoria de los tests de esta
    // clase no llegan a ese codigo y no necesitan el stub.
    @BeforeEach
    void configurarClockPorDefecto() {
        lenient().when(clock.instant()).thenReturn(HOY_FIJO.atStartOfDay(ZoneId.of("America/Bogota")).toInstant());
        lenient().when(clock.getZone()).thenReturn(ZoneId.of("America/Bogota"));
    }

    private static final String  CATEGORIA = "Recreativo";
    private static final String  CURSO     = "Natacion";
    private static final Integer ANIO      = 2025;
    private static final Integer ITERABLE  = 1;

    private Grupo grupoModelo() {
        Grupo g = new Grupo();
        g.setCategoria(CATEGORIA);
        g.setCurso(CURSO);
        g.setAnio(ANIO);
        g.setIterable(ITERABLE);
        g.setCupos(20);
        g.setImagenGrupo(1);
        g.setIdInstructor("INS001");
        g.setFechaCreacion(LocalDate.of(2025, 1, 15));
        g.setFechaIncripcionCierre(LocalDate.of(2026, 12, 31));
        g.setPeriodo(1);
        return g;
    }

    // ──────────────────────────────────────────────────────────────────────────
    // obtenerTodosGrupos
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void obtenerTodosGrupos_delegaAlGateway() {
        when(grupoGateway.obtenerTodosGrupos()).thenReturn(List.of(grupoModelo(), grupoModelo()));

        List<Grupo> resultado = grupoServicio.obtenerTodosGrupos();

        assertEquals(2, resultado.size());
        verify(grupoGateway).obtenerTodosGrupos();
    }

    // Al eliminar un grupo se cancelan (desvinculan) todas sus inscripciones activas, para que el
    // alumno recupere su cupo de curso y no quede "inscrito" en un grupo inexistente.
    @Test
    void eliminarGrupo_exitoso_desvinculaInscripcionesActivasDelGrupo() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.existeGrupoEliminado(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(false);
        when(grupoGateway.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(grupoModelo());

        grupoServicio.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE);

        verify(inscripcionGateway).desvincularInscripcionesActivasGrupo(CATEGORIA, CURSO, ANIO, ITERABLE);
    }

    @Test
    void eliminarGrupo_exitoso_noPromueveListaDeEspera() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.existeGrupoEliminado(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(false);
        when(grupoGateway.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(grupoModelo());

        grupoServicio.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE);

        verifyNoInteractions(cruceHorarios);
    }

    @Test
    void eliminarGrupo_noExiste_noDesvinculaInscripciones() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(false);

        assertThrows(NoExisteExcepcion.class,
                () -> grupoServicio.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE));

        verify(inscripcionGateway, never()).desvincularInscripcionesActivasGrupo(any(), any(), anyInt(), anyInt());
    }

    @Test
    void eliminarGrupo_yaEstabaEliminado_noDesvinculaInscripciones() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.existeGrupoEliminado(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);

        assertThrows(YaExisteElementoExcepcion.class,
                () -> grupoServicio.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE));

        verify(inscripcionGateway, never()).desvincularInscripcionesActivasGrupo(any(), any(), anyInt(), anyInt());
    }

    @Test
    void eliminarGrupo_desvincularInscripciones_ocurreDespuesDeMarcarEliminado() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.existeGrupoEliminado(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(false);
        when(grupoGateway.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(grupoModelo());

        grupoServicio.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE);

        org.mockito.InOrder orden = org.mockito.Mockito.inOrder(grupoGateway, inscripcionGateway);
        orden.verify(grupoGateway).eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE);
        orden.verify(inscripcionGateway).desvincularInscripcionesActivasGrupo(CATEGORIA, CURSO, ANIO, ITERABLE);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // obtenerGruposDisponibles
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void obtenerGruposDisponibles_delegaAlGateway() {
        when(grupoGateway.obtenerGruposDisponibles()).thenReturn(List.of(grupoModelo()));

        List<Grupo> resultado = grupoServicio.obtenerGruposDisponibles();

        assertEquals(1, resultado.size());
        verify(grupoGateway).obtenerGruposDisponibles();
    }

    // ──────────────────────────────────────────────────────────────────────────
    // obtenerGruposDeCurso
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void obtenerGruposDeCurso_delegaAlGatewayConParametros() {
        when(grupoGateway.obtenerGruposDeCurso(CATEGORIA, CURSO)).thenReturn(List.of(grupoModelo()));

        List<Grupo> resultado = grupoServicio.obtenerGruposDeCurso(CATEGORIA, CURSO);

        assertEquals(1, resultado.size());
        verify(grupoGateway).obtenerGruposDeCurso(CATEGORIA, CURSO);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // obtenerGruposInscripcionDisponible
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void obtenerGruposInscripcionDisponible_delegaAlGatewayConHoyDelClock() {
        when(grupoGateway.obtenerGruposInscripcionDisponible(HOY_FIJO)).thenReturn(List.of(grupoModelo()));

        List<Grupo> resultado = grupoServicio.obtenerGruposInscripcionDisponible();

        assertEquals(1, resultado.size());
        verify(grupoGateway).obtenerGruposInscripcionDisponible(HOY_FIJO);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // obtenerGruposInstructor
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void obtenerGruposInstructor_delegaAlGatewayConIdInstructor() {
        when(grupoGateway.obtenerGruposInstructor("INS001")).thenReturn(List.of(grupoModelo()));

        List<Grupo> resultado = grupoServicio.obtenerGruposInstructor("INS001");

        assertEquals(1, resultado.size());
        verify(grupoGateway).obtenerGruposInstructor("INS001");
    }

    // ──────────────────────────────────────────────────────────────────────────
    // insertarGrupo
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void insertarGrupo_exitoso_delegaAlGateway() {
        when(grupoGateway.insertarGrupo(any())).thenReturn(grupoModelo());

        Grupo resultado = grupoServicio.insertarGrupo(grupoModelo());

        assertNotNull(resultado);
        assertEquals(CATEGORIA, resultado.getCategoria());
        verify(grupoGateway).insertarGrupo(any());
    }

    @Test
    void insertarGrupo_conNulo_delegaNuloAlGateway() {
        when(grupoGateway.insertarGrupo(nullable(Grupo.class))).thenReturn(grupoModelo());

        assertDoesNotThrow(() -> grupoServicio.insertarGrupo(null));

        verify(grupoGateway).insertarGrupo(null);
    }

    // R1: fechaFinalizacion no puede ser anterior a fechaCreacion.
    // R2: fechaIncripcionCierre no puede ser anterior a fechaInscripcionApertura.
    // Si cualquiera de las dos fechas de una regla es null, esa regla no aplica.

    @Test
    void insertarGrupo_R1_fechaFinalizacionAnteriorAFechaCreacion_lanzaFechasGrupoInvalidasExcepcion() {
        Grupo grupo = grupoModelo();
        grupo.setFechaCreacion(LocalDate.of(2026, 2, 1));
        grupo.setFechaFinalizacion(LocalDate.of(2026, 1, 1));

        assertThrows(FechasGrupoInvalidasExcepcion.class,
                () -> grupoServicio.insertarGrupo(grupo));
        verify(grupoGateway, never()).insertarGrupo(any());
    }

    @Test
    void insertarGrupo_R2_fechaCierreAnteriorAFechaApertura_lanzaFechasGrupoInvalidasExcepcion() {
        Grupo grupo = grupoModelo();
        grupo.setFechaInscripcionApertura(LocalDate.of(2026, 2, 1));
        grupo.setFechaIncripcionCierre(LocalDate.of(2026, 1, 1));

        assertThrows(FechasGrupoInvalidasExcepcion.class,
                () -> grupoServicio.insertarGrupo(grupo));
        verify(grupoGateway, never()).insertarGrupo(any());
    }

    @Test
    void insertarGrupo_fechasValidas_delegaAlGateway() {
        Grupo grupo = grupoModelo();
        grupo.setFechaCreacion(LocalDate.of(2026, 1, 1));
        grupo.setFechaFinalizacion(LocalDate.of(2026, 6, 1));
        grupo.setFechaInscripcionApertura(LocalDate.of(2026, 1, 1));
        grupo.setFechaIncripcionCierre(LocalDate.of(2026, 1, 15));
        when(grupoGateway.insertarGrupo(grupo)).thenReturn(grupo);

        assertDoesNotThrow(() -> grupoServicio.insertarGrupo(grupo));
        verify(grupoGateway).insertarGrupo(grupo);
    }

    @Test
    void insertarGrupo_conFechaCreacionNula_noValidaR1() {
        Grupo grupo = grupoModelo();
        grupo.setFechaCreacion(null);
        // Anterior a cualquier fecha de creacion razonable, pero R1 no aplica sin fechaCreacion.
        grupo.setFechaFinalizacion(LocalDate.of(2020, 1, 1));
        when(grupoGateway.insertarGrupo(grupo)).thenReturn(grupo);

        assertDoesNotThrow(() -> grupoServicio.insertarGrupo(grupo));
        verify(grupoGateway).insertarGrupo(grupo);
    }

    // Fase 3: toda inscripcion tiene fecha de cierre; un grupo sin ella quedaria abierto para siempre.
    @Test
    void insertarGrupo_sinFechaCierre_lanzaFechasGrupoInvalidasExcepcion() {
        Grupo grupo = grupoModelo();
        grupo.setFechaInscripcionApertura(LocalDate.of(2026, 1, 1));
        grupo.setFechaIncripcionCierre(null);

        FechasGrupoInvalidasExcepcion ex = assertThrows(FechasGrupoInvalidasExcepcion.class,
                () -> grupoServicio.insertarGrupo(grupo));
        assertTrue(ex.getMessage().toLowerCase().contains("cierre"));
        verify(grupoGateway, never()).insertarGrupo(any());
    }

    // ──────────────────────────────────────────────────────────────────────────
    // obtenerGrupoPorId
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void obtenerGrupoPorId_exitoso_retornaGrupo() {
        when(grupoGateway.obtenerGrupoPorId(CATEGORIA, CURSO, ANIO, ITERABLE))
                .thenReturn(grupoModelo());

        Grupo resultado = grupoServicio.obtenerGrupoPorId(CATEGORIA, CURSO, ANIO, ITERABLE);

        assertNotNull(resultado);
        assertEquals(CATEGORIA, resultado.getCategoria());
        assertEquals(CURSO, resultado.getCurso());
    }

    @Test
    void obtenerGrupoPorId_grupoNulo_lanzaNoExisteExcepcion() {
        when(grupoGateway.obtenerGrupoPorId(CATEGORIA, CURSO, ANIO, ITERABLE))
                .thenReturn(null);

        assertThrows(NoExisteExcepcion.class,
                () -> grupoServicio.obtenerGrupoPorId(CATEGORIA, CURSO, ANIO, ITERABLE));
    }

    // ──────────────────────────────────────────────────────────────────────────
    // actualizarGrupo
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void actualizarGrupo_exitoso_actualizaCorrectamente() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(grupoModelo());
        when(grupoGateway.actualizarGrupo(eq(CATEGORIA), eq(CURSO), eq(ANIO), eq(ITERABLE), any()))
                .thenReturn(grupoModelo());

        Grupo resultado = grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo());

        assertNotNull(resultado);
        assertEquals(CATEGORIA, resultado.getCategoria());
        verify(grupoGateway).actualizarGrupo(eq(CATEGORIA), eq(CURSO), eq(ANIO), eq(ITERABLE), any());
    }

    @Test
    void actualizarGrupo_noExiste_lanzaNoExisteExcepcion() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(false);

        assertThrows(NoExisteExcepcion.class,
                () -> grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo()));

        verify(grupoGateway, never()).actualizarGrupo(any(), any(), any(), any(), any());
    }

    // La validacion debe evaluarse sobre los valores FINALES (body combinado con lo
    // que ya tenia la fila) -- no solo sobre lo que trae el body.

    @Test
    void actualizarGrupo_R1_fechaFinalizacionDelBodyAnteriorAFechaCreacionDeLaFila_lanzaExcepcion() {
        Grupo filaActual = grupoModelo();
        filaActual.setFechaCreacion(LocalDate.of(2026, 3, 1));
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(filaActual);

        Grupo datos = new Grupo();
        datos.setFechaFinalizacion(LocalDate.of(2026, 1, 1)); // body solo trae esta; fechaCreacion sale de la fila

        assertThrows(FechasGrupoInvalidasExcepcion.class,
                () -> grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, datos));
        verify(grupoGateway, never()).actualizarGrupo(any(), any(), any(), any(), any());
    }

    @Test
    void actualizarGrupo_R2_fechaCierreDelBodyAnteriorAFechaAperturaDeLaFila_lanzaExcepcion() {
        Grupo filaActual = grupoModelo();
        filaActual.setFechaInscripcionApertura(LocalDate.of(2026, 3, 1));
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(filaActual);

        Grupo datos = new Grupo();
        datos.setFechaIncripcionCierre(LocalDate.of(2026, 1, 1)); // body solo trae esta; apertura sale de la fila

        assertThrows(FechasGrupoInvalidasExcepcion.class,
                () -> grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, datos));
        verify(grupoGateway, never()).actualizarGrupo(any(), any(), any(), any(), any());
    }

    @Test
    void actualizarGrupo_fechasCombinadasValidas_actualizaCorrectamente() {
        Grupo filaActual = grupoModelo();
        filaActual.setFechaCreacion(LocalDate.of(2026, 1, 1));
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(filaActual);
        when(grupoGateway.actualizarGrupo(eq(CATEGORIA), eq(CURSO), eq(ANIO), eq(ITERABLE), any()))
                .thenReturn(grupoModelo());

        Grupo datos = new Grupo();
        datos.setFechaFinalizacion(LocalDate.of(2026, 6, 1)); // posterior a la fechaCreacion de la fila

        assertDoesNotThrow(() -> grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, datos));
        verify(grupoGateway).actualizarGrupo(eq(CATEGORIA), eq(CURSO), eq(ANIO), eq(ITERABLE), any());
    }

    @Test
    void actualizarGrupo_fechaAperturaEnviadaEnElBody_laUsaParaValidarEnVezDeLaDeLaFila() {
        Grupo filaActual = grupoModelo();
        filaActual.setFechaInscripcionApertura(LocalDate.of(2020, 1, 1)); // iria antes que cualquier cierre razonable
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(filaActual);
        when(grupoGateway.actualizarGrupo(eq(CATEGORIA), eq(CURSO), eq(ANIO), eq(ITERABLE), any()))
                .thenReturn(grupoModelo());

        Grupo datos = new Grupo();
        // El body trae su propia fechaInscripcionApertura, mas reciente que la de la fila;
        // la validacion debe usar esta, no la de la fila (que hubiera hecho fallar R2).
        datos.setFechaInscripcionApertura(LocalDate.of(2026, 1, 1));
        datos.setFechaIncripcionCierre(LocalDate.of(2026, 1, 15));

        assertDoesNotThrow(() -> grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, datos));
        verify(grupoGateway).actualizarGrupo(eq(CATEGORIA), eq(CURSO), eq(ANIO), eq(ITERABLE), any());
    }

    @Test
    void actualizarGrupo_sinCierreNiEnBodyNiEnFila_lanzaExcepcion() {
        Grupo filaActual = grupoModelo();
        filaActual.setFechaIncripcionCierre(null); // grupo anterior a la regla, sin cierre
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(filaActual);

        assertThrows(FechasGrupoInvalidasExcepcion.class,
                () -> grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, new Grupo()));
        verify(grupoGateway, never()).actualizarGrupo(any(), any(), any(), any(), any());
    }

    @Test
    void actualizarGrupo_sinCierreEnBodyPeroLaFilaLoTiene_conservaElCierreYActualiza() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(grupoModelo());
        when(grupoGateway.actualizarGrupo(eq(CATEGORIA), eq(CURSO), eq(ANIO), eq(ITERABLE), any()))
                .thenReturn(grupoModelo());

        assertDoesNotThrow(() -> grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, new Grupo()));
    }

    // ──────────────────────────────────────────────────────────────────────────
    // cambiarCierreManual (Fase 3)
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void cambiarCierreManual_cerrar_delegaAlGateway() {
        Grupo cerrado = grupoModelo();
        cerrado.setInscripcionesCerradasManual(true);
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.cambiarCierreManual(CATEGORIA, CURSO, ANIO, ITERABLE, true)).thenReturn(cerrado);

        Grupo resultado = grupoServicio.cambiarCierreManual(CATEGORIA, CURSO, ANIO, ITERABLE, true);

        assertTrue(resultado.isInscripcionesCerradasManual());
        verify(grupoGateway).cambiarCierreManual(CATEGORIA, CURSO, ANIO, ITERABLE, true);
    }

    @Test
    void cambiarCierreManual_cerrarUnGrupoCuyaFechaYaPaso_tambienSeGuarda() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.cambiarCierreManual(CATEGORIA, CURSO, ANIO, ITERABLE, true)).thenReturn(grupoModelo());

        assertDoesNotThrow(() -> grupoServicio.cambiarCierreManual(CATEGORIA, CURSO, ANIO, ITERABLE, true));
        verify(grupoGateway, never()).obtenerGrupo(any(), any(), any(), any());
    }

    @Test
    void cambiarCierreManual_reabrirConFechaDeCierreVigente_delegaAlGateway() {
        Grupo vigente = grupoModelo();
        vigente.setFechaIncripcionCierre(HOY_FIJO); // el dia de cierre es inclusivo
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(vigente);
        when(grupoGateway.cambiarCierreManual(CATEGORIA, CURSO, ANIO, ITERABLE, false)).thenReturn(vigente);

        assertDoesNotThrow(() -> grupoServicio.cambiarCierreManual(CATEGORIA, CURSO, ANIO, ITERABLE, false));
        verify(grupoGateway).cambiarCierreManual(CATEGORIA, CURSO, ANIO, ITERABLE, false);
    }

    @Test
    void cambiarCierreManual_reabrirConFechaDeCierreVencida_lanzaExcepcionConLaSalida() {
        Grupo vencido = grupoModelo();
        vencido.setFechaIncripcionCierre(HOY_FIJO.minusDays(1));
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(vencido);

        FechasGrupoInvalidasExcepcion ex = assertThrows(FechasGrupoInvalidasExcepcion.class,
                () -> grupoServicio.cambiarCierreManual(CATEGORIA, CURSO, ANIO, ITERABLE, false));
        assertTrue(ex.getMessage().toLowerCase().contains("fecha de cierre"));
        verify(grupoGateway, never()).cambiarCierreManual(any(), any(), any(), any(), anyBoolean());
    }

    @Test
    void cambiarCierreManual_grupoNoExiste_lanzaNoExisteExcepcion() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(false);

        assertThrows(NoExisteExcepcion.class,
                () -> grupoServicio.cambiarCierreManual(CATEGORIA, CURSO, ANIO, ITERABLE, true));
        verify(grupoGateway, never()).cambiarCierreManual(any(), any(), any(), any(), anyBoolean());
    }

    // ──────────────────────────────────────────────────────────────────────────
    // eliminarGrupo
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void eliminarGrupo_exitoso_delegaAlGateway() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.existeGrupoEliminado(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(false);
        when(grupoGateway.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(grupoModelo());

        Grupo resultado = grupoServicio.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE);

        assertNotNull(resultado);
        verify(grupoGateway).eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE);
    }

    @Test
    void eliminarGrupo_noExiste_lanzaNoExisteExcepcion() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(false);

        assertThrows(NoExisteExcepcion.class,
                () -> grupoServicio.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE));

        verify(grupoGateway, never()).eliminarGrupo(any(), any(), any(), any());
    }

    // Llamar eliminarGrupo() dos veces seguidas: la primera exitosa, la segunda debe
    // dar 409 en vez de volver a marcar eliminado=1 sin avisar (ver GrupoIT para la
    // prueba real HTTP, y GrupoRestSecurityTest para los roles).
    @Test
    void eliminarGrupo_yaEstabaEliminado_lanzaYaExisteElementoExcepcion() {
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.existeGrupoEliminado(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);

        YaExisteElementoExcepcion ex = assertThrows(YaExisteElementoExcepcion.class,
                () -> grupoServicio.eliminarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE));

        assertEquals("El grupo ya se encuentra eliminado", ex.getMessage());
        verify(grupoGateway, never()).eliminarGrupo(any(), any(), any(), any());
    }

    // ──────────────────────────────────────────────────────────────────────────
    // obtenerGrupo
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void obtenerGrupo_exitoso_retornaGrupo() {
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE))
                .thenReturn(grupoModelo());

        Grupo resultado = grupoServicio.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE);

        assertNotNull(resultado);
        assertEquals(CATEGORIA, resultado.getCategoria());
    }

    @Test
    void obtenerGrupo_retornaNullSiGatewayDevuelveNull() {
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE))
                .thenReturn(null);

        Grupo resultado = grupoServicio.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE);

        assertNull(resultado);
    }

    // ──────────────────────────────────────────────────────────────────────────
    // obtenerMisGrupos
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void obtenerMisGrupos_conDatos_componeCursoHorariosYConteos() {
        Grupo grupoConConteo = grupoModelo();
        Grupo grupoSinConteo = grupoModelo();
        grupoSinConteo.setCurso("Futbol");
        Curso curso = new Curso();
        curso.setEstadoCurso(EstadoCurso.ACTIVO);
        curso.setEstadoInscripciones(EstadoInscripciones.ABIERTO);
        Horario horarioLunes = new Horario(1, CATEGORIA, CURSO, ANIO, ITERABLE, "LUNES", "08:00", "10:00", "Cancha 1", 0);
        Horario horarioMiercoles = new Horario(2, CATEGORIA, CURSO, ANIO, ITERABLE, "MIERCOLES", "08:00", "10:00", "Cancha 1", 0);

        when(grupoGateway.obtenerGruposInstructor("INS001")).thenReturn(List.of(grupoConConteo, grupoSinConteo));
        when(inscripcionGateway.contarInscripcionesPorInstructor("INS001"))
                .thenReturn(List.of(new ConteoInscripcionGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, 3, 1)));
        when(cursoGateway.obtenerCurso(eq(CATEGORIA), anyString())).thenReturn(curso);
        when(horarioGateway.listarHorariosPorGrupo(CATEGORIA, CURSO, ANIO, ITERABLE))
                .thenReturn(List.of(horarioLunes, horarioMiercoles));
        when(horarioGateway.listarHorariosPorGrupo(CATEGORIA, "Futbol", ANIO, ITERABLE))
                .thenReturn(List.of());

        List<InstructorGrupoResumen> resultado = grupoServicio.obtenerMisGrupos("INS001");

        assertEquals(2, resultado.size());
        InstructorGrupoResumen filaConConteo = resultado.get(0);
        assertEquals(CATEGORIA, filaConConteo.getCategoria());
        assertEquals(CURSO, filaConConteo.getCurso());
        assertEquals(ANIO, filaConConteo.getAnio());
        assertEquals(ITERABLE, filaConConteo.getIterable());
        assertEquals(1, filaConConteo.getPeriodo());
        assertEquals(20, filaConConteo.getCupos());
        assertEquals(3, filaConConteo.getInscritos());
        assertEquals(1, filaConConteo.getEnEspera());
        assertEquals(2, filaConConteo.getHorarios().size(), "una sola fila por grupo, con los 2 horarios anidados");
        assertEquals(EstadoCurso.ACTIVO, filaConConteo.getEstadoCurso());
        assertEquals(EstadoInscripciones.ABIERTO, filaConConteo.getEstadoInscripciones());

        // Grupo sin inscripciones no aparece en el query agrupado -- debe tratarse
        // como 0/0, no lanzar excepcion ni omitirse de la respuesta.
        InstructorGrupoResumen filaSinConteo = resultado.get(1);
        assertEquals("Futbol", filaSinConteo.getCurso());
        assertEquals(0, filaSinConteo.getInscritos());
        assertEquals(0, filaSinConteo.getEnEspera());
        assertTrue(filaSinConteo.getHorarios().isEmpty());

        // Un solo query de conteos para TODOS los grupos, no uno por grupo.
        verify(inscripcionGateway, times(1)).contarInscripcionesPorInstructor("INS001");
    }

    @Test
    void obtenerMisGrupos_conNovedadActivaHoy_laTraeEnElResumen_yElOtroGrupoQuedaSinNovedad() {
        Grupo conNovedad = grupoModelo();
        Grupo sinNovedad = grupoModelo();
        sinNovedad.setCurso("Futbol");
        Curso curso = new Curso();
        curso.setEstadoCurso(EstadoCurso.ACTIVO);
        NovedadClase novedad = new NovedadClase();
        novedad.setCodigo(9L);
        novedad.setFecha(HOY_FIJO);
        novedad.setMotivo("CLIMA");

        when(grupoGateway.obtenerGruposInstructor("INS001")).thenReturn(List.of(conNovedad, sinNovedad));
        when(inscripcionGateway.contarInscripcionesPorInstructor("INS001")).thenReturn(List.of());
        when(cursoGateway.obtenerCurso(eq(CATEGORIA), anyString())).thenReturn(curso);
        when(horarioGateway.listarHorariosPorGrupo(any(), any(), anyInt(), anyInt())).thenReturn(List.of());
        when(novedadGateway.obtenerNovedadesPorGrupoFecha(CATEGORIA, CURSO, ANIO, ITERABLE, HOY_FIJO)).thenReturn(List.of(novedad));
        when(novedadGateway.obtenerNovedadesPorGrupoFecha(CATEGORIA, "Futbol", ANIO, ITERABLE, HOY_FIJO)).thenReturn(List.of());

        List<InstructorGrupoResumen> resultado = grupoServicio.obtenerMisGrupos("INS001");

        assertEquals(9L, resultado.get(0).getNovedadHoy().getCodigo());
        assertEquals("CLIMA", resultado.get(0).getNovedadHoy().getMotivo());
        assertNull(resultado.get(1).getNovedadHoy());
    }

    // La tarjeta de "Cursos a mi cargo" necesita saber si la asistencia de hoy ya se registro.
    @Test
    void obtenerMisGrupos_conAsistenciaDeHoyConfirmada_laMarcaConLaFechaDeHoy_yElOtroGrupoNo() {
        Grupo registrado = grupoModelo();
        Grupo pendiente = grupoModelo();
        pendiente.setCurso("Futbol");
        Curso curso = new Curso();
        curso.setEstadoCurso(EstadoCurso.ACTIVO);

        when(grupoGateway.obtenerGruposInstructor("INS001")).thenReturn(List.of(registrado, pendiente));
        when(inscripcionGateway.contarInscripcionesPorInstructor("INS001")).thenReturn(List.of());
        when(cursoGateway.obtenerCurso(eq(CATEGORIA), anyString())).thenReturn(curso);
        when(horarioGateway.listarHorariosPorGrupo(any(), any(), anyInt(), anyInt())).thenReturn(List.of());
        lenient().when(claseGateway.existeAsistenciaConfirmadaEnFecha(CATEGORIA, CURSO, ANIO, ITERABLE, HOY_FIJO)).thenReturn(true);

        List<InstructorGrupoResumen> resultado = grupoServicio.obtenerMisGrupos("INS001");

        assertEquals(HOY_FIJO, resultado.get(0).getFechaAsistenciaHoy());
        assertNull(resultado.get(1).getFechaAsistenciaHoy());
    }

    @Test
    void obtenerMisGrupos_instructorSinGrupos_retornaListaVaciaSinConsultarNada() {
        when(grupoGateway.obtenerGruposInstructor("INS001")).thenReturn(List.of());

        List<InstructorGrupoResumen> resultado = grupoServicio.obtenerMisGrupos("INS001");

        assertNotNull(resultado);
        assertTrue(resultado.isEmpty());
        verify(inscripcionGateway, never()).contarInscripcionesPorInstructor(any());
        verify(cursoGateway, never()).obtenerCurso(any(), any());
        verify(horarioGateway, never()).listarHorariosPorGrupo(any(), any(), anyInt(), anyInt());
    }

    // Hallazgo del diseno: un curso INACTIVO no debe ocultar el grupo -- debe
    // devolverse igual, con estadoCurso=INACTIVO reflejado tal cual.
    @Test
    void obtenerMisGrupos_cursoInactivo_devuelveGrupoConEstadoInactivo() {
        Grupo grupo = grupoModelo();
        Curso cursoInactivo = new Curso();
        cursoInactivo.setEstadoCurso(EstadoCurso.INACTIVO);
        cursoInactivo.setEstadoInscripciones(EstadoInscripciones.CERRADO);
        when(grupoGateway.obtenerGruposInstructor("INS001")).thenReturn(List.of(grupo));
        when(inscripcionGateway.contarInscripcionesPorInstructor("INS001")).thenReturn(List.of());
        when(cursoGateway.obtenerCurso(CATEGORIA, CURSO)).thenReturn(cursoInactivo);
        when(horarioGateway.listarHorariosPorGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(List.of());

        List<InstructorGrupoResumen> resultado = grupoServicio.obtenerMisGrupos("INS001");

        assertEquals(1, resultado.size());
        assertEquals(EstadoCurso.INACTIVO, resultado.get(0).getEstadoCurso());
    }

    // ──────────────────────────────────────────────────────────────────────────
    // obtenerGruposDeInstructor (SCRUM-78, HE-13 HU-02)
    // GET /grupo/instructor?idInstructor= -- a diferencia de misGrupos() (identidad
    // SIEMPRE del JWT, nunca validada porque es el propio usuario), aqui el id lo
    // manda el cliente (Coordinador consultando a OTRO instructor), asi que debe
    // validarse antes de construir la respuesta. Reutiliza obtenerMisGrupos() para
    // el armado real -- no se duplica esa logica.
    // ──────────────────────────────────────────────────────────────────────────

    @Test
    void obtenerGruposDeInstructor_instructorExistenteConGrupos_delegaAObtenerMisGrupos() {
        Grupo grupo = grupoModelo();
        Curso curso = new Curso();
        curso.setEstadoCurso(EstadoCurso.ACTIVO);
        curso.setEstadoInscripciones(EstadoInscripciones.ABIERTO);
        when(instructorGateway.existeInstructorActivo("INS001")).thenReturn(true);
        when(grupoGateway.obtenerGruposInstructor("INS001")).thenReturn(List.of(grupo));
        when(inscripcionGateway.contarInscripcionesPorInstructor("INS001")).thenReturn(List.of());
        when(cursoGateway.obtenerCurso(CATEGORIA, CURSO)).thenReturn(curso);
        when(horarioGateway.listarHorariosPorGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(List.of());

        List<InstructorGrupoResumen> resultado = grupoServicio.obtenerGruposDeInstructor("INS001");

        assertEquals(1, resultado.size());
        assertEquals(CURSO, resultado.get(0).getCurso());
    }

    @Test
    void obtenerGruposDeInstructor_instructorExistenteSinGrupos_retornaListaVacia() {
        when(instructorGateway.existeInstructorActivo("INS001")).thenReturn(true);
        when(grupoGateway.obtenerGruposInstructor("INS001")).thenReturn(List.of());

        List<InstructorGrupoResumen> resultado = grupoServicio.obtenerGruposDeInstructor("INS001");

        assertNotNull(resultado);
        assertTrue(resultado.isEmpty());
    }

    @Test
    void obtenerGruposDeInstructor_instructorInexistente_lanzaNoExisteExcepcionSinConsultarGrupos() {
        when(instructorGateway.existeInstructorActivo("desconocido")).thenReturn(false);

        assertThrows(NoExisteExcepcion.class,
                () -> grupoServicio.obtenerGruposDeInstructor("desconocido"));

        verify(grupoGateway, never()).obtenerGruposInstructor(any());
        verify(inscripcionGateway, never()).contarInscripcionesPorInstructor(any());
    }

    @Test
    void obtenerGruposDeInstructor_instructorEliminado_lanzaNoExisteExcepcionSinConsultarGrupos() {
        // existeInstructorActivo() ya filtra eliminado=1 -- desde el punto de vista
        // de este servicio, eliminado e inexistente son el mismo caso (false).
        when(instructorGateway.existeInstructorActivo("eliminado1")).thenReturn(false);

        assertThrows(NoExisteExcepcion.class,
                () -> grupoServicio.obtenerGruposDeInstructor("eliminado1"));

        verify(grupoGateway, never()).obtenerGruposInstructor(any());
    }

    // ──────────────────────────────────────────────────────────────────────────
    // actualizarGrupo: al AMPLIAR los cupos se promueve automaticamente, en orden, a quienes esperan
    // ──────────────────────────────────────────────────────────────────────────

    /** Prepara una actualizacion de cupos: la fila tenia {@code antes} y el grupo actualizado queda con {@code despues}. */
    private void prepararCambioDeCupos(Integer antes, Integer despues, EstadoCurso estadoCurso) {
        Grupo filaActual = grupoModelo();
        filaActual.setCupos(antes);
        Grupo actualizado = grupoModelo();
        actualizado.setCupos(despues);
        Curso curso = new Curso();
        curso.setEstadoCurso(estadoCurso);
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(filaActual);
        when(grupoGateway.actualizarGrupo(eq(CATEGORIA), eq(CURSO), eq(ANIO), eq(ITERABLE), any())).thenReturn(actualizado);
        lenient().when(cursoGateway.obtenerCurso(CATEGORIA, CURSO)).thenReturn(curso);
    }

    private void prepararOcupacion(long inscritos, long enEspera) {
        lenient().when(grupoGateway.obtenerGrupoConLock(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(grupoModelo());
        lenient().when(inscripcionGateway.contarInscripcionesActivasGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(inscritos);
        lenient().when(inscripcionGateway.contarEnEsperaGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(enEspera);
    }

    @Test
    void actualizarGrupo_ampliaCupos_promueveTantosEnEsperaComoCuposNuevosLibres() {
        prepararCambioDeCupos(5, 8, EstadoCurso.ACTIVO);
        prepararOcupacion(5, 2);   // 3 cupos libres, 2 esperando -> se promueven los 2

        grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo());

        verify(cruceHorarios).promoverSiguientes(any(), eq(2));
    }

    @Test
    void actualizarGrupo_ampliaCupos_conMasEsperaQueCuposLibres_promueveSoloLosQueCaben() {
        prepararCambioDeCupos(5, 7, EstadoCurso.ACTIVO);
        prepararOcupacion(5, 4);   // 2 cupos libres, 4 esperando -> solo 2

        grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo());

        verify(cruceHorarios).promoverSiguientes(any(), eq(2));
    }

    @Test
    void actualizarGrupo_ampliaCupos_sinListaDeEspera_noPromueveA_nadie() {
        prepararCambioDeCupos(5, 8, EstadoCurso.ACTIVO);
        prepararOcupacion(5, 0);

        grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo());

        verify(cruceHorarios).promoverSiguientes(any(), eq(0));
    }

    @Test
    void actualizarGrupo_ampliaCupos_peroElGrupoSigueLleno_noPromueve() {
        prepararCambioDeCupos(3, 4, EstadoCurso.ACTIVO);
        prepararOcupacion(6, 2);   // datos inconsistentes: mas inscritos que cupos -> no hay cupo libre

        grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo());

        verify(cruceHorarios).promoverSiguientes(any(), intThat(n -> n <= 0));
    }

    @Test
    void actualizarGrupo_cuposSinCambio_noConsultaNiPromueve() {
        prepararCambioDeCupos(5, 5, EstadoCurso.ACTIVO);

        grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo());

        verifyNoInteractions(inscripcionGateway);
        verify(grupoGateway, never()).obtenerGrupoConLock(any(), any(), any(), any());
    }

    @Test
    void actualizarGrupo_reduceCupos_noPromueve() {
        prepararCambioDeCupos(8, 5, EstadoCurso.ACTIVO);

        grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo());

        verifyNoInteractions(inscripcionGateway);
    }

    @Test
    void actualizarGrupo_cursoNoActivo_noPromueve() {
        prepararCambioDeCupos(5, 8, EstadoCurso.INACTIVO);   // misma regla que promoverManualmente (SCRUM-178)
        prepararOcupacion(5, 2);

        grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo());

        verifyNoInteractions(cruceHorarios);
    }

    @Test
    void actualizarGrupo_cursoInexistente_noPromueveNiFalla() {
        prepararCambioDeCupos(5, 8, EstadoCurso.ACTIVO);
        when(cursoGateway.obtenerCurso(CATEGORIA, CURSO)).thenReturn(null);

        assertDoesNotThrow(() -> grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo()));
        verifyNoInteractions(cruceHorarios);
    }

    @Test
    void actualizarGrupo_cuposAnterioresNulos_noPromueve() {
        prepararCambioDeCupos(null, 8, EstadoCurso.ACTIVO);
        grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo());
        verifyNoInteractions(inscripcionGateway);
    }

    @Test
    void actualizarGrupo_cuposNuevosNulos_noPromueve() {
        prepararCambioDeCupos(5, null, EstadoCurso.ACTIVO);
        grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo());
        verifyNoInteractions(inscripcionGateway);
    }

    @Test
    void actualizarGrupo_ampliaCupos_tomaElLockDelGrupoAntesDeContarLosCupos() {
        prepararCambioDeCupos(5, 8, EstadoCurso.ACTIVO);
        prepararOcupacion(5, 1);

        grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, grupoModelo());

        org.mockito.InOrder orden = inOrder(grupoGateway, inscripcionGateway, cruceHorarios);
        orden.verify(grupoGateway).actualizarGrupo(eq(CATEGORIA), eq(CURSO), eq(ANIO), eq(ITERABLE), any());
        orden.verify(grupoGateway).obtenerGrupoConLock(CATEGORIA, CURSO, ANIO, ITERABLE);
        orden.verify(inscripcionGateway).contarInscripcionesActivasGrupo(CATEGORIA, CURSO, ANIO, ITERABLE);
        orden.verify(cruceHorarios).promoverSiguientes(any(), eq(1));
    }

    @Test
    void actualizarGrupo_validacionFalla_noActualizaNiPromueve() {
        Grupo filaActual = grupoModelo();
        filaActual.setFechaCreacion(LocalDate.of(2026, 3, 1));
        when(grupoGateway.existeGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(true);
        when(grupoGateway.obtenerGrupo(CATEGORIA, CURSO, ANIO, ITERABLE)).thenReturn(filaActual);
        Grupo datos = new Grupo();
        datos.setCupos(50);
        datos.setFechaFinalizacion(LocalDate.of(2026, 1, 1));

        assertThrows(FechasGrupoInvalidasExcepcion.class, () -> grupoServicio.actualizarGrupo(CATEGORIA, CURSO, ANIO, ITERABLE, datos));

        verifyNoInteractions(inscripcionGateway);
    }

    // Fase 3: la fila del instructor muestra el estado de inscripcion DEL GRUPO (fechas + cierre manual),
    // ya no el interruptor del curso.
    @Test
    void obtenerMisGrupos_estadoInscripciones_esDelGrupoNoDelCurso() {
        Grupo abierto = grupoModelo();
        Grupo cerradoManual = grupoModelo();
        cerradoManual.setIterable(2);
        cerradoManual.setInscripcionesCerradasManual(true);
        Grupo vencido = grupoModelo();
        vencido.setIterable(3);
        vencido.setFechaIncripcionCierre(HOY_FIJO.minusDays(1));
        Curso curso = new Curso();
        curso.setEstadoCurso(EstadoCurso.ACTIVO);
        curso.setEstadoInscripciones(EstadoInscripciones.CERRADO); // el valor viejo del curso ya no manda

        when(grupoGateway.obtenerGruposInstructor("INS001")).thenReturn(List.of(abierto, cerradoManual, vencido));
        when(inscripcionGateway.contarInscripcionesPorInstructor("INS001")).thenReturn(List.of());
        when(cursoGateway.obtenerCurso(eq(CATEGORIA), anyString())).thenReturn(curso);
        when(horarioGateway.listarHorariosPorGrupo(any(), any(), anyInt(), anyInt())).thenReturn(List.of());

        List<InstructorGrupoResumen> filas = grupoServicio.obtenerMisGrupos("INS001");

        assertEquals(EstadoInscripciones.ABIERTO, filas.get(0).getEstadoInscripciones());
        assertEquals(EstadoInscripciones.CERRADO, filas.get(1).getEstadoInscripciones());
        assertEquals(EstadoInscripciones.CERRADO, filas.get(2).getEstadoInscripciones());
    }
}
