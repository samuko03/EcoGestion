package com.ecogestion.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.MenuItem;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.ActionBarDrawerToggle;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.Toolbar;
import androidx.core.content.ContextCompat;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.ecogestion.app.activities.AuditoriaActivity;
import com.ecogestion.app.activities.LoginActivity;
import com.ecogestion.app.activities.EspeciesActivity;
import com.ecogestion.app.activities.ZonasActivity;
import com.ecogestion.app.activities.UsuariosActivity;
import com.ecogestion.app.activities.PlantacionesActivity;
import com.ecogestion.app.activities.TareasActivity;
import com.ecogestion.app.activities.ReportesActivity;
import com.ecogestion.app.database.DatabaseHelper;
import com.ecogestion.app.database.dao.EspecieDAO;
import com.ecogestion.app.database.dao.PlantacionDAO;
import com.ecogestion.app.database.dao.TareaDAO;
import com.ecogestion.app.database.dao.ZonaDAO;
import com.ecogestion.app.models.Plantacion;
import com.ecogestion.app.models.Tarea;
import com.ecogestion.app.models.Zona;
import com.ecogestion.app.utils.Etiquetas;
import com.ecogestion.app.utils.FiltroReporte;
import com.ecogestion.app.utils.RolHelper;
import com.ecogestion.app.utils.SessionManager;
import com.google.android.material.navigation.NavigationView;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    private DrawerLayout drawerLayout;
    private SessionManager sessionManager;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        sessionManager = new SessionManager(this);

        Toolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);

        drawerLayout = findViewById(R.id.drawerLayout);
        NavigationView navigationView = findViewById(R.id.navigationView);
        navigationView.setNavigationItemSelectedListener(this);

        ActionBarDrawerToggle toggle = new ActionBarDrawerToggle(
                this, drawerLayout, toolbar,
                R.string.nav_open, R.string.nav_close);
        drawerLayout.addDrawerListener(toggle);
        toggle.syncState();

        configurarBienvenida(navigationView);
        aplicarPermisosMenu(navigationView);
        ajustarLayoutTarjetas();
        configurarTarjetas();
    }

    @Override
    protected void onResume() {
        super.onResume();
        executor.execute(() -> {
            final Runnable[] updates = calcularContadores();
            runOnUiThread(() -> { for (Runnable r : updates) r.run(); });
        });
    }

    private void aplicarPermisosMenu(NavigationView navigationView) {
        String rol = sessionManager.getRol();
        android.view.Menu menu = navigationView.getMenu();

        // Usuarios y Auditoría: solo ADMIN
        menu.findItem(R.id.nav_usuarios).setVisible(RolHelper.puedeVerMenuUsuarios(rol));
        menu.findItem(R.id.nav_auditoria).setVisible(RolHelper.puedeVerMenuUsuarios(rol));

        // Reportes: todos excepto OPERADOR
        menu.findItem(R.id.nav_reportes).setVisible(RolHelper.puedeVerReportes(rol));
    }

    private void configurarBienvenida(NavigationView navigationView) {
        TextView txtBienvenida = findViewById(R.id.txtBienvenida);
        txtBienvenida.setText("Bienvenido/a, " + sessionManager.getNombre());

        android.view.View header = navigationView.getHeaderView(0);
        TextView navNombre = header.findViewById(R.id.navHeaderNombre);
        navNombre.setText(sessionManager.getNombreCompleto());

        // Mostrar rol debajo del nombre si existe el TextView
        TextView navRol = header.findViewById(R.id.navHeaderRol);
        if (navRol != null) {
            navRol.setText(RolHelper.etiqueta(sessionManager.getRol()));
        }
    }

    /** Ejecutar en hilo de fondo. Devuelve lambdas de UI listas para runOnUiThread. */
    private Runnable[] calcularContadores() {
        DatabaseHelper db = DatabaseHelper.getInstance(this);

        // Plantaciones
        List<Plantacion> plantaciones = new PlantacionDAO(db).obtenerTodas();
        int totalPlantines = 0;
        Set<Integer> especiesEnUso = new HashSet<>();
        for (Plantacion p : plantaciones) {
            totalPlantines += p.getCantidadArboles();
            if (p.getEspecieId() > 0) especiesEnUso.add(p.getEspecieId());
        }
        final int cntPlant = plantaciones.size();
        final int cntPlantines = totalPlantines;
        final int cntEspUsadas = especiesEnUso.size();

        // Zonas
        List<Zona> zonas = new ZonaDAO(db).obtenerTodas();
        int zonasActivas = 0;
        for (Zona z : zonas) if ("ACTIVA".equals(z.getEstado())) zonasActivas++;
        final int cntZonas = zonas.size();
        final int cntActivas = zonasActivas;

        // Especies
        final int cntEsp = new EspecieDAO(db).contarTodas();

        // Tareas
        int abiertas = 0, enCurso = 0, vencidas = 0;
        for (Tarea t : new TareaDAO(db).obtenerTodas()) {
            if (!FiltroReporte.estaAbierta(t)) continue;
            abiertas++;
            if ("EN_CURSO".equals(t.getEstado())) enCurso++;
            if (FiltroReporte.estaVencida(t)) vencidas++;
        }
        final int cntAbiertas = abiertas;
        final int cntEnCurso  = enCurso;
        final int cntVencidas = vencidas;

        return new Runnable[]{
            () -> {
                setTexto(R.id.txtCountPlantaciones, Etiquetas.numero(cntPlant));
                setTexto(R.id.txtTituloPlantaciones,
                        cntPlant == 1 ? "Plantación registrada" : "Plantaciones registradas");
                setTexto(R.id.txtDetallePlantaciones,
                        Etiquetas.numero(cntPlantines) + " plantines en total");
            },
            () -> {
                setTexto(R.id.txtCountZonas, Etiquetas.numero(cntZonas));
                setTexto(R.id.txtTituloZonas,
                        cntZonas == 1 ? "Zona de trabajo" : "Zonas de trabajo");
                setTexto(R.id.txtDetalleZonas,
                        cntActivas + (cntActivas == 1 ? " activa" : " activas"));
            },
            () -> {
                setTexto(R.id.txtCountEspecies, Etiquetas.numero(cntEsp));
                setTexto(R.id.txtTituloEspecies,
                        cntEsp == 1 ? "Especie catalogada" : "Especies catalogadas");
                setTexto(R.id.txtDetalleEspecies, cntEspUsadas + " usadas en plantaciones");
            },
            () -> {
                setTexto(R.id.txtCountTareas, Etiquetas.numero(cntAbiertas));
                setTexto(R.id.txtTituloTareas,
                        cntAbiertas == 1 ? "Tarea pendiente" : "Tareas pendientes");
                TextView det = findViewById(R.id.txtDetalleTareas);
                if (cntVencidas > 0) {
                    det.setText(cntVencidas + (cntVencidas == 1 ? " vencida" : " vencidas")
                            + " · " + cntEnCurso + " en curso");
                    det.setTextColor(ContextCompat.getColor(this, R.color.error_red));
                } else {
                    det.setText(cntAbiertas == 0 ? "Todo al día"
                            : "Sin vencidas · " + cntEnCurso + " en curso");
                    det.setTextColor(ContextCompat.getColor(this, R.color.green_dark));
                }
            }
        };
    }

    private void setTexto(int id, String texto) {
        ((TextView) findViewById(id)).setText(texto);
    }

    /** En pantallas anchas (tablet / escritorio) las 4 tarjetas van en una sola fila. */
    private void ajustarLayoutTarjetas() {
        if (getResources().getConfiguration().screenWidthDp < 600) return;
        LinearLayout stats = findViewById(R.id.layoutStats);
        stats.setOrientation(LinearLayout.HORIZONTAL);
        for (int id : new int[]{R.id.filaStats1, R.id.filaStats2}) {
            View fila = findViewById(id);
            fila.setLayoutParams(new LinearLayout.LayoutParams(
                    0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        }
    }

    /** Cada tarjeta funciona como atajo al módulo correspondiente. */
    private void configurarTarjetas() {
        findViewById(R.id.cardPlantaciones).setOnClickListener(v ->
                startActivity(new Intent(this, PlantacionesActivity.class)));
        findViewById(R.id.cardZonas).setOnClickListener(v ->
                startActivity(new Intent(this, ZonasActivity.class)));
        findViewById(R.id.cardEspecies).setOnClickListener(v ->
                startActivity(new Intent(this, EspeciesActivity.class)));
        findViewById(R.id.cardTareas).setOnClickListener(v -> {
            Intent i = new Intent(this, TareasActivity.class);
            i.putExtra(TareasActivity.EXTRA_FILTRO, TareasActivity.FILTRO_PENDIENTES);
            startActivity(i);
        });

        View cardReportes = findViewById(R.id.cardReportes);
        if (RolHelper.puedeVerReportes(sessionManager.getRol())) {
            cardReportes.setOnClickListener(v ->
                    startActivity(new Intent(this, ReportesActivity.class)));
        } else {
            cardReportes.setVisibility(View.GONE);
        }
    }

    @Override
    public boolean onNavigationItemSelected(MenuItem item) {
        int id = item.getItemId();

        if (id == R.id.nav_plantaciones) {
            startActivity(new Intent(this, PlantacionesActivity.class));
        } else if (id == R.id.nav_zonas) {
            startActivity(new Intent(this, ZonasActivity.class));
        } else if (id == R.id.nav_especies) {
            startActivity(new Intent(this, EspeciesActivity.class));
        } else if (id == R.id.nav_tareas) {
            startActivity(new Intent(this, TareasActivity.class));
        } else if (id == R.id.nav_reportes) {
            startActivity(new Intent(this, ReportesActivity.class));
        } else if (id == R.id.nav_usuarios) {
            startActivity(new Intent(this, UsuariosActivity.class));
        } else if (id == R.id.nav_auditoria) {
            startActivity(new Intent(this, AuditoriaActivity.class));
        } else if (id == R.id.nav_cerrar_sesion) {
            cerrarSesion();
        }

        drawerLayout.closeDrawer(GravityCompat.START);
        return true;
    }

    private void cerrarSesion() {
        sessionManager.cerrarSesion();
        Intent intent = new Intent(this, LoginActivity.class);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() {
        if (drawerLayout.isDrawerOpen(GravityCompat.START)) {
            drawerLayout.closeDrawer(GravityCompat.START);
        } else {
            super.onBackPressed();
        }
    }
}
