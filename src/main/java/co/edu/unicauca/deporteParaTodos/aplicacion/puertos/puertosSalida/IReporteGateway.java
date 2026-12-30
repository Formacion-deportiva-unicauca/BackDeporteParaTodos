package co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConsultaReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConsultaTendencia;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConteoMes;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.CursoConActividad;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaCrudaMes;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaCrudaReporte;

/** Consultas de solo lectura del reporte mensual. */
public interface IReporteGateway {

    /** Inscripciones INSCRITO vigentes en algun momento del mes, por curso, vinculo y genero. */
    List<FilaCrudaReporte> inscritos(ConsultaReporte consulta);

    /** Atenciones (asistencia PRESENTE) del mes, por curso, vinculo y genero, con las que no tienen inscripcion en el grupo. */
    List<FilaCrudaReporte> atenciones(ConsultaReporte consulta);

    long personasDistintasInscritas(ConsultaReporte consulta);

    long personasDistintasAtendidas(ConsultaReporte consulta);

    /** Personas distintas inscritas, agrupadas por deporte (DEPT_NOMBRE; null = sin deporte asignado). */
    Map<String, Long> personasDistintasInscritasPorDeporte(ConsultaReporte consulta);

    /** Personas distintas atendidas, agrupadas por deporte (DEPT_NOMBRE; null = sin deporte asignado). */
    Map<String, Long> personasDistintasAtendidasPorDeporte(ConsultaReporte consulta);

    /** Cursos no eliminados (ni de categoria eliminada/ignorada) con al menos una inscripcion o atencion vigente en el mes. */
    List<CursoConActividad> cursosConActividad(LocalDate inicio, LocalDate finExclusivo, String disciplina, String categoriaCurso);

    /** Clases del mes (hasta hoy, no eliminadas, sin novedad) cuya asistencia aun no se confirmo. */
    long clasesSinConfirmar(ConsultaReporte consulta);

    LocalDate primeraFechaConDatos();

    LocalDate ultimaFechaConDatos();

    List<String> disciplinas();

    /** Titulos de categoria sin normalizar (sin las eliminadas ni las ignoradas). */
    List<String> modalidades();

    List<String> facultades();

    /**
     * Inscripciones INSCRITO vigentes en algun momento de cada mes de la tendencia, por mes y genero, en UNA sola consulta
     * (une los meses pedidos contra la misma logica de inscritos(), en vez de repetir la consulta mes por mes).
     */
    List<FilaCrudaMes> tendenciaInscritos(ConsultaTendencia consulta);

    /** Igual que tendenciaInscritos, pero para atenciones (asistencia PRESENTE) de cada mes. */
    List<FilaCrudaMes> tendenciaAtenciones(ConsultaTendencia consulta);

    /** Personas distintas inscritas, por mes de la tendencia. */
    List<ConteoMes> tendenciaPersonasDistintasInscritas(ConsultaTendencia consulta);

    /** Personas distintas atendidas, por mes de la tendencia. */
    List<ConteoMes> tendenciaPersonasDistintasAtendidas(ConsultaTendencia consulta);
}
