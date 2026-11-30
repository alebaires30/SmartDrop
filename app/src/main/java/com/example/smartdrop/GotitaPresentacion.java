package com.example.smartdrop;

import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.card.MaterialCardView;

/**
 * Para que el usuario note a Gotita (también una persona mayor) y no la confunda con un logo:
 * - un letrero "Pregúntale a Gotita" junto a la gota,
 * - una tarjeta que dice quién es y qué se le puede preguntar (sale hasta 3 veces),
 * - un latido suave en la gota.
 * Cuando el usuario la abre o toca "Ahora no", se recuerda y todo eso desaparece. Igual que en la web.
 */
final class GotitaPresentacion {

    private static final String PREFS = "gotita_presentacion";
    private static final int MAX_VISTAS = 3;

    private final Activity actividad;
    private final SharedPreferences prefs;
    private final String claveConocida;
    private final String claveVistas;
    private final Runnable abrir;
    private final FrameLayout capa;
    private final View boton;
    private TextView etiqueta;
    private MaterialCardView tarjeta;
    private ObjectAnimator latido;
    private final Handler principal = new Handler(Looper.getMainLooper());

    private GotitaPresentacion(Activity actividad, FrameLayout capa, View boton, int margenAbajoBoton,
                               boolean esAdmin, Runnable abrir) {
        this.actividad = actividad;
        this.capa = capa;
        this.boton = boton;
        this.abrir = abrir;
        prefs = actividad.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        int usuario = actividad.getSharedPreferences("sesion", Context.MODE_PRIVATE).getInt("id_usuario", 0);
        claveConocida = "conocida_" + usuario;
        claveVistas = "vistas_" + usuario;
        if (prefs.getBoolean(claveConocida, false)) return;

        crearEtiqueta(margenAbajoBoton);
        if (!animacionesApagadas()) {
            latido = ObjectAnimator.ofPropertyValuesHolder(boton,
                    PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.08f, 1f),
                    PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.08f, 1f));
            latido.setDuration(1600);
            latido.setRepeatCount(ValueAnimator.INFINITE);
            latido.setStartDelay(600);
            latido.start();
        }
        int vistas = prefs.getInt(claveVistas, 0);
        if (vistas < MAX_VISTAS) {
            principal.postDelayed(() -> {
                if (actividad.isFinishing()) return;
                prefs.edit().putInt(claveVistas, vistas + 1).apply();
                crearTarjeta(margenAbajoBoton, esAdmin);
            }, 1500);
        }
    }

    static GotitaPresentacion preparar(Activity actividad, FrameLayout capa, View boton, int margenAbajoBoton,
                                       boolean esAdmin, Runnable abrir) {
        return new GotitaPresentacion(actividad, capa, boton, margenAbajoBoton, esAdmin, abrir);
    }

    /** El usuario ya abrió a Gotita (o dijo "Ahora no"): se quita todo y no se vuelve a mostrar. */
    void yaLaConoce() {
        principal.removeCallbacksAndMessages(null);
        prefs.edit().putBoolean(claveConocida, true).apply();
        if (latido != null) {
            latido.cancel();
            boton.setScaleX(1f);
            boton.setScaleY(1f);
        }
        if (etiqueta != null) capa.removeView(etiqueta);
        if (tarjeta != null) capa.removeView(tarjeta);
        etiqueta = null;
        tarjeta = null;
    }

    /** Si Gotita muestra un aviso, la tarjeta se quita para no taparlo. */
    void ocultarTarjeta() {
        if (tarjeta != null) tarjeta.setVisibility(View.GONE);
    }

    private void crearEtiqueta(int margenAbajoBoton) {
        etiqueta = new TextView(actividad);
        etiqueta.setText("Pregúntale a Gotita");
        etiqueta.setTextAppearance(R.style.TextAppearance_SmartDrop_BodyStrong);
        etiqueta.setTextColor(ContextCompat.getColor(actividad, R.color.anil_strong));
        etiqueta.setGravity(Gravity.CENTER_VERTICAL);
        etiqueta.setMinHeight(dp(40));
        etiqueta.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable fondo = new GradientDrawable();
        fondo.setCornerRadius(dp(20));
        fondo.setColor(ContextCompat.getColor(actividad, R.color.surface));
        fondo.setStroke(dp(1), ContextCompat.getColor(actividad, R.color.line));
        etiqueta.setBackground(fondo);
        etiqueta.setElevation(dp(6));
        // La gota ya dice "Gotita, tu asistente" al lector de pantalla: el letrero no lo repite.
        etiqueta.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        etiqueta.setOnClickListener(v -> abrir.run());
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.END);
        lp.setMargins(0, 0, dp(16 + 60 + 8), margenAbajoBoton + dp(10));
        capa.addView(etiqueta, lp);
    }

    private void crearTarjeta(int margenAbajoBoton, boolean esAdmin) {
        tarjeta = new MaterialCardView(actividad);
        tarjeta.setRadius(dp(20));
        tarjeta.setCardElevation(dp(8));
        tarjeta.setStrokeWidth(dp(2));
        tarjeta.setStrokeColor(ContextCompat.getColor(actividad, R.color.agua));
        tarjeta.setCardBackgroundColor(ContextCompat.getColor(actividad, R.color.surface));

        LinearLayout caja = new LinearLayout(actividad);
        caja.setOrientation(LinearLayout.VERTICAL);
        caja.setPadding(dp(18), dp(16), dp(18), dp(12));
        tarjeta.addView(caja);

        TextView titulo = new TextView(actividad);
        titulo.setText("¡Hola! Soy Gotita, tu asistente");
        titulo.setTextAppearance(R.style.TextAppearance_SmartDrop_Title);
        titulo.setTextColor(ContextCompat.getColor(actividad, R.color.ink));
        titulo.setAccessibilityHeading(true);
        caja.addView(titulo);

        TextView texto = new TextView(actividad);
        texto.setText(esAdmin
                ? "Te resumo alertas, fugas y reportes, te explico cualquier pantalla y te llevo a donde necesites. Puedes escribirme o hablarme."
                : "Te explico tu consumo, te digo cómo está el agua y te llevo a cualquier pantalla. Puedes escribirme o hablarme.");
        texto.setTextAppearance(R.style.TextAppearance_SmartDrop_BodyLarge);
        texto.setTextColor(ContextCompat.getColor(actividad, R.color.ink_2));
        texto.setPadding(0, dp(6), 0, 0);
        caja.addView(texto);

        TextView ejemplo = new TextView(actividad);
        ejemplo.setText(esAdmin ? "Por ejemplo: “¿Hay fugas hoy?”" : "Por ejemplo: “¿Cuánta agua gasté este mes?”");
        ejemplo.setTextAppearance(R.style.TextAppearance_SmartDrop_Body);
        ejemplo.setTextColor(ContextCompat.getColor(actividad, R.color.ink_3));
        ejemplo.setPadding(0, dp(8), 0, 0);
        caja.addView(ejemplo);

        LinearLayout acciones = new LinearLayout(actividad);
        acciones.setOrientation(LinearLayout.HORIZONTAL);
        acciones.setGravity(Gravity.END | Gravity.CENTER_VERTICAL);
        acciones.setPadding(0, dp(10), 0, 0);
        MaterialButton no = new MaterialButton(actividad, null, com.google.android.material.R.attr.borderlessButtonStyle);
        no.setText("Ahora no");
        no.setOnClickListener(v -> yaLaConoce());
        MaterialButton si = new MaterialButton(actividad);
        si.setText("Hablar con Gotita");
        si.setOnClickListener(v -> abrir.run());
        acciones.addView(no);
        acciones.addView(si);
        caja.addView(acciones);

        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(dp(320), ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM | Gravity.END);
        lp.setMargins(dp(16), 0, dp(16), margenAbajoBoton + dp(72));
        capa.addView(tarjeta, lp);
        tarjeta.announceForAccessibility(titulo.getText() + ". " + texto.getText());
    }

    private boolean animacionesApagadas() {
        try {
            return Settings.Global.getFloat(actividad.getContentResolver(), Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f;
        } catch (Exception e) {
            return false;
        }
    }

    private int dp(int valor) {
        return Math.round(valor * actividad.getResources().getDisplayMetrics().density);
    }
}
