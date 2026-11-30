package com.example.smartdrop;

import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import okhttp3.ResponseBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Predicción de fugas (solo admin): estado del monitor automático, avisos sin leer y la última
 * evaluación de cada vivienda, con las posibles fugas primero y todos sus detalles.
 */
public class PrediccionFugasActivity extends BaseActivity {

    private SwipeRefreshLayout swipeRefresh;
    private TextView tvMonitor, tvAvisos, tvSinDatos;
    private Button btnMarcarLeidos;
    private LinearLayout llFugasActivas;
    /** Cuántas fugas activas se muestran arriba; las demás se cuentan en una línea. */
    private static final int MAX_ACTIVAS = 3;
    private FugasAdapter adapter;
    private ApiService api;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_prediccion_fugas);

        ImageButton btnVolver = findViewById(R.id.btnVolver);
        btnVolver.setOnClickListener(v -> finish());

        swipeRefresh = findViewById(R.id.swipeRefresh);
        tvMonitor = findViewById(R.id.tvEstadoMonitor);
        tvAvisos = findViewById(R.id.tvAvisosSinLeer);
        tvSinDatos = findViewById(R.id.tvSinDatos);
        btnMarcarLeidos = findViewById(R.id.btnMarcarLeidos);
        btnMarcarLeidos.setOnClickListener(v -> marcarLeidos());
        llFugasActivas = findViewById(R.id.llFugasActivas);

        adapter = new FugasAdapter();
        RecyclerView recycler = findViewById(R.id.recyclerFugas);
        recycler.setLayoutManager(new LinearLayoutManager(this));
        recycler.setAdapter(adapter);

        api = ApiClient.getClientAutenticado(this).create(ApiService.class);
        swipeRefresh.setOnRefreshListener(this::cargar);

        tvUmbral = findViewById(R.id.tvUmbralPresion);
        findViewById(R.id.btnCambiarUmbral).setOnClickListener(v -> pedirUmbral());
        cargarUmbral();
    }

    // ── PB060: Umbral de Alerta de Presión ──

    private TextView tvUmbral;
    private double umbralActual = Double.NaN;

    private void cargarUmbral() {
        api.obtenerUmbralPresion().enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                if (response.isSuccessful() && response.body() != null) pintarUmbral(response.body());
                else tvUmbral.setText("Umbral de Alerta de Presión: no se pudo cargar.");
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                tvUmbral.setText("Umbral de Alerta de Presión: sin conexión.");
            }
        });
    }

    private void pintarUmbral(Map<String, Object> datos) {
        Object valor = datos.get("umbral_kpa");
        if (valor instanceof Number) {
            umbralActual = ((Number) valor).doubleValue();
            tvUmbral.setText(String.format(Locale.US, "Umbral de Alerta de Presión: %.1f kPa", umbralActual));
        }
    }

    private void pedirUmbral() {
        TextInputLayout campo = new TextInputLayout(this);
        campo.setHint("Umbral (kPa)");
        campo.setHelperText("Entre 0.5 y 500 kPa. Si la presión cae de golpe por debajo, se avisa Fuga Crítica por Presión.");
        TextInputEditText entrada = new TextInputEditText(campo.getContext());
        entrada.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        if (!Double.isNaN(umbralActual)) entrada.setText(String.format(Locale.US, "%.1f", umbralActual));
        campo.addView(entrada);
        int margen = getResources().getDimensionPixelSize(R.dimen.gutter);
        LinearLayout caja = new LinearLayout(this);
        caja.setPadding(margen, margen / 2, margen, 0);
        caja.addView(campo, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        AlertDialog dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle("Umbral de Alerta de Presión")
                .setView(caja)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Guardar", null)
                .create();
        dialogo.setOnShowListener(d -> dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String texto = entrada.getText() == null ? "" : entrada.getText().toString().trim().replace(',', '.');
            double valor;
            try {
                valor = Double.parseDouble(texto);
            } catch (NumberFormatException e) {
                valor = Double.NaN;
            }
            if (Double.isNaN(valor) || valor < 0.5 || valor > 500) {
                campo.setError("Escribe un número entre 0.5 y 500.");
                return;
            }
            campo.setError(null);
            guardarUmbral(valor, dialogo, campo);
        }));
        dialogo.show();
    }

    private void guardarUmbral(double valor, AlertDialog dialogo, TextInputLayout campo) {
        Map<String, Object> cuerpo = new HashMap<>();
        cuerpo.put("umbral_kpa", valor);
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        api.guardarUmbralPresion(cuerpo).enqueue(new Callback<Map<String, Object>>() {
            @Override
            public void onResponse(Call<Map<String, Object>> call, Response<Map<String, Object>> response) {
                dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                if (!response.isSuccessful() || response.body() == null) {
                    campo.setError("No se pudo guardar el umbral. Revisa el valor e inténtalo de nuevo.");
                    return;
                }
                pintarUmbral(response.body());
                dialogo.dismiss();
                Toast.makeText(PrediccionFugasActivity.this, "Umbral de presión guardado.", Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onFailure(Call<Map<String, Object>> call, Throwable t) {
                dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                campo.setError(ErrorApi.SIN_CONEXION);
            }
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        cargar();
    }

    private void cargar() {
        swipeRefresh.setRefreshing(true);
        api.obtenerFugas().enqueue(new Callback<FugasResponse>() {
            @Override
            public void onResponse(Call<FugasResponse> call, Response<FugasResponse> response) {
                swipeRefresh.setRefreshing(false);
                if (response.code() == 403) {
                    Toast.makeText(PrediccionFugasActivity.this,
                            "Esta sección es solo para administradores", Toast.LENGTH_LONG).show();
                    finish();
                    return;
                }
                if (!response.isSuccessful() || response.body() == null) {
                    Toast.makeText(PrediccionFugasActivity.this,
                            "No se pudo cargar el estado de las viviendas", Toast.LENGTH_SHORT).show();
                    return;
                }
                FugasResponse datos = response.body();
                List<FugaVivienda> viviendas = datos.getViviendas();
                adapter.setViviendas(viviendas);
                tvSinDatos.setVisibility(viviendas == null || viviendas.isEmpty() ? View.VISIBLE : View.GONE);
                pintarMonitor(datos);
            }

            @Override
            public void onFailure(Call<FugasResponse> call, Throwable t) {
                swipeRefresh.setRefreshing(false);
                Toast.makeText(PrediccionFugasActivity.this,
                        "Sin conexión con el servidor", Toast.LENGTH_SHORT).show();
            }
        });
        cargarAvisos();
    }

    private void cargarAvisos() {
        api.obtenerAlertasFuga(null).enqueue(new Callback<AlertasFugaResponse>() {
            @Override
            public void onResponse(Call<AlertasFugaResponse> call, Response<AlertasFugaResponse> response) {
                if (!response.isSuccessful() || response.body() == null) return;
                pintarFugasActivas(response.body().getAlertas());
                int sinLeer = response.body().getNoLeidas();
                tvAvisos.setText(sinLeer == 0 ? "Sin avisos de fuga pendientes"
                        : sinLeer + (sinLeer == 1 ? " aviso de fuga sin leer" : " avisos de fuga sin leer"));
                tvAvisos.setTextColor(ContextCompat.getColor(PrediccionFugasActivity.this,
                        sinLeer == 0 ? R.color.text_secondary : R.color.text_alert));
                btnMarcarLeidos.setVisibility(sinLeer == 0 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onFailure(Call<AlertasFugaResponse> call, Throwable t) { }
        });
    }

    private void marcarLeidos() {
        btnMarcarLeidos.setEnabled(false);
        Map<String, Object> cuerpo = Collections.singletonMap("todas", true);
        api.marcarAlertasFugaLeidas(cuerpo).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                btnMarcarLeidos.setEnabled(true);
                if (!response.isSuccessful()) {
                    Toast.makeText(PrediccionFugasActivity.this,
                            "No se pudieron marcar como leídos", Toast.LENGTH_SHORT).show();
                    return;
                }
                AvisosFuga.quitarNotificaciones(PrediccionFugasActivity.this);
                cargarAvisos();
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                btnMarcarLeidos.setEnabled(true);
                Toast.makeText(PrediccionFugasActivity.this,
                        "Sin conexión con el servidor", Toast.LENGTH_SHORT).show();
            }
        });
    }

    /** Crítica primero, luego alta, media y baja; dentro de cada una, la más reciente. */
    private static int rangoSeveridad(String prioridad) {
        if ("critica".equals(prioridad)) return 0;
        if ("alta".equals(prioridad)) return 1;
        if ("media".equals(prioridad)) return 2;
        if ("baja".equals(prioridad)) return 3;
        return 9;
    }

    private static String textoSeveridad(String prioridad) {
        if ("critica".equals(prioridad)) return "Crítica";
        if ("alta".equals(prioridad)) return "Alta";
        if ("media".equals(prioridad)) return "Media";
        if ("baja".equals(prioridad)) return "Baja";
        return "Sin dato";
    }

    private void pintarFugasActivas(List<AlertaFuga> alertas) {
        llFugasActivas.removeAllViews();
        List<AlertaFuga> activas = new ArrayList<>();
        if (alertas != null) for (AlertaFuga a : alertas) if (!a.isAtendida()) activas.add(a);
        activas.sort((x, y) -> {
            int porSeveridad = Integer.compare(rangoSeveridad(x.getPrioridad()), rangoSeveridad(y.getPrioridad()));
            if (porSeveridad != 0) return porSeveridad;
            return String.valueOf(y.getFecha()).compareTo(String.valueOf(x.getFecha()));
        });
        if (activas.isEmpty()) {
            llFugasActivas.setVisibility(View.GONE);
            return;
        }
        llFugasActivas.setVisibility(View.VISIBLE);
        TextView titulo = new TextView(this);
        titulo.setText("Fugas activas (" + activas.size() + ")");
        titulo.setTextAppearance(R.style.TextAppearance_SmartDrop_BodyStrong);
        titulo.setPadding(0, dp(12), 0, dp(4));
        llFugasActivas.addView(titulo);
        for (int i = 0; i < Math.min(MAX_ACTIVAS, activas.size()); i++) {
            llFugasActivas.addView(filaFuga(activas.get(i)));
        }
        if (activas.size() > MAX_ACTIVAS) {
            TextView mas = new TextView(this);
            int resto = activas.size() - MAX_ACTIVAS;
            mas.setText("y " + resto + (resto == 1 ? " fuga activa más" : " fugas activas más"));
            mas.setTextAppearance(R.style.TextAppearance_SmartDrop_Caption);
            llFugasActivas.addView(mas);
        }
    }

    private View filaFuga(AlertaFuga alerta) {
        boolean grave = rangoSeveridad(alerta.getPrioridad()) <= 1;
        LinearLayout fila = new LinearLayout(this);
        fila.setOrientation(LinearLayout.HORIZONTAL);
        fila.setGravity(Gravity.CENTER_VERTICAL);
        fila.setBackgroundResource(grave ? R.drawable.bg_status_bad : R.drawable.bg_status_info);
        fila.setPadding(dp(12), dp(8), dp(8), dp(8));
        LinearLayout.LayoutParams filaParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        filaParams.topMargin = dp(6);
        fila.setLayoutParams(filaParams);

        TextView texto = new TextView(this);
        String lugar = alerta.getNic() == null ? "" : alerta.getNic();
        if (alerta.getZona() != null && !alerta.getZona().isEmpty()) lugar += " · " + alerta.getZona();
        String fecha = Fechas.corta(alerta.getFecha());
        texto.setText((alerta.getTitulo() == null ? "Posible fuga" : alerta.getTitulo())
                + "\nSeveridad " + textoSeveridad(alerta.getPrioridad()) + " · " + lugar
                + (fecha.isEmpty() ? "" : "\n" + fecha));
        texto.setTextAppearance(R.style.TextAppearance_SmartDrop_BodySmall);
        texto.setTextColor(ContextCompat.getColor(this, grave ? R.color.text_alert : R.color.ink));
        fila.addView(texto, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1));

        TextView boton = new TextView(this);
        boton.setText("Marcar como atendida");
        boton.setTextAppearance(R.style.TextAppearance_SmartDrop_Label);
        boton.setTextColor(ContextCompat.getColor(this, R.color.anil));
        boton.setGravity(Gravity.CENTER);
        boton.setMinHeight(dp(48));
        boton.setPadding(dp(8), 0, dp(8), 0);
        boton.setBackgroundResource(android.R.drawable.list_selector_background);
        boton.setContentDescription("Marcar como atendida la fuga de " + lugar);
        boton.setOnClickListener(v -> marcarAtendida(alerta, boton));
        fila.addView(boton);
        return fila;
    }

    private void marcarAtendida(AlertaFuga alerta, TextView boton) {
        boton.setEnabled(false);
        api.marcarFugaAtendida(alerta.getIdAlerta(), Collections.emptyMap()).enqueue(new Callback<ResponseBody>() {
            @Override
            public void onResponse(Call<ResponseBody> call, Response<ResponseBody> response) {
                if (!response.isSuccessful()) {
                    boton.setEnabled(true);
                    Toast.makeText(PrediccionFugasActivity.this,
                            "No se pudo guardar. Inténtalo de nuevo.", Toast.LENGTH_SHORT).show();
                    return;
                }
                Toast.makeText(PrediccionFugasActivity.this,
                        "Listo: la fuga quedó como Resuelta", Toast.LENGTH_SHORT).show();
                cargarAvisos();
            }

            @Override
            public void onFailure(Call<ResponseBody> call, Throwable t) {
                boton.setEnabled(true);
                Toast.makeText(PrediccionFugasActivity.this,
                        "Sin conexión con el servidor", Toast.LENGTH_SHORT).show();
            }
        });
    }

    private void pintarMonitor(FugasResponse datos) {
        FugasResponse.Monitor monitor = datos.getMonitor();
        int cada = monitor == null ? 10 : (int) Math.round(monitor.getCadaMinutos());
        Date ultimo = monitor == null ? null : Fechas.parse(monitor.getUltimoCiclo());
        boolean activo = false;
        String texto;
        if (ultimo == null) {
            texto = "La vigilancia automática aún no ha hecho su primer análisis (revisa cada " + cada + " min).";
        } else {
            long minutos = Math.max(0, (System.currentTimeMillis() - ultimo.getTime()) / 60000);
            if (minutos > cada * 2L + 1) {
                texto = "La vigilancia automática lleva " + minutos + " min sin analizar. Revisa que el servidor esté encendido.";
            } else {
                activo = "ok".equals(monitor.getEstado());
                int posibles = 0;
                if (datos.getViviendas() != null) {
                    for (FugaVivienda v : datos.getViviendas()) if (v.isPosibleFuga()) posibles++;
                }
                texto = String.format(Locale.getDefault(), "Vigilancia automática activa · último análisis hace %d min\n%s",
                        minutos, posibles == 0 ? "Ninguna vivienda con posible fuga"
                                : posibles + (posibles == 1 ? " vivienda con posible fuga" : " viviendas con posible fuga"));
            }
        }
        tvMonitor.setText(texto);
        tvMonitor.setTextColor(ContextCompat.getColor(this, activo ? R.color.ok : R.color.warn));
    }
}
