package com.example.pizzeriaapp

import androidx.test.core.app.ApplicationProvider
import com.example.pizzeriaapp.data.PizzeriaRepositorio
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.Pedido
import java.util.UUID

// Ayudas comunes de las pruebas instrumentadas
// Todas las pruebas comparten el MISMO repositorio (el de PizzeriaApp, uno por proceso) y pueden
// correr en cualquier orden. Por eso cada prueba crea sus propios pedidos con un cliente de nombre
// único y busca los ids reales en el repositorio, en vez de suponer números o estados

// Tiempo máximo de espera en waitUntil: la primera carga del repositorio demora 2 s
const val ESPERA_MS = 10_000L

val app: PizzeriaApp
    get() = ApplicationProvider.getApplicationContext()

val repositorio: PizzeriaRepositorio
    get() = app.repositorio

// Nombre que no se repite entre pruebas ni entre ejecuciones
fun nombreUnico(prefijo: String): String = "$prefijo ${UUID.randomUUID().toString().take(6)}"

// Cliente de prueba con datos válidos; el correo, teléfono y dirección son únicos para poder
// buscarlos (por ejemplo, para comprobar que el provider NO los entrega)
fun clienteDePrueba(nombre: String): Cliente {
    val codigo = UUID.randomUUID().toString().take(8)
    return Cliente(nombre, "9${(10_000_000..99_999_999).random()}", "prueba.$codigo@correo.cl", "Calle Prueba $codigo")
}

// Agrega al repositorio un pedido nuevo (queda "En preparación") y lo devuelve
fun agregarPedidoDePrueba(nombre: String = nombreUnico("Cliente Prueba")): Pedido {
    val pedido = Pedido(clienteDePrueba(nombre), listOf(Carta.napolitana, Carta.napolitana))
    repositorio.agregarPedido(pedido)
    return pedido
}

// Un id que ningún pedido tiene (mayor que todos los actuales)
fun idInexistente(): Long = (repositorio.pedidos.value.maxOfOrNull { it.id } ?: 0) + 1_000
