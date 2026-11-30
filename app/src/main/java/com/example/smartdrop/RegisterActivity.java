package com.example.smartdrop;

import android.os.Bundle;
import android.widget.*;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RegisterActivity extends BaseActivity {

    //Referencias de los campos del fomulario
    EditText nombre, apellido, correo, password, confirmPassword;
    Button btnCrear;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_register);

        nombre = findViewById(R.id.nombre);
        apellido = findViewById(R.id.apellido);
        correo = findViewById(R.id.correo);
        password = findViewById(R.id.password);
        confirmPassword = findViewById(R.id.confirmPassword);
        btnCrear = findViewById(R.id.btnCrear);

        // Tema agua: burbujas, olas y la tarjeta que aparece.
        AnimacionesAgua.burbujas(findViewById(R.id.burbujasRegistro));
        AnimacionesAgua.olas(findViewById(R.id.olasRegistro));
        AnimacionesAgua.entrada(findViewById(R.id.cardRegistro), 120);

        btnCrear.setOnClickListener(v -> intentarRegistro());

    }
    private void intentarRegistro(){
        String nombreVal = nombre.getText().toString().trim();
        String apellidoVal = apellido.getText().toString().trim();
        String correoVal = correo.getText().toString().trim();
        String passVal = password.getText().toString().trim();
        String confirmVal = confirmPassword.getText().toString().trim();

        // El error sale debajo de cada campo que falta (antes solo decía "Completa todos los campos").
        CamposFormulario.limpiar(nombre, apellido, correo, password, confirmPassword);
        boolean falta = CamposFormulario.vacio(nombre, "Escribe tu nombre");
        falta |= CamposFormulario.vacio(apellido, "Escribe tu apellido");
        falta |= CamposFormulario.vacio(correo, "Escribe tu correo");
        falta |= CamposFormulario.vacio(password, "Escribe una contraseña");
        falta |= CamposFormulario.vacio(confirmPassword, "Repite la contraseña");
        if (!falta && !passVal.equals(confirmVal)) {
            CamposFormulario.error(confirmPassword, "Las contraseñas no coinciden");
            falta = true;
        }
        if (falta) {
            CamposFormulario.enfocarPrimero(nombre, apellido, correo, password, confirmPassword);
            return;
        }

        // Mientras se crea la cuenta el botón no se puede tocar otra vez (así no se envía dos veces).
        btnCrear.setEnabled(false);
        CharSequence textoBoton = btnCrear.getText();
        btnCrear.setText("Creando cuenta…");

        RegisterRequest request = new RegisterRequest(
                nombreVal,
                apellidoVal,
                correoVal,
                passVal
        );

        ApiService api = ApiClient.getClient().create(ApiService.class);
        Call<RegisterResponse> call = api.registrarUsuario(request);
        call.enqueue(new Callback<RegisterResponse>() {
            @Override
            public void onResponse(Call<RegisterResponse> call, Response<RegisterResponse> response) {
                btnCrear.setEnabled(true);
                btnCrear.setText(textoBoton);

                if (response.isSuccessful() && response.body() != null) {
                    Toast.makeText(RegisterActivity.this, "Registro exitoso " + response.body().getMensaje(), Toast.LENGTH_LONG).show();
                    finish();
                } else if (response.code() == 409) {
                    // El servidor responde 409 cuando el correo ya existe (400 = datos incompletos).
                    CamposFormulario.error(correo, ErrorApi.de(response, "El correo ya está registrado."));
                    correo.requestFocus();
                } else {
                    // 400 (contraseña o correo no válidos), 429 (demasiados intentos: "Espera N segundos…")
                    // o error del servidor. El servidor explica el motivo.
                    Toast.makeText(RegisterActivity.this, ErrorApi.de(response), Toast.LENGTH_LONG).show();
                }
            }

            @Override
            public void onFailure(Call<RegisterResponse> call, Throwable t) {
                btnCrear.setEnabled(true);
                btnCrear.setText(textoBoton);

                Toast.makeText(RegisterActivity.this, ErrorApi.SIN_CONEXION, Toast.LENGTH_LONG).show();

            }
        });
    }
}