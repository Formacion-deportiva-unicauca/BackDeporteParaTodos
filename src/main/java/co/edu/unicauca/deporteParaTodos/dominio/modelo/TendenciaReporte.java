package co.edu.unicauca.deporteParaTodos.dominio.modelo;

import java.util.List;

/**
 * Tendencia mensual: una serie de meses, del mas antiguo al mas reciente, SIEMPRE con todos los meses pedidos (un mes sin
 * datos sale con ceros, nunca se omite). inscritos y atenciones de cada mes son EXACTAMENTE los mismos numeros que
 * /reportes/mensual devuelve para ese mes con los mismos filtros (ver ReporteMensual); personasDistintas* igual.
 */
public record TendenciaReporte(List<Mes> meses) {

    /** inscritos y atenciones: mismo significado que en ReporteMensual (inscripciones vigentes / asistencias PRESENTE del mes). */
    public record Mes(int anio, int mes, ReporteMensual.ConteoGenero inscritos, ReporteMensual.ConteoGenero atenciones,
            long personasDistintasInscritas, long personasDistintasAtendidas) {
    }
}
