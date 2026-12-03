package com.ecogestion.app.utils;

import java.text.NumberFormat;
import java.util.Locale;

/** Convierte valores internos (EN_CURSO, PLANIFICADA…) en texto legible para el usuario. */
public final class Etiquetas {

    private Etiquetas() {}

    public static String estado(String valor) {
        if (valor == null || valor.trim().isEmpty()) return "-";
        switch (valor) {
            case "PENDIENTE":   return "Pendiente";
            case "EN_CURSO":    return "En curso";
            case "COMPLETADA":  return "Completada";
            case "CANCELADA":   return "Cancelada";
            case "PLANIFICADA": return "Planificada";
            case "EN_PROCESO":  return "En proceso";
            case "ACTIVA":      return "Activa";
            case "FINALIZADA":  return "Finalizada";
            case "ALTA":        return "Alta";
            case "MEDIA":       return "Media";
            case "BAJA":        return "Baja";
            case FiltroReporte.ESTADO_VENCIDAS: return "Vencidas";
            case FiltroReporte.ESTADO_ABIERTAS: return "Pendientes y en curso";
            default:
                String s = valor.replace('_', ' ').toLowerCase(Locale.ROOT);
                return Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }
    }

    /** 6178 → "6.178" */
    public static String numero(int n) {
        return NumberFormat.getIntegerInstance(new Locale("es", "AR")).format(n);
    }
}
