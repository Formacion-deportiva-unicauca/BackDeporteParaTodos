package co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada;

import java.util.List;

import co.edu.unicauca.deporteParaTodos.dominio.modelo.OpcionesReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.TendenciaReporte;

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

    /**
     * Tendencia de los ultimos "meses" meses (minimo 2, maximo 12), terminando en anio/mes. Mismos filtros que mensual()
     * (sin agruparFuncionarios, que no aplica aqui): cada mes de la serie trae exactamente los mismos numeros que mensual()
     * para ese mes y esos filtros. La serie siempre trae todos los meses pedidos, del mas antiguo al mas reciente; un mes
     * sin datos sale con ceros.
     */
    TendenciaReporte tendencia(int anio, int mes, int meses, String disciplina, String modalidad, String publico,
            List<String> vinculos, String genero, String facultad, String categoriaCurso, String curso, String programa);
}
