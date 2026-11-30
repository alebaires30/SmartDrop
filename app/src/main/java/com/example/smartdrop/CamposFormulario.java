package com.example.smartdrop;

import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.ViewParent;
import android.widget.EditText;

import com.google.android.material.textfield.TextInputLayout;

/**
 * Errores de formulario debajo del campo que está mal (como en la web), en vez de un mensajito que
 * se borra solo. El error se quita apenas la persona vuelve a escribir en ese campo.
 */
final class CamposFormulario {

    private CamposFormulario() { }

    /** Muestra el error debajo del campo y lo deja seleccionado para corregirlo. */
    static void error(EditText campo, String mensaje) {
        TextInputLayout caja = cajaDe(campo);
        if (caja != null) caja.setError(mensaje);
        else campo.setError(mensaje);
        quitarAlEscribir(campo);
    }

    /** true si el campo está vacío (y entonces ya muestra el error). */
    static boolean vacio(EditText campo, String mensaje) {
        if (campo.getText() != null && !campo.getText().toString().trim().isEmpty()) return false;
        error(campo, mensaje);
        return true;
    }

    static void limpiar(EditText... campos) {
        for (EditText campo : campos) {
            TextInputLayout caja = cajaDe(campo);
            if (caja != null) caja.setError(null);
            else campo.setError(null);
        }
    }

    /** Lleva el foco al primer campo con error. */
    static void enfocarPrimero(EditText... campos) {
        for (EditText campo : campos) {
            TextInputLayout caja = cajaDe(campo);
            boolean conError = caja != null ? caja.getError() != null : campo.getError() != null;
            if (conError) {
                campo.requestFocus();
                return;
            }
        }
    }

    private static TextInputLayout cajaDe(View campo) {
        ViewParent padre = campo.getParent();
        for (int i = 0; i < 3 && padre != null; i++) {
            if (padre instanceof TextInputLayout) return (TextInputLayout) padre;
            padre = padre.getParent();
        }
        return null;
    }

    private static void quitarAlEscribir(EditText campo) {
        if (campo.getTag(R.id.campo_error_vigilado) != null) return;
        campo.setTag(R.id.campo_error_vigilado, Boolean.TRUE);
        campo.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) { }
            @Override public void afterTextChanged(Editable s) { limpiar(campo); }
        });
    }
}
