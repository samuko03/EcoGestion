package com.ecogestion.app.activities;

import android.app.DatePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.FileProvider;

import com.ecogestion.app.R;
import com.ecogestion.app.database.DatabaseHelper;
import com.ecogestion.app.database.dao.EspecieDAO;
import com.ecogestion.app.database.dao.ZonaDAO;
import com.ecogestion.app.models.Especie;
import com.ecogestion.app.models.Zona;
import com.ecogestion.app.utils.Etiquetas;
import com.ecogestion.app.utils.FiltroReporte;
import com.ecogestion.app.utils.ReporteGenerator;
import com.ecogestion.app.utils.RolHelper;
import com.ecogestion.app.utils.SessionManager;
import com.google.android.material.button.MaterialButton;

import java.io.File;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class ReportesActivity extends AppCompatActivity {

    /** Cada reporte define qué filtros tienen sentido para él. */
    private enum TipoReporte {
        GENERAL("Resumen General", false, false, null, false,
                "Se aplica a la fecha de plantación y a la fecha límite de las tareas."),
        PLANTACIONES("Plantaciones", true, true,
                new String[]{"PLANIFICADA", "EN_PROCESO", "COMPLETADA", "CANCELADA"}, false,
                "Se aplica a la fecha de plantación."),
        TAREAS("Tareas", false, true,
                new String[]{FiltroReporte.ESTADO_ABIERTAS, "PENDIENTE", "EN_CURSO",
                        FiltroReporte.ESTADO_VENCIDAS, "COMPLETADA", "CANCELADA"}, true,
                "Se aplica a la fecha límite de cada tarea."),
        ZONAS("Zonas", false, true,
                new String[]{"ACTIVA", "PENDIENTE", "FINALIZADA"}, false,
                "Se aplica a las plantaciones y tareas que se listan en cada zona.");

        final String   nombre;
        final boolean  usaEspecie;
        final boolean  usaEstado;
        final String[] estados;
        final boolean  usaPrioridad;
        final String   ayudaPeriodo;

        TipoReporte(String nombre, boolean usaEspecie, boolean usaEstado, String[] estados,
                    boolean usaPrioridad, String ayudaPeriodo) {
            this.nombre       = nombre;
            this.usaEspecie   = usaEspecie;
            this.usaEstado    = usaEstado;
            this.estados      = estados;
            this.usaPrioridad = usaPrioridad;
            this.ayudaPeriodo = ayudaPeriodo;
        }
    }

    private static final String[] PRIORIDADES = {"ALTA", "MEDIA", "BAJA"};

    private ReporteGenerator generator;
    private List<Zona>    zonas    = new ArrayList<>();
    private List<Especie> especies = new ArrayList<>();
    /** Último filtro usado en cada reporte, para no tener que cargarlo de nuevo. */
    private final Map<TipoReporte, FiltroReporte> filtros = new EnumMap<>(TipoReporte.class);

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_reportes);

        String rol = new SessionManager(this).getRol();
        if (!RolHelper.puedeVerReportes(rol)) {
            Toast.makeText(this, "Tu rol no tiene acceso a reportes", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        generator = new ReporteGenerator(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayShowTitleEnabled(false);
        toolbar.setNavigationOnClickListener(v -> finish());

        findViewById(R.id.btnReporteGeneral).setOnClickListener(v -> mostrarFiltros(TipoReporte.GENERAL));
        findViewById(R.id.btnReportePlantaciones).setOnClickListener(v -> mostrarFiltros(TipoReporte.PLANTACIONES));
        findViewById(R.id.btnReporteTareas).setOnClickListener(v -> mostrarFiltros(TipoReporte.TAREAS));
        findViewById(R.id.btnReporteZonas).setOnClickListener(v -> mostrarFiltros(TipoReporte.ZONAS));

        findViewById(R.id.btnReporteGrafico).setOnClickListener(v ->
                startActivity(new Intent(this, ReporteGraficoActivity.class)));
    }

    @Override
    protected void onResume() {
        super.onResume();
        DatabaseHelper db = DatabaseHelper.getInstance(this);
        zonas    = new ZonaDAO(db).obtenerTodas();
        especies = new EspecieDAO(db).obtenerTodas();
    }

    // ── Diálogo de filtros ─────────────────────────────────────

    private void mostrarFiltros(TipoReporte tipo) {
        FiltroReporte previo = filtros.get(tipo);
        if (previo == null) previo = new FiltroReporte();
        final FiltroReporte f = previo;

        View view = getLayoutInflater().inflate(R.layout.dialog_filtros_reporte, null);

        Spinner spZona      = view.findViewById(R.id.spinnerFiltroZona);
        Spinner spEspecie   = view.findViewById(R.id.spinnerFiltroEspecie);
        Spinner spEstado    = view.findViewById(R.id.spinnerFiltroEstado);
        Spinner spPrioridad = view.findViewById(R.id.spinnerFiltroPrioridad);
        MaterialButton btnDesde = view.findViewById(R.id.btnFiltroDesde);
        MaterialButton btnHasta = view.findViewById(R.id.btnFiltroHasta);
        ((TextView) view.findViewById(R.id.txtAyudaPeriodo)).setText(tipo.ayudaPeriodo);
        if (tipo == TipoReporte.ZONAS) {
            ((TextView) view.findViewById(R.id.lblFiltroEstado)).setText("Estado de la zona");
        }

        view.findViewById(R.id.grupoEspecie).setVisibility(tipo.usaEspecie ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.grupoEstado).setVisibility(tipo.usaEstado ? View.VISIBLE : View.GONE);
        view.findViewById(R.id.grupoPrioridad).setVisibility(tipo.usaPrioridad ? View.VISIBLE : View.GONE);

        // Zona
        List<String> nZonas = new ArrayList<>();
        nZonas.add("Todas las zonas");
        int selZona = 0;
        for (int i = 0; i < zonas.size(); i++) {
            nZonas.add(zonas.get(i).getNombre());
            if (zonas.get(i).getId() == f.zonaId) selZona = i + 1;
        }
        spZona.setAdapter(adapter(nZonas));
        spZona.setSelection(selZona);

        // Especie
        List<String> nEsp = new ArrayList<>();
        nEsp.add("Todas las especies");
        int selEsp = 0;
        for (int i = 0; i < especies.size(); i++) {
            nEsp.add(especies.get(i).getNombre());
            if (especies.get(i).getId() == f.especieId) selEsp = i + 1;
        }
        spEspecie.setAdapter(adapter(nEsp));
        spEspecie.setSelection(selEsp);

        // Estado
        if (tipo.usaEstado) {
            spEstado.setAdapter(adapter(etiquetasConTodos(tipo.estados, "Todos los estados")));
            spEstado.setSelection(indiceDe(tipo.estados, f.estado));
        }

        // Prioridad
        if (tipo.usaPrioridad) {
            spPrioridad.setAdapter(adapter(etiquetasConTodos(PRIORIDADES, "Todas las prioridades")));
            spPrioridad.setSelection(indiceDe(PRIORIDADES, f.prioridad));
        }

        // Período: guardamos las fechas elegidas en un array para poder modificarlas desde lambdas
        final String[] fechas = {f.fechaDesde, f.fechaHasta};
        actualizarBotonFecha(btnDesde, "Desde", fechas[0]);
        actualizarBotonFecha(btnHasta, "Hasta", fechas[1]);
        btnDesde.setOnClickListener(v -> elegirFecha(fechas[0], fecha -> {
            fechas[0] = fecha;
            actualizarBotonFecha(btnDesde, "Desde", fecha);
        }));
        btnHasta.setOnClickListener(v -> elegirFecha(fechas[1], fecha -> {
            fechas[1] = fecha;
            actualizarBotonFecha(btnHasta, "Hasta", fecha);
        }));

        view.findViewById(R.id.btnLimpiarFiltrosReporte).setOnClickListener(v -> {
            spZona.setSelection(0);
            spEspecie.setSelection(0);
            if (tipo.usaEstado)    spEstado.setSelection(0);
            if (tipo.usaPrioridad) spPrioridad.setSelection(0);
            fechas[0] = null;
            fechas[1] = null;
            actualizarBotonFecha(btnDesde, "Desde", null);
            actualizarBotonFecha(btnHasta, "Hasta", null);
        });

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle("Reporte de " + tipo.nombre + " — filtros")
                .setView(view)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Generar PDF", null) // listener propio para poder validar
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            Date desde = FiltroReporte.parse(fechas[0]);
            Date hasta = FiltroReporte.parse(fechas[1]);
            if (desde != null && hasta != null && desde.after(hasta)) {
                Toast.makeText(this, "La fecha «Desde» no puede ser posterior a «Hasta»",
                        Toast.LENGTH_LONG).show();
                return;
            }

            FiltroReporte nuevo = new FiltroReporte();
            int pz = spZona.getSelectedItemPosition();
            if (pz > 0) {
                nuevo.zonaId     = zonas.get(pz - 1).getId();
                nuevo.zonaNombre = zonas.get(pz - 1).getNombre();
            }
            if (tipo.usaEspecie) {
                int pe = spEspecie.getSelectedItemPosition();
                if (pe > 0) {
                    nuevo.especieId     = especies.get(pe - 1).getId();
                    nuevo.especieNombre = especies.get(pe - 1).getNombre();
                }
            }
            if (tipo.usaEstado && spEstado.getSelectedItemPosition() > 0) {
                nuevo.estado = tipo.estados[spEstado.getSelectedItemPosition() - 1];
            }
            if (tipo.usaPrioridad && spPrioridad.getSelectedItemPosition() > 0) {
                nuevo.prioridad = PRIORIDADES[spPrioridad.getSelectedItemPosition() - 1];
            }
            nuevo.fechaDesde = fechas[0];
            nuevo.fechaHasta = fechas[1];

            filtros.put(tipo, nuevo);
            dialog.dismiss();
            generar(tipo, nuevo);
        }));

        dialog.show();
    }

    private void generar(TipoReporte tipo, FiltroReporte f) {
        switch (tipo) {
            case GENERAL:
                generarYCompartir(() -> generator.generarResumenGeneral(f), tipo.nombre); break;
            case PLANTACIONES:
                generarYCompartir(() -> generator.generarReportePlantaciones(f), tipo.nombre); break;
            case TAREAS:
                generarYCompartir(() -> generator.generarReporteTareas(f), tipo.nombre); break;
            case ZONAS:
                generarYCompartir(() -> generator.generarReporteZonas(f), tipo.nombre); break;
        }
    }

    // ── Helpers de UI ──────────────────────────────────────────

    private ArrayAdapter<String> adapter(List<String> items) {
        ArrayAdapter<String> ad = new ArrayAdapter<>(this,
                android.R.layout.simple_spinner_item, items);
        ad.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        return ad;
    }

    private List<String> etiquetasConTodos(String[] valores, String todos) {
        List<String> out = new ArrayList<>();
        out.add(todos);
        for (String v : valores) out.add(Etiquetas.estado(v));
        return out;
    }

    private int indiceDe(String[] valores, String valor) {
        if (valor == null) return 0;
        for (int i = 0; i < valores.length; i++) if (valores[i].equals(valor)) return i + 1;
        return 0;
    }

    private void actualizarBotonFecha(MaterialButton btn, String prefijo, String fecha) {
        btn.setText(fecha == null || fecha.isEmpty() ? prefijo : prefijo + ": " + fecha);
    }

    private interface OnFecha { void elegida(String fecha); }

    private void elegirFecha(String actual, OnFecha callback) {
        Calendar cal = Calendar.getInstance();
        Date d = FiltroReporte.parse(actual);
        if (d != null) cal.setTime(d);
        new DatePickerDialog(this, (picker, year, month, day) ->
                callback.elegida(String.format(new Locale("es", "AR"), "%02d/%02d/%04d",
                        day, month + 1, year)),
                cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))
                .show();
    }

    // ── Generación y envío ─────────────────────────────────────

    private void generarYCompartir(GeneradorPdf generador, String nombre) {
        // Deshabilitar botones mientras genera
        setButtonsEnabled(false);
        Toast.makeText(this, "Generando reporte…", Toast.LENGTH_SHORT).show();

        new Thread(() -> {
            try {
                File pdf = generador.generar();
                runOnUiThread(() -> {
                    setButtonsEnabled(true);
                    compartirPdf(pdf, nombre);
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setButtonsEnabled(true);
                    Toast.makeText(this,
                            "Error al generar el reporte: " + e.getMessage(),
                            Toast.LENGTH_LONG).show();
                });
            }
        }).start();
    }

    private void compartirPdf(File pdf, String nombre) {
        Uri uri = FileProvider.getUriForFile(
                this,
                getPackageName() + ".fileprovider",
                pdf);

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("application/pdf");
        intent.putExtra(Intent.EXTRA_STREAM, uri);
        intent.putExtra(Intent.EXTRA_SUBJECT, "Reporte EcoGestión — " + nombre);
        intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);

        startActivity(Intent.createChooser(intent, "Compartir reporte"));
    }

    private void setButtonsEnabled(boolean enabled) {
        int[] ids = {
                R.id.btnReporteGeneral,
                R.id.btnReportePlantaciones,
                R.id.btnReporteTareas,
                R.id.btnReporteZonas,
                R.id.btnReporteGrafico
        };
        for (int id : ids) {
            View v = findViewById(id);
            if (v != null) v.setEnabled(enabled);
        }
    }

    // Interfaz funcional para pasar el método de generación
    interface GeneradorPdf {
        File generar() throws Exception;
    }
}
