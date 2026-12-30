package co.edu.unicauca.deporteParaTodos.dominio.modelo;

import java.time.LocalDate;

/** Un mes de la tendencia ya resuelto a fechas: inicio (incluido) y finExclusivo, igual que ConsultaReporte. */
public record RangoMes(int anio, int mes, LocalDate inicio, LocalDate finExclusivo) {
}
