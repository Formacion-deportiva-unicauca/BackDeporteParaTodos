package co.edu.unicauca.deporteParaTodos.dominio.modelo;

/** Personas distintas de un mes de la tendencia (inscritas o atendidas, segun la consulta). */
public record ConteoMes(int anio, int mes, long personas) {
}
