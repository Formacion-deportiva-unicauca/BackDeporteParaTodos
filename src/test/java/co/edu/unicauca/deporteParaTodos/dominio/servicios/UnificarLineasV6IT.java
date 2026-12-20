package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.sql.Connection;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ScriptUtils;

/**
 * V6 (db/flyway/V6__unificar_lineas_duplicadas.sql, BD MySQL real). Reproduce el catalogo de produccion con las
 * lineas viejas ("Futbol sala", "Halterofilia"), cursos e instructores que las usan, ejecuta el archivo real y
 * comprueba que todo queda en "Futsal" y "Pesas", sin duplicados y con las llaves foraneas validas. Solo datos
 * ficticios.
 */
@SpringBootTest(properties = {
        "app.jwt.secret=dGVzdFNlY3JldEtleUZvckNJMTIzNDU2Nzg5MDEyMzQ1Njc4OTA="
})
class UnificarLineasV6IT {

    private static final String RUTA_V6 = "db/flyway/V6__unificar_lineas_duplicadas.sql";

    @Autowired
    private JdbcTemplate jdbc;

    private void ejecutarV6() throws Exception {
        try (Connection con = jdbc.getDataSource().getConnection()) {
            ScriptUtils.executeSqlScript(con, new FileSystemResource(RUTA_V6));
        }
    }

    private void instructor(String id) {
        jdbc.update("INSERT INTO tbl_perfil (META_ELIMINADO, PERF_ID, PERF_NOMBRE, PERF_CORREO, PERF_IMAGEN, PERF_TIPOID, PERF_SEXO)"
                + " VALUES (0, ?, 'Instructor Ficticio V6', ?, NULL, 'CC', 'M')", id, id + "@example.com");
        jdbc.update("INSERT INTO tbl_instructor (META_ELIMINADO, PERF_ID) VALUES (0, ?)", id);
    }

    private void curso(String nombre, String linea) {
        jdbc.update("INSERT INTO tbl_curso (META_ELIMINADO, CUR_NOMBRE, DEPT_NOMBRE, CAT_TITULO, CUR_DESCRIPCION)"
                + " VALUES (0, ?, ?, 'Recreativo', 'Curso ficticio V6')", nombre, linea);
    }

    private List<String> lineasDe(String instructor) {
        return jdbc.queryForList("SELECT DEPT_NOMBRE FROM tbl_instructor_deporte WHERE PERF_ID = ? ORDER BY DEPT_NOMBRE",
                String.class, instructor);
    }

    private int contar(String sql, Object... args) {
        return jdbc.queryForObject(sql, Integer.class, args);
    }

    @Test
    void v6_mueveCursosEInstructoresALosNombresNuevos_sinDuplicar_yEsIdempotente() throws Exception {
        String s = UUID.randomUUID().toString().substring(0, 8);
        String soloViejo = "v6it-a-" + s;
        String ambos = "v6it-b-" + s;
        String otra = "v6it-c-" + s;
        String cursoFutsal = "V6IT futsal " + s;
        String cursoPesas = "V6IT pesas " + s;
        String cursoJudo = "V6IT judo " + s;

        jdbc.update("INSERT IGNORE INTO tbl_deporte (META_ELIMINADO, DEPT_NOMBRE) VALUES (0, 'Futbol sala'), (0, 'Halterofilia')");
        curso(cursoFutsal, "Futbol sala");
        curso(cursoPesas, "Halterofilia");
        curso(cursoJudo, "Judo");
        instructor(soloViejo);
        instructor(ambos);
        instructor(otra);
        jdbc.update("INSERT INTO tbl_instructor_deporte (PERF_ID, DEPT_NOMBRE) VALUES (?, 'Futbol sala'), (?, 'Halterofilia')", soloViejo, soloViejo);
        jdbc.update("INSERT INTO tbl_instructor_deporte (PERF_ID, DEPT_NOMBRE) VALUES (?, 'Futbol sala'), (?, 'Futsal')", ambos, ambos);
        jdbc.update("INSERT INTO tbl_instructor_deporte (PERF_ID, DEPT_NOMBRE) VALUES (?, 'Judo'), (?, 'Tenis')", otra, otra);

        ejecutarV6();

        assertEquals("Futsal", jdbc.queryForObject("SELECT DEPT_NOMBRE FROM tbl_curso WHERE CUR_NOMBRE = ?", String.class, cursoFutsal));
        assertEquals("Pesas", jdbc.queryForObject("SELECT DEPT_NOMBRE FROM tbl_curso WHERE CUR_NOMBRE = ?", String.class, cursoPesas));
        assertEquals("Judo", jdbc.queryForObject("SELECT DEPT_NOMBRE FROM tbl_curso WHERE CUR_NOMBRE = ?", String.class, cursoJudo));
        assertEquals(List.of("Futsal", "Pesas"), lineasDe(soloViejo));
        assertEquals(List.of("Futsal"), lineasDe(ambos));
        assertEquals(List.of("Judo", "Tenis"), lineasDe(otra));

        assertEquals(0, contar("SELECT COUNT(*) FROM tbl_deporte WHERE DEPT_NOMBRE IN ('Futbol sala', 'Halterofilia')"));
        assertEquals(1, contar("SELECT COUNT(*) FROM tbl_deporte WHERE DEPT_NOMBRE = 'Futsal'"));
        assertEquals(1, contar("SELECT COUNT(*) FROM tbl_deporte WHERE DEPT_NOMBRE = 'Pesas'"));
        // "Tenis" y "Defensa personal" no se tocan.
        assertEquals(1, contar("SELECT COUNT(*) FROM tbl_deporte WHERE DEPT_NOMBRE = 'Tenis'"));

        // Llaves foraneas validas: nada apunta a una linea que no existe y ningun curso perdio su linea.
        assertEquals(0, contar("SELECT COUNT(*) FROM tbl_curso c LEFT JOIN tbl_deporte d ON d.DEPT_NOMBRE = c.DEPT_NOMBRE"
                + " WHERE c.DEPT_NOMBRE IS NOT NULL AND d.DEPT_NOMBRE IS NULL"));
        assertEquals(0, contar("SELECT COUNT(*) FROM tbl_instructor_deporte i LEFT JOIN tbl_deporte d ON d.DEPT_NOMBRE = i.DEPT_NOMBRE"
                + " WHERE d.DEPT_NOMBRE IS NULL"));
        assertEquals(0, contar("SELECT COUNT(*) FROM tbl_curso WHERE CUR_NOMBRE IN (?, ?, ?) AND DEPT_NOMBRE IS NULL",
                cursoFutsal, cursoPesas, cursoJudo));

        // Segunda ejecucion (y base sin los nombres viejos): no cambia nada.
        int deportes = contar("SELECT COUNT(*) FROM tbl_deporte");
        int relaciones = contar("SELECT COUNT(*) FROM tbl_instructor_deporte");
        ejecutarV6();
        assertEquals(deportes, contar("SELECT COUNT(*) FROM tbl_deporte"));
        assertEquals(relaciones, contar("SELECT COUNT(*) FROM tbl_instructor_deporte"));
        assertEquals(List.of("Futsal", "Pesas"), lineasDe(soloViejo));

        jdbc.update("DELETE FROM tbl_curso WHERE CUR_NOMBRE IN (?, ?, ?)", cursoFutsal, cursoPesas, cursoJudo);
        jdbc.update("DELETE FROM tbl_instructor WHERE PERF_ID IN (?, ?, ?)", soloViejo, ambos, otra);
        jdbc.update("DELETE FROM tbl_perfil WHERE PERF_ID IN (?, ?, ?)", soloViejo, ambos, otra);
    }
}
