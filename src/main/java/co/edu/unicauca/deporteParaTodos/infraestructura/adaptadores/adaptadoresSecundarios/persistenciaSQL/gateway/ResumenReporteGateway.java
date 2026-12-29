package co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.gateway;

import static co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.gateway.ReporteGateway.DESDE_ATENCIONES;
import static co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.gateway.ReporteGateway.DESDE_INSCRIPCIONES;
import static co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.gateway.ReporteGateway.FILTRO_CURSO;
import static co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.gateway.ReporteGateway.UNIONES_GRUPO_CLASE;
import static co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.gateway.ReporteGateway.enlazarAtenciones;
import static co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.gateway.ReporteGateway.enlazarCurso;
import static co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.gateway.ReporteGateway.enlazarInscripciones;
import static co.edu.unicauca.deporteParaTodos.infraestructura.adaptadores.adaptadoresSecundarios.persistenciaSQL.gateway.ReporteGateway.numero;

import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IResumenReporteGateway;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.AsistenciaInstructor;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConsultaReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaCrudaResumen;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.OfertaInstructor;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.Query;

/**
 * Consultas SQL nativas de SOLO LECTURA del resumen por deporte e instructor. Reutilizan los fragmentos del reporte mensual (mismas
 * exclusiones y filtros); el instructor es el del GRUPO (tbl_grupo.PERF_ID), no el de la clase. Todos los valores viajan como
 * parametros enlazados.
 */
@Service
public class ResumenReporteGateway implements IResumenReporteGateway {

    private static final String AGRUPAR = " GROUP BY c.DEPT_NOMBRE, g.PERF_ID, al.ALM_TIPO, p.PERF_SEXO";
    private static final String COLUMNAS = "SELECT c.DEPT_NOMBRE, g.PERF_ID, al.ALM_TIPO, p.PERF_SEXO, COUNT(*), ";

    private static final String SQL_INSCRITOS = COLUMNAS + "COUNT(DISTINCT i.PERF_ID) " + DESDE_INSCRIPCIONES + AGRUPAR;
    private static final String SQL_ATENCIONES = COLUMNAS + "COUNT(DISTINCT a.PERF_ID) " + DESDE_ATENCIONES + AGRUPAR;

    /** Igual que SQL_ATENCIONES pero sin agrupar por deporte: la misma persona con el mismo instructor en varios deportes cuenta una vez. */
    private static final String SQL_ASISTENTES_INSTRUCTOR = "SELECT g.PERF_ID, al.ALM_TIPO, p.PERF_SEXO, COUNT(DISTINCT a.PERF_ID) "
            + DESDE_ATENCIONES + " GROUP BY g.PERF_ID, al.ALM_TIPO, p.PERF_SEXO";

    /**
     * Un grupo se ofrece en el mes si su periodo lo solapa; fechas nulas = sin limite por ese lado (misma regla que
     * EstadoRegistroMensual.grupoActivoEnMes).
     */
    private static final String SQL_OFERTA = """
            SELECT c.DEPT_NOMBRE, g.PERF_ID, COUNT(DISTINCT c.CAT_TITULO, c.CUR_NOMBRE)
            FROM tbl_grupo g
            JOIN tbl_curso c ON c.CAT_TITULO = g.CAT_TITULO AND c.CUR_NOMBRE = g.CUR_NOMBRE
            JOIN tbl_categoria_curso cc ON cc.CAT_TITULO = c.CAT_TITULO
            WHERE (g.GRP_FECHACREACION IS NULL OR g.GRP_FECHACREACION < :finExclusivo)
              AND (g.GRP_FECHA_FINALIZACION IS NULL OR g.GRP_FECHA_FINALIZACION >= :inicio)
            """ + FILTRO_CURSO + " GROUP BY c.DEPT_NOMBRE, g.PERF_ID";

    private static final String SQL_CLASES_OTRO_INSTRUCTOR = """
            SELECT COUNT(*) FROM tbl_clase cl
            """ + UNIONES_GRUPO_CLASE + """
            WHERE cl.CLS_FECHA >= :inicio AND cl.CLS_FECHA < :finExclusivo AND cl.META_ELIMINADO = 0
              AND cl.PERF_ID IS NOT NULL AND (g.PERF_ID IS NULL OR cl.PERF_ID <> g.PERF_ID)
            """ + FILTRO_CURSO;

    private static final String SQL_NOMBRES = "SELECT PERF_ID, PERF_NOMBRE FROM tbl_perfil WHERE PERF_ID IN (:ids)";

    @PersistenceContext
    private EntityManager em;

    @Override
    @Transactional(readOnly = true)
    public List<FilaCrudaResumen> inscritos(ConsultaReporte q) {
        Query query = em.createNativeQuery(SQL_INSCRITOS);
        enlazarInscripciones(query, q);
        return filas(query);
    }

    @Override
    @Transactional(readOnly = true)
    public List<FilaCrudaResumen> atenciones(ConsultaReporte q) {
        Query query = em.createNativeQuery(SQL_ATENCIONES);
        enlazarAtenciones(query, q);
        return filas(query);
    }

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<AsistenciaInstructor> asistentesPorInstructor(ConsultaReporte q) {
        Query query = em.createNativeQuery(SQL_ASISTENTES_INSTRUCTOR);
        enlazarAtenciones(query, q);
        List<Object[]> crudas = query.getResultList();
        return crudas.stream()
                .map(o -> new AsistenciaInstructor((String) o[0], (String) o[1], (String) o[2], numero(o[3])))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public List<OfertaInstructor> cursosOfertados(ConsultaReporte q) {
        Query query = em.createNativeQuery(SQL_OFERTA);
        query.setParameter("inicio", q.inicio());
        query.setParameter("finExclusivo", q.finExclusivo());
        enlazarCurso(query, q);
        List<Object[]> crudas = query.getResultList();
        return crudas.stream().map(o -> new OfertaInstructor((String) o[0], (String) o[1], numero(o[2]))).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long clasesDeOtroInstructor(ConsultaReporte q) {
        Query query = em.createNativeQuery(SQL_CLASES_OTRO_INSTRUCTOR);
        query.setParameter("inicio", q.inicio());
        query.setParameter("finExclusivo", q.finExclusivo());
        enlazarCurso(query, q);
        return numero(query.getSingleResult());
    }

    @Override
    @Transactional(readOnly = true)
    @SuppressWarnings("unchecked")
    public Map<String, String> nombresInstructores(Collection<String> identificadores) {
        Map<String, String> nombres = new HashMap<>();
        if (identificadores.isEmpty()) {
            return nombres;
        }
        Query query = em.createNativeQuery(SQL_NOMBRES);
        query.setParameter("ids", identificadores);
        List<Object[]> crudas = query.getResultList();
        crudas.forEach(o -> nombres.put((String) o[0], (String) o[1]));
        return nombres;
    }

    @SuppressWarnings("unchecked")
    private static List<FilaCrudaResumen> filas(Query query) {
        List<Object[]> crudas = query.getResultList();
        return crudas.stream().map(o -> new FilaCrudaResumen((String) o[0], (String) o[1], (String) o[2], (String) o[3],
                numero(o[4]), numero(o[5]))).toList();
    }
}
