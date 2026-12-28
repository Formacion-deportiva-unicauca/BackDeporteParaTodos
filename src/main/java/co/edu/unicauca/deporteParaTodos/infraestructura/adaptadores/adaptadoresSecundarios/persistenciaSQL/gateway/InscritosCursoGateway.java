package co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.gateway;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IInscritosCursoGateway;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.CursoConActividad;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaPersonaInscrita;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

/**
 * Consultas SQL nativas de SOLO LECTURA del listado de inscritos de un curso. Todos los valores viajan como parametros
 * enlazados. categoria y curso llegan ya resueltos (resolverCurso) a su valor EXACTO, asi que aqui se comparan sin TRIM/LOWER.
 */
@Service
public class InscritosCursoGateway implements IInscritosCursoGateway {

    private static final String SQL_RESOLVER_CURSO = """
            SELECT cc.CAT_TITULO, c.CUR_NOMBRE, c.DEPT_NOMBRE, c.CUR_PUBLICO
            FROM tbl_curso c
            JOIN tbl_categoria_curso cc ON cc.CAT_TITULO = c.CAT_TITULO
            WHERE c.META_ELIMINADO = 0 AND cc.META_ELIMINADO = 0
              AND LOWER(TRIM(cc.CAT_TITULO)) = LOWER(TRIM(:categoria))
              AND LOWER(TRIM(c.CUR_NOMBRE)) = LOWER(TRIM(:curso))
            """;

    /** programa: el alumno puede tener varios; se muestra el primero en orden alfabetico (null si no tiene ninguno). */
    private static final String SQL_PERSONAS = """
            SELECT p.PERF_NOMBRE, al.ALM_TIPO, p.PERF_SEXO, i.GRP_ANIO, i.GRP_ITERABLE,
                (SELECT MIN(ip.PRG_NOMBRE) FROM tbl_intermedia_alumno_programa ip
                    WHERE ip.PERF_ID = i.PERF_ID AND ip.META_ELIMINADO = 0) AS programa,
                (SELECT COUNT(*) FROM tbl_asistencia a JOIN tbl_clase cl ON cl.CLS_CODIGO = a.CLS_CODIGO
                    WHERE a.PERF_ID = i.PERF_ID AND a.META_ELIMINADO = 0 AND a.ASI_ESTADO = 'PRESENTE' AND cl.META_ELIMINADO = 0
                      AND cl.CAT_TITULO = i.CAT_TITULO AND cl.CUR_NOMBRE = i.CUR_NOMBRE
                      AND cl.GRP_ANIO = i.GRP_ANIO AND cl.GRP_ITERABLE = i.GRP_ITERABLE
                      AND cl.CLS_FECHA >= :inicio AND cl.CLS_FECHA < :finExclusivo) AS atenciones
            FROM tbl_inscripcion i
            JOIN tbl_alumno al ON al.PERF_ID = i.PERF_ID
            JOIN tbl_perfil p ON p.PERF_ID = i.PERF_ID
            WHERE i.CAT_TITULO = :categoria AND i.CUR_NOMBRE = :curso
              AND i.META_ELIMINADO = 0 AND i.INSCR_ESTADO = 'INSCRITO'
              AND i.INSCR_FECHAINSCRIPCION < :finExclusivo
              AND (i.INSCR_FECHADESVINCULACION IS NULL OR i.INSCR_FECHADESVINCULACION >= :inicio)
              AND (:grpAnio IS NULL OR i.GRP_ANIO = :grpAnio)
              AND (:grpIterable IS NULL OR i.GRP_ITERABLE = :grpIterable)
            ORDER BY p.PERF_NOMBRE
            """;

    @PersistenceContext
    private EntityManager em;

    @Override
    @Transactional(readOnly = true)
    public Optional<CursoConActividad> resolverCurso(String categoria, String curso) {
        Query query = em.createNativeQuery(SQL_RESOLVER_CURSO);
        query.setParameter("categoria", categoria);
        query.setParameter("curso", curso);
        query.setMaxResults(1);
        @SuppressWarnings("unchecked")
        List<Object[]> crudas = query.getResultList();
        if (crudas.isEmpty()) {
            return Optional.empty();
        }
        Object[] o = crudas.get(0);
        return Optional.of(new CursoConActividad((String) o[0], (String) o[1], (String) o[2], (String) o[3]));
    }

    @Override
    @Transactional(readOnly = true)
    public List<FilaPersonaInscrita> personas(String categoria, String curso, LocalDate inicio, LocalDate finExclusivo,
            Long grpAnio, Long grpIterable) {
        Query query = em.createNativeQuery(SQL_PERSONAS);
        query.setParameter("categoria", categoria);
        query.setParameter("curso", curso);
        query.setParameter("inicio", LocalDateTime.of(inicio, LocalTime.MIDNIGHT));
        query.setParameter("finExclusivo", LocalDateTime.of(finExclusivo, LocalTime.MIDNIGHT));
        query.setParameter("grpAnio", grpAnio);
        query.setParameter("grpIterable", grpIterable);
        @SuppressWarnings("unchecked")
        List<Object[]> crudas = query.getResultList();
        return crudas.stream().map(o -> new FilaPersonaInscrita((String) o[0], (String) o[1], (String) o[2],
                ReporteGateway.numero(o[3]), ReporteGateway.numero(o[4]), (String) o[5], ReporteGateway.numero(o[6]))).toList();
    }
}
