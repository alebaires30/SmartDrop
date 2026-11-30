package com.example.smartdrop;

import android.app.DatePickerDialog;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Calendar;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Historial de predicciones (solo admin, PB058): las predicciones de desabasto que ya se hicieron,
 * filtradas por un rango de fechas. Es lo mismo que la web muestra en Predicción de suministro.
 */
public class HistorialPrediccionesActivity extends BaseActivity {

    private Button btnDesde, btnHasta, btnBuscar;
    private TextView tvMensaje;
    private LinearLayout llLista;
    /** Fechas elegidas en formato AAAA-MM-DD; vacías = sin ese límite. */
    private String desde = "", hasta = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_historial_predicciones);

        ImageButton btnVolver = findViewById(R.id.btnVolver);
        btnVolver.setOnClickListener(v -> finish());
        btnDesde = findViewById(R.id.btnDesde);
        btnHasta = findViewById(R.id.btnHasta);
        btnBuscar = findViewById(R.id.btnBuscarHistorial);
        tvMensaje = findViewById(R.id.tvMensajeHistorial);
        llLista = findViewById(R.id.llHistorial);

        btnDesde.setOnClickListener(v -> elegirFecha(true));
        btnHasta.setOnClickListener(v -> elegirFecha(false));
        btnBuscar.setOnClickListener(v -> cargar());
        cargar();
    }

    private void elegirFecha(boolean esDesde) {
        Calendar hoy = Calendar.getInstance();
        new DatePickerDialog(this, (picker, anio, mes, dia) -> {
            String fecha = String.format(Locale.US, "%04d-%02d-%02d", anio, mes + 1, dia);
            String texto = String.format(Locale.getDefault(), "%02d/%02d/%04d", dia, mes + 1, anio);
            if (esDesde) {
                desde = fecha;
                btnDesde.setText("Desde: " + texto);
            } else {
                hasta = fecha;
                btnHasta.setText("Hasta: " + texto);
            }
        }, hoy.get(Calendar.YEAR), hoy.get(Calendar.MONTH), hoy.get(Calendar.DAY_OF_MONTH)).show();
    }

    private void cargar() {
        // Igual que en la web: si la fecha de inicio es posterior a la de fin, no se busca.
        if (!desde.isEmpty() && !hasta.isEmpty() && desde.compareTo(hasta) > 0) {
            llLista.removeAllViews();
            mostrarMensaje("La fecha de inicio no puede ser posterior a la fecha de fin. Corrige el rango.", true);
            return;
        }
        btnBuscar.setEnabled(false);
        mostrarMensaje("Cargando…", false);
        ApiService api = ApiClient.getClientAutenticado(this).create(ApiService.class);
        api.obtenerHistorialPredicciones(desde.isEmpty() ? null : desde, hasta.isEmpty() ? null : hasta)
                .enqueue(new Callback<JsonObject>() {
                    @Override
                    public void onResponse(Call<JsonObject> call, Response<JsonObject> response) {
                        btnBuscar.setEnabled(true);
                        if (response.code() == 403) {
                            mostrarMensaje("Esta sección es solo para administradores", true);
                            return;
                        }
                        if (!response.isSuccessful() || response.body() == null) {
                            mostrarMensaje("No se pudo cargar el historial de predicciones", true);
                            return;
                        }
                        pintar(response.body());
                    }

                    @Override
                    public void onFailure(Call<JsonObject> call, Throwable t) {
                        btnBuscar.setEnabled(true);
                        mostrarMensaje("Sin conexión con el servidor", true);
                    }
                });
    }

    private void pintar(JsonObject datos) {
        llLista.removeAllViews();
        JsonArray filas = datos.has("predicciones") && datos.get("predicciones").isJsonArray()
                ? datos.getAsJsonArray("predicciones") : new JsonArray();
        if (filas.size() == 0) {
            mostrarMensaje(desde.isEmpty() && hasta.isEmpty()
                    ? "Todavía no hay predicciones guardadas."
                    : "No hay predicciones en estas fechas.", false);
            return;
        }
        mostrarMensaje(filas.size() + (filas.size() == 1 ? " predicción" : " predicciones"), false);
        for (JsonElement elemento : filas) {
            llLista.addView(fila(elemento.getAsJsonObject()));
        }
    }

    private View fila(JsonObject p) {
        String riesgo = texto(p, "nivel_riesgo");
        boolean malo = "alto".equals(riesgo) || "critico".equals(riesgo);
        boolean medio = "medio".equals(riesgo);

        TextView tv = new TextView(this);
        String horas = p.has("horas_hasta_desabasto") && !p.get("horas_hasta_desabasto").isJsonNull()
                ? String.format(Locale.getDefault(), "%.1f h", p.get("horas_hasta_desabasto").getAsDouble()) : "—";
        tv.setText(Fechas.corta(texto(p, "fecha")) + " · " + texto(p, "tanque")
                + "\nRiesgo " + texto(p, "riesgo_texto")
                + " · sin agua en " + horas
                + " · " + texto(p, "probabilidad") + " % en " + texto(p, "horizonte_horas") + " h");
        tv.setTextAppearance(R.style.TextAppearance_SmartDrop_BodySmall);
        tv.setTextColor(ContextCompat.getColor(this, R.color.ink));
        tv.setBackgroundResource(malo ? R.drawable.bg_status_bad : medio ? R.drawable.bg_status_warn : R.drawable.bg_status_ok);
        tv.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        params.topMargin = dp(8);
        tv.setLayoutParams(params);
        return tv;
    }

    private static String texto(JsonObject p, String campo) {
        return p.has(campo) && !p.get(campo).isJsonNull() ? p.get(campo).getAsString() : "";
    }

    private void mostrarMensaje(String mensaje, boolean esError) {
        tvMensaje.setText(mensaje);
        tvMensaje.setTextColor(ContextCompat.getColor(this, esError ? R.color.text_alert : R.color.ink_2));
        tvMensaje.setVisibility(View.VISIBLE);
    }
}
