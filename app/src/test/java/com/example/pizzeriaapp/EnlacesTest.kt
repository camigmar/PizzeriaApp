package com.example.pizzeriaapp

import com.example.pizzeriaapp.logica.enlaceDePedido
import com.example.pizzeriaapp.logica.idDePedidoDesdeEnlace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// El enlace llega desde fuera de la app: todo lo que no tenga el formato exacto debe dar null
class EnlacesTest {

    // ---------- Enlaces válidos ----------

    @Test
    fun enlacesValidos() {
        assertEquals(3L, idDePedidoDesdeEnlace("pizzeriaapp://pedido/3"))
        assertEquals(1L, idDePedidoDesdeEnlace("pizzeriaapp://pedido/1"))
        assertEquals(1234L, idDePedidoDesdeEnlace("pizzeriaapp://pedido/1234"))
    }

    @Test
    fun aceptaBarraFinalEspaciosYMayusculasEnEsquemaYHost() {
        assertEquals(3L, idDePedidoDesdeEnlace("pizzeriaapp://pedido/3/"))
        assertEquals(3L, idDePedidoDesdeEnlace("  pizzeriaapp://pedido/3  "))
        assertEquals(3L, idDePedidoDesdeEnlace("PizzeriaApp://Pedido/3"))
    }

    @Test
    fun ignoraParametrosYFragmento() {
        assertEquals(3L, idDePedidoDesdeEnlace("pizzeriaapp://pedido/3?origen=correo"))
        assertEquals(3L, idDePedidoDesdeEnlace("pizzeriaapp://pedido/3#detalle"))
    }

    @Test
    fun elEnlaceQueArmaLaAppSeLeeDeVuelta() {
        assertEquals("pizzeriaapp://pedido/42", enlaceDePedido(42))
        assertEquals(42L, idDePedidoDesdeEnlace(enlaceDePedido(42)))
    }

    // ---------- Id no numérico ----------

    @Test
    fun idNoNumerico() {
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/abc"))
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/3a"))
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/3.0"))
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/+3"))
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/-1"))
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/%33"))   // "3" codificado
    }

    @Test
    fun idCeroODemasiadoGrande() {
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/0"))
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/99999999999999999999"))
    }

    // ---------- Enlace vacío o incompleto ----------

    @Test
    fun enlaceVacioONulo() {
        assertNull(idDePedidoDesdeEnlace(null))
        assertNull(idDePedidoDesdeEnlace(""))
        assertNull(idDePedidoDesdeEnlace("   "))
    }

    @Test
    fun enlaceSinId() {
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido"))
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/"))
    }

    @Test
    fun tramosDeMas() {
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/3/4"))
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/3/editar"))
    }

    @Test
    fun textoQueNoEsUnEnlace() {
        assertNull(idDePedidoDesdeEnlace("pedido 3"))
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedido/ 3"))
        assertNull(idDePedidoDesdeEnlace("3"))
    }

    // ---------- Host o esquema equivocado ----------

    @Test
    fun hostEquivocado() {
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://cliente/3"))
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp://pedidos/3"))
        assertNull(idDePedidoDesdeEnlace("pizzeriaapp:///3"))
    }

    @Test
    fun esquemaEquivocado() {
        assertNull(idDePedidoDesdeEnlace("https://pedido/3"))
        assertNull(idDePedidoDesdeEnlace("otraapp://pedido/3"))
    }
}
