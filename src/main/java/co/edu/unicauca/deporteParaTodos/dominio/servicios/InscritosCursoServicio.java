package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import org.springframework.stereotype.Service;

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IInscritosCursoServicio;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IGrupoGateway;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IHorarioGateway;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IInscritosCursoGateway;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.DatosInvalidosExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.NoExisteExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.CruceHorarios;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.CursoConActividad;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaPersonaInscrita;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Grupo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.Horario;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.InscritosCurso;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.InscritosCurso.CursoInfo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.InscritosCurso.GrupoInfo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.InscritosCurso.Persona;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.InscritosCurso.Resumen;

/**
 * Listado de inscritos de un curso (solo Coordinador, lo exige el endpoint). Reutiliza los gateways existentes de curso,
 * grupo y horario (misma logica de "disponible" que el resto de la aplicacion); solo la consulta de personas es nueva.
 */
@Service
public class InscritosCursoServicio implements IInscritosCursoServicio {

    private static final int ANIO_MINIMO = 2000;
    private static final int ANIO_MAXIMO = 2100;

    /** En minuscula: en una lista de dias en espanol solo el primero se capitaliza (se hace al final, sobre toda la frase). */
    private static final Map<String, String> NOMBRE_DIA = Map.of(
            "LUNES", "lunes", "MARTES", "martes", "MIERCOLES", "miércoles", "JUEVES", "jueves",
            "VIERNES", "viernes", "SABADO", "sábado", "DOMINGO", "domingo");
    private static final List<String> ORDEN_DIAS = List.of(
            "LUNES", "MARTES", "MIERCOLES", "JUEVES", "VIERNES", "SABADO", "DOMINGO");
    private static final DateTimeFormatter HORA_ES = DateTimeFormatter.ofPattern("h:mm a", Locale.forLanguageTag("es"));

    private final IGrupoGateway grupoGateway;
    private final IHorarioGateway horarioGateway;
    private final IInscritosCursoGateway gateway;

    public InscritosCursoServicio(IGrupoGateway grupoGateway, IHorarioGateway horarioGateway, IInscritosCursoGateway gateway) {
        this.grupoGateway = grupoGateway;
        this.horarioGateway = horarioGateway;
        this.gateway = gateway;
    }

    @Override
    public InscritosCurso inscritos(String categoria, String curso, int anio, int mes, Long grpAnio, Long grpIterable) {
        if (anio < ANIO_MINIMO || anio > ANIO_MAXIMO) {
            throw new DatosInvalidosExcepcion("El anio debe estar entre " + ANIO_MINIMO + " y " + ANIO_MAXIMO);
        }
        if (mes < 1 || mes > 12) {
            throw new DatosInvalidosExcepcion("El mes debe estar entre 1 y 12");
        }
        if ((grpAnio == null) != (grpIterable == null)) {
            throw new DatosInvalidosExcepcion("grpAnio y grpIterable deben enviarse juntos, nunca uno solo");
        }

        CursoConActividad datosCurso = resolverCursoOFallar(categoria, curso);
        List<Grupo> gruposDisponibles = grupoGateway.obtenerGruposDeCurso(datosCurso.categoria(), datosCurso.curso());
        if (grpAnio != null && gruposDisponibles.stream().noneMatch(g -> g.getAnio() == grpAnio && g.getIterable() == grpIterable)) {
            throw new NoExisteExcepcion("El grupo no existe o no pertenece a este curso");
        }

        List<GrupoInfo> grupos = gruposDisponibles.stream()
                .map(g -> new GrupoInfo(g.getAnio(), g.getIterable(), etiquetaGrupo(g.getIterable()),
                        formatearHorario(horarioGateway.listarHorariosPorGrupo(datosCurso.categoria(), datosCurso.curso(), g.getAnio(), g.getIterable()))))
                .toList();

        YearMonth ym = YearMonth.of(anio, mes);
        List<FilaPersonaInscrita> filas = gateway.personas(datosCurso.categoria(), datosCurso.curso(), ym.atDay(1), ym.plusMonths(1).atDay(1),
                grpAnio, grpIterable);

        List<Persona> personas = filas.stream()
                .map(f -> new Persona(f.nombreCompleto(), f.vinculo(), f.programa(), etiquetaGrupo(f.grpIterable()), f.atenciones()))
                .toList();
        long hombres = filas.stream().filter(f -> "M".equals(f.sexo())).count();
        long mujeres = filas.stream().filter(f -> "F".equals(f.sexo())).count();
        long atencionesTotal = filas.stream().mapToLong(FilaPersonaInscrita::atenciones).sum();
        Resumen resumen = new Resumen(filas.size(), atencionesTotal, hombres, mujeres);

        String deporte = datosCurso.deporte() == null || datosCurso.deporte().isBlank() ? ReporteServicio.SIN_DEPORTE : datosCurso.deporte();
        CursoInfo cursoInfo = new CursoInfo(datosCurso.categoria(), datosCurso.curso(), deporte, datosCurso.publico());

        return new InscritosCurso(cursoInfo, grupos, resumen, personas);
    }

    /** Misma etiqueta que ve el usuario en el resto de la aplicacion: el iterable 1 se llama "Grupo A", el 2 "Grupo B", etc. */
    private static String etiquetaGrupo(long iterable) {
        return "Grupo " + CruceHorarios.letraDeIterable((int) iterable);
    }

    private CursoConActividad resolverCursoOFallar(String categoria, String curso) {
        Optional<CursoConActividad> datos = gateway.resolverCurso(categoria, curso);
        return datos.orElseThrow(() -> new NoExisteExcepcion("No existe el curso " + curso + " en la categoria " + categoria));
    }

    /** "Lunes y miercoles 4:00 p. m." (dias distintos, en orden de semana; la hora es la del primer dia). Null si no tiene horario. */
    private static String formatearHorario(List<Horario> horarios) {
        if (horarios == null || horarios.isEmpty()) {
            return null;
        }
        List<Horario> ordenados = horarios.stream()
                .sorted(Comparator.comparingInt(h -> indiceDia(h.getDia())))
                .toList();
        List<String> dias = ordenados.stream().map(h -> NOMBRE_DIA.getOrDefault(h.getDia(), h.getDia())).distinct().toList();
        String listaDias = unirConY(dias);
        String capitalizada = listaDias.substring(0, 1).toUpperCase(Locale.ROOT) + listaDias.substring(1);
        return capitalizada + " " + formatearHora(ordenados.get(0).getHoraInicio());
    }

    private static int indiceDia(String dia) {
        int i = ORDEN_DIAS.indexOf(dia);
        return i < 0 ? ORDEN_DIAS.size() : i;
    }

    private static String unirConY(List<String> items) {
        if (items.size() == 1) {
            return items.get(0);
        }
        return String.join(", ", items.subList(0, items.size() - 1)) + " y " + items.get(items.size() - 1);
    }

    private static String formatearHora(String horaInicio) {
        return LocalTime.parse(horaInicio).format(HORA_ES);
    }
}
