package com.example.smartdrop;

import android.content.SharedPreferences;
import android.content.res.Configuration;
import android.graphics.Color;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ScrollView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.core.widget.NestedScrollView;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.progressindicator.LinearProgressIndicator;
import com.google.android.material.snackbar.Snackbar;
import android.widget.FrameLayout;
import android.content.Intent;

/**
 * Activity base que aplica los insets del sistema (barra de estado y barra de
 * navegación/gestos) como padding al layout raíz, para que el contenido no se
 * dibuje debajo de ellas (edge-to-edge de Android 15+).
 *
 * Uso: hacer que cada Activity extienda BaseActivity en vez de AppCompatActivity.
 */
public abstract class BaseActivity extends AppCompatActivity {

    /** Gotita, la asistente: botón en la esquina y su panel (null en login, registro y portada). */
    private GotitaVista gotita;

    @Override
    protected void onPostCreate(Bundle savedInstanceState) {
        super.onPostCreate(savedInstanceState);
        gotita = GotitaVista.adjuntar(this);
    }

    /**
     * Pide una carita a Gotita: "preocupada" (fuga, tanque bajo), "celebrando" (el usuario ahorró agua) o
     * "feliz". Con duracion 0 se queda así en esta pantalla; si no, vuelve sola a la de antes.
     */
    protected void animoGotita(String animo, long duracion) {
        if (gotita != null) gotita.ponerAnimo(animo, duracion);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (gotita != null) gotita.reanudar();
    }

    @Override
    protected void onPause() {
        if (gotita != null) gotita.pausar();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        if (gotita != null) gotita.destruir();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (gotita != null) gotita.alResultadoPermiso(requestCode, grantResults);
    }

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        SharedPreferences prefs = getSharedPreferences("sesion", MODE_PRIVATE);
        boolean modoOscuro = prefs.getBoolean("modo_oscuro", false);
        if (modoOscuro) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES);
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO);
        }

        super.onCreate(savedInstanceState);
        getWindow().setNavigationBarColor(Color.TRANSPARENT);
        aplicarAparienciaBarras();
    }

    /**
     * Iconos oscuros en la barra de estado y de navegación en modo claro (fondo page claro) y
     * claros en modo oscuro. Antes de Android 8.0 la barra de navegación no admite iconos oscuros,
     * así que en modo claro se le da fondo ink para que sus botones sigan viéndose.
     */
    private void aplicarAparienciaBarras() {
        boolean noche = (getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat barras =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        barras.setAppearanceLightStatusBars(!noche);
        barras.setAppearanceLightNavigationBars(!noche);
        if (!noche && Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            getWindow().setNavigationBarColor(ContextCompat.getColor(this, R.color.ink));
        }
    }

    @Override
    public void setContentView(int layoutResID) {
        super.setContentView(layoutResID);
        aplicarInsets();
    }

    private void aplicarInsets() {
        View raiz = findViewById(android.R.id.content);
        if (!(raiz instanceof ViewGroup)) return;
        View contenido = ((ViewGroup) raiz).getChildAt(0);
        if (contenido == null) return;

        final int paddingIzq = contenido.getPaddingLeft();
        final int paddingTop = contenido.getPaddingTop();
        final int paddingDer = contenido.getPaddingRight();
        final int paddingBot = contenido.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(contenido, (v, insets) -> {
            Insets barras = insets.getInsets(
                    WindowInsetsCompat.Type.systemBars()
                            | WindowInsetsCompat.Type.displayCutout());
            Insets ime = insets.getInsets(WindowInsetsCompat.Type.ime());

            // Si la pantalla tiene barra de navegación inferior, el padding de
            // la barra de gestos lo recibe la propia barra (para quedar pegada
            // justo arriba de los botones del teléfono), no el contenedor.
            BottomNavigationView bottomNav = buscarBottomNav(v);
            if (bottomNav != null) {
                v.setPadding(
                        paddingIzq + barras.left,
                        paddingTop + barras.top,
                        paddingDer + barras.right,
                        paddingBot);
                bottomNav.setPadding(
                        bottomNav.getPaddingLeft(),
                        bottomNav.getPaddingTop(),
                        bottomNav.getPaddingRight(),
                        Math.max(barras.bottom, ime.bottom));
            } else if (!(v instanceof ScrollView)
                    && !(v instanceof NestedScrollView)
                    && !(v instanceof RecyclerView)) {
                v.setPadding(
                        paddingIzq + barras.left,
                        paddingTop + barras.top,
                        paddingDer + barras.right,
                        paddingBot + Math.max(barras.bottom, ime.bottom));
            }

            return insets;
        });

        ViewCompat.requestApplyInsets(contenido);
    }

    /** Barra inferior compartida por las pantallas de tanque, calidad, presión y consumo. */
    protected void configurarBottomNav(int itemActual) {
        BottomNavigationView nav = findViewById(R.id.bottomNav);
        if (nav == null) return;
        nav.setSelectedItemId(itemActual);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == itemActual) return true;
            if (id == R.id.nav_tanque) {
                startActivity(new Intent(this, NivelTanqueActivity.class));
            } else if (id == R.id.nav_calidad) {
                startActivity(new Intent(this, CalidadActivity.class));
            } else if (id == R.id.nav_presion) {
                startActivity(new Intent(this, PresionActivity.class));
            } else if (id == R.id.nav_consumo) {
                startActivity(new Intent(this, ConsumoActivity.class));
            }
            finish();
            return true;
        });
    }

    // ── Carga y errores (mismo patrón que la web: "Cargando…" y, si falla, aviso con Reintentar) ──

    private LinearProgressIndicator barraCarga;
    private Snackbar avisoError;
    private boolean hayDatos = false;

    /** Antes de pedir datos: si la pantalla aún está vacía, sale una barrita de carga arriba. */
    protected void empezarCarga() {
        if (hayDatos) return;
        View raiz = findViewById(android.R.id.content);
        if (!(raiz instanceof FrameLayout)) return;
        if (barraCarga == null) {
            barraCarga = new LinearProgressIndicator(this);
            barraCarga.setIndeterminate(true);
            barraCarga.setContentDescription("Cargando");
            ((FrameLayout) raiz).addView(barraCarga, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
            ViewCompat.setOnApplyWindowInsetsListener(barraCarga, (v, insets) -> {
                ((FrameLayout.LayoutParams) v.getLayoutParams()).topMargin =
                        insets.getInsets(WindowInsetsCompat.Type.systemBars()).top;
                return insets;
            });
            ViewCompat.requestApplyInsets(barraCarga);
        }
        barraCarga.setVisibility(View.VISIBLE);
        brilloCarga(true);
    }

    /**
     * Mientras la pantalla espera su primer dato, el contenido "respira" suave (como las siluetas grises
     * de la web), así se nota que algo viene en camino. Se apaga si el teléfono tiene las animaciones apagadas.
     */
    private android.animation.ObjectAnimator brillo;

    private void brilloCarga(boolean encender) {
        View raiz = findViewById(android.R.id.content);
        View contenido = raiz instanceof ViewGroup ? ((ViewGroup) raiz).getChildAt(0) : null;
        if (contenido == null) return;
        if (!encender) {
            if (brillo != null) brillo.cancel();
            brillo = null;
            contenido.setAlpha(1f);
            return;
        }
        if (brillo != null) return;
        float escala = android.provider.Settings.Global.getFloat(getContentResolver(),
                android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f);
        if (escala == 0f) return;
        brillo = android.animation.ObjectAnimator.ofFloat(contenido, View.ALPHA, 1f, 0.55f);
        brillo.setDuration(900);
        brillo.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        brillo.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        brillo.start();
    }

    /** Los datos llegaron bien: se quita la barra y el aviso de error. */
    protected void cargaLista() {
        hayDatos = true;
        brilloCarga(false);
        if (barraCarga != null) barraCarga.setVisibility(View.GONE);
        if (avisoError != null) {
            avisoError.dismiss();
            avisoError = null;
        }
    }

    /**
     * No se pudo cargar: aviso que se queda en pantalla con el botón Reintentar (no se borra solo como
     * un Toast). Si ya había datos, dice que lo que se ve puede no estar al día. Sale una sola vez aunque
     * la pantalla se refresque cada pocos segundos.
     */
    protected void cargaFallida(Runnable reintentar) {
        brilloCarga(false);
        if (barraCarga != null) barraCarga.setVisibility(View.GONE);
        if (avisoError != null && avisoError.isShownOrQueued()) return;
        View raiz = findViewById(android.R.id.content);
        if (raiz == null) return;
        String mensaje = hayDatos
                ? "No se pudo actualizar. Lo que ves puede no estar al día."
                : "No se pudieron cargar los datos. Revisa tu internet.";
        avisoError = Snackbar.make(raiz, mensaje, Snackbar.LENGTH_INDEFINITE)
                .setAction("Reintentar", v -> {
                    avisoError = null;
                    empezarCarga();
                    reintentar.run();
                });
        BottomNavigationView nav = buscarBottomNav(raiz);
        if (nav != null) avisoError.setAnchorView(nav);
        avisoError.show();
    }

    protected int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private BottomNavigationView buscarBottomNav(View vista) {
        if (vista instanceof BottomNavigationView) return (BottomNavigationView) vista;
        if (!(vista instanceof ViewGroup)) return null;
        ViewGroup grupo = (ViewGroup) vista;
        for (int i = 0; i < grupo.getChildCount(); i++) {
            BottomNavigationView resultado = buscarBottomNav(grupo.getChildAt(i));
            if (resultado != null) return resultado;
        }
        return null;
    }
}
