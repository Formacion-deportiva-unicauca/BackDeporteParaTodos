package co.edu.unicauca.deporteParaTodos.dominio.servicios;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import org.springframework.stereotype.Service;

import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosEntrada.IReporteServicio;
import co.edu.unicauca.deporteParaTodos.aplicacion.puertos.puertosSalida.IReporteGateway;
import co.edu.unicauca.deporteParaTodos.dominio.excepciones.DatosInvalidosExcepcion;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConsultaReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConsultaTendencia;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ConteoMes;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.CursoConActividad;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaCrudaMes;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.FilaCrudaReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.OpcionesReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.RangoMes;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.ConteoGenero;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.TendenciaReporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.Calidad;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.ConteoGenero;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.ConteoTotalGeneral;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.DetalleDeporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.Fila;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.FilaCurso;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.Filtros;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.InscritosVinculo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.PorVinculo;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.SubtotalDeporte;
import co.edu.unicauca.deporteParaTodos.dominio.modelo.ReporteMensual.Totales;

/**
 * Reporte mensual (solo Coordinador, lo exige el endpoint). Arma el reporte desde conteos granulares de la base (por curso,
 * vinculo y genero), asi las filas, los totales y la distribucion por vinculo salen de los mismos numeros y concilian siempre.
 */
@Service
public class ReporteServicio implements IReporteServicio {

    static final String FUNCIONARIOS = "Funcionarios";
    static final List<String> VINCULOS = List.of("Estudiante", "Docente", "Administrativo", "Contratista");
    private static final List<String> VINCULOS_FUNCIONARIOS = List.of("Docente", "Administrativo", "Contratista");
    static final List<String> PUBLICOS = List.of("ESTUDIANTE", "FUNCIONARIO", "MIXTO");
    private static final int ANIO_MINIMO = 2000;
    private static final int ANIO_MAXIMO = 2100;
    private static final int TENDENCIA_MESES_MINIMO = 2;
    private static final int TENDENCIA_MESES_MAXIMO = 12;

    private final IReporteGateway gateway;
    private final Clock clock;

    public ReporteServicio(IReporteGateway gateway, Clock clock) {
        this.gateway = gateway;
        this.clock = clock;
    }

    @Override
    public ReporteMensual mensual(int anio, int mes, String disciplina, String modalidad, String publico,
            List<String> vinculos, String genero, String facultad, boolean agruparFuncionarios, String categoriaCurso,
            String curso, String programa) {
        ConsultaReporte consulta = prepararConsulta(anio, mes, disciplina, modalidad, publico, vinculos, genero, facultad,
                categoriaCurso, curso, programa, clock);
        String disciplinaFiltro = consulta.disciplina();
        String modalidadFiltro = consulta.modalidad();
        String publicoFiltro = consulta.publico();
        String generoFiltro = consulta.genero();
        String facultadFiltro = consulta.facultad();
        List<String> vinculosFiltro = consulta.vinculos();

        List<FilaCrudaReporte> inscritos = gateway.inscritos(consulta);
        List<FilaCrudaReporte> atenciones = gateway.atenciones(consulta);

        List<Fila> filas = armarFilas(inscritos, atenciones);
        Totales totales = armarTotales(filas, gateway.personasDistintasInscritas(consulta), gateway.personasDistintasAtendidas(consulta));
        List<PorVinculo> porVinculo = armarPorVinculo(inscritos, atenciones, vinculosFiltro, agruparFuncionarios);
        long sinInscripcion = atenciones.stream().mapToLong(FilaCrudaReporte::sinInscripcion).sum();
        Calidad calidad = new Calidad(gateway.clasesSinConfirmar(consulta), sinInscripcion);

        List<DetalleDeporte> detallePorDeporte = armarDetallePorDeporte(inscritos, atenciones,
                gateway.personasDistintasInscritasPorDeporte(consulta), gateway.personasDistintasAtendidasPorDeporte(consulta),
                agruparFuncionarios);
        ConteoTotalGeneral totalGeneral = armarTotalGeneral(detallePorDeporte, totales, agruparFuncionarios);

        Filtros filtros = new Filtros(disciplinaFiltro, modalidadFiltro == null ? null : normalizarModalidad(modalidadFiltro), publicoFiltro,
                vinculosFiltro, generoFiltro, facultadFiltro, agruparFuncionarios, consulta.categoriaCurso(), consulta.curso(), consulta.programa());
        return new ReporteMensual(anio, mes, filtros, filas, totales, porVinculo, calidad, detallePorDeporte, totalGeneral);
    }

    /**
     * Valida y normaliza los parametros del reporte (anio, mes y filtros) y arma la consulta. Lo comparten el reporte mensual y el
     * resumen por deporte e instructor, para que ambos apliquen exactamente las mismas reglas.
     *
     * categoriaCurso y curso identifican un curso puntual: siempre se deben enviar juntos (su nombre se repite entre categorias).
     */
    static ConsultaReporte prepararConsulta(int anio, int mes, String disciplina, String modalidad, String publico,
            List<String> vinculos, String genero, String facultad, String categoriaCurso, String curso, String programa, Clock reloj) {
        if (anio < ANIO_MINIMO || anio > ANIO_MAXIMO) {
            throw new DatosInvalidosExcepcion("El anio debe estar entre " + ANIO_MINIMO + " y " + ANIO_MAXIMO);
        }
        if (mes < 1 || mes > 12) {
            throw new DatosInvalidosExcepcion("El mes debe estar entre 1 y 12");
        }
        String modalidadFiltro = vacioANulo(modalidad) == null ? null : modalidad.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        String publicoFiltro = vacioANulo(publico) == null ? null : publico.trim().toUpperCase(Locale.ROOT);
        if (publicoFiltro != null && !PUBLICOS.contains(publicoFiltro)) {
            throw new DatosInvalidosExcepcion("El publico del curso debe ser ESTUDIANTE, FUNCIONARIO o MIXTO");
        }
        String generoFiltro = vacioANulo(genero) == null ? null : genero.trim().toUpperCase(Locale.ROOT);
        if (generoFiltro != null && !generoFiltro.equals("M") && !generoFiltro.equals("F")) {
            throw new DatosInvalidosExcepcion("El genero debe ser M o F");
        }
        String categoriaCursoFiltro = vacioANulo(categoriaCurso);
        String cursoFiltro = vacioANulo(curso);
        if ((categoriaCursoFiltro == null) != (cursoFiltro == null)) {
            throw new DatosInvalidosExcepcion("categoria y curso deben enviarse juntos, nunca uno solo");
        }
        YearMonth ym = YearMonth.of(anio, mes);
        return new ConsultaReporte(ym.atDay(1), ym.plusMonths(1).atDay(1), LocalDate.now(reloj), vacioANulo(disciplina),
                modalidadFiltro, publicoFiltro, expandirVinculos(vinculos), generoFiltro, vacioANulo(facultad),
                categoriaCursoFiltro, cursoFiltro, vacioANulo(programa));
    }

    /**
     * Tendencia de varios meses: reutiliza prepararConsulta() solo para validar anio/mes (del ultimo mes) y normalizar los
     * filtros (mismas reglas y mismos errores 422 que mensual()); el rango de fechas de esa llamada no se usa, cada mes de
     * la serie tiene su propio RangoMes. Las 4 consultas al gateway (inscritos, atenciones, personas distintas de cada una)
     * resuelven TODOS los meses pedidos de una vez (ver IReporteGateway.tendenciaInscritos), nunca una consulta por mes.
     */
    @Override
    public TendenciaReporte tendencia(int anio, int mes, int meses, String disciplina, String modalidad, String publico,
            List<String> vinculos, String genero, String facultad, String categoriaCurso, String curso, String programa) {
        if (meses < TENDENCIA_MESES_MINIMO || meses > TENDENCIA_MESES_MAXIMO) {
            throw new DatosInvalidosExcepcion("meses debe estar entre " + TENDENCIA_MESES_MINIMO + " y " + TENDENCIA_MESES_MAXIMO);
        }
        ConsultaReporte ultima = prepararConsulta(anio, mes, disciplina, modalidad, publico, vinculos, genero, facultad,
                categoriaCurso, curso, programa, clock);

        YearMonth ultimoMes = YearMonth.of(anio, mes);
        List<RangoMes> rangos = new ArrayList<>();
        for (int i = meses - 1; i >= 0; i--) {
            YearMonth ym = ultimoMes.minusMonths(i);
            rangos.add(new RangoMes(ym.getYear(), ym.getMonthValue(), ym.atDay(1), ym.plusMonths(1).atDay(1)));
        }
        ConsultaTendencia consulta = new ConsultaTendencia(rangos, ultima.disciplina(), ultima.modalidad(), ultima.publico(),
                ultima.vinculos(), ultima.genero(), ultima.facultad(), ultima.categoriaCurso(), ultima.curso(), ultima.programa());

        Map<String, long[]> inscritosPorMes = acumularPorMes(gateway.tendenciaInscritos(consulta));
        Map<String, long[]> atencionesPorMes = acumularPorMes(gateway.tendenciaAtenciones(consulta));
        Map<String, Long> distintasInscritasPorMes = indexarConteoMes(gateway.tendenciaPersonasDistintasInscritas(consulta));
        Map<String, Long> distintasAtendidasPorMes = indexarConteoMes(gateway.tendenciaPersonasDistintasAtendidas(consulta));

        List<TendenciaReporte.Mes> listaMeses = new ArrayList<>();
        for (RangoMes r : rangos) {
            String clave = claveMes(r.anio(), r.mes());
            listaMeses.add(new TendenciaReporte.Mes(r.anio(), r.mes(), conteoGenero(inscritosPorMes.get(clave)),
                    conteoGenero(atencionesPorMes.get(clave)), distintasInscritasPorMes.getOrDefault(clave, 0L),
                    distintasAtendidasPorMes.getOrDefault(clave, 0L)));
        }
        return new TendenciaReporte(listaMeses);
    }

    private static String claveMes(int anio, int mes) {
        return anio + "-" + mes;
    }

    /** Acumula [hombres, mujeres, sinDato] por mes; sinDato siempre sale en 0 (el esquema solo admite M/F), igual que ConteoGenero. */
    private static Map<String, long[]> acumularPorMes(List<FilaCrudaMes> filas) {
        Map<String, long[]> acum = new LinkedHashMap<>();
        for (FilaCrudaMes f : filas) {
            long[] v = acum.computeIfAbsent(claveMes(f.anio(), f.mes()), k -> new long[3]);
            if ("M".equals(f.sexo())) {
                v[0] += f.total();
            } else if ("F".equals(f.sexo())) {
                v[1] += f.total();
            } else {
                v[2] += f.total();
            }
        }
        return acum;
    }

    private static Map<String, Long> indexarConteoMes(List<ConteoMes> conteos) {
        Map<String, Long> mapa = new LinkedHashMap<>();
        conteos.forEach(c -> mapa.put(claveMes(c.anio(), c.mes()), c.personas()));
        return mapa;
    }

    private static ConteoGenero conteoGenero(long[] v) {
        if (v == null) {
            return new ConteoGenero(0, 0, 0, 0);
        }
        return new ConteoGenero(v[0], v[1], v[2], v[0] + v[1] + v[2]);
    }

    @Override
    public OpcionesReporte opciones(Integer anio, Integer mes, String disciplina, String categoriaCurso) {
        LocalDate primera = gateway.primeraFechaConDatos();
        LocalDate ultima = gateway.ultimaFechaConDatos();
        String primerMes = primera == null ? null : YearMonth.from(primera).toString();
        String ultimoMes = ultima == null ? primerMes : YearMonth.from(ultima).toString();
        Set<String> modalidades = new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        gateway.modalidades().forEach(m -> modalidades.add(normalizarModalidad(m)));

        if ((anio == null) != (mes == null)) {
            throw new DatosInvalidosExcepcion("anio y mes deben enviarse juntos, nunca uno solo");
        }
        YearMonth ym = anio == null ? YearMonth.now(clock) : YearMonth.of(anio, mes);
        List<CursoConActividad> cursos = gateway.cursosConActividad(ym.atDay(1), ym.plusMonths(1).atDay(1), vacioANulo(disciplina),
                vacioANulo(categoriaCurso));

        return new OpcionesReporte(primerMes, ultimoMes, gateway.disciplinas(), new ArrayList<>(modalidades), PUBLICOS,
                VINCULOS, gateway.facultades(), cursos);
    }

    /** "seleccionado " -> "Seleccionado": sin espacios sobrantes, todo en minuscula salvo la primera letra. */
    public static String normalizarModalidad(String titulo) {
        if (titulo == null || titulo.isBlank()) {
            return "Sin modalidad";
        }
        String limpio = titulo.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
        return limpio.substring(0, 1).toUpperCase(Locale.ROOT) + limpio.substring(1);
    }

    private static String vacioANulo(String valor) {
        return valor == null || valor.isBlank() ? null : valor.trim();
    }

    /** Sin filtro = los cuatro vinculos; "Funcionarios" = Docente + Administrativo + Contratista. */
    private static List<String> expandirVinculos(List<String> pedidos) {
        if (pedidos == null || pedidos.stream().allMatch(v -> v == null || v.isBlank())) {
            return VINCULOS;
        }
        Set<String> resultado = new LinkedHashSet<>();
        for (String pedido : pedidos) {
            if (pedido == null || pedido.isBlank()) {
                continue;
            }
            String v = pedido.trim();
            if (v.equalsIgnoreCase(FUNCIONARIOS)) {
                resultado.addAll(VINCULOS_FUNCIONARIOS);
                continue;
            }
            String conocido = VINCULOS.stream().filter(x -> x.equalsIgnoreCase(v)).findFirst()
                    .orElseThrow(() -> new DatosInvalidosExcepcion(
                            "El vinculo debe ser Estudiante, Docente, Administrativo, Contratista o Funcionarios"));
            resultado.add(conocido);
        }
        // Siempre en el orden canonico, para que la respuesta no dependa del orden pedido.
        return VINCULOS.stream().filter(resultado::contains).toList();
    }

    private static List<Fila> armarFilas(List<FilaCrudaReporte> inscritos, List<FilaCrudaReporte> atenciones) {
        Map<String, long[]> acum = new LinkedHashMap<>();   // [inscH, inscM, atH, atM]
        Map<String, String[]> datos = new LinkedHashMap<>(); // [modalidad, curso, disciplina, publico]
        sumar(inscritos, 0, acum, datos);
        sumar(atenciones, 2, acum, datos);
        List<Fila> filas = new ArrayList<>();
        acum.forEach((clave, v) -> {
            String[] d = datos.get(clave);
            filas.add(new Fila(d[0], d[1], d[2], d[3], v[0], v[1], v[0] + v[1], v[2], v[3], v[2] + v[3]));
        });
        filas.sort(Comparator.comparing(Fila::modalidad, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(Fila::curso, String.CASE_INSENSITIVE_ORDER));
        return filas;
    }

    private static void sumar(List<FilaCrudaReporte> crudas, int desplazamiento, Map<String, long[]> acum, Map<String, String[]> datos) {
        for (FilaCrudaReporte f : crudas) {
            String modalidad = normalizarModalidad(f.categoria());
            String clave = modalidad + "\u0000" + f.curso();
            long[] v = acum.computeIfAbsent(clave, k -> new long[4]);
            datos.putIfAbsent(clave, new String[] {modalidad, f.curso(), f.disciplina(), f.publico()});
            if ("M".equals(f.sexo())) {
                v[desplazamiento] += f.total();
            } else if ("F".equals(f.sexo())) {
                v[desplazamiento + 1] += f.total();
            }
        }
    }

    private static Totales armarTotales(List<Fila> filas, long distintasInscritas, long distintasAtendidas) {
        long ih = filas.stream().mapToLong(Fila::inscritosHombres).sum();
        long im = filas.stream().mapToLong(Fila::inscritosMujeres).sum();
        long ah = filas.stream().mapToLong(Fila::atencionesHombres).sum();
        long am = filas.stream().mapToLong(Fila::atencionesMujeres).sum();
        return new Totales(ih, im, ih + im, ah, am, ah + am, distintasInscritas, distintasAtendidas);
    }

    private static List<PorVinculo> armarPorVinculo(List<FilaCrudaReporte> inscritos, List<FilaCrudaReporte> atenciones,
            List<String> vinculosFiltro, boolean agruparFuncionarios) {
        Map<String, long[]> acum = new LinkedHashMap<>();
        for (String v : vinculosFiltro) {
            acum.put(etiquetaVinculo(v, agruparFuncionarios), new long[2]);
        }
        for (FilaCrudaReporte f : inscritos) {
            acum.computeIfAbsent(etiquetaVinculo(f.vinculo(), agruparFuncionarios), k -> new long[2])[0] += sexoValido(f) ? f.total() : 0;
        }
        for (FilaCrudaReporte f : atenciones) {
            acum.computeIfAbsent(etiquetaVinculo(f.vinculo(), agruparFuncionarios), k -> new long[2])[1] += sexoValido(f) ? f.total() : 0;
        }
        List<PorVinculo> lista = new ArrayList<>();
        acum.forEach((v, n) -> lista.add(new PorVinculo(v, n[0], n[1])));
        return lista;
    }

    /** Solo cuentan M y F (el esquema no admite otro valor); asi la distribucion por vinculo suma igual que los totales. */
    private static boolean sexoValido(FilaCrudaReporte f) {
        return "M".equals(f.sexo()) || "F".equals(f.sexo());
    }

    static final String SIN_DEPORTE = "Sin deporte";

    /**
     * Detalle por deporte: a diferencia de {@link #armarFilas}, aqui si se cuentan las personas con sexo nulo u otro distinto
     * de M/F (en sinDato), para que total = hombres + mujeres + sinDato siempre concilie con las filas crudas de la base.
     */
    private static List<DetalleDeporte> armarDetallePorDeporte(List<FilaCrudaReporte> inscritos, List<FilaCrudaReporte> atenciones,
            Map<String, Long> distintasInscritasPorDeporte, Map<String, Long> distintasAtendidasPorDeporte,
            boolean agruparFuncionarios) {
        Map<String, long[]> acum = new LinkedHashMap<>();    // [ih, im, isd, ah, am, asd]
        Map<String, String[]> datos = new LinkedHashMap<>(); // [modalidad, curso, disciplina, publico]
        sumarConSinDato(inscritos, 0, acum, datos);
        sumarConSinDato(atenciones, 3, acum, datos);
        Map<String, Map<String, Long>> vinculosPorCurso = new LinkedHashMap<>();
        for (FilaCrudaReporte f : inscritos) {
            String clave = normalizarModalidad(f.categoria()) + "\u0000" + f.curso();
            vinculosPorCurso.computeIfAbsent(clave, k -> new LinkedHashMap<>()).merge(etiquetaInscritos(f.vinculo(), agruparFuncionarios), f.total(), Long::sum);
        }

        Map<String, List<FilaCurso>> cursosPorDeporte = new LinkedHashMap<>();
        Map<String, long[]> subtotalPorDeporte = new LinkedHashMap<>();
        Map<String, Map<String, Long>> vinculosPorDeporte = new LinkedHashMap<>();
        acum.forEach((clave, v) -> {
            String[] d = datos.get(clave);
            String deporte = d[2];
            cursosPorDeporte.computeIfAbsent(deporte, k -> new ArrayList<>())
                    .add(new FilaCurso(d[0], d[1], d[3], new ConteoGenero(v[0], v[1], v[2], v[0] + v[1] + v[2]),
                            new ConteoGenero(v[3], v[4], v[5], v[3] + v[4] + v[5]),
                            listaInscritosPorVinculo(vinculosPorCurso.get(clave), agruparFuncionarios)));
            Map<String, Long> deVinculos = vinculosPorDeporte.computeIfAbsent(deporte, k -> new LinkedHashMap<>());
            vinculosPorCurso.getOrDefault(clave, Map.of()).forEach((etiqueta, n) -> deVinculos.merge(etiqueta, n, Long::sum));
            long[] s = subtotalPorDeporte.computeIfAbsent(deporte, k -> new long[6]);
            for (int i = 0; i < 6; i++) {
                s[i] += v[i];
            }
        });

        List<DetalleDeporte> lista = new ArrayList<>();
        cursosPorDeporte.forEach((deporte, cursos) -> {
            cursos.sort(Comparator.comparing(FilaCurso::curso, String.CASE_INSENSITIVE_ORDER));
            long[] s = subtotalPorDeporte.get(deporte);
            SubtotalDeporte subtotal = new SubtotalDeporte(new ConteoGenero(s[0], s[1], s[2], s[0] + s[1] + s[2]),
                    new ConteoGenero(s[3], s[4], s[5], s[3] + s[4] + s[5]),
                    obtenerConteo(distintasInscritasPorDeporte, deporte), obtenerConteo(distintasAtendidasPorDeporte, deporte),
                    listaInscritosPorVinculo(vinculosPorDeporte.get(deporte), agruparFuncionarios));
            lista.add(new DetalleDeporte(deporte == null || deporte.isBlank() ? SIN_DEPORTE : deporte, cursos, subtotal));
        });
        lista.sort(Comparator.comparing(DetalleDeporte::deporte, String.CASE_INSENSITIVE_ORDER));
        return lista;
    }

    /**
     * mapa.getOrDefault(null, ...) lanza NullPointerException si mapa es un Map inmutable (Map.of(), que prohibe null como
     * argumento de busqueda); por eso nunca se le pasa null directamente, se busca la entrada a mano.
     */
    private static long obtenerConteo(Map<String, Long> mapa, String deporte) {
        if (deporte == null) {
            for (Map.Entry<String, Long> e : mapa.entrySet()) {
                if (e.getKey() == null) {
                    return e.getValue();
                }
            }
            return 0L;
        }
        return mapa.getOrDefault(deporte, 0L);
    }

    /** Igual que {@link #sumar}, pero ademas acumula en el tercer/sexto puesto las personas con sexo nulo u otro distinto de M/F. */
    private static void sumarConSinDato(List<FilaCrudaReporte> crudas, int desplazamiento, Map<String, long[]> acum,
            Map<String, String[]> datos) {
        for (FilaCrudaReporte f : crudas) {
            String modalidad = normalizarModalidad(f.categoria());
            String clave = modalidad + "\u0000" + f.curso();
            long[] v = acum.computeIfAbsent(clave, k -> new long[6]);
            datos.putIfAbsent(clave, new String[] {modalidad, f.curso(), f.disciplina(), f.publico()});
            if ("M".equals(f.sexo())) {
                v[desplazamiento] += f.total();
            } else if ("F".equals(f.sexo())) {
                v[desplazamiento + 1] += f.total();
            } else {
                v[desplazamiento + 2] += f.total();
            }
        }
    }

    /** Total general: la suma de los subtotales de todos los deportes; personasDistintas reutiliza la consulta global (sin filtrar por deporte). */
    private static ConteoTotalGeneral armarTotalGeneral(List<DetalleDeporte> detallePorDeporte, Totales totalesExistentes,
            boolean agruparFuncionarios) {
        Map<String, Long> porVinculo = new LinkedHashMap<>();
        long ih = 0, im = 0, isd = 0, ah = 0, am = 0, asd = 0;
        for (DetalleDeporte d : detallePorDeporte) {
            ih += d.subtotal().inscritos().hombres();
            im += d.subtotal().inscritos().mujeres();
            isd += d.subtotal().inscritos().sinDato();
            ah += d.subtotal().atenciones().hombres();
            am += d.subtotal().atenciones().mujeres();
            asd += d.subtotal().atenciones().sinDato();
            d.subtotal().inscritosPorVinculo().forEach(v -> porVinculo.merge(v.vinculo(), v.inscritos(), Long::sum));
        }
        return new ConteoTotalGeneral(new ConteoGenero(ih, im, isd, ih + im + isd), new ConteoGenero(ah, am, asd, ah + am + asd),
                totalesExistentes.personasDistintasInscritas(), totalesExistentes.personasDistintasAtendidas(),
                listaInscritosPorVinculo(porVinculo, agruparFuncionarios));
    }

    static final String SIN_VINCULO = "Sin v\u00ednculo";

    /** Etiqueta de un inscrito: Funcionarios si se agrupan, y "Sin vinculo" si es nulo o no es uno de los cuatro conocidos. */
    private static String etiquetaInscritos(String vinculo, boolean agruparFuncionarios) {
        return vinculo != null && VINCULOS.contains(vinculo) ? etiquetaVinculo(vinculo, agruparFuncionarios) : SIN_VINCULO;
    }

    /**
     * Columnas fijas (aunque valgan 0): Estudiante, Docente, Administrativo, Contratista; o Estudiante, Funcionarios si se agrupan.
     * "Sin vinculo" solo aparece, al final, si tiene inscritos. No depende del filtro vinculo[]: ese filtro ya recorta las filas.
     */
    private static List<InscritosVinculo> listaInscritosPorVinculo(Map<String, Long> conteos, boolean agruparFuncionarios) {
        Map<String, Long> c = conteos == null ? Map.of() : conteos;
        List<String> columnas = agruparFuncionarios ? List.of("Estudiante", FUNCIONARIOS) : VINCULOS;
        List<InscritosVinculo> lista = new ArrayList<>();
        for (String columna : columnas) {
            lista.add(new InscritosVinculo(columna, c.getOrDefault(columna, 0L)));
        }
        long sin = c.getOrDefault(SIN_VINCULO, 0L);
        if (sin > 0) {
            lista.add(new InscritosVinculo(SIN_VINCULO, sin));
        }
        return lista;
    }

    private static String etiquetaVinculo(String vinculo, boolean agruparFuncionarios) {
        return agruparFuncionarios && VINCULOS_FUNCIONARIOS.contains(vinculo) ? FUNCIONARIOS : vinculo;
    }
}
