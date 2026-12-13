package com.ecogestion.app.activities;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.ecogestion.app.R;
import com.ecogestion.app.adapters.TareaAdapter;
import com.ecogestion.app.database.DatabaseHelper;
import com.ecogestion.app.database.dao.TareaDAO;
import com.ecogestion.app.database.dao.UsuarioDAO;
import com.ecogestion.app.models.Tarea;
import com.ecogestion.app.utils.FiltroReporte;
import com.ecogestion.app.utils.RolHelper;
import com.ecogestion.app.utils.SessionManager;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.floatingactionbutton.FloatingActionButton;

import java.util.ArrayList;
import java.util.List;

public class TareasActivity extends AppCompatActivity
        implements TareaAdapter.OnTareaListener {

    private static final int REQUEST_FORM = 1;

    /** Extra opcional para abrir la pantalla ya filtrada (ej. desde el dashboard). */
    public static final String EXTRA_FILTRO        = "extra_filtro_tareas";
    public static final String FILTRO_TODAS        = "TODAS";
    public static final String FILTRO_PENDIENTES   = "PENDIENTES";
    public static final String FILTRO_VENCIDAS     = "VENCIDAS";
    public static final String FILTRO_COMPLETADAS  = "COMPLETADAS";

    private String filtroActual = FILTRO_TODAS;
    private TextView tvResultados;
    private TextView tvVacio;

    private RecyclerView recyclerTareas;
    private View layoutVacio;
    private TareaDAO tareaDAO;
    private UsuarioDAO usuarioDAO;
    private SessionManager sessionManager;
    private List<Tarea> listaTareas;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_tareas);

        DatabaseHelper db = DatabaseHelper.getInstance(this);
        tareaDAO       = new TareaDAO(db);
        usuarioDAO     = new UsuarioDAO(db);
        sessionManager = new SessionManager(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) getSupportActionBar().setDisplayShowTitleEnabled(false);
        toolbar.setNavigationOnClickListener(v -> finish());

        recyclerTareas = findViewById(R.id.recyclerTareas);
        layoutVacio    = findViewById(R.id.layoutVacio);
        tvResultados   = findViewById(R.id.tvResultadosTareas);
        tvVacio        = findViewById(R.id.tvVacioTareas);
        recyclerTareas.setLayoutManager(new LinearLayoutManager(this));

        if (savedInstanceState != null && savedInstanceState.containsKey("filtro")) {
            filtroActual = savedInstanceState.getString("filtro", FILTRO_TODAS);
        } else {
            String extra = getIntent().getStringExtra(EXTRA_FILTRO);
            if (extra != null) filtroActual = extra;
        }
        configurarChips();

        FloatingActionButton fab = findViewById(R.id.fabAgregarTarea);
        if (RolHelper.puedeCrearTareas(sessionManager.getRol())) {
            fab.setOnClickListener(v -> abrirFormulario(null));
        } else {
            fab.setVisibility(View.GONE);
        }

    }

    private void configurarChips() {
        ChipGroup group = findViewById(R.id.chipGroupFiltro);
        switch (filtroActual) {
            case FILTRO_PENDIENTES:  group.check(R.id.chipPendientes);  break;
            case FILTRO_VENCIDAS:    group.check(R.id.chipVencidas);    break;
            case FILTRO_COMPLETADAS: group.check(R.id.chipCompletadas); break;
            default:                 group.check(R.id.chipTodas);       break;
        }
        group.setOnCheckedStateChangeListener((g, ids) -> {
            if (ids.isEmpty()) return;
            int id = ids.get(0);
            if (id == R.id.chipPendientes)       filtroActual = FILTRO_PENDIENTES;
            else if (id == R.id.chipVencidas)    filtroActual = FILTRO_VENCIDAS;
            else if (id == R.id.chipCompletadas) filtroActual = FILTRO_COMPLETADAS;
            else                                 filtroActual = FILTRO_TODAS;
            cargarTareas();
        });
    }

    private List<Tarea> aplicarFiltro(List<Tarea> todas) {
        if (FILTRO_TODAS.equals(filtroActual)) return todas;
        List<Tarea> out = new ArrayList<>();
        for (Tarea t : todas) {
            boolean incluir;
            switch (filtroActual) {
                case FILTRO_PENDIENTES:  incluir = FiltroReporte.estaAbierta(t);         break;
                case FILTRO_VENCIDAS:    incluir = FiltroReporte.estaVencida(t);         break;
                case FILTRO_COMPLETADAS: incluir = "COMPLETADA".equals(t.getEstado());   break;
                default:                 incluir = true;
            }
            if (incluir) out.add(t);
        }
        return out;
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargarTareas();
    }

    private void cargarTareas() {
        List<Tarea> todas = tareaDAO.obtenerTodas();
        listaTareas = aplicarFiltro(todas);
        boolean filtrado = !FILTRO_TODAS.equals(filtroActual);
        tvResultados.setText(filtrado
                ? listaTareas.size() + " de " + todas.size() + " tareas"
                : todas.size() + (todas.size() == 1 ? " tarea" : " tareas"));

        if (listaTareas.isEmpty()) {
            recyclerTareas.setVisibility(View.GONE);
            layoutVacio.setVisibility(View.VISIBLE);
            tvVacio.setText(filtrado
                    ? "No hay tareas con este filtro"
                    : "No hay tareas registradas");
        } else {
            recyclerTareas.setVisibility(View.VISIBLE);
            layoutVacio.setVisibility(View.GONE);
            boolean edit = RolHelper.puedeCrearTareas(sessionManager.getRol());
            boolean del  = RolHelper.puedeEliminarTareas(sessionManager.getRol());
            recyclerTareas.setAdapter(new TareaAdapter(listaTareas, this, edit, del));
        }
    }

    private void abrirFormulario(Tarea tarea) {
        Intent intent = new Intent(this, FormTareaActivity.class);
        if (tarea != null) {
            intent.putExtra(FormTareaActivity.EXTRA_TAREA_ID, tarea.getId());
        }
        startActivityForResult(intent, REQUEST_FORM);
    }

    @Override
    public void onEditar(Tarea tarea) {
        abrirFormulario(tarea);
    }

    @Override
    public void onEliminar(Tarea tarea) {
        new AlertDialog.Builder(this)
                .setTitle("Eliminar tarea")
                .setMessage("¿Estás seguro de que querés eliminar \"" + tarea.getTitulo() + "\"?\n"
                        + "Esta acción no se puede deshacer.")
                .setPositiveButton("Eliminar", (dialog, which) -> {
                    tareaDAO.eliminar(tarea.getId());
                    usuarioDAO.registrarAcceso(
                            sessionManager.getUsuarioId(),
                            "ELIMINAR_TAREA",
                            "Tarea eliminada: " + tarea.getTitulo()
                    );
                    cargarTareas();
                })
                .setNegativeButton("Cancelar", null)
                .show();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString("filtro", filtroActual);
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_FORM && resultCode == RESULT_OK) {
            cargarTareas();
        }
    }
}
