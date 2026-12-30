package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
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

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IReporteGateway;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.DatosInvalidosExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConsultaReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConsultaTendencia;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConteoMes;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaCrudaMes;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaCrudaReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.OpcionesReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.RangoMes;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.DetalleDeporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.Fila;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.FilaCurso;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.PorVinculo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.TendenciaReporte;

@ExtendWith(MockitoExtension.class)
class ReporteServicioTest {

    private static final ZoneId BOGOTA = ZoneId.of("America/Bogota");

    @Mock
    private IReporteGateway gateway;

    private ReporteServicio servicio;

    @BeforeEach
    void setUp() {
        Clock reloj = Clock.fixed(LocalDate.of(2026, 11, 19).atStartOfDay(BOGOTA).toInstant(), BOGOTA);
        servicio = new ReporteServicio(gateway, reloj);
        lenient().when(gateway.inscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        lenient().when(gateway.atenciones(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        lenient().when(gateway.personasDistintasInscritasPorDeporte(org.mockito.ArgumentMatchers.any())).thenReturn(Map.of());
        lenient().when(gateway.personasDistintasAtendidasPorDeporte(org.mockito.ArgumentMatchers.any())).thenReturn(Map.of());
        lenient().when(gateway.cursosConActividad(org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
    }

    private static FilaCrudaReporte fila(String categoria, String curso, String vinculo, String sexo, long total, long sinInscripcion) {
        return new FilaCrudaReporte(categoria, curso, "Voleibol", "MIXTO", vinculo, sexo, total, sinInscripcion);
    }

    private ReporteMensual reporte() {
        return servicio.mensual(2026, 10, null, null, null, null, null, null, false, null, null, null);
    }

    // ── Normalizacion de modalidad ────────────────────────────────────────────

    @Test
    void normalizarModalidad_recortaYCapitaliza() {
        assertEquals("Seleccionado", ReporteServicio.normalizarModalidad("seleccionado "));
        assertEquals("Recreativo", ReporteServicio.normalizarModalidad("RECREATIVO"));
        assertEquals("Semillero deportivo", ReporteServicio.normalizarModalidad("  semillero    DEPORTIVO "));
        assertEquals("Sin modalidad", ReporteServicio.normalizarModalidad(null));
        assertEquals("Sin modalidad", ReporteServicio.normalizarModalidad("   "));
    }

    @Test
    void dosCategoriasQueSoloDifierenPorEspaciosOMayusculas_seUnenEnUnaFila() {
        when(gateway.atenciones(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("seleccionado ", "Voleibol", "Estudiante", "M", 3, 0),
                fila("Seleccionado", "Voleibol", "Estudiante", "F", 2, 0)));

        List<Fila> filas = reporte().filas();

        assertEquals(1, filas.size());
        assertEquals("Seleccionado", filas.get(0).modalidad());
        assertEquals(3, filas.get(0).atencionesHombres());
        assertEquals(2, filas.get(0).atencionesMujeres());
    }

    // ── Conciliacion ──────────────────────────────────────────────────────────

    @Test
    void conciliacion_totalesSumaDeFilasYDistribucionPorVinculoIgualAlTotal() {
        when(gateway.inscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("Recreativo", "Natacion", "Estudiante", "M", 4, 0), fila("Recreativo", "Natacion", "Estudiante", "F", 6, 0),
                fila("Recreativo", "Natacion", "Docente", "F", 2, 0), fila("Semillero", "Futbol", "Contratista", "M", 1, 0)));
        when(gateway.atenciones(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("Recreativo", "Natacion", "Estudiante", "M", 10, 1), fila("Recreativo", "Natacion", "Docente", "F", 5, 0),
                fila("Semillero", "Futbol", "Administrativo", "M", 3, 2), fila("Semillero", "Futbol", "Estudiante", "F", 7, 0)));
        when(gateway.personasDistintasInscritas(org.mockito.ArgumentMatchers.any())).thenReturn(11L);
        when(gateway.personasDistintasAtendidas(org.mockito.ArgumentMatchers.any())).thenReturn(9L);

        ReporteMensual r = reporte();

        assertEquals(2, r.filas().size());
        long inscritos = r.filas().stream().mapToLong(Fila::inscritosTotal).sum();
        long atenciones = r.filas().stream().mapToLong(Fila::atencionesTotal).sum();
        assertEquals(13, inscritos);
        assertEquals(25, atenciones);
        assertEquals(inscritos, r.totales().inscritosTotal());
        assertEquals(atenciones, r.totales().atencionesTotal());
        assertEquals(r.totales().inscritosHombres() + r.totales().inscritosMujeres(), r.totales().inscritosTotal());
        assertEquals(r.totales().atencionesHombres() + r.totales().atencionesMujeres(), r.totales().atencionesTotal());
        assertEquals(inscritos, r.porVinculo().stream().mapToLong(PorVinculo::inscritos).sum());
        assertEquals(atenciones, r.porVinculo().stream().mapToLong(PorVinculo::atenciones).sum());
        // Las personas distintas vienen de la consulta separada: no son la suma de nada.
        assertEquals(11, r.totales().personasDistintasInscritas());
        assertEquals(9, r.totales().personasDistintasAtendidas());
        // Orden estable: modalidad y luego curso.
        assertEquals("Recreativo", r.filas().get(0).modalidad());
        assertEquals("Semillero", r.filas().get(1).modalidad());
    }

    @Test
    void atencionesSinInscripcion_seCuentanEnLasFilasYSeInformanAparte() {
        when(gateway.atenciones(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("Recreativo", "Natacion", "Estudiante", "M", 10, 1), fila("Semillero", "Futbol", "Estudiante", "F", 4, 3)));
        when(gateway.clasesSinConfirmar(org.mockito.ArgumentMatchers.any())).thenReturn(5L);

        ReporteMensual r = reporte();

        assertEquals(14, r.totales().atencionesTotal(), "las atenciones sin inscripcion TAMBIEN cuentan");
        assertEquals(4, r.calidad().atencionesSinInscripcion());
        assertEquals(5, r.calidad().clasesSinConfirmar());
    }

    @Test
    void mesSinDatos_devuelveCerosYLosCuatroVinculos_sinError() {
        ReporteMensual r = reporte();

        assertTrue(r.filas().isEmpty());
        assertEquals(0, r.totales().atencionesTotal());
        assertEquals(0, r.totales().inscritosTotal());
        assertEquals(0, r.calidad().atencionesSinInscripcion());
        assertEquals(List.of("Estudiante", "Docente", "Administrativo", "Contratista"),
                r.porVinculo().stream().map(PorVinculo::vinculo).toList());
        assertTrue(r.porVinculo().stream().allMatch(v -> v.inscritos() == 0 && v.atenciones() == 0));
    }

    @Test
    void ausentes_noSonAtenciones_porqueLaConsultaSoloTraePresentes() {
        // El gateway devuelve solo PRESENTE (el filtro ASI_ESTADO esta en el SQL, cubierto por la prueba de integracion);
        // aqui se confirma que el servicio no inventa atenciones donde no hay filas.
        when(gateway.inscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(fila("Recreativo", "Natacion", "Estudiante", "M", 5, 0)));

        ReporteMensual r = reporte();

        assertEquals(5, r.totales().inscritosTotal());
        assertEquals(0, r.totales().atencionesTotal());
        assertEquals(0, r.filas().get(0).atencionesTotal());
    }

    // ── Vinculo y Funcionarios ────────────────────────────────────────────────

    @Test
    void filtroFuncionarios_seExpandeADocenteAdministrativoYContratista() {
        servicio.mensual(2026, 10, null, null, null, List.of("Funcionarios"), null, null, false, null, null, null);

        ArgumentCaptor<ConsultaReporte> captor = ArgumentCaptor.forClass(ConsultaReporte.class);
        verify(gateway).atenciones(captor.capture());
        assertEquals(List.of("Docente", "Administrativo", "Contratista"), captor.getValue().vinculos());
    }

    @Test
    void sinFiltroDeVinculo_seConsultanLosCuatro_yElOrdenPedidoNoImporta() {
        servicio.mensual(2026, 10, null, null, null, null, null, null, false, null, null, null);
        servicio.mensual(2026, 10, null, null, null, List.of("contratista", "ESTUDIANTE"), null, null, false, null, null, null);

        ArgumentCaptor<ConsultaReporte> captor = ArgumentCaptor.forClass(ConsultaReporte.class);
        verify(gateway, org.mockito.Mockito.times(2)).atenciones(captor.capture());
        assertEquals(List.of("Estudiante", "Docente", "Administrativo", "Contratista"), captor.getAllValues().get(0).vinculos());
        assertEquals(List.of("Estudiante", "Contratista"), captor.getAllValues().get(1).vinculos());
    }

    @Test
    void agruparFuncionarios_unePorVinculoPeroNoCambiaLosTotales() {
        when(gateway.atenciones(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("Recreativo", "Natacion", "Estudiante", "M", 10, 0), fila("Recreativo", "Natacion", "Docente", "F", 5, 0),
                fila("Recreativo", "Natacion", "Administrativo", "M", 3, 0), fila("Recreativo", "Natacion", "Contratista", "M", 2, 0)));

        ReporteMensual agrupado = servicio.mensual(2026, 10, null, null, null, null, null, null, true, null, null, null);
        ReporteMensual normal = reporte();

        assertEquals(List.of("Estudiante", "Funcionarios"), agrupado.porVinculo().stream().map(PorVinculo::vinculo).toList());
        assertEquals(10, agrupado.porVinculo().get(1).atenciones());
        assertEquals(20, agrupado.porVinculo().stream().mapToLong(PorVinculo::atenciones).sum());
        assertEquals(normal.totales(), agrupado.totales());
    }

    // ── Filtros y validaciones ────────────────────────────────────────────────

    @Test
    void filtrosVacios_seTratanComoSinFiltro_yLaModalidadSeNormaliza() {
        servicio.mensual(2026, 10, "  ", " SEMILLERO ", " ", null, "", "", false, null, null, null);

        ArgumentCaptor<ConsultaReporte> captor = ArgumentCaptor.forClass(ConsultaReporte.class);
        verify(gateway).atenciones(captor.capture());
        ConsultaReporte c = captor.getValue();
        assertNull(c.disciplina());
        assertEquals("semillero", c.modalidad());
        assertNull(c.publico());
        assertNull(c.genero());
        assertNull(c.facultad());
    }

    @Test
    void elMesDefineElRango_yDiciembreCierraEnEneroDelAnioSiguiente() {
        servicio.mensual(2026, 12, null, null, null, null, null, null, false, null, null, null);

        ArgumentCaptor<ConsultaReporte> captor = ArgumentCaptor.forClass(ConsultaReporte.class);
        verify(gateway).atenciones(captor.capture());
        assertEquals(LocalDate.of(2026, 12, 1), captor.getValue().inicio());
        assertEquals(LocalDate.of(2027, 1, 1), captor.getValue().finExclusivo());
        assertEquals(LocalDate.of(2026, 11, 19), captor.getValue().hoy());
    }

    @Test
    void parametrosInvalidos_seRechazanConDatosInvalidos() {
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.mensual(2026, 0, null, null, null, null, null, null, false, null, null, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.mensual(2026, 13, null, null, null, null, null, null, false, null, null, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.mensual(1999, 5, null, null, null, null, null, null, false, null, null, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.mensual(2026, 5, null, null, "TODOS", null, null, null, false, null, null, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.mensual(2026, 5, null, null, null, null, "X", null, false, null, null, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.mensual(2026, 5, null, null, null, List.of("Jefe"), null, null, false, null, null, null));
    }

    @Test
    void generoYPublico_seAceptanSinImportarLasMayusculas() {
        servicio.mensual(2026, 10, null, null, "mixto", null, "f", null, false, null, null, null);

        ArgumentCaptor<ConsultaReporte> captor = ArgumentCaptor.forClass(ConsultaReporte.class);
        verify(gateway).atenciones(captor.capture());
        assertEquals("MIXTO", captor.getValue().publico());
        assertEquals("F", captor.getValue().genero());
    }

    // ── Filtro por curso puntual y por programa ─────────────────────────────────

    @Test
    void categoriaYCurso_llegaJuntosAlGateway() {
        servicio.mensual(2026, 10, null, null, null, null, null, null, false, "Recreativo", "Natacion", null);

        ArgumentCaptor<ConsultaReporte> captor = ArgumentCaptor.forClass(ConsultaReporte.class);
        verify(gateway).atenciones(captor.capture());
        assertEquals("Recreativo", captor.getValue().categoriaCurso());
        assertEquals("Natacion", captor.getValue().curso());
    }

    @Test
    void categoriaOCursoSoloUno_sinElOtro_esInvalido() {
        assertThrows(DatosInvalidosExcepcion.class,
                () -> servicio.mensual(2026, 10, null, null, null, null, null, null, false, "Recreativo", null, null));
        assertThrows(DatosInvalidosExcepcion.class,
                () -> servicio.mensual(2026, 10, null, null, null, null, null, null, false, null, "Natacion", null));
    }

    @Test
    void cursoQueNoEncajaConLosDemasFiltros_daResultadoVacio_noError() {
        // El gateway (mockeado) simplemente no devuelve filas para una combinacion que no existe: no hay excepcion.
        ReporteMensual r = servicio.mensual(2026, 10, null, null, null, null, null, null, false, "Inexistente", "Curso raro", null);

        assertTrue(r.filas().isEmpty());
    }

    @Test
    void programa_llegaAlGateway() {
        servicio.mensual(2026, 10, null, null, null, null, null, null, false, null, null, "Ingenieria de Sistemas");

        ArgumentCaptor<ConsultaReporte> captor = ArgumentCaptor.forClass(ConsultaReporte.class);
        verify(gateway).atenciones(captor.capture());
        assertEquals("Ingenieria de Sistemas", captor.getValue().programa());
    }

    // ── Detalle por deporte (A4) ─────────────────────────────────────────────────

    @Test
    void detallePorDeporte_agrupaCursosPorDeporteConSuSubtotal() {
        when(gateway.inscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("Recreativo", "Natacion", "Estudiante", "M", 4, 0), fila("Recreativo", "Natacion", "Estudiante", "F", 6, 0),
                fila("Semillero", "Futbol", "Estudiante", "M", 3, 0)));

        ReporteMensual r = reporte();

        assertEquals(1, r.detallePorDeporte().size(), "las dos categorias comparten el mismo deporte en la fixture (Voleibol)");
        DetalleDeporte voleibol = r.detallePorDeporte().stream().filter(d -> d.deporte().equals("Voleibol")).findFirst().orElseThrow();
        assertEquals(2, voleibol.cursos().size());
        FilaCurso natacion = voleibol.cursos().stream().filter(c -> c.curso().equals("Natacion")).findFirst().orElseThrow();
        assertEquals("Recreativo", natacion.categoria());
        assertEquals(4, natacion.inscritos().hombres());
        assertEquals(6, natacion.inscritos().mujeres());
        assertEquals(10, natacion.inscritos().total());
        assertEquals(13, voleibol.subtotal().inscritos().total(), "el subtotal es la suma de sus cursos (Natacion + Futbol)");
    }

    @Test
    void sexoNuloUOtro_seCuentaComoSinDato_enDetallePorDeporteYTotalGeneral() {
        when(gateway.inscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("Recreativo", "Natacion", "Estudiante", "M", 4, 0), fila("Recreativo", "Natacion", "Estudiante", null, 1, 0),
                fila("Recreativo", "Natacion", "Estudiante", "OTRO", 2, 0)));

        ReporteMensual r = reporte();

        FilaCurso natacion = r.detallePorDeporte().get(0).cursos().get(0);
        assertEquals(4, natacion.inscritos().hombres());
        assertEquals(3, natacion.inscritos().sinDato(), "sexo nulo (1) + sexo distinto de M/F (2)");
        assertEquals(7, natacion.inscritos().total(), "total = hombres + mujeres + sinDato");
        assertEquals(3, r.totalGeneral().inscritos().sinDato());
        assertEquals(7, r.totalGeneral().inscritos().total());
        // El bloque de filas/totales existente (contrato previo) sigue ignorando el sexo sin dato: no se modifico su calculo.
        assertEquals(4, r.totales().inscritosTotal());
    }

    @Test
    void unaPersonaEnDosCursosDelMismoDeporte_sumaDosVecesEnSubtotal_peroPersonasDistintasNoEsAditivo() {
        when(gateway.inscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("Recreativo", "Natacion", "Estudiante", "M", 1, 0), fila("Semillero", "Buceo", "Estudiante", "M", 1, 0)));
        when(gateway.personasDistintasInscritasPorDeporte(org.mockito.ArgumentMatchers.any())).thenReturn(Map.of("Voleibol", 1L));

        ReporteMensual r = reporte();

        DetalleDeporte voleibol = r.detallePorDeporte().get(0);
        assertEquals(2, voleibol.subtotal().inscritos().total(), "la misma persona en dos cursos del deporte suma dos veces");
        assertEquals(1, voleibol.subtotal().personasDistintasInscritas(), "pero es una sola persona distinta");
    }

    // ── Inscritos por vinculo ───────────────────────────────────────────────────

    private static String texto(List<ReporteMensual.InscritosVinculo> lista) {
        return lista.stream().map(v -> v.vinculo() + "=" + v.inscritos()).collect(java.util.stream.Collectors.joining(","));
    }

    @Test
    void inscritosPorVinculo_siempreLosCuatroVinculosEnOrdenFijo_conCeros() {
        when(gateway.inscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("Recreativo", "Natacion", "Contratista", "M", 2, 0), fila("Recreativo", "Natacion", "Estudiante", "F", 3, 0),
                fila("Recreativo", "Natacion", "Contratista", "F", 1, 0), fila("Recreativo", "Buceo", "Docente", "M", 4, 0)));

        ReporteMensual r = reporte();

        DetalleDeporte d = r.detallePorDeporte().get(0);
        FilaCurso natacion = d.cursos().stream().filter(c -> c.curso().equals("Natacion")).findFirst().orElseThrow();
        FilaCurso buceo = d.cursos().stream().filter(c -> c.curso().equals("Buceo")).findFirst().orElseThrow();
        assertEquals("Estudiante=3,Docente=0,Administrativo=0,Contratista=3", texto(natacion.inscritosPorVinculo()));
        assertEquals("Estudiante=0,Docente=4,Administrativo=0,Contratista=0", texto(buceo.inscritosPorVinculo()));
        assertEquals("Estudiante=3,Docente=4,Administrativo=0,Contratista=3", texto(d.subtotal().inscritosPorVinculo()));
        assertEquals("Estudiante=3,Docente=4,Administrativo=0,Contratista=3", texto(r.totalGeneral().inscritosPorVinculo()));
        assertEquals(natacion.inscritos().total(), natacion.inscritosPorVinculo().stream().mapToLong(ReporteMensual.InscritosVinculo::inscritos).sum());
    }

    @Test
    void inscritosPorVinculo_sinInscritos_devuelveLasCuatroColumnasEnCero() {
        when(gateway.atenciones(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(fila("Recreativo", "Natacion", "Estudiante", "M", 1, 0)));

        ReporteMensual r = reporte();

        assertEquals("Estudiante=0,Docente=0,Administrativo=0,Contratista=0", texto(r.detallePorDeporte().get(0).cursos().get(0).inscritosPorVinculo()));
        assertEquals("Estudiante=0,Docente=0,Administrativo=0,Contratista=0", texto(r.totalGeneral().inscritosPorVinculo()));
    }

    @Test
    void inscritosPorVinculo_agruparFuncionarios_unaSolaEntradaFuncionarios() {
        when(gateway.inscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("Recreativo", "Natacion", "Estudiante", "M", 2, 0), fila("Recreativo", "Natacion", "Docente", "M", 1, 0),
                fila("Recreativo", "Natacion", "Administrativo", "F", 2, 0), fila("Recreativo", "Natacion", "Contratista", "F", 3, 0)));

        ReporteMensual r = servicio.mensual(2026, 10, null, null, null, null, null, null, true, null, null, null);

        assertEquals("Estudiante=2,Funcionarios=6", texto(r.detallePorDeporte().get(0).cursos().get(0).inscritosPorVinculo()));
        assertEquals("Estudiante=2,Funcionarios=6", texto(r.detallePorDeporte().get(0).subtotal().inscritosPorVinculo()));
        assertEquals("Estudiante=2,Funcionarios=6", texto(r.totalGeneral().inscritosPorVinculo()));
    }

    @Test
    void inscritosPorVinculo_vinculoNuloODesconocido_vaAlFinalComoSinVinculo_yLaSumaConcilia() {
        when(gateway.inscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("Recreativo", "Natacion", "Estudiante", "M", 2, 0), fila("Recreativo", "Natacion", null, "F", 1, 0),
                fila("Recreativo", "Natacion", "Egresado", "M", 2, 0)));

        ReporteMensual r = reporte();

        FilaCurso natacion = r.detallePorDeporte().get(0).cursos().get(0);
        assertEquals("Estudiante=2,Docente=0,Administrativo=0,Contratista=0,Sin v\u00ednculo=3", texto(natacion.inscritosPorVinculo()));
        assertEquals(5, natacion.inscritos().total());
        assertEquals("Estudiante=2,Docente=0,Administrativo=0,Contratista=0,Sin v\u00ednculo=3", texto(r.totalGeneral().inscritosPorVinculo()));
    }

    @Test
    void inscritosPorVinculo_unaPersonaEnDosCursosDelMismoDeporte_subtotalEsLaSumaDeLasFilas() {
        when(gateway.inscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                fila("Recreativo", "Natacion", "Estudiante", "M", 1, 0), fila("Semillero", "Buceo", "Estudiante", "M", 1, 0)));

        ReporteMensual r = reporte();

        assertEquals("Estudiante=2,Docente=0,Administrativo=0,Contratista=0", texto(r.detallePorDeporte().get(0).subtotal().inscritosPorVinculo()));
    }

    @Test
    void cursoSinDeporteAsignado_vaEnSinDeporte() {
        when(gateway.atenciones(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                new FilaCrudaReporte("Recreativo", "Ajedrez", null, "MIXTO", "Estudiante", "M", 1, 0)));

        ReporteMensual r = reporte();

        assertEquals(ReporteServicio.SIN_DEPORTE, r.detallePorDeporte().get(0).deporte());
    }

    // ── Opciones ──────────────────────────────────────────────────────────────

    @Test
    void opciones_normalizaYDeduplicaModalidades_yDaElPrimerMesConDatos() {
        when(gateway.primeraFechaConDatos()).thenReturn(LocalDate.of(2026, 10, 5));
        when(gateway.ultimaFechaConDatos()).thenReturn(LocalDate.of(2026, 11, 12));
        when(gateway.modalidades()).thenReturn(List.of("seleccionado ", "Recreativo", "RECREATIVO", "Semillero"));
        when(gateway.disciplinas()).thenReturn(List.of("Futbol", "Voleibol"));
        when(gateway.facultades()).thenReturn(List.of("Ingenieria"));

        OpcionesReporte o = servicio.opciones(null, null, null, null);

        assertEquals("2026-10", o.primerMes());
        assertEquals("2026-11", o.ultimoMes());
        assertEquals(List.of("Recreativo", "Seleccionado", "Semillero"), o.modalidades());
        assertEquals(List.of("ESTUDIANTE", "FUNCIONARIO", "MIXTO"), o.publicos());
        assertEquals(List.of("Futbol", "Voleibol"), o.disciplinas());
    }

    @Test
    void opciones_sinDatos_primerMesNulo() {
        when(gateway.primeraFechaConDatos()).thenReturn(null);
        when(gateway.ultimaFechaConDatos()).thenReturn(null);

        OpcionesReporte o = servicio.opciones(null, null, null, null);

        assertNull(o.primerMes());
        assertNull(o.ultimoMes());
    }

    @Test
    void opciones_sinAnioNiMes_usaElMesActualDelReloj() {
        servicio.opciones(null, null, null, null);

        verify(gateway).cursosConActividad(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 1), null, null);
    }

    @Test
    void opciones_conAnioYMes_pasaElRangoYLosFiltrosAlGateway() {
        when(gateway.cursosConActividad(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 11, 1), "Voleibol", "Recreativo"))
                .thenReturn(List.of(new co.edu.unicauca.deporteParaTodos.dominio.modelo.CursoConActividad("Recreativo", "Natacion",
                        "Voleibol", "MIXTO")));

        OpcionesReporte o = servicio.opciones(2026, 10, "Voleibol", "Recreativo");

        assertEquals(1, o.cursos().size());
        assertEquals("Natacion", o.cursos().get(0).curso());
    }

    @Test
    void opciones_soloAnioOSoloMes_esInvalido() {
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.opciones(2026, null, null, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.opciones(null, 10, null, null));
    }

    @Test
    void relojFijo_esElDeBogota() {
        assertEquals(Instant.parse("2026-11-19T05:00:00Z"), LocalDate.of(2026, 11, 19).atStartOfDay(BOGOTA).toInstant());
    }

    // ── Tendencia mensual ───────────────────────────────────────────────────

    @Test
    void tendencia_mesesFueraDeRango_esInvalido() {
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.tendencia(2026, 10, 1, null, null, null, null, null, null, null, null, null));
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.tendencia(2026, 10, 13, null, null, null, null, null, null, null, null, null));
    }

    @Test
    void tendencia_mesesEnLosLimites_2y12_noLanzan() {
        when(gateway.tendenciaInscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(gateway.tendenciaAtenciones(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(gateway.tendenciaPersonasDistintasInscritas(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(gateway.tendenciaPersonasDistintasAtendidas(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());

        TendenciaReporte dos = servicio.tendencia(2026, 10, 2, null, null, null, null, null, null, null, null, null);
        TendenciaReporte doce = servicio.tendencia(2026, 10, 12, null, null, null, null, null, null, null, null, null);

        assertEquals(2, dos.meses().size());
        assertEquals(12, doce.meses().size());
    }

    @Test
    void tendencia_porDefecto_sinMesesExplicito_elServicioNoDecideElDefecto() {
        // El valor por defecto (6) lo fija el @RequestParam del controlador; el servicio solo valida el rango [2,12].
        assertThrows(DatosInvalidosExcepcion.class, () -> servicio.tendencia(2026, 10, 0, null, null, null, null, null, null, null, null, null));
    }

    @Test
    void tendencia_cruceDeAnio_eneroConTresMeses_incluyeNoviembreYDiciembreDelAnioAnterior() {
        when(gateway.tendenciaInscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(gateway.tendenciaAtenciones(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(gateway.tendenciaPersonasDistintasInscritas(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(gateway.tendenciaPersonasDistintasAtendidas(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        ArgumentCaptor<ConsultaTendencia> captor = ArgumentCaptor.forClass(ConsultaTendencia.class);

        TendenciaReporte r = servicio.tendencia(2026, 1, 3, null, null, null, null, null, null, null, null, null);

        verify(gateway).tendenciaInscritos(captor.capture());
        List<RangoMes> meses = captor.getValue().meses();
        assertEquals(3, meses.size());
        assertEquals(new RangoMes(2025, 11, LocalDate.of(2025, 11, 1), LocalDate.of(2025, 12, 1)), meses.get(0));
        assertEquals(new RangoMes(2025, 12, LocalDate.of(2025, 12, 1), LocalDate.of(2026, 1, 1)), meses.get(1));
        assertEquals(new RangoMes(2026, 1, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 1)), meses.get(2));
        // La respuesta sigue el mismo orden: del mas antiguo al mas reciente.
        assertEquals(2025, r.meses().get(0).anio());
        assertEquals(11, r.meses().get(0).mes());
        assertEquals(2026, r.meses().get(2).anio());
        assertEquals(1, r.meses().get(2).mes());
    }

    @Test
    void tendencia_serieConHuecos_elMesSinDatosSaleEnCeros_yLosDemasConservanSusCifras() {
        when(gateway.tendenciaInscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(
                new FilaCrudaMes(2026, 8, "M", 3), new FilaCrudaMes(2026, 8, "F", 2), new FilaCrudaMes(2026, 10, "M", 1)));
        when(gateway.tendenciaAtenciones(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(new FilaCrudaMes(2026, 10, "F", 4)));
        when(gateway.tendenciaPersonasDistintasInscritas(org.mockito.ArgumentMatchers.any()))
                .thenReturn(List.of(new ConteoMes(2026, 8, 5), new ConteoMes(2026, 10, 1)));
        when(gateway.tendenciaPersonasDistintasAtendidas(org.mockito.ArgumentMatchers.any())).thenReturn(List.of(new ConteoMes(2026, 10, 1)));

        TendenciaReporte r = servicio.tendencia(2026, 10, 3, null, null, null, null, null, null, null, null, null);

        assertEquals(3, r.meses().size());
        TendenciaReporte.Mes agosto = r.meses().get(0);
        TendenciaReporte.Mes septiembre = r.meses().get(1);
        TendenciaReporte.Mes octubre = r.meses().get(2);
        assertEquals(8, agosto.mes());
        assertEquals(3, agosto.inscritos().hombres());
        assertEquals(2, agosto.inscritos().mujeres());
        assertEquals(0, agosto.inscritos().sinDato());
        assertEquals(5, agosto.inscritos().total());
        assertEquals(0, agosto.atenciones().total());
        assertEquals(5, agosto.personasDistintasInscritas());
        assertEquals(0, agosto.personasDistintasAtendidas());
        // Setiembre no tiene ningun dato: sale con todo en cero, no se omite de la serie.
        assertEquals(9, septiembre.mes());
        assertEquals(0, septiembre.inscritos().total());
        assertEquals(0, septiembre.atenciones().total());
        assertEquals(0, septiembre.personasDistintasInscritas());
        assertEquals(0, septiembre.personasDistintasAtendidas());
        assertEquals(10, octubre.mes());
        assertEquals(1, octubre.inscritos().total());
        assertEquals(4, octubre.atenciones().total());
        assertEquals(1, octubre.personasDistintasInscritas());
        assertEquals(1, octubre.personasDistintasAtendidas());
    }

    @Test
    void tendencia_pasaLosFiltrosYaNormalizadosAlGateway() {
        when(gateway.tendenciaInscritos(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(gateway.tendenciaAtenciones(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(gateway.tendenciaPersonasDistintasInscritas(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        when(gateway.tendenciaPersonasDistintasAtendidas(org.mockito.ArgumentMatchers.any())).thenReturn(List.of());
        ArgumentCaptor<ConsultaTendencia> captor = ArgumentCaptor.forClass(ConsultaTendencia.class);

        servicio.tendencia(2026, 10, 2, "Voleibol", "  SEMILLERO  ", "mixto", List.of("Docente"), "f", "Ingenieria",
                "Recreativo", "Natacion", "Ingenieria de Sistemas");

        verify(gateway).tendenciaInscritos(captor.capture());
        ConsultaTendencia c = captor.getValue();
        assertEquals("Voleibol", c.disciplina());
        assertEquals("semillero", c.modalidad());
        assertEquals("MIXTO", c.publico());
        assertEquals(List.of("Docente"), c.vinculos());
        assertEquals("F", c.genero());
        assertEquals("Ingenieria", c.facultad());
        assertEquals("Recreativo", c.categoriaCurso());
        assertEquals("Natacion", c.curso());
        assertEquals("Ingenieria de Sistemas", c.programa());
    }
}
