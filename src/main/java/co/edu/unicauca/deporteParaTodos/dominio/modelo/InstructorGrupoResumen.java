package co.edu.unicauca.deporteParaTodos.dominio.modelo;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@AllArgsConstructor
@NoArgsConstructor
@Getter
@Setter
public class InstructorGrupoResumen {

    private String categoria;
    private String curso;
    private int anio;
    private int iterable;
    private int periodo;
    private Integer cupos;
    private EstadoCurso estadoCurso;
    private EstadoInscripciones estadoInscripciones;
    private int inscritos;
    private int enEspera;
    private List<Horario> horarios;
    /** Novedad de clase no realizada activa para HOY (zona del servidor); null si la clase de hoy no esta cancelada. */
    private NovedadClase novedadHoy;
    /** HOY (zona del servidor) si la clase de hoy ya tiene la asistencia confirmada; null si no. */
    private LocalDate fechaAsistenciaHoy;
}
