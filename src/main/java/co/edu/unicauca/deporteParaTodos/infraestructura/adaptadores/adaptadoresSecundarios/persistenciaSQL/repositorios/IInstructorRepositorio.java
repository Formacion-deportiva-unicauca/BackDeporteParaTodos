package co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.repositorios;

import java.util.Collection;
import java.util.List;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.CrudRepository;
import org.springframework.data.repository.query.Param;

import co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.entidades.InstructorEntidad;

public interface IInstructorRepositorio extends CrudRepository<InstructorEntidad, String>{

    List<InstructorEntidad> findByEliminado(Integer eliminado);

    boolean existsByIdPerfilAndEliminado(String idPerfil, Integer eliminado);

    @Query(value = """
        SELECT
            inst.perf_id AS id,
            perf.perf_nombre AS nombre,
            perf.perf_correo AS correo,
            perf.perf_sexo AS sexo
        FROM tbl_instructor inst
        INNER JOIN tbl_perfil perf ON perf.perf_id = inst.perf_id
        WHERE inst.meta_eliminado = :eliminado
          AND perf.meta_eliminado = :eliminado
        """, nativeQuery = true)
    List<Object[]> buscarInstructoresRaw(@Param("eliminado") Integer eliminado);

    // Una sola consulta para todos los instructores pedidos: filas [perf_id, linea].
    @Query(value = "SELECT PERF_ID, DEPT_NOMBRE FROM tbl_instructor_deporte WHERE PERF_ID IN (:ids) ORDER BY DEPT_NOMBRE",
            nativeQuery = true)
    List<Object[]> buscarLineas(@Param("ids") Collection<String> ids);

    @Modifying
    @Query(value = "DELETE FROM tbl_instructor_deporte WHERE PERF_ID = :id", nativeQuery = true)
    void borrarLineas(@Param("id") String id);

    @Modifying
    @Query(value = "INSERT INTO tbl_instructor_deporte (PERF_ID, DEPT_NOMBRE) VALUES (:id, :linea)", nativeQuery = true)
    void agregarLinea(@Param("id") String id, @Param("linea") String linea);
}
