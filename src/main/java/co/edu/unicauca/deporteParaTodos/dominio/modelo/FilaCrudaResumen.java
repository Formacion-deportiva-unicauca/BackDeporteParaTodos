package co.edu.unicauca.deporteParaTodos.dominio.modelo;

/**
 * Conteo granular de la base para el resumen por deporte e instructor: por deporte, instructor del grupo, vinculo y genero. total
 * cuenta filas (inscripciones o asistencias) y personas las personas distintas. instructorId es de uso interno: nunca se expone.
 */
public record FilaCrudaResumen(String deporte, String instructorId, String vinculo, String sexo, long total, long personas) {
}
