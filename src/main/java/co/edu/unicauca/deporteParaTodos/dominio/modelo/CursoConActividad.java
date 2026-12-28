package co.edu.unicauca.deporteParaTodos.dominio.modelo;

/** Un curso con actividad en el mes (al menos una inscripcion o atencion vigente), para el listado de /reportes/mensual/opciones. */
public record CursoConActividad(String categoria, String curso, String deporte, String publico) {
}
