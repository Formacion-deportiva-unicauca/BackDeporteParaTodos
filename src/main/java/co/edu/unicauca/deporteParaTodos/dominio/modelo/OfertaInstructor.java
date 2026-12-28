package co.edu.unicauca.deporteParaTodos.dominio.modelo;

/** Cursos distintos con al menos un grupo activo en el mes a cargo de un instructor, por deporte. instructorId es de uso interno. */
public record OfertaInstructor(String deporte, String instructorId, long cursos) {
}
