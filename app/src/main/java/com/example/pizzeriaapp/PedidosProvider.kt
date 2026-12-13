package com.example.pizzeriaapp

import android.content.ContentProvider
import android.content.ContentResolver
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import com.example.pizzeriaapp.data.PizzeriaRepositorio
import com.example.pizzeriaapp.logica.AUTORIDAD_PEDIDOS
import com.example.pizzeriaapp.logica.RutaPedidos
import com.example.pizzeriaapp.logica.columnasPedidas
import com.example.pizzeriaapp.logica.filaDePedido
import com.example.pizzeriaapp.logica.interpretarRuta

// Entrega los pedidos del día a otras apps (y a la exportación de PedidosActivity)
//   content://com.example.pizzeriaapp.provider/pedidos     -> todos los pedidos
//   content://com.example.pizzeriaapp.provider/pedidos/5   -> el pedido 5 (cursor vacío si no existe)
// Columnas: _id, cliente (solo el nombre), estado, productos, total, fecha y notas (ver logica/Exportacion.kt)
// Es de SOLO LECTURA y está protegido con el permiso com.example.pizzeriaapp.permission.LEER_PEDIDOS
// (nivel "signature", ver el AndroidManifest): solo apps firmadas con nuestra misma llave pueden leerlo
//
// Para comprobar que otra app sin el permiso no puede leerlo (debe fallar con SecurityException,
// porque el shell de adb no tiene el permiso):
//     adb shell content query --uri content://com.example.pizzeriaapp.provider/pedidos
class PedidosProvider : ContentProvider() {

    // El provider se crea ANTES que el onCreate de PizzeriaApp, así que aquí no se toca el repositorio:
    // se pide recién en cada consulta (ver repositorio más abajo)
    override fun onCreate(): Boolean = true

    // El repositorio compartido de PizzeriaApp, obtenido en el momento de la consulta
    private val repositorio: PizzeriaRepositorio
        get() = (requireContext().applicationContext as PizzeriaApp).repositorio

    // Puede correr en un hilo del sistema (consultas desde otra app); StateFlow.value es seguro entre hilos
    // Errores claros en vez de cierres inesperados:
    // - URI que no es /pedidos ni /pedidos/<id válido>: IllegalArgumentException con la URI
    // - columna desconocida en projection: IllegalArgumentException con las columnas disponibles
    // - id que no existe: cursor vacío
    // Android devuelve estas excepciones a la app que consultó; este proceso no se cae
    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?
    ): Cursor {
        // No hay filtros ni orden: mejor avisar que devolver todo como si se hubiera filtrado
        require(selection == null && selectionArgs == null) { "Este provider no admite filtros (selection)" }
        require(sortOrder == null) { "Este provider no admite ordenar (sortOrder); los pedidos van en el orden del día" }

        val columnas = columnasPedidas(projection)

        val pedidos = when (val ruta = rutaDe(uri)) {
            RutaPedidos.Lista -> repositorio.pedidos.value
            is RutaPedidos.Uno -> listOfNotNull(repositorio.buscarPedido(ruta.id))
            RutaPedidos.Invalida -> throw IllegalArgumentException("URI no válida: $uri")
        }

        val cursor = MatrixCursor(columnas.toTypedArray(), pedidos.size)
        pedidos.forEach { pedido -> cursor.addRow(filaDePedido(pedido, columnas)) }
        return cursor
    }

    // Tipo MIME: "dir" para la lista y "item" para un pedido; null si la URI no es válida
    override fun getType(uri: Uri): String? {
        return when (rutaDe(uri)) {
            RutaPedidos.Lista -> TIPO_LISTA
            is RutaPedidos.Uno -> TIPO_PEDIDO
            RutaPedidos.Invalida -> null
        }
    }

    // De solo lectura A PROPÓSITO: los pedidos se crean y cambian únicamente dentro de la app
    // (formulario y botones, que pasan por las reglas del modelo y del repositorio).
    // Otra app no debe poder agregar, modificar ni borrar pedidos de clientes
    override fun insert(uri: Uri, values: ContentValues?): Uri? {
        throw UnsupportedOperationException("PedidosProvider es de solo lectura: no se pueden agregar pedidos")
    }

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<String>?): Int {
        throw UnsupportedOperationException("PedidosProvider es de solo lectura: no se pueden modificar pedidos")
    }

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<String>?): Int {
        throw UnsupportedOperationException("PedidosProvider es de solo lectura: no se pueden borrar pedidos")
    }

    // Revisa la autoridad y deja la ruta a la función pura (sin decodificar, como en Enlaces.kt)
    private fun rutaDe(uri: Uri): RutaPedidos {
        if (uri.scheme != ContentResolver.SCHEME_CONTENT || uri.authority != AUTORIDAD_PEDIDOS) {
            return RutaPedidos.Invalida
        }
        return interpretarRuta(uri.encodedPath)
    }

    companion object {
        private const val TIPO_LISTA = "${ContentResolver.CURSOR_DIR_BASE_TYPE}/vnd.$AUTORIDAD_PEDIDOS.pedido"
        private const val TIPO_PEDIDO = "${ContentResolver.CURSOR_ITEM_BASE_TYPE}/vnd.$AUTORIDAD_PEDIDOS.pedido"
    }
}
