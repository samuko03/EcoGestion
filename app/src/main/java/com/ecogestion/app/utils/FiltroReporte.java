package com.ecogestion.app.utils;

import com.ecogestion.app.models.Plantacion;
import com.ecogestion.app.models.Tarea;

import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Filtros opcionales que se aplican a los reportes PDF.
 * Un campo en 0 / null / vacío significa "sin filtro".
 * Las fechas se manejan en formato dd/MM/yyyy (el mismo que guarda la base).
 */
public class FiltroReporte {

    /** Estado especial (no existe en la base) para tareas abiertas con fecha límite pasada. */
    public static final String ESTADO_VENCIDAS = "VENCIDAS";
    /** Estado especial: PENDIENTE + EN_CURSO. */
    public static final String ESTADO_ABIERTAS = "ABIERTAS";

    public int    zonaId;
    public String zonaNombre;
    public int    especieId;
    public String especieNombre;
    public String estado;      // valor de la base, o ESTADO_VENCIDAS / ESTADO_ABIERTAS
    public String prioridad;   // ALTA | MEDIA | BAJA
    public String fechaDesde;  // dd/MM/yyyy
    public String fechaHasta;  // dd/MM/yyyy

    public static FiltroReporte vacio() { return new FiltroReporte(); }

    public boolean tieneFiltros() {
        return zonaId > 0 || especieId > 0 || !vacio(estado) || !vacio(prioridad)
                || !vacio(fechaDesde) || !vacio(fechaHasta);
    }

    /** Texto legible para imprimir en el PDF, ej: "Zona: Achala · Estado: Pendiente · Desde 01/01/2024". */
    public String descripcion() {
        List<String> partes = new ArrayList<>();
        if (zonaId > 0 && zonaNombre != null)       partes.add("Zona: " + zonaNombre);
        if (especieId > 0 && especieNombre != null) partes.add("Especie: " + especieNombre);
        if (!vacio(estado))    partes.add("Estado: " + Etiquetas.estado(estado));
        if (!vacio(prioridad)) partes.add("Prioridad: " + Etiquetas.estado(prioridad));
        if (!vacio(fechaDesde) && !vacio(fechaHasta)) partes.add("Período: " + fechaDesde + " al " + fechaHasta);
        else if (!vacio(fechaDesde)) partes.add("Desde " + fechaDesde);
        else if (!vacio(fechaHasta)) partes.add("Hasta " + fechaHasta);
        if (partes.isEmpty()) return "Sin filtros (todos los registros)";
        StringBuilder sb = new StringBuilder("Filtros: ");
        for (int i = 0; i < partes.size(); i++) {
            if (i > 0) sb.append("  ·  ");
            sb.append(partes.get(i));
        }
        return sb.toString();
    }

    // ── Aplicación de filtros ──────────────────────────────────

    public List<Plantacion> filtrarPlantaciones(List<Plantacion> origen) {
        List<Plantacion> out = new ArrayList<>();
        for (Plantacion p : origen) {
            if (zonaId > 0 && p.getZonaId() != zonaId) continue;
            if (especieId > 0 && p.getEspecieId() != especieId) continue;
            if (!vacio(estado) && !estado.equals(p.getEstado())) continue;
            if (!fechaEnRango(p.getFechaPlantacion())) continue;
            out.add(p);
        }
        return out;
    }

    /** Filtra tareas. El rango de fechas se aplica sobre la fecha límite. */
    public List<Tarea> filtrarTareas(List<Tarea> origen) {
        List<Tarea> out = new ArrayList<>();
        for (Tarea t : origen) {
            if (zonaId > 0 && t.getZonaId() != zonaId) continue;
            if (!vacio(prioridad) && !prioridad.equals(t.getPrioridad())) continue;
            if (!vacio(estado)) {
                if (ESTADO_VENCIDAS.equals(estado)) {
                    if (!estaVencida(t)) continue;
                } else if (ESTADO_ABIERTAS.equals(estado)) {
                    if (!estaAbierta(t)) continue;
                } else if (!estado.equals(t.getEstado())) {
                    continue;
                }
            }
            if (!fechaEnRango(t.getFechaLimite())) continue;
            out.add(t);
        }
        return out;
    }

    /** Sólo usa zona y fechas: para filtrar tareas dentro de reportes que no son "de tareas". */
    public List<Tarea> filtrarTareasPorZonaYFecha(List<Tarea> origen) {
        List<Tarea> out = new ArrayList<>();
        for (Tarea t : origen) {
            if (zonaId > 0 && t.getZonaId() != zonaId) continue;
            if (!fechaEnRango(t.getFechaLimite())) continue;
            out.add(t);
        }
        return out;
    }

    public boolean fechaEnRango(String fecha) {
        if (vacio(fechaDesde) && vacio(fechaHasta)) return true;
        Date d = parse(fecha);
        if (d == null) return false; // sin fecha no puede ubicarse en un período
        Date desde = parse(fechaDesde);
        Date hasta = parse(fechaHasta);
        if (desde != null && d.before(desde)) return false;
        if (hasta != null && d.after(hasta))  return false;
        return true;
    }

    // ── Helpers estáticos reutilizables ────────────────────────

    public static boolean estaAbierta(Tarea t) {
        return "PENDIENTE".equals(t.getEstado()) || "EN_CURSO".equals(t.getEstado());
    }

    /** Abierta y con fecha límite anterior a hoy. */
    public static boolean estaVencida(Tarea t) {
        if (!estaAbierta(t)) return false;
        Date limite = parse(t.getFechaLimite());
        return limite != null && limite.before(hoy());
    }

    public static Date parse(String fecha) {
        if (vacio(fecha)) return null;
        try {
            SimpleDateFormat f = new SimpleDateFormat("dd/MM/yyyy", new Locale("es", "AR"));
            f.setLenient(false);
            return f.parse(fecha.trim());
        } catch (ParseException e) {
            return null;
        }
    }

    private static Date hoy() {
        Calendar c = Calendar.getInstance();
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);
        return c.getTime();
    }

    private static boolean vacio(String s) {
        return s == null || s.trim().isEmpty();
    }
}
