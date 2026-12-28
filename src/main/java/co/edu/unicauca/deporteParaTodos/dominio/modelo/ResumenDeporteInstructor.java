package co.edu.unicauca.deporteParaTodos.dominio.modelo;

import java.util.List;

/**
 * Resumen mensual por deporte e instructor (estructura del informe oficial de la coordinacion). Solo cifras agregadas: del
 * instructor se devuelve unicamente el nombre (nunca su identificador ni su correo).
 *
 * Reglas: las inscripciones y las asistencias se atribuyen al instructor del GRUPO. Asistentes = personas distintas con al menos una
 * asistencia PRESENTE en el mes (hombres + mujeres = total). Los subtotales y el total general son la suma de las filas: una persona
 * que asiste con dos instructores cuenta una vez en cada uno.
 */
public record ResumenDeporteInstructor(int anio, int mes, ReporteMensual.Filtros filtros, List<Fila> filas,
        List<SubtotalDeporte> subtotalesPorDeporte, Totales totales, Calidad calidad, List<String> noDisponible) {

    public static final String SIN_DEPORTE = "Sin deporte";
    public static final String SIN_INSTRUCTOR = "Sin instructor";

    /** Hombres, mujeres y total (el total es siempre hombres + mujeres). */
    public record Conteo(long hombres, long mujeres, long total) {
    }

    /** Inscritos y asistentes de un vinculo (Estudiante, Docente, Administrativo, Contratista). */
    public record PorVinculo(String vinculo, long inscritos, long asistentes) {
    }

    public record Fila(String deporte, String instructor, long cursosOfertados, Conteo inscritos, Conteo atenciones,
            Conteo asistentes, List<PorVinculo> porVinculo) {
    }

    public record SubtotalDeporte(String deporte, long cursosOfertados, Conteo inscritos, Conteo atenciones, Conteo asistentes,
            List<PorVinculo> porVinculo) {
    }

    public record Totales(long cursosOfertados, Conteo inscritos, Conteo atenciones, Conteo asistentes, List<PorVinculo> porVinculo) {
    }

    /** clasesDeOtroInstructor: clases del mes dictadas por alguien distinto al instructor del grupo (no se usan en el resumen). */
    public record Calidad(long clasesDeOtroInstructor) {
    }
}
