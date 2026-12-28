package co.edu.unicauca.deporteParaTodos.dominio.modelo;

import java.util.List;

/**
 * Valores para los filtros del reporte y primer/ultimo mes con datos (formato yyyy-MM; null si no hay datos).
 *
 * cursos: solo los que tienen actividad en el mes consultado (anio/mes; por defecto el mes actual), ordenados por deporte y
 * luego por nombre. disciplina y categoriaCurso (si se envian) reducen esta lista; no afectan el resto de los campos.
 */
public record OpcionesReporte(String primerMes, String ultimoMes, List<String> disciplinas, List<String> modalidades,
        List<String> publicos, List<String> vinculos, List<String> facultades, List<CursoConActividad> cursos) {
}
