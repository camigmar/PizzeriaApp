package com.example.pizzeriaapp.data

import android.content.Context
import androidx.core.content.edit
import com.example.pizzeriaapp.logica.AlmacenUsuarios
import com.example.pizzeriaapp.logica.CuentaGuardada

// Cuentas guardadas en SharedPreferences privadas de la app (solo esta app puede leerlas)
// Cada cuenta es un texto "iteraciones:salt:hash:nombre" con el correo como clave
// Solo hay hash y salt: la contraseña nunca se escribe en el teléfono
class AlmacenUsuariosPreferencias(contexto: Context) : AlmacenUsuarios {

    private val preferencias = contexto.getSharedPreferences("usuarios", Context.MODE_PRIVATE)

    override fun buscar(correo: String): CuentaGuardada? {
        val texto = preferencias.getString(correo, null) ?: return null
        // Si el texto está dañado se trata como cuenta inexistente (no se cae la app)
        val partes = texto.split(":", limit = 4)
        if (partes.size != 4) return null
        val iteraciones = partes[0].toIntOrNull() ?: return null
        return CuentaGuardada(correo, partes[3], partes[1], partes[2], iteraciones)
    }

    // commit() y no apply(): la contraseña nueva queda escrita antes de avisar que se cambió
    override fun guardar(cuenta: CuentaGuardada) {
        preferencias.edit(commit = true) {
            putString(cuenta.correo, "${cuenta.iteraciones}:${cuenta.salt}:${cuenta.hash}:${cuenta.nombre}")
        }
    }
}
