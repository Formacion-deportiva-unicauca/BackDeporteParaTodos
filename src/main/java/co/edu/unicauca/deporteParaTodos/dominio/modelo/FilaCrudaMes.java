package co.edu.unicauca.deporteParaTodos.dominio.modelo;

/** Resultado granular de la tendencia: un conteo por mes y sexo (sin desglose por curso, a diferencia de FilaCrudaReporte). */
public record FilaCrudaMes(int anio, int mes, String sexo, long total) {
}
