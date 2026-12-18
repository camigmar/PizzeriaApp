package com.example.pizzeriaapp.modelo

import java.util.concurrent.atomic.AtomicLong

// Cliente: además del contacto tiene correo, dirección y preferencias de compra
// preferencias e id van al final con valor por defecto para no cambiar los constructores existentes
// El id se genera solo y es único: el repositorio lo usa para editar y eliminar
class Cliente(
    nombre: String,
    telefono: String,
    val correo: String,
    val direccion: String,
    val preferencias: String = "",
    val id: Long = nuevoId()
) : Usuario(nombre, telefono) {

    companion object {
        // Contador compartido por todos los clientes; AtomicLong evita ids repetidos entre hilos
        private val ultimoId = AtomicLong(0)

        fun nuevoId(): Long = ultimoId.incrementAndGet()
    }

    override fun presentarse(): String {
        return "Soy el cliente $nombre | Teléfono: $contacto | Correo: $correo | Dirección: $direccion"
    }

    // Dos clientes son iguales si tienen el mismo nombre y el mismo correo
    // (el correo sin importar mayúsculas; el teléfono y la dirección no cuentan)
    override fun equals(other: Any?): Boolean {
        if (this === other) return true          // es el mismo objeto
        if (other !is Cliente) return false      // no es un Cliente
        return nombre == other.nombre && correo.equals(other.correo, ignoreCase = true)
    }

    // Se calcula con los mismos datos que equals (correo en minúsculas), para que sea coherente
    override fun hashCode(): Int {
        return 31 * nombre.hashCode() + correo.lowercase().hashCode()
    }

    // Desestructuración: val (nombre, correo, telefono) = cliente

    // Primer valor: el nombre
    operator fun component1(): String = nombre

    // Segundo valor: el correo
    operator fun component2(): String = correo

    // Tercer valor: el teléfono (se guarda en contacto)
    operator fun component3(): String = contacto
}
