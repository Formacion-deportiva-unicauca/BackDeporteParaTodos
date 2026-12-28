package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.when;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IGrupoGateway;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IHorarioGateway;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IInscritosCursoGateway;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.DatosInvalidosExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.NoExisteExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.CursoConActividad;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaPersonaInscrita;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Grupo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Horario;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.InscritosCurso;

@ExtendWith(MockitoExtension.class)
class InscritosCursoServicioTest {

    @Mock
    private IGrupoGateway grupoGateway;
    @Mock
    private IHorarioGateway horarioGateway;
    @Mock
    private IInscritosCursoGateway gateway;

    private InscritosCursoServicio servicio;

    @BeforeEach
    void setUp() {
        servicio = new InscritosCursoServicio(grupoGateway, horarioGateway, gateway);
        lenient().when(gateway.resolverCurso(any(), any())).thenReturn(Optional.of(new CursoConActividad("Recreativo", "Natacion", "Natacion", "MIXTO")));
        lenient().when(grupoGateway.obtenerGruposDeCurso(any(), any())).thenReturn(List.of());
        lenient().when(gateway.personas(any(), any(), any(), any(), any(), any())).thenReturn(List.of());
    }

    private static Grupo grupo(long anio, long iterable) {
        Grupo g = new Grupo();
        g.setAnio((int) anio);
        g.setIterable((int) iterable);
        return g;
    }

    private static Horario horario(String dia, String horaInicio) {
        Horario h = new Horario();
        h.setDia(dia);
        h.setHoraInicio(horaInicio);
        return h;
    }

    private static FilaPersonaInscrita fila(String nombre, String vinculo, String sexo, long grpAnio, long grpIterable,
            String programa, long atenciones) {
        return new FilaPersonaInscrita(nombre, vinculo, sexo, grpAnio, grpIterable, programa, atenciones);
    }

    @Test
    void cursoInexistente_lanzaNoExiste() {
        when(gateway.resolverCurso(any(), any())).thenReturn(Optional.empty());

        assertThrows(NoExisteExcepcion.class, () -> servicio.inscritos("X", "Y", 2026, 10, null, null));
    }

    @Test
    void grupoQueNoPerteneceAlCurso_lanzaNoExiste() {
        when(grupoGateway.obtenerGruposDeCurso(any(), any())).thenReturn(List.of(grupo(2026, 1)));

        assertThrows(NoExisteExcepcion.class, () -> servicio.inscritos("Recreativo", "Natacion", 2026, 10, 2026L, 2L));
    }

    @Test
    void grupoQueSiPerteneceAlCurso_noLanzaNada() {
        when(grupoGateway.obtenerGruposDeCurso(any(), any())).thenReturn(List.of(grupo(2026, 1)));

        InscritosCurso r = servicio.inscritos("Recreativo", "Natacion", 2026, 10, 2026L, 1L);
        assertEquals(0, r.resumen().inscritos());
    }

    @Test
    void mesInvalido_lanzaDatosInvalidos() {
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.inscritos("Recreativo", "Natacion", 2026, 0, null, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.inscritos("Recreativo", "Natacion", 2026, 13, null, null));
    }

    @Test
    void grpAnioOGrpIterableSoloUno_esInvalido() {
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.inscritos("Recreativo", "Natacion", 2026, 10, 2026L, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.inscritos("Recreativo", "Natacion", 2026, 10, null, 1L));
    }

    @Test
    void resumen_cuentaHombresMujeresYSumaAtenciones() {
        when(gateway.personas(any(), any(), any(), any(), any(), any())).thenReturn(List.of(
                fila("Ana", "Estudiante", "F", 2026, 1, null, 3),
                fila("Beto", "Estudiante", "M", 2026, 1, "Prog1", 2),
                fila("Carla", "Docente", "F", 2026, 1, null, 0)));

        InscritosCurso r = servicio.inscritos("Recreativo", "Natacion", 2026, 10, null, null);

        assertEquals(3, r.resumen().inscritos());
        assertEquals(1, r.resumen().hombres());
        assertEquals(2, r.resumen().mujeres());
        assertEquals(5, r.resumen().atenciones());
        assertEquals(3, r.personas().size());
        assertEquals("Ana", r.personas().get(0).nombreCompleto());
        assertNull(r.personas().get(0).programa());
        assertEquals("Prog1", r.personas().get(1).programa());
        assertEquals("Grupo 1", r.personas().get(0).grupo());
    }

    @Test
    void cursoSinInscritos_personasVaciaYResumenEnCero() {
        InscritosCurso r = servicio.inscritos("Recreativo", "Natacion", 2026, 10, null, null);

        assertTrue(r.personas().isEmpty());
        assertEquals(0, r.resumen().inscritos());
        assertEquals(0, r.resumen().atenciones());
        assertEquals(0, r.resumen().hombres());
        assertEquals(0, r.resumen().mujeres());
    }

    @Test
    void grpAnioYGrpIterable_sePasanAlGateway() {
        when(grupoGateway.obtenerGruposDeCurso(any(), any())).thenReturn(List.of(grupo(2026, 1)));

        servicio.inscritos("Recreativo", "Natacion", 2026, 10, 2026L, 1L);

        org.mockito.Mockito.verify(gateway).personas(eq("Recreativo"), eq("Natacion"), eq(LocalDate.of(2026, 10, 1)),
                eq(LocalDate.of(2026, 11, 1)), eq(2026L), eq(1L));
    }

    @Test
    void grupos_devuelveNombreYHorarioFormateado() {
        when(grupoGateway.obtenerGruposDeCurso(any(), any())).thenReturn(List.of(grupo(2026, 1), grupo(2026, 2)));
        when(horarioGateway.listarHorariosPorGrupo(eq("Recreativo"), eq("Natacion"), eq(2026), eq(1))).thenReturn(List.of(
                horario("LUNES", "16:00"), horario("MIERCOLES", "16:00")));
        when(horarioGateway.listarHorariosPorGrupo(eq("Recreativo"), eq("Natacion"), eq(2026), eq(2))).thenReturn(List.of());

        InscritosCurso r = servicio.inscritos("Recreativo", "Natacion", 2026, 10, null, null);

        assertEquals(2, r.grupos().size());
        assertEquals("Grupo 1", r.grupos().get(0).nombre());
        // Locale "es" de Java separa "p." y "m." con un espacio de no separacion (U+00A0), no un espacio comun.
        assertEquals("Lunes y miércoles 4:00 p.\u00A0m.", r.grupos().get(0).horario());
        assertEquals("Grupo 2", r.grupos().get(1).nombre());
        assertNull(r.grupos().get(1).horario(), "sin filas de horario, el grupo queda sin horario (null)");
    }

    @Test
    void sinDeporteAsignado_cursoInfoUsaSinDeporte() {
        when(gateway.resolverCurso(any(), any())).thenReturn(Optional.of(new CursoConActividad("Recreativo", "Ajedrez", null, "MIXTO")));

        InscritosCurso r = servicio.inscritos("Recreativo", "Ajedrez", 2026, 10, null, null);

        assertEquals(ReporteServicio.SIN_DEPORTE, r.curso().deporte());
        assertEquals("Recreativo", r.curso().categoria());
        assertEquals("Ajedrez", r.curso().curso());
        assertEquals("MIXTO", r.curso().publico());
    }

    @Test
    void anioFueraDeRango_lanzaDatosInvalidos() {
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.inscritos("Recreativo", "Natacion", 1999, 10, null, null));
    }
}
