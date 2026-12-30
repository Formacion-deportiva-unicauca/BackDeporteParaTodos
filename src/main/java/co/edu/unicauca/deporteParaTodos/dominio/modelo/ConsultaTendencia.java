package co.edu.unicauca.deporteParaTodos.dominio.modelo;

import java.util.List;

/**
 * Parametros ya validados y normalizados de una consulta de tendencia (varios meses de una vez). Los filtros tienen el mismo
 * significado que en ConsultaReporte; aqui no hay un unico inicio/finExclusivo sino uno por mes (ver RangoMes).
 */
public record ConsultaTendencia(List<RangoMes> meses, String disciplina, String modalidad, String publico,
        List<String> vinculos, String genero, String facultad, String categoriaCurso, String curso, String programa) {
}
