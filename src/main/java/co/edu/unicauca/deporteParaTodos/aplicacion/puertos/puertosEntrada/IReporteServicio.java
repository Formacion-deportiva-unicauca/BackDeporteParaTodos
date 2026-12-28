package co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada;

import java.util.List;

import co.edu.unicauca.deporteParaTodos.dominio.modelo.OpcionesReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual;

public interface IReporteServicio {

    /**
     * Reporte del mes. Filtros nulos o vacios = sin filtro. vinculos admite Estudiante, Docente, Administrativo, Contratista y
     * "Funcionarios" (= Docente + Administrativo + Contratista). categoriaCurso y curso identifican un curso puntual: deben
     * enviarse siempre juntos (su nombre se repite entre categorias). programa filtra por el programa del alumno.
     */
    ReporteMensual mensual(int anio, int mes, String disciplina, String modalidad, String publico, List<String> vinculos,
            String genero, String facultad, boolean agruparFuncionarios, String categoriaCurso, String curso, String programa);

    /**
     * Valores de los filtros y lista de cursos con actividad en el mes (anio y mes opcionales: por defecto el mes actual; deben
     * enviarse juntos). disciplina y categoriaCurso reducen la lista de cursos; no afectan el resto de los valores.
     */
    OpcionesReporte opciones(Integer anio, Integer mes, String disciplina, String categoriaCurso);
}
