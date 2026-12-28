package co.edu.unicauca.deporteParaTodos.dominio.modelo;

/** Resultado granular de la base para el listado de inscritos de un curso: una fila por inscripcion vigente. */
public record FilaPersonaInscrita(String nombreCompleto, String vinculo, String sexo, long grpAnio, long grpIterable,
        String programa, long atenciones) {
}
