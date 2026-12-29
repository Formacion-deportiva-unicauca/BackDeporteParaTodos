package co.edu.unicauca.deporteParaTodos.dominio.modelo;

import java.util.List;

/**
 * Resumen mensual por deporte e instructor (estructura del informe oficial de la coordinacion). Solo cifras agregadas: del
 * instructor se devuelve unicamente el nombre (nunca su identificador ni su correo).
 *
 * Reglas: las inscripciones y las asistencias se atribuyen al instructor del GRUPO. Asistentes = personas distintas con al menos una
 * asistencia PRESENTE en el mes (hombres + mujeres = total). Los subtotales y el total general ({@code totales}) son la suma de las
 * filas (deporte+instructor): una persona que asiste con dos instructores cuenta una vez en cada uno.
 *
 * {@code porInstructor} agrupa esas mismas filas por la identidad real del instructor (nunca por el texto del nombre), para que el
 * frontend muestre una fila por instructor con sus deportes desplegables. cursosOfertados/inscritos/atenciones de cada instructor son
 * la suma exacta de sus deportes; asistentes es personas distintas del instructor en TODOS sus deportes (una persona que asiste con el
 * mismo instructor en dos deportes cuenta una sola vez, a diferencia de la suma por deporte). totalGeneralPorInstructor usa la misma
 * semantica que totales: suma de las filas de porInstructor, asi que una persona que asiste con dos instructores distintos sigue
 * contando una vez por cada uno.
 */
public record ResumenDeporteInstructor(int anio, int mes, ReporteMensual.Filtros filtros, List<Fila> filas,
        List<SubtotalDeporte> subtotalesPorDeporte, Totales totales, Calidad calidad, List<String> noDisponible,
        List<PorInstructor> porInstructor, Totales totalGeneralPorInstructor) {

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

    /** Un instructor con sus deportes agrupados: cursosOfertados/inscritos/atenciones son la suma exacta de {@code deportes}; asistentes
     * es personas distintas del instructor en todos sus deportes (no es la suma, puede ser menor). */
    public record PorInstructor(String instructor, long cursosOfertados, Conteo inscritos, Conteo atenciones, Conteo asistentes,
            List<PorVinculo> porVinculo, List<Fila> deportes) {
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
