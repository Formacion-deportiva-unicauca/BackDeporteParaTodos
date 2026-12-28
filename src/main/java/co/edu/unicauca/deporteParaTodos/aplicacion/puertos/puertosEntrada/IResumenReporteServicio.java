package co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada;

import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor;

public interface IResumenReporteServicio {

    /**
     * Resumen del mes por deporte e instructor. Filtros nulos o vacios = sin filtro. categoriaCurso y curso identifican un
     * curso puntual: deben enviarse siempre juntos. programa filtra por el programa del alumno.
     */
    ResumenDeporteInstructor resumenDeporteInstructor(int anio, int mes, String disciplina, String modalidad, String publico,
            String genero, String facultad, String categoriaCurso, String curso, String programa);
}
