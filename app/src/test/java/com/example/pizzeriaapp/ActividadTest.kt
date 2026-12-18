package com.example.pizzeriaapp

import com.example.pizzeriaapp.data.PizzeriaRepositorio
import com.example.pizzeriaapp.logica.Resultado
import com.example.pizzeriaapp.logica.agruparPorDia
import com.example.pizzeriaapp.logica.cambiosEntre
import com.example.pizzeriaapp.logica.historialDe
import com.example.pizzeriaapp.logica.textoDia
import com.example.pizzeriaapp.logica.textoHoraYUsuario
import com.example.pizzeriaapp.modelo.Carta
import com.example.pizzeriaapp.modelo.Cliente
import com.example.pizzeriaapp.modelo.EstadoPedido
import com.example.pizzeriaapp.modelo.EventoPedido
import com.example.pizzeriaapp.modelo.Pedido
import com.example.pizzeriaapp.modelo.PreferenciaEntrega
import com.example.pizzeriaapp.modelo.TamanoPizza
import com.example.pizzeriaapp.modelo.TipoEvento
import com.example.pizzeriaapp.modelo.USUARIO_SISTEMA
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

// Registro de actividad: un evento por cada operación sobre pedidos, con hora y usuario,
// historial de un pedido, agrupación por día y conservación tras eliminar
class ActividadTest {

    // Reloj que se puede adelantar a mano (cada evento queda con la hora que marque)
    private var ahora = LocalDateTime.of(2026, 12, 18, 10, 0)
    private val repositorio = PizzeriaRepositorio(reloj = { ahora }, historialDeEjemplo = false)
    private val pedro = Cliente("Pedro Lagos", "912345678", "pedro.lagos@correo.cl", "Av. Sur 100")

    private fun pedidoCon(estado: EstadoPedido): Pedido = repositorio.pedidos.value.first { it.estado == estado }

    private fun ultimo(): EventoPedido = repositorio.eventos.value.last()

    // ---------- Un evento por operación ----------

    @Test
    fun sinHistorialDeEjemploElRegistroParteVacio() {
        assertTrue(repositorio.eventos.value.isEmpty())
        assertTrue(agruparPorDia(repositorio.eventos.value).isEmpty())
    }

    @Test
    fun crearRegistraCreadoConElUsuarioDeLaSesion() {
        repositorio.cambiarUsuario("Administración")
        val pedido = Pedido(pedro, listOf(Carta.napolitana))
        repositorio.agregarPedido(pedido)

        val evento = ultimo()
        assertEquals(pedido.id, evento.pedidoId)
        assertEquals(TipoEvento.CREADO, evento.tipo)
        assertTrue(evento.detalle.startsWith("Pedido de Pedro Lagos: 1 Napolitana"))
        assertEquals(ahora, evento.fechaHora)
        assertEquals("Administración", evento.usuario)
    }

    @Test
    fun sinSesionLosCambiosQuedanComoSistema() {
        repositorio.agregarPedido(Pedido(pedro, listOf(Carta.napolitana)))
        assertEquals(USUARIO_SISTEMA, ultimo().usuario)

        repositorio.cambiarUsuario("Caja")
        repositorio.cambiarUsuario(null)   // cerró sesión
        repositorio.avanzarEstado(pedidoCon(EstadoPedido.EN_PREPARACION).id)
        assertEquals(USUARIO_SISTEMA, ultimo().usuario)
    }

    @Test
    fun editarRegistraQueCambio() {
        repositorio.cambiarUsuario("Caja")
        val original = pedidoCon(EstadoPedido.EN_PREPARACION)
        val editado = Pedido(
            original.cliente, listOf(Carta.hawaiana), null, original.fecha, original.id,
            TamanoPizza.FAMILIAR, setOf("queso"), PreferenciaEntrega.RETIRO
        )
        assertTrue(repositorio.editarPedido(editado) is Resultado.Exito)

        val evento = ultimo()
        assertEquals(TipoEvento.EDITADO, evento.tipo)
        assertEquals(original.id, evento.pedidoId)
        assertTrue(evento.detalle.contains("Productos: ${original.resumirProductos()} → 1 Hawaiana"))
        assertTrue(evento.detalle.contains("Tamaño: Mediana → Familiar"))
        assertTrue(evento.detalle.contains("Extras: sin extras → queso"))
        assertTrue(evento.detalle.contains("Entrega: Despacho a domicilio → Retiro en el local"))
        assertEquals("Caja", evento.usuario)
    }

    @Test
    fun editarSinCambiosNoAnotaNada() {
        val original = pedidoCon(EstadoPedido.EN_PREPARACION)
        repositorio.editarPedido(original.copiar())
        assertTrue(repositorio.eventos.value.isEmpty())
        assertTrue(cambiosEntre(original, original.copiar()).isEmpty())
    }

    @Test
    fun avanzarRegistraElCambioDeEstadoLegible() {
        val id = pedidoCon(EstadoPedido.EN_PREPARACION).id
        repositorio.avanzarEstado(id)

        assertEquals(TipoEvento.ESTADO_CAMBIADO, ultimo().tipo)
        assertEquals("Pasó de En preparación a Listo", ultimo().detalle)
    }

    @Test
    fun alPasarAEnCaminoElSistemaAsignaRepartidor() {
        repositorio.cambiarUsuario("Caja")
        val id = pedidoCon(EstadoPedido.LISTO).id
        repositorio.avanzarEstado(id)

        val (cambio, asignacion) = repositorio.eventos.value.takeLast(2)
        assertEquals("Pasó de Listo a En camino", cambio.detalle)
        assertEquals("Caja", cambio.usuario)
        assertEquals(TipoEvento.REPARTIDOR_ASIGNADO, asignacion.tipo)
        assertEquals(USUARIO_SISTEMA, asignacion.usuario)   // proceso automático
        val repartidor = repositorio.buscarPedido(id)!!.repartidor
        assertEquals("Lo lleva $repartidor", asignacion.detalle)
        // Nunca un repartidor no disponible (Pedro)
        assertTrue(repartidor in listOf("Ana", "Luis", "Sofía"))
    }

    @Test
    fun cancelarRegistraEnQueEstadoEstaba() {
        val id = pedidoCon(EstadoPedido.LISTO).id
        repositorio.cancelarPedido(id)
        assertEquals(TipoEvento.CANCELADO, ultimo().tipo)
        assertEquals("Se canceló cuando estaba Listo", ultimo().detalle)
    }

    @Test
    fun asignarRepartidorAManoRegistraElCambio() {
        val pedido = pedidoCon(EstadoPedido.EN_CAMINO)
        val anterior = pedido.repartidor!!
        val otro = listOf("Ana", "Luis", "Sofía").first { it != anterior }
        repositorio.cambiarUsuario("Administración")

        assertTrue(repositorio.asignarRepartidor(pedido.id, otro) is Resultado.Exito)
        assertEquals(otro, repositorio.buscarPedido(pedido.id)!!.repartidor)
        assertEquals(TipoEvento.REPARTIDOR_ASIGNADO, ultimo().tipo)
        assertEquals("Cambió de $anterior a $otro", ultimo().detalle)
        assertEquals("Administración", ultimo().usuario)
    }

    @Test
    fun asignarRepartidorConErroresNoAnotaNada() {
        assertTrue(repositorio.asignarRepartidor(-1, "Ana") is Resultado.Error)
        assertTrue(repositorio.asignarRepartidor(pedidoCon(EstadoPedido.EN_CAMINO).id, "Nadie") is Resultado.Error)
        val id = pedidoCon(EstadoPedido.LISTO).id
        repositorio.cancelarPedido(id)
        val eventos = repositorio.eventos.value.size
        assertTrue(repositorio.asignarRepartidor(id, "Ana") is Resultado.Error)
        assertEquals(eventos, repositorio.eventos.value.size)
    }

    @Test
    fun operacionesFallidasNoAnotanEventos() {
        val enCamino = pedidoCon(EstadoPedido.EN_CAMINO)
        val listo = pedidoCon(EstadoPedido.LISTO)
        repositorio.avanzarEstado(-1)
        repositorio.cancelarPedido(-1)
        repositorio.eliminarPedido(-1)
        repositorio.eliminarPedido(enCamino.id)                       // en camino no se elimina
        repositorio.editarPedido(Pedido(listo.cliente, listOf(Carta.margarita), id = listo.id))   // no editable
        assertTrue(repositorio.eventos.value.isEmpty())
    }

    // ---------- Eliminar conserva el historial ----------

    @Test
    fun alEliminarSeConservaElHistorialYSeAgregaElEvento() {
        repositorio.cambiarUsuario("Caja")
        val pedido = Pedido(pedro, listOf(Carta.margarita))
        repositorio.agregarPedido(pedido)
        ahora = ahora.plusMinutes(5)
        repositorio.avanzarEstado(pedido.id)
        ahora = ahora.plusMinutes(5)
        assertTrue(repositorio.eliminarPedido(pedido.id) is Resultado.Exito)

        assertNull(repositorio.buscarPedido(pedido.id))
        val historial = repositorio.historialDe(pedido.id)
        assertEquals(listOf(TipoEvento.ELIMINADO, TipoEvento.ESTADO_CAMBIADO, TipoEvento.CREADO), historial.map { it.tipo })
        assertEquals("Se eliminó el pedido de Pedro Lagos (estaba Listo)", historial.first().detalle)
    }

    // ---------- Historial de ejemplo ----------

    @Test
    fun losPedidosDeEjemploPartenConSuHistorial() {
        val repo = PizzeriaRepositorio(reloj = { ahora })
        val enCamino = repo.pedidos.value.first { it.estado == EstadoPedido.EN_CAMINO }

        val tipos = repo.historialDe(enCamino.id).map { it.tipo }
        assertEquals(
            listOf(TipoEvento.REPARTIDOR_ASIGNADO, TipoEvento.ESTADO_CAMBIADO, TipoEvento.ESTADO_CAMBIADO, TipoEvento.CREADO),
            tipos
        )
        assertTrue(repo.eventos.value.all { it.usuario == USUARIO_SISTEMA })
        // Un pedido que sigue "En preparación" solo tiene su creación
        val enPreparacion = repo.pedidos.value.first { it.estado == EstadoPedido.EN_PREPARACION }
        assertEquals(listOf(TipoEvento.CREADO), repo.historialDe(enPreparacion.id).map { it.tipo })
    }

    // ---------- Consultas puras ----------

    private fun evento(id: Long, pedidoId: Long, fechaHora: LocalDateTime) =
        EventoPedido(id, pedidoId, TipoEvento.ESTADO_CAMBIADO, "x", fechaHora, "Caja")

    @Test
    fun historialDeUnPedidoMasRecientePrimero() {
        val nueve = LocalDateTime.of(2026, 12, 18, 9, 0)
        val eventos = listOf(
            evento(1, 7, nueve),
            evento(2, 8, nueve.plusMinutes(1)),
            evento(3, 7, nueve.plusMinutes(30)),
            evento(4, 7, nueve.plusMinutes(30))   // misma hora: gana el registrado después
        )
        assertEquals(listOf(4L, 3L, 1L), historialDe(7, eventos).map { it.id })
        assertTrue(historialDe(99, eventos).isEmpty())
        assertTrue(historialDe(7, emptyList()).isEmpty())
    }

    @Test
    fun agruparPorDiaConElDiaMasRecientePrimero() {
        val ayer = LocalDateTime.of(2026, 12, 17, 23, 50)
        val hoy = LocalDateTime.of(2026, 12, 18, 8, 0)
        val grupos = agruparPorDia(listOf(evento(1, 1, ayer), evento(2, 1, hoy), evento(3, 2, hoy.plusHours(1))))

        assertEquals(listOf(LocalDate.of(2026, 12, 18), LocalDate.of(2026, 12, 17)), grupos.map { it.first })
        assertEquals(listOf(3L, 2L), grupos[0].second.map { it.id })
        assertEquals(listOf(1L), grupos[1].second.map { it.id })
    }

    @Test
    fun textosDeDiaYHora() {
        val hoy = LocalDate.of(2026, 12, 18)
        assertEquals("Hoy", textoDia(hoy, hoy))
        assertEquals("Ayer", textoDia(hoy.minusDays(1), hoy))
        assertEquals("Martes 15 de diciembre de 2026", textoDia(LocalDate.of(2026, 12, 15), hoy))
        assertEquals("09:05 · Caja", textoHoraYUsuario(evento(1, 1, LocalDateTime.of(2026, 12, 18, 9, 5))))
    }

    @Test
    fun losEventosTienenIdsUnicosYCrecientes() {
        repositorio.agregarPedido(Pedido(pedro, listOf(Carta.napolitana)))
        repositorio.avanzarEstado(pedidoCon(EstadoPedido.EN_PREPARACION).id)
        repositorio.cancelarPedido(pedidoCon(EstadoPedido.LISTO).id)
        val ids = repositorio.eventos.value.map { it.id }
        assertEquals(ids.sorted(), ids)
        assertEquals(ids.size, ids.distinct().size)
        assertFalse(ids.isEmpty())
    }
}
