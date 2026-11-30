package com.example.smartdrop;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.widget.*;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends BaseActivity {

    EditText usuario, password;
    Button btnLogin, btnRegistro;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        usuario     = findViewById(R.id.usuario);
        password    = findViewById(R.id.password);
        btnLogin    = findViewById(R.id.btnLogin);
        btnRegistro = findViewById(R.id.btnRegistro);

        // Tema agua: burbujas que suben, olas que se mecen y la tarjeta que aparece.
        AnimacionesAgua.burbujas(findViewById(R.id.burbujasLogin));
        AnimacionesAgua.olas(findViewById(R.id.olasLogin));
        AnimacionesAgua.entrada(findViewById(R.id.cardLogin), 120);

        btnRegistro.setOnClickListener(v -> {
            startActivity(new Intent(MainActivity.this, RegisterActivity.class));
        });

        btnLogin.setOnClickListener(v -> intentarLogin());
    }

    private void intentarLogin() {

        String correoVal = usuario.getText().toString().trim();
        String passVal   = password.getText().toString().trim();

        // Escenario 2: campos vacíos
        CamposFormulario.limpiar(usuario, password);
        boolean falta = CamposFormulario.vacio(usuario, "Escribe tu correo");
        falta |= CamposFormulario.vacio(password, "Escribe tu contraseña");
        if (falta) {
            CamposFormulario.enfocarPrimero(usuario, password);
            return;
        }

        // Construir el objeto que se envía al backend
        LoginRequest request = new LoginRequest(correoVal, passVal);

        // Llamar a la API (el botón se desactiva para no mandar el mismo intento varias veces)
        ApiService api = ApiClient.getClient().create(ApiService.class);
        Call<LoginResponse> call = api.loginUsuario(request);
        btnLogin.setEnabled(false);

        call.enqueue(new Callback<LoginResponse>() {

            @Override
            public void onResponse(Call<LoginResponse> call, Response<LoginResponse> response) {
                btnLogin.setEnabled(true);

                if (response.isSuccessful() && response.body() != null) {

                    LoginResponse body = response.body();

                    // Guardar tokens (cifrados) y datos de sesión
                    Sesion.guardarTokens(MainActivity.this, body.getAccess(), body.getRefresh());
                    SharedPreferences prefs = getSharedPreferences("sesion", MODE_PRIVATE);
                    SharedPreferences.Editor editor = prefs.edit();
                    editor.putString("nombre", body.getNombre());
                    editor.putString("email", correoVal);
                    editor.putString("nombre_rol", body.getNombreRol() != null ? body.getNombreRol() : (body.getIdRol() == 2 ? "Administrador" : "Usuario Estándar"));
                    editor.putInt("id_rol", body.getIdRol());
                    editor.putInt("id_usuario", body.getIdUsuario());
                    editor.apply();

                    Toast.makeText(MainActivity.this,
                            "¡Bienvenido " + body.getNombre() + "!",
                            Toast.LENGTH_SHORT).show();

                    if (body.getIdRol() == 2) {
                        Intent intent = new Intent(MainActivity.this, AdminDashboardActivity.class);
                        startActivity(intent);
                        finish();
                    } else {
                        verificarViviendaYRedirigir();
                    }

                } else if (response.code() == 400) {
                    // Escenario 2 y 3: credenciales incorrectas o usuario no encontrado
                    Toast.makeText(MainActivity.this,
                            ErrorApi.de(response, "Correo o contraseña incorrectos."),
                            Toast.LENGTH_LONG).show();
                } else {
                    // 429: demasiados intentos (el servidor dice cuántos segundos esperar); 503: no puede validar ahora.
                    Toast.makeText(MainActivity.this, ErrorApi.de(response), Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<LoginResponse> call, Throwable t) {
                btnLogin.setEnabled(true);
                Toast.makeText(MainActivity.this, ErrorApi.SIN_CONEXION, Toast.LENGTH_LONG).show();
            }
        });
    }
    private void verificarViviendaYRedirigir() {
        ApiService api = ApiClient.getClientAutenticado(this).create(ApiService.class);
        api.obtenerMisViviendas().enqueue(new Callback<MisViviendasResponse>() {
            @Override
            public void onResponse(Call<MisViviendasResponse> call, Response<MisViviendasResponse> response) {
                Intent intent;
                if (response.isSuccessful() && response.body() != null
                        && response.body().getViviendas() != null
                        && !response.body().getViviendas().isEmpty()) {
                    intent = new Intent(MainActivity.this, InicioActivity.class);
                } else {
                    intent = new Intent(MainActivity.this, VincularViviendaActivity.class);
                }
                startActivity(intent);
                finish();
            }

            @Override
            public void onFailure(Call<MisViviendasResponse> call, Throwable t) {
                Toast.makeText(MainActivity.this,
                        "No se pudo verificar tu vivienda, intenta vincularla.", Toast.LENGTH_SHORT).show();
                startActivity(new Intent(MainActivity.this, VincularViviendaActivity.class));
                finish();
            }
        });
    }
}