package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IResumenReporteGateway;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.DatosInvalidosExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.AsistenciaInstructor;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConsultaReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaCrudaResumen;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.OfertaInstructor;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor.Fila;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor.PorInstructor;

/** Datos 100% ficticios. Los identificadores de instructor son internos y nunca salen en la respuesta. */
@ExtendWith(MockitoExtension.class)
class ResumenReporteServicioTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    @Mock
    private IResumenReporteGateway gateway;

    private ResumenReporteServicio servicio;

    @BeforeEach
    void setUp() {
        Clock reloj = Clock.fixed(LocalDate.of(2026, 11, 19).atStartOfDay(BOGOTA).toInstant(), BOGOTA);
        servicio = new ResumenReporteServicio(gateway, reloj);
        lenient().when(gateway.inscritos(any())).thenReturn(List.of());
        lenient().when(gateway.atenciones(any())).thenReturn(List.of());
        lenient().when(gateway.cursosOfertados(any())).thenReturn(List.of());
        lenient().when(gateway.asistentesPorInstructor(any())).thenReturn(List.of());
        lenient().when(gateway.nombresInstructores(anyCollection())).thenReturn(Map.of());
    }

    private static AsistenciaInstructor asistencia(String instructor, String vinculo, String sexo, long personas) {
        return new AsistenciaInstructor(instructor, vinculo, sexo, personas);
    }

    private static FilaCrudaResumen cruda(String deporte, String instructor, String vinculo, String sexo, long total, long personas) {
        return new FilaCrudaResumen(deporte, instructor, vinculo, sexo, total, personas);
    }

    private ResumenDeporteInstructor resumen() {
        return servicio.resumenDeporteInstructor(2026, 10, null, null, null, null, null, null, null, null);
    }

    @Test
    void sinDatos_devuelveEstructuraVaciaValida() {
        ResumenDeporteInstructor r = resumen();
        assertEquals(2026, r.anio());
        assertEquals(10, r.mes());
        assertTrue(r.filas().isEmpty());
        assertTrue(r.subtotalesPorDeporte().isEmpty());
        assertEquals(0, r.totales().cursosOfertados());
        assertEquals(0, r.totales().asistentes().total());
        assertEquals(4, r.totales().porVinculo().size());
        assertEquals(0, r.calidad().clasesDeOtroInstructor());
    }

    @Test
    void unaFila_porDeporteEInstructor_conHombresMujeresYTotal() {
        when(gateway.inscritos(any())).thenReturn(List.of(
                cruda("Voleibol", "i1", "Estudiante", "M", 3, 3), cruda("Voleibol", "i1", "Estudiante", "F", 2, 2),
                cruda("Voleibol", "i1", "Docente", "F", 1, 1)));
        when(gateway.atenciones(any())).thenReturn(List.of(
                cruda("Voleibol", "i1", "Estudiante", "M", 9, 3), cruda("Voleibol", "i1", "Estudiante", "F", 4, 2),
                cruda("Voleibol", "i1", "Docente", "F", 2, 1)));
        when(gateway.cursosOfertados(any())).thenReturn(List.of(new OfertaInstructor("Voleibol", "i1", 2)));
        when(gateway.nombresInstructores(anyCollection())).thenReturn(Map.of("i1", "Instructora Ficticia Uno"));

        ResumenDeporteInstructor r = resumen();

        assertEquals(1, r.filas().size());
        Fila f = r.filas().get(0);
        assertEquals("Voleibol", f.deporte());
        assertEquals("Instructora Ficticia Uno", f.instructor());
        assertEquals(2, f.cursosOfertados());
        assertEquals(3, f.inscritos().hombres());
        assertEquals(3, f.inscritos().mujeres());
        assertEquals(6, f.inscritos().total());
        assertEquals(9, f.atenciones().hombres());
        assertEquals(6, f.atenciones().mujeres());
        assertEquals(15, f.atenciones().total());
        // Asistentes = personas distintas: hombres + mujeres = total
        assertEquals(3, f.asistentes().hombres());
        assertEquals(3, f.asistentes().mujeres());
        assertEquals(6, f.asistentes().total());
        // Por vinculo: Estudiante, Docente, Administrativo, Contratista (los que no tienen datos van en 0 porque SI existen en la base)
        assertEquals(List.of("Estudiante", "Docente", "Administrativo", "Contratista"),
                f.porVinculo().stream().map(ResumenDeporteInstructor.PorVinculo::vinculo).toList());
        assertEquals(5, f.porVinculo().get(0).inscritos());
        assertEquals(5, f.porVinculo().get(0).asistentes());
        assertEquals(1, f.porVinculo().get(1).inscritos());
        assertEquals(1, f.porVinculo().get(1).asistentes());
        assertEquals(0, f.porVinculo().get(2).inscritos());
        assertEquals(f.asistentes().total(), f.porVinculo().stream().mapToLong(ResumenDeporteInstructor.PorVinculo::asistentes).sum());
        assertEquals(f.inscritos().total(), f.porVinculo().stream().mapToLong(ResumenDeporteInstructor.PorVinculo::inscritos).sum());
    }

    @Test
    void subtotalesPorDeporte_yTotalGeneral_sonLaSumaDeLasFilas_yUnaPersonaEnDosInstructoresCuentaEnCada() {
        when(gateway.atenciones(any())).thenReturn(List.of(
                cruda("Futsal", "i1", "Estudiante", "M", 4, 1), cruda("Futsal", "i2", "Estudiante", "M", 2, 1),   // la misma persona, dos instructores
                cruda("Ajedrez", "i3", "Docente", "F", 5, 2)));
        when(gateway.inscritos(any())).thenReturn(List.of(
                cruda("Futsal", "i1", "Estudiante", "M", 1, 1), cruda("Futsal", "i2", "Estudiante", "M", 1, 1),
                cruda("Ajedrez", "i3", "Docente", "F", 2, 2)));
        when(gateway.cursosOfertados(any())).thenReturn(List.of(new OfertaInstructor("Futsal", "i1", 1),
                new OfertaInstructor("Futsal", "i2", 1), new OfertaInstructor("Ajedrez", "i3", 3)));
        when(gateway.nombresInstructores(anyCollection())).thenReturn(Map.of("i1", "Instructor A", "i2", "Instructor B", "i3", "Instructor C"));

        ResumenDeporteInstructor r = resumen();

        assertEquals(3, r.filas().size());
        assertEquals(2, r.subtotalesPorDeporte().size());
        ResumenDeporteInstructor.SubtotalDeporte futsal = r.subtotalesPorDeporte().stream().filter(s -> s.deporte().equals("Futsal")).findFirst().orElseThrow();
        assertEquals(2, futsal.cursosOfertados());
        assertEquals(2, futsal.asistentes().hombres());   // una persona, una vez por instructor
        assertEquals(2, futsal.asistentes().total());
        assertEquals(6, futsal.atenciones().total());
        assertEquals(2, futsal.inscritos().total());
        assertEquals(5, r.totales().cursosOfertados());
        assertEquals(4, r.totales().asistentes().total());
        assertEquals(2, r.totales().asistentes().hombres());
        assertEquals(2, r.totales().asistentes().mujeres());
        assertEquals(11, r.totales().atenciones().total());
        assertEquals(4, r.totales().inscritos().total());
        assertEquals(2, r.totales().porVinculo().get(0).asistentes());   // Estudiante
        assertEquals(2, r.totales().porVinculo().get(1).asistentes());   // Docente
    }

    @Test
    void sinInstructor_ySinDeporte_tienenNombreVisible() {
        when(gateway.inscritos(any())).thenReturn(List.of(cruda(null, null, "Estudiante", "M", 2, 2)));
        when(gateway.cursosOfertados(any())).thenReturn(List.of(new OfertaInstructor(null, null, 1)));

        Fila f = resumen().filas().get(0);

        assertEquals("Sin deporte", f.deporte());
        assertEquals("Sin instructor", f.instructor());
        assertEquals(1, f.cursosOfertados());
        assertEquals(2, f.inscritos().total());
    }

    @Test
    void instructorSinPerfil_noRevelaElIdentificador() {
        when(gateway.inscritos(any())).thenReturn(List.of(cruda("Judo", "cedula-1234", "Estudiante", "F", 1, 1)));

        Fila f = resumen().filas().get(0);

        assertEquals("Instructor sin nombre registrado", f.instructor());
        assertTrue(!f.toString().contains("cedula-1234"));
    }

    @Test
    void filaSoloConCursosOfertados_apareceConCeros() {
        when(gateway.cursosOfertados(any())).thenReturn(List.of(new OfertaInstructor("Tenis", "i1", 2)));
        when(gateway.nombresInstructores(anyCollection())).thenReturn(Map.of("i1", "Instructor A"));

        Fila f = resumen().filas().get(0);

        assertEquals(2, f.cursosOfertados());
        assertEquals(0, f.inscritos().total());
        assertEquals(0, f.atenciones().total());
        assertEquals(0, f.asistentes().total());
    }

    @Test
    void ordenaPorDeporteYLuegoPorNombreDeInstructor_ignorandoMayusculasYAcentos() {
        when(gateway.inscritos(any())).thenReturn(List.of(
                cruda("Voleibol", "i1", "Estudiante", "M", 1, 1), cruda("Ajedrez", "i2", "Estudiante", "M", 1, 1),
                cruda("Voleibol", "i3", "Estudiante", "M", 1, 1), cruda("Ajedrez", "i4", "Estudiante", "M", 1, 1),
                cruda("\u00c1rbitros", "i5", "Estudiante", "M", 1, 1)));
        when(gateway.nombresInstructores(anyCollection())).thenReturn(Map.of("i1", "Zoila", "i2", "\u00c1ngela", "i3", "ana", "i4", "Beatriz",
                "i5", "Carlos"));

        List<String> orden = resumen().filas().stream().map(f -> f.deporte() + "/" + f.instructor()).toList();

        assertEquals(List.of("Ajedrez/\u00c1ngela", "Ajedrez/Beatriz", "\u00c1rbitros/Carlos", "Voleibol/ana", "Voleibol/Zoila"), orden);
    }

    @Test
    void dosInstructoresConElMismoNombre_sonFilasSeparadas() {
        when(gateway.inscritos(any())).thenReturn(List.of(cruda("Judo", "i1", "Estudiante", "M", 1, 1), cruda("Judo", "i2", "Estudiante", "F", 1, 1)));
        when(gateway.nombresInstructores(anyCollection())).thenReturn(Map.of("i1", "Instructor Igual", "i2", "Instructor Igual"));

        assertEquals(2, resumen().filas().size());
    }

    @Test
    void generoDesconocido_noSeCuentaEnNingunaColumna() {
        when(gateway.atenciones(any())).thenReturn(List.of(cruda("Judo", "i1", "Estudiante", "X", 5, 5), cruda("Judo", "i1", "Estudiante", "M", 1, 1)));

        Fila f = resumen().filas().get(0);

        assertEquals(1, f.atenciones().total());
        assertEquals(1, f.asistentes().total());
        assertEquals(1, f.porVinculo().get(0).asistentes());
    }

    @Test
    void declaraLoQueLaBaseNoTiene_yReportaClasesDeOtroInstructor() {
        when(gateway.clasesDeOtroInstructor(any())).thenReturn(3L);

        ResumenDeporteInstructor r = resumen();

        assertEquals(3, r.calidad().clasesDeOtroInstructor());
        assertEquals(List.of("familiares", "postgrado", "tipoVinculacionInstructor"), r.noDisponible());
    }

    @Test
    void normalizaLosFiltrosComoElReporteMensual_yNoFiltraPorVinculo() {
        servicio.resumenDeporteInstructor(2026, 10, " Voleibol ", "  SEMILLERO ", "mixto", "f", "Ingenieria", null, null, null);

        ArgumentCaptor<ConsultaReporte> c = ArgumentCaptor.forClass(ConsultaReporte.class);
        verify(gateway).inscritos(c.capture());
        ConsultaReporte q = c.getValue();
        assertEquals(LocalDate.of(2026, 10, 1), q.inicio());
        assertEquals(LocalDate.of(2026, 11, 1), q.finExclusivo());
        assertEquals("Voleibol", q.disciplina());
        assertEquals("semillero", q.modalidad());
        assertEquals("MIXTO", q.publico());
        assertEquals("F", q.genero());
        assertEquals("Ingenieria", q.facultad());
        assertEquals(ReporteServicio.VINCULOS, q.vinculos());
    }

    @Test
    void parametrosInvalidos_seRechazanIgualQueEnElReporteMensual() {
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.resumenDeporteInstructor(2026, 13, null, null, null, null, null, null, null, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.resumenDeporteInstructor(1999, 1, null, null, null, null, null, null, null, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.resumenDeporteInstructor(2026, 1, null, null, "TODOS", null, null, null, null, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.resumenDeporteInstructor(2026, 1, null, null, null, "X", null, null, null, null));
        assertThrows(DatosInvalidosExcepcion.class,
                () -> servicio.resumenDeporteInstructor(2026, 1, null, null, null, null, null, "Recreativo", null, null));
    }

    @Test
    void categoriaCursoYPrograma_llegaAlGateway() {
        servicio.resumenDeporteInstructor(2026, 10, null, null, null, null, null, "Recreativo", "Natacion", "Ingenieria de Sistemas");

        ArgumentCaptor<ConsultaReporte> c = ArgumentCaptor.forClass(ConsultaReporte.class);
        verify(gateway).inscritos(c.capture());
        assertEquals("Recreativo", c.getValue().categoriaCurso());
        assertEquals("Natacion", c.getValue().curso());
        assertEquals("Ingenieria de Sistemas", c.getValue().programa());
    }

    // ── porInstructor ────────────────────────────────────────────────────────

    @Test
    void instructorConTresDeportes_sumaCursosInscritosYAtenciones_yElDesgloseCoincideConDetallePorDeporte() {
        when(gateway.inscritos(any())).thenReturn(List.of(
                cruda("Voleibol", "i1", "Estudiante", "M", 2, 2), cruda("Futsal", "i1", "Estudiante", "M", 3, 3),
                cruda("Ajedrez", "i1", "Estudiante", "F", 1, 1)));
        when(gateway.atenciones(any())).thenReturn(List.of(
                cruda("Voleibol", "i1", "Estudiante", "M", 4, 2), cruda("Futsal", "i1", "Estudiante", "M", 6, 3),
                cruda("Ajedrez", "i1", "Estudiante", "F", 2, 1)));
        when(gateway.cursosOfertados(any())).thenReturn(List.of(new OfertaInstructor("Voleibol", "i1", 1),
                new OfertaInstructor("Futsal", "i1", 2), new OfertaInstructor("Ajedrez", "i1", 1)));
        when(gateway.asistentesPorInstructor(any())).thenReturn(List.of(asistencia("i1", "Estudiante", "M", 5),
                asistencia("i1", "Estudiante", "F", 1)));
        when(gateway.nombresInstructores(anyCollection())).thenReturn(Map.of("i1", "Instructor Completo"));

        ResumenDeporteInstructor r = resumen();

        assertEquals(1, r.porInstructor().size());
        PorInstructor p = r.porInstructor().get(0);
        assertEquals("Instructor Completo", p.instructor());
        assertEquals(4, p.cursosOfertados());   // 1 + 2 + 1
        assertEquals(6, p.inscritos().total());   // 2 + 3 + 1
        assertEquals(12, p.atenciones().total());  // 4 + 6 + 2
        assertEquals(3, p.deportes().size());
        assertEquals(List.of("Ajedrez", "Futsal", "Voleibol"), p.deportes().stream().map(Fila::deporte).sorted().toList());
        for (Fila d : p.deportes()) {
            Fila enDetalle = r.filas().stream().filter(f -> f.deporte().equals(d.deporte())).findFirst().orElseThrow();
            assertEquals(enDetalle.cursosOfertados(), d.cursosOfertados());
            assertEquals(enDetalle.inscritos().total(), d.inscritos().total());
            assertEquals(enDetalle.atenciones().total(), d.atenciones().total());
        }
    }

    @Test
    void personaQueAsisteADosDeportesDelMismoInstructor_cuentaUnaVezEnAsistentes_peroLaSumaPorDeporteCuentaDosVeces() {
        when(gateway.atenciones(any())).thenReturn(List.of(
                cruda("Voleibol", "i1", "Estudiante", "M", 1, 1), cruda("Futsal", "i1", "Estudiante", "M", 1, 1)));
        // La misma persona asiste a los dos deportes del mismo instructor: la consulta real por instructor la cuenta una sola vez.
        when(gateway.asistentesPorInstructor(any())).thenReturn(List.of(asistencia("i1", "Estudiante", "M", 1)));
        when(gateway.nombresInstructores(anyCollection())).thenReturn(Map.of("i1", "Instructor Multi"));

        ResumenDeporteInstructor r = resumen();

        long sumaAsistentesPorDeporte = r.filas().stream().mapToLong(f -> f.asistentes().total()).sum();
        assertEquals(2, sumaAsistentesPorDeporte);   // la fila de cada deporte SI la cuenta dos veces
        assertEquals(1, r.porInstructor().get(0).asistentes().total());   // pero el instructor la cuenta una sola vez
    }

    @Test
    void sinInstructor_juntaTodosSusDeportesEnUnaSolaEntrada() {
        when(gateway.inscritos(any())).thenReturn(List.of(
                cruda("Voleibol", null, "Estudiante", "M", 1, 1), cruda("Futsal", null, "Estudiante", "F", 1, 1)));

        ResumenDeporteInstructor r = resumen();

        assertEquals(1, r.porInstructor().size());
        assertEquals("Sin instructor", r.porInstructor().get(0).instructor());
        assertEquals(2, r.porInstructor().get(0).deportes().size());
        assertEquals(2, r.porInstructor().get(0).inscritos().total());
    }

    @Test
    void filtros_sonConsistentesEntrePorInstructorYDetallePorDeporte() {
        when(gateway.inscritos(any())).thenReturn(List.of(cruda("Voleibol", "i1", "Estudiante", "F", 3, 3)));
        when(gateway.nombresInstructores(anyCollection())).thenReturn(Map.of("i1", "Instructora Filtrada"));

        ResumenDeporteInstructor r = servicio.resumenDeporteInstructor(2026, 10, "Voleibol", null, null, "F", "Ingenieria", null, null, null);

        assertEquals(r.totales().inscritos().total(), r.totalGeneralPorInstructor().inscritos().total());
        assertEquals(r.filas().get(0).inscritos().total(), r.porInstructor().get(0).inscritos().total());
    }

    @Test
    void porVinculo_sumaElTotalDeInscritos() {
        when(gateway.inscritos(any())).thenReturn(List.of(
                cruda("Voleibol", "i1", "Estudiante", "M", 2, 2), cruda("Futsal", "i1", "Docente", "F", 3, 3)));

        PorInstructor p = resumen().porInstructor().get(0);

        long sumaPorVinculo = p.porVinculo().stream().mapToLong(ResumenDeporteInstructor.PorVinculo::inscritos).sum();
        assertEquals(p.inscritos().total(), sumaPorVinculo);
    }

    @Test
    void ordenEstable_nombresPrimero_sinNombreDespues_sinInstructorAlFinal() {
        when(gateway.inscritos(any())).thenReturn(List.of(
                cruda("Voleibol", null, "Estudiante", "M", 1, 1), cruda("Futsal", "cedula-9999", "Estudiante", "M", 1, 1),
                cruda("Ajedrez", "i1", "Estudiante", "M", 1, 1), cruda("Judo", "i2", "Estudiante", "M", 1, 1)));
        when(gateway.nombresInstructores(anyCollection())).thenReturn(Map.of("i1", "Zoila", "i2", "Beatriz"));

        List<String> orden = resumen().porInstructor().stream().map(PorInstructor::instructor).toList();

        assertEquals(List.of("Beatriz", "Zoila", "Instructor sin nombre registrado", "Sin instructor"), orden);
    }

    @Test
    void camposAntiguosDeLaRespuesta_noCambian() {
        when(gateway.inscritos(any())).thenReturn(List.of(cruda("Voleibol", "i1", "Estudiante", "M", 1, 1)));
        when(gateway.nombresInstructores(anyCollection())).thenReturn(Map.of("i1", "Instructor A"));

        ResumenDeporteInstructor r = resumen();

        assertEquals(1, r.filas().size());
        assertEquals(1, r.subtotalesPorDeporte().size());
        assertEquals(1, r.totales().inscritos().total());
        assertEquals(List.of("familiares", "postgrado", "tipoVinculacionInstructor"), r.noDisponible());
    }
}
