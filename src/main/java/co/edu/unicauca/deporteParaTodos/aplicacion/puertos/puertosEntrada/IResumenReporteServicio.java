package co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada;

import co.edu.unicauca.deporteParaTodos.dominio.modelo.ResumenDeporteInstructor;

public interface IResumenReporteServicio {

    /** Resumen del mes por deporte e instructor. Filtros nulos o vacios = sin filtro. */
    ResumenDeporteInstructor resumenDeporteInstructor(int anio, int mes, String disciplina, String modalidad, String publico,
            String genero, String facultad);
}
