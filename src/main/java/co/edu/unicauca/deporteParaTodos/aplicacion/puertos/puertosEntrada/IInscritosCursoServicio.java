package co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada;

import co.edu.unicauca.deporteParaTodos.dominio.modelo.InscritosCurso;

public interface IInscritosCursoServicio {

    /**
     * Listado de inscritos de un curso puntual en un mes. categoria y curso identifican el curso (sin distinguir mayusculas
     * ni espacios sobrantes); grpAnio y grpIterable son opcionales pero deben enviarse siempre juntos.
     */
    InscritosCurso inscritos(String categoria, String curso, int anio, int mes, Long grpAnio, Long grpIterable);
}
