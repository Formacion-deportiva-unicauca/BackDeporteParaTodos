package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import java.text.Collator;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IResumenReporteServicio;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IResumenReporteGateway;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.AsistenciaInstructor;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConsultaReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaCrudaResumen;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.OfertaInstructor;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.Filtros;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor.Calidad;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor.Conteo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor.Fila;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor.PorInstructor;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor.PorVinculo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor.SubtotalDeporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor.Totales;

/**
 * Resumen mensual por deporte e instructor (solo Coordinador, lo exige el endpoint). Reutiliza la validacion y las reglas del reporte
 * mensual; las filas se arman con conteos granulares (deporte, instructor del grupo, vinculo y genero), asi hombres + mujeres y la
 * suma por vinculo concilian siempre con el total de cada fila.
 */
@Service
public class ResumenReporteServicio implements IResumenReporteServicio {

    /** Datos que el informe oficial pide y que la base aun no guarda: se declaran, no se rellenan con ceros. */
    static final List<String> NO_DISPONIBLE = List.of("familiares", "postgrado", "tipoVinculacionInstructor");

    private static final String SIN_NOMBRE = "Instructor sin nombre registrado";

    private final IResumenReporteGateway gateway;
    private final Clock clock;

    public ResumenReporteServicio(IResumenReporteGateway gateway, Clock clock) {
        this.gateway = gateway;
        this.clock = clock;
    }

    @Override
    public ResumenDeporteInstructor resumenDeporteInstructor(int anio, int mes, String disciplina, String modalidad, String publico,
            String genero, String facultad, String categoriaCurso, String curso, String programa) {
        ConsultaReporte consulta = ReporteServicio.prepararConsulta(anio, mes, disciplina, modalidad, publico, null, genero, facultad,
                categoriaCurso, curso, programa, clock);

        Map<ClaveFila, Acumulado> acumulados = new LinkedHashMap<>();
        for (FilaCrudaResumen f : gateway.inscritos(consulta)) {
            acumulados.computeIfAbsent(new ClaveFila(f.deporte(), f.instructorId()), k -> new Acumulado()).sumarInscritos(f);
        }
        for (FilaCrudaResumen f : gateway.atenciones(consulta)) {
            acumulados.computeIfAbsent(new ClaveFila(f.deporte(), f.instructorId()), k -> new Acumulado()).sumarAtenciones(f);
        }
        for (OfertaInstructor o : gateway.cursosOfertados(consulta)) {
            acumulados.computeIfAbsent(new ClaveFila(o.deporte(), o.instructorId()), k -> new Acumulado()).cursos += o.cursos();
        }

        Set<String> ids = new HashSet<>();
        acumulados.keySet().stream().map(ClaveFila::instructorId).filter(id -> id != null).forEach(ids::add);
        Map<String, String> nombres = gateway.nombresInstructores(ids);

        List<FilaOrdenable> ordenables = new ArrayList<>();
        acumulados.forEach((clave, a) -> ordenables.add(new FilaOrdenable(clave.instructorId(),
                new Fila(nombreDeporte(clave.deporte()), nombreInstructor(clave.instructorId(), nombres), a.cursos, a.inscritos(),
                        a.atenciones(), a.asistentes(), a.porVinculo()))));
        Comparator<FilaOrdenable> orden = Comparator.comparing((FilaOrdenable o) -> o.fila().deporte(), COMPARADOR_TEXTO)
                .thenComparing(o -> o.fila().instructor(), COMPARADOR_TEXTO)
                .thenComparing(o -> o.instructorId() == null ? "" : o.instructorId());
        ordenables.sort(orden);
        List<Fila> filas = ordenables.stream().map(FilaOrdenable::fila).toList();

        List<PorInstructor> porInstructor = agruparPorInstructor(ordenables, gateway.asistentesPorInstructor(consulta), nombres);

        Filtros filtros = new Filtros(consulta.disciplina(), consulta.modalidad() == null ? null : ReporteServicio.normalizarModalidad(consulta.modalidad()),
                consulta.publico(), consulta.vinculos(), consulta.genero(), consulta.facultad(), false, consulta.categoriaCurso(),
                consulta.curso(), consulta.programa());
        return new ResumenDeporteInstructor(anio, mes, filtros, filas, subtotales(filas), totales(filas),
                new Calidad(gateway.clasesDeOtroInstructor(consulta)), NO_DISPONIBLE, porInstructor, totalesPorInstructor(porInstructor));
    }

    /**
     * Agrupa las filas (ya calculadas por deporte+instructor) por la identidad real del instructor: cursosOfertados, inscritos y
     * atenciones son la suma exacta de sus deportes; asistentes viene de una consulta aparte que NO agrupa por deporte, para no contar
     * dos veces a quien asiste con el mismo instructor en mas de un deporte. Orden: por nombre, con "Sin instructor" y los instructores
     * sin nombre registrado al final (estos ultimos, al compartir la misma etiqueta, se ordenan entre si por su identificador interno).
     */
    private static List<PorInstructor> agruparPorInstructor(List<FilaOrdenable> ordenables, List<AsistenciaInstructor> asistentesCrudos,
            Map<String, String> nombres) {
        Map<String, List<Fila>> deportesPorInstructor = new LinkedHashMap<>();
        Map<String, Acumulado> acumuladosPorInstructor = new LinkedHashMap<>();
        for (FilaOrdenable o : ordenables) {
            deportesPorInstructor.computeIfAbsent(o.instructorId(), k -> new ArrayList<>()).add(o.fila());
            acumuladosPorInstructor.computeIfAbsent(o.instructorId(), k -> new Acumulado()).sumarFilaSinAsistentes(o.fila());
        }
        for (AsistenciaInstructor a : asistentesCrudos) {
            acumuladosPorInstructor.computeIfAbsent(a.instructorId(), k -> new Acumulado()).sumarAsistentesDistintos(a);
        }

        List<InstructorOrdenable> lista = new ArrayList<>();
        acumuladosPorInstructor.forEach((instructorId, a) -> {
            String nombre = nombreInstructor(instructorId, nombres);
            List<Fila> deportes = deportesPorInstructor.getOrDefault(instructorId, List.of());
            lista.add(new InstructorOrdenable(instructorId, nombre,
                    new PorInstructor(nombre, a.cursos, a.inscritos(), a.atenciones(), a.asistentes(), a.porVinculo(), deportes)));
        });
        Comparator<InstructorOrdenable> orden = Comparator.comparing(InstructorOrdenable::categoriaDeOrden)
                .thenComparing(InstructorOrdenable::nombre, COMPARADOR_TEXTO)
                .thenComparing(o -> o.instructorId() == null ? "" : o.instructorId());
        lista.sort(orden);
        return lista.stream().map(InstructorOrdenable::porInstructor).toList();
    }

    private record InstructorOrdenable(String instructorId, String nombre, PorInstructor porInstructor) {
        /** 0 = instructor con nombre real, 1 = instructor registrado sin nombre, 2 = sin instructor (siempre uno solo, al final). */
        int categoriaDeOrden() {
            if (instructorId == null) {
                return 2;
            }
            return SIN_NOMBRE.equals(nombre) ? 1 : 0;
        }
    }

    private static final Comparator<String> COMPARADOR_TEXTO = comparadorEspanol();

    private static Comparator<String> comparadorEspanol() {
        Collator collator = Collator.getInstance(Locale.forLanguageTag("es"));
        collator.setStrength(Collator.PRIMARY);
        return collator::compare;
    }

    private static String nombreDeporte(String deporte) {
        return deporte == null || deporte.isBlank() ? ResumenDeporteInstructor.SIN_DEPORTE : deporte;
    }

    private static String nombreInstructor(String id, Map<String, String> nombres) {
        if (id == null) {
            return ResumenDeporteInstructor.SIN_INSTRUCTOR;
        }
        String nombre = nombres.get(id);
        return nombre == null || nombre.isBlank() ? SIN_NOMBRE : nombre;
    }

    /** Subtotal por deporte: suma de sus filas (ya vienen ordenadas por deporte). */
    private static List<SubtotalDeporte> subtotales(List<Fila> filas) {
        Map<String, Acumulado> porDeporte = new LinkedHashMap<>();
        for (Fila f : filas) {
            porDeporte.computeIfAbsent(f.deporte(), k -> new Acumulado()).sumarFila(f);
        }
        List<SubtotalDeporte> lista = new ArrayList<>();
        porDeporte.forEach((deporte, a) -> lista.add(new SubtotalDeporte(deporte, a.cursos, a.inscritos(), a.atenciones(), a.asistentes(),
                a.porVinculo())));
        return lista;
    }

    private static Totales totales(List<Fila> filas) {
        Acumulado a = new Acumulado();
        filas.forEach(a::sumarFila);
        return new Totales(a.cursos, a.inscritos(), a.atenciones(), a.asistentes(), a.porVinculo());
    }

    /** Misma semantica que totales(List<Fila>): suma de las filas de porInstructor (una persona en dos instructores cuenta en cada uno). */
    private static Totales totalesPorInstructor(List<PorInstructor> porInstructor) {
        Acumulado a = new Acumulado();
        porInstructor.forEach(a::sumarFila);
        return new Totales(a.cursos, a.inscritos(), a.atenciones(), a.asistentes(), a.porVinculo());
    }

    private record ClaveFila(String deporte, String instructorId) {
    }

    private record FilaOrdenable(String instructorId, Fila fila) {
    }

    /** Suma de conteos de una fila (o de un conjunto de filas): hombres, mujeres y personas por vinculo. */
    private static final class Acumulado {
        long cursos;
        private final long[] inscritos = new long[2];   // hombres, mujeres
        private final long[] atenciones = new long[2];
        private final long[] asistentes = new long[2];
        private final Map<String, long[]> vinculos = new LinkedHashMap<>(); // vinculo -> [inscritos, asistentes]

        Acumulado() {
            ReporteServicio.VINCULOS.forEach(v -> vinculos.put(v, new long[2]));
        }

        void sumarInscritos(FilaCrudaResumen f) {
            if (sumarSexo(inscritos, f.sexo(), f.total())) {
                vinculos.computeIfAbsent(f.vinculo(), k -> new long[2])[0] += f.total();
            }
        }

        void sumarAtenciones(FilaCrudaResumen f) {
            sumarSexo(atenciones, f.sexo(), f.total());
            if (sumarSexo(asistentes, f.sexo(), f.personas())) {
                vinculos.computeIfAbsent(f.vinculo(), k -> new long[2])[1] += f.personas();
            }
        }

        void sumarFila(Fila f) {
            cursos += f.cursosOfertados();
            sumarConteo(inscritos, f.inscritos());
            sumarConteo(atenciones, f.atenciones());
            sumarConteo(asistentes, f.asistentes());
            for (PorVinculo v : f.porVinculo()) {
                long[] n = vinculos.computeIfAbsent(v.vinculo(), k -> new long[2]);
                n[0] += v.inscritos();
                n[1] += v.asistentes();
            }
        }

        void sumarFila(PorInstructor f) {
            cursos += f.cursosOfertados();
            sumarConteo(inscritos, f.inscritos());
            sumarConteo(atenciones, f.atenciones());
            sumarConteo(asistentes, f.asistentes());
            for (PorVinculo v : f.porVinculo()) {
                long[] n = vinculos.computeIfAbsent(v.vinculo(), k -> new long[2]);
                n[0] += v.inscritos();
                n[1] += v.asistentes();
            }
        }

        /** Como sumarFila(Fila), pero sin tocar asistentes: para agrupar por instructor, donde asistentes viene de otra consulta
         * (sumarAsistentesDistintos) que no agrupa por deporte. */
        void sumarFilaSinAsistentes(Fila f) {
            cursos += f.cursosOfertados();
            sumarConteo(inscritos, f.inscritos());
            sumarConteo(atenciones, f.atenciones());
            for (PorVinculo v : f.porVinculo()) {
                vinculos.computeIfAbsent(v.vinculo(), k -> new long[2])[0] += v.inscritos();
            }
        }

        void sumarAsistentesDistintos(AsistenciaInstructor a) {
            if (sumarSexo(asistentes, a.sexo(), a.personas())) {
                vinculos.computeIfAbsent(a.vinculo(), k -> new long[2])[1] += a.personas();
            }
        }

        /** Solo cuentan M y F (el esquema no admite otro valor), asi hombres + mujeres = total y concilia con el vinculo. */
        private static boolean sumarSexo(long[] destino, String sexo, long valor) {
            if ("M".equals(sexo)) {
                destino[0] += valor;
                return true;
            }
            if ("F".equals(sexo)) {
                destino[1] += valor;
                return true;
            }
            return false;
        }

        private static void sumarConteo(long[] destino, Conteo c) {
            destino[0] += c.hombres();
            destino[1] += c.mujeres();
        }

        Conteo inscritos() {
            return conteo(inscritos);
        }

        Conteo atenciones() {
            return conteo(atenciones);
        }

        Conteo asistentes() {
            return conteo(asistentes);
        }

        private static Conteo conteo(long[] v) {
            return new Conteo(v[0], v[1], v[0] + v[1]);
        }

        List<PorVinculo> porVinculo() {
            List<PorVinculo> lista = new ArrayList<>();
            vinculos.forEach((v, n) -> lista.add(new PorVinculo(v, n[0], n[1])));
            return lista;
        }
    }
}
