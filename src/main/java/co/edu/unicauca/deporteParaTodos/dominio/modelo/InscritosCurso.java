package co.edu.unicauca.deporteParaTodos.dominio.modelo;

import java.util.List;

/**
 * Listado de inscritos de un curso puntual en un mes (solo Coordinador, lo exige el endpoint). Sin datos personales sensibles:
 * ni cedula, ni correo, ni telefono; el sexo solo se usa para contar hombres y mujeres en el resumen.
 */
public record InscritosCurso(CursoInfo curso, List<GrupoInfo> grupos, Resumen resumen, List<Persona> personas) {

    /** categoria y curso identifican el curso puntual (ver ConsultaReporte); deporte usa "Sin deporte" si no tiene. */
    public record CursoInfo(String categoria, String curso, String deporte, String publico) {
    }

    /** Un grupo del curso, para el selector del panel. */
    public record GrupoInfo(long grpAnio, long grpIterable, String nombre, String horario) {
    }

    /** Del grupo elegido, o de todos los grupos del curso si no se eligio ninguno. */
    public record Resumen(long inscritos, long atenciones, long hombres, long mujeres) {
    }

    /** Sin cedula, correo, telefono ni sexo. atenciones excluye asistencias sin inscripcion vigente. */
    public record Persona(String nombreCompleto, String vinculo, String programa, String grupo, long atenciones) {
    }
}
