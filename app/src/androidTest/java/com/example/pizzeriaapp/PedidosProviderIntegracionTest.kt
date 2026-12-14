package com.example.pizzeriaapp

import android.content.ContentResolver
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// Consulta PedidosProvider de verdad, a través de contentResolver (como lo haría otra app)
// La app no necesita el permiso LEER_PEDIDOS para leer su propio provider
// No espera la carga inicial: el provider lee los pedidos que ya están en memoria
@RunWith(AndroidJUnit4::class)
class PedidosProviderIntegracionTest {

    private val resolver: ContentResolver = app.contentResolver
    private val uriPedidos: Uri = Uri.parse("content://com.example.pizzeriaapp.provider/pedidos")

    private val columnasExportadas = listOf("_id", "cliente", "estado", "productos", "total", "fecha", "notas")

    private fun uriPedido(id: Long): Uri = Uri.withAppendedPath(uriPedidos, id.toString())

    private fun consultar(uri: Uri, projection: Array<String>? = null): Cursor =
        checkNotNull(resolver.query(uri, projection, null, null, null)) { "El provider devolvió null" }

    @Test
    fun listaTieneUnaFilaPorPedidoDelRepositorio() {
        agregarPedidoDePrueba()   // al menos uno, aunque otras pruebas hayan cambiado la lista
        consultar(uriPedidos).use { cursor ->
            assertEquals(repositorio.pedidos.value.size, cursor.count)
        }
    }

    @Test
    fun columnasSonExactamenteLasExportadas() {
        consultar(uriPedidos).use { cursor ->
            assertEquals(columnasExportadas, cursor.columnNames.toList())
        }
    }

    @Test
    fun ningunaFilaTieneCorreoTelefonoNiDireccion() {
        agregarPedidoDePrueba()
        // Datos personales de TODOS los clientes del repositorio
        val privados = repositorio.pedidos.value.flatMap {
            listOf(it.cliente.correo, it.cliente.contacto, it.cliente.direccion)
        }.toSet()

        consultar(uriPedidos).use { cursor ->
            assertTrue(cursor.count > 0)
            while (cursor.moveToNext()) {
                for (columna in 0 until cursor.columnCount) {
                    val valor = cursor.getString(columna) ?: continue
                    privados.forEach { privado ->
                        assertFalse("La columna ${cursor.getColumnName(columna)} trae \"$privado\"", valor.contains(privado))
                    }
                }
            }
        }
    }

    @Test
    fun unPedidoRealDevuelveUnaFila() {
        val pedido = agregarPedidoDePrueba()
        consultar(uriPedido(pedido.id)).use { cursor ->
            assertEquals(1, cursor.count)
            cursor.moveToFirst()
            assertEquals(pedido.id, cursor.getLong(cursor.getColumnIndexOrThrow("_id")))
            assertEquals(pedido.cliente.nombre, cursor.getString(cursor.getColumnIndexOrThrow("cliente")))
            assertEquals(pedido.estado.texto, cursor.getString(cursor.getColumnIndexOrThrow("estado")))
        }
    }

    @Test
    fun respetaLaProjection() {
        val pedido = agregarPedidoDePrueba()
        consultar(uriPedido(pedido.id), arrayOf("cliente", "_id")).use { cursor ->
            assertEquals(listOf("cliente", "_id"), cursor.columnNames.toList())
        }
    }

    @Test
    fun idQueNoExisteDevuelveCursorVacio() {
        consultar(uriPedido(idInexistente())).use { cursor ->
            assertEquals(0, cursor.count)
            assertEquals(columnasExportadas, cursor.columnNames.toList())
        }
    }

    @Test
    fun uriInvalidaLanzaIllegalArgumentException() {
        listOf(
            "content://com.example.pizzeriaapp.provider/clientes",
            "content://com.example.pizzeriaapp.provider/pedidos/abc",
            "content://com.example.pizzeriaapp.provider/pedidos/0",
            "content://com.example.pizzeriaapp.provider/pedidos/5/extra"
        ).forEach { uri ->
            assertThrows(uri, IllegalArgumentException::class.java) {
                resolver.query(Uri.parse(uri), null, null, null, null)?.close()
            }
        }
    }

    @Test
    fun columnaDesconocidaLanzaIllegalArgumentException() {
        listOf("correo", "telefono", "direccion", "inventada").forEach { columna ->
            assertThrows(columna, IllegalArgumentException::class.java) {
                resolver.query(uriPedidos, arrayOf("_id", columna), null, null, null)?.close()
            }
        }
    }

    @Test
    fun getTypeDevuelveLosTiposEsperados() {
        val pedido = agregarPedidoDePrueba()
        assertEquals("vnd.android.cursor.dir/vnd.com.example.pizzeriaapp.provider.pedido", resolver.getType(uriPedidos))
        assertEquals("vnd.android.cursor.item/vnd.com.example.pizzeriaapp.provider.pedido", resolver.getType(uriPedido(pedido.id)))
        assertNull(resolver.getType(Uri.parse("content://com.example.pizzeriaapp.provider/clientes")))
    }

    @Test
    fun esDeSoloLectura() {
        val pedido = agregarPedidoDePrueba()
        val valores = ContentValues().apply { put("cliente", "Otra persona") }

        assertThrows(UnsupportedOperationException::class.java) { resolver.insert(uriPedidos, valores) }
        assertThrows(UnsupportedOperationException::class.java) {
            resolver.update(uriPedido(pedido.id), valores, null, null)
        }
        assertThrows(UnsupportedOperationException::class.java) { resolver.delete(uriPedido(pedido.id), null, null) }

        // El pedido sigue igual en el repositorio
        assertEquals(pedido.cliente.nombre, repositorio.buscarPedido(pedido.id)?.cliente?.nombre)
    }
}
