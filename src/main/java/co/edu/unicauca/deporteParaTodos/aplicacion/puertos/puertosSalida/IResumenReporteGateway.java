package co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConsultaReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaCrudaResumen;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.OfertaInstructor;

/** Consultas de solo lectura del resumen mensual por deporte e instructor. */
public interface IResumenReporteGateway {

    /** Inscripciones INSCRITO vigentes en algun momento del mes, por deporte, instructor del grupo, vinculo y genero. */
    List<FilaCrudaResumen> inscritos(ConsultaReporte consulta);

    /** Atenciones (asistencia PRESENTE) y personas distintas atendidas en el mes, por deporte, instructor del grupo, vinculo y genero. */
    List<FilaCrudaResumen> atenciones(ConsultaReporte consulta);

    /** Cursos distintos con algun grupo activo en el mes, por deporte e instructor (solo filtros de curso, no de persona). */
    List<OfertaInstructor> cursosOfertados(ConsultaReporte consulta);

    /** Clases del mes cuyo instructor es distinto al del grupo. */
    long clasesDeOtroInstructor(ConsultaReporte consulta);

    /** Nombre de cada instructor por identificador (los identificadores sin perfil no aparecen). */
    Map<String, String> nombresInstructores(Collection<String> identificadores);
}
