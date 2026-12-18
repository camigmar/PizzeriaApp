package com.example.pizzeriaapp.modelo

// Opciones que se eligen para todo el pedido (no para cada pizza por separado)

// Tamaño de las pizzas; el recargo se suma por cada pizza (las bebidas no cambian)
// Mediana es el precio de la carta, por eso los pedidos de antes siguen costando lo mismo
enum class TamanoPizza(val texto: String, val recargo: Double) {
    MEDIANA("Mediana", 0.0),
    FAMILIAR("Familiar", 3000.0);

    override fun toString(): String = texto
}

// Cómo recibe el cliente su pedido
enum class PreferenciaEntrega(val texto: String) {
    DESPACHO("Despacho a domicilio"),
    RETIRO("Retiro en el local");

    override fun toString(): String = texto
}

// Ingredientes que se pueden agregar a cada pizza, con el mismo nombre que en el inventario
val INGREDIENTES_EXTRA = listOf("queso", "pepperoni", "jamón", "piña", "tomate", "verduras", "albahaca")

// Precio de cada ingrediente extra por pizza
const val PRECIO_INGREDIENTE_EXTRA = 990.0
