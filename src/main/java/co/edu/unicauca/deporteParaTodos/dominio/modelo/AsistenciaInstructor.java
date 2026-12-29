package co.edu.unicauca.deporteParaTodos.dominio.modelo;

/**
 * Personas distintas con asistencia PRESENTE en el mes, por instructor del GRUPO, vinculo y genero, SIN agrupar por deporte: asi una
 * persona que asiste con el mismo instructor en mas de un deporte cuenta una sola vez. instructorId es de uso interno: nunca se expone.
 */
public record AsistenciaInstructor(String instructorId, String vinculo, String sexo, long personas) {
}
