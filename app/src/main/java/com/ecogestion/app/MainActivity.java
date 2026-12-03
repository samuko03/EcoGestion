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

public class MainActivity extends AppCompatActivity implements NavigationView.OnNavigationItemSelectedListener {

    private DrawerLayout drawerLayout;
    private SessionManager sessionManager;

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
        actualizarContadores();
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

    private void actualizarContadores() {
        DatabaseHelper db = DatabaseHelper.getInstance(this);

        // Plantaciones: cantidad de jornadas/lotes + total de ejemplares plantados
        List<Plantacion> plantaciones = new PlantacionDAO(db).obtenerTodas();
        int totalPlantines = 0;
        Set<Integer> especiesEnUso = new HashSet<>();
        for (Plantacion p : plantaciones) {
            totalPlantines += p.getCantidadArboles();
            if (p.getEspecieId() > 0) especiesEnUso.add(p.getEspecieId());
        }
        setTexto(R.id.txtCountPlantaciones, Etiquetas.numero(plantaciones.size()));
        setTexto(R.id.txtTituloPlantaciones,
                plantaciones.size() == 1 ? "Plantación registrada" : "Plantaciones registradas");
        setTexto(R.id.txtDetallePlantaciones, Etiquetas.numero(totalPlantines) + " plantines en total");

        // Zonas: total y cuántas están activas
        List<Zona> zonas = new ZonaDAO(db).obtenerTodas();
        int zonasActivas = 0;
        for (Zona z : zonas) if ("ACTIVA".equals(z.getEstado())) zonasActivas++;
        setTexto(R.id.txtCountZonas, Etiquetas.numero(zonas.size()));
        setTexto(R.id.txtTituloZonas, zonas.size() == 1 ? "Zona de trabajo" : "Zonas de trabajo");
        setTexto(R.id.txtDetalleZonas, zonasActivas + (zonasActivas == 1 ? " activa" : " activas"));

        // Especies: catálogo vs. las que realmente se usan
        int especies = new EspecieDAO(db).contarTodas();
        setTexto(R.id.txtCountEspecies, Etiquetas.numero(especies));
        setTexto(R.id.txtTituloEspecies, especies == 1 ? "Especie catalogada" : "Especies catalogadas");
        setTexto(R.id.txtDetalleEspecies, especiesEnUso.size() + " usadas en plantaciones");

        // Tareas: abiertas (pendientes + en curso) y cuántas están vencidas
        int abiertas = 0, enCurso = 0, vencidas = 0;
        for (Tarea t : new TareaDAO(db).obtenerTodas()) {
            if (!FiltroReporte.estaAbierta(t)) continue;
            abiertas++;
            if ("EN_CURSO".equals(t.getEstado())) enCurso++;
            if (FiltroReporte.estaVencida(t)) vencidas++;
        }
        setTexto(R.id.txtCountTareas, Etiquetas.numero(abiertas));
        setTexto(R.id.txtTituloTareas, abiertas == 1 ? "Tarea pendiente" : "Tareas pendientes");
        TextView detalleTareas = findViewById(R.id.txtDetalleTareas);
        if (vencidas > 0) {
            detalleTareas.setText(vencidas + (vencidas == 1 ? " vencida" : " vencidas")
                    + " · " + enCurso + " en curso");
            detalleTareas.setTextColor(ContextCompat.getColor(this, R.color.error_red));
        } else {
            detalleTareas.setText(abiertas == 0 ? "Todo al día" : "Sin vencidas · " + enCurso + " en curso");
            detalleTareas.setTextColor(ContextCompat.getColor(this, R.color.green_dark));
        }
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
                    0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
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
