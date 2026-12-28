package co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import co.edu.unicauca.deporteParaTodos.dominio.modelo.CursoConActividad;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaPersonaInscrita;

/** Consultas de solo lectura del listado de inscritos de un curso. */
public interface IInscritosCursoGateway {

    /**
     * Resuelve un curso por categoria y nombre, sin distinguir mayusculas ni espacios sobrantes (igual que el filtro de
     * curso puntual del reporte mensual); devuelve los valores EXACTOS tal como estan guardados, o vacio si no existe
     * (o esta eliminado, o su categoria esta eliminada).
     */
    Optional<CursoConActividad> resolverCurso(String categoria, String curso);

    /** Inscripciones INSCRITO vigentes en algun momento del mes, para ese curso (y ese grupo, si se indica). */
    List<FilaPersonaInscrita> personas(String categoria, String curso, LocalDate inicio, LocalDate finExclusivo,
            Long grpAnio, Long grpIterable);
}
