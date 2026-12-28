package co.edu.unicauca.deporteParaTodos.dominio.modelo;

import java.util.List;

/**
 * Reporte mensual de estadisticas (solo cifras agregadas, sin datos personales).
 *
 * Atencion = una asistencia PRESENTE de una persona a una sesion (clase) del mes. Inscritos = inscripciones INSCRITO (sin lista de
 * espera) vigentes en algun momento del mes. Las personas distintas NO son aditivas: se calculan con una consulta aparte.
 */
public record ReporteMensual(int anio, int mes, Filtros filtros, List<Fila> filas, Totales totales,
        List<PorVinculo> porVinculo, Calidad calidad, List<DetalleDeporte> detallePorDeporte, ConteoTotalGeneral totalGeneral) {

    /** Filtros aplicados (ya normalizados). categoriaCurso y curso siempre van juntos (o ninguno); identifican un curso puntual. */
    public record Filtros(String disciplina, String modalidad, String publico, List<String> vinculos, String genero,
            String facultad, boolean agruparFuncionarios, String categoriaCurso, String curso, String programa) {
    }

    /** Una fila por curso (con su modalidad ya normalizada). */
    public record Fila(String modalidad, String curso, String disciplina, String publico,
            long inscritosHombres, long inscritosMujeres, long inscritosTotal,
            long atencionesHombres, long atencionesMujeres, long atencionesTotal) {
    }

    /** Totales: la suma exacta de las filas, mas las personas distintas (consulta separada). */
    public record Totales(long inscritosHombres, long inscritosMujeres, long inscritosTotal,
            long atencionesHombres, long atencionesMujeres, long atencionesTotal,
            long personasDistintasInscritas, long personasDistintasAtendidas) {
    }

    /** Distribucion por vinculo (o "Funcionarios" cuando se agrupan Docente, Administrativo y Contratista). */
    public record PorVinculo(String vinculo, long inscritos, long atenciones) {
    }

    /** Calidad de datos del mes: clases sin confirmar y atenciones de personas sin inscripcion INSCRITO en ese grupo. */
    public record Calidad(long clasesSinConfirmar, long atencionesSinInscripcion) {
    }

    /** Hombres, mujeres, sinDato (sexo nulo o distinto de M/F) y total = la suma de los tres. */
    public record ConteoGenero(long hombres, long mujeres, long sinDato, long total) {
    }

    /** Una fila por curso dentro de un deporte. categoria y curso identifican el curso puntual (ver ConsultaReporte). */
    public record FilaCurso(String categoria, String curso, String publico, ConteoGenero inscritos, ConteoGenero atenciones,
            List<InscritosVinculo> inscritosPorVinculo) {
    }

    /** Inscritos de un vinculo (o "Funcionarios" / "Sin vinculo"); mismo criterio que ConteoGenero.total de inscritos. */
    public record InscritosVinculo(String vinculo, long inscritos) {
    }

    /**
     * Subtotal de un deporte: inscritos y atenciones son la SUMA de las filas (una persona en dos cursos del mismo deporte
     * cuenta dos veces); personasDistintasInscritas/Atendidas salen de una consulta aparte (no son aditivas).
     */
    public record SubtotalDeporte(ConteoGenero inscritos, ConteoGenero atenciones, long personasDistintasInscritas,
            long personasDistintasAtendidas, List<InscritosVinculo> inscritosPorVinculo) {
    }

    /** Detalle por deporte: sus cursos con actividad en el mes y el subtotal del deporte. */
    public record DetalleDeporte(String deporte, List<FilaCurso> cursos, SubtotalDeporte subtotal) {
    }

    /** Total general: la suma de los subtotales de todos los deportes (respeta los filtros vigentes). */
    public record ConteoTotalGeneral(ConteoGenero inscritos, ConteoGenero atenciones, long personasDistintasInscritas,
            long personasDistintasAtendidas, List<InscritosVinculo> inscritosPorVinculo) {
    }
}
