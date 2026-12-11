package com.example.pizzeriaapp

import android.app.Application
import com.example.pizzeriaapp.data.PizzeriaRepositorio

// Clase Application de la app (registrada en AndroidManifest.xml)
// Guarda UN solo repositorio para toda la app: cualquier Activity, Service o Provider lo obtiene con
// (context.applicationContext as PizzeriaApp).repositorio
class PizzeriaApp : Application() {

    // Se crea la primera vez que alguien lo pide (by lazy, seguro entre hilos)
    // Así también funciona desde un ContentProvider, cuyo onCreate corre antes que el de Application
    val repositorio: PizzeriaRepositorio by lazy { PizzeriaRepositorio() }
}
