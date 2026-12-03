package com.example.sanaesencia

import androidx.compose.runtime.*
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.viewModelScope
import com.example.sanaesencia.data.remote.*
import com.example.sanaesencia.data.repository.MensajeRepository
import com.example.sanaesencia.ui.mensajes.MensajesScreen
import com.example.sanaesencia.viewmodel.MensajesViewModel
import kotlinx.coroutines.cancel
import org.junit.*

/** Prueba la pantalla de ambos roles sobre un mismo transporte de pruebas, sin cuentas reales. */
class MensajesPantallaTest {
    @get:Rule val compose=createComposeRule()
    private var actual by mutableStateOf<MensajesViewModel?>(null)
    private val paciente=UsuarioRemoto(42,"Ana","Paciente","12345678-5","paciente@test.cl","PACIENTE",null,true)
    private val admin=paciente.copy(id=10,nombre="Admin",apellido="Centro",correo="admin@test.cl",rol="ADMIN")
    private val datos=mutableListOf<MensajeRemoto>()
    private val api=object:MensajesApi {
        override suspend fun conversaciones(despues:Long,auth:String)=
            if(datos.isEmpty())emptyList() else listOf(ConversacionRemota(42,"Ana Paciente",datos.last().texto,"2026-12-03T15:00:00Z"))
        override suspend fun mensajes(paciente:Long,despues:Long?,antes:Long?,auth:String)=datos.filter {
            it.pacienteId==paciente && (despues==null || it.id>despues) && (antes==null || it.id<antes)
        }
        override suspend fun enviar(paciente:Long,mensaje:MensajeSolicitud,auth:String):MensajeRemoto {
            val usuario=SesionBackend.actual()!!.usuario
            return MensajeRemoto(datos.size+1L,paciente,usuario.id,usuario.nombre,usuario.rol,mensaje.texto,
                "2026-12-03T15:00:00Z",mensaje.envioId).also {datos+=it}
        }
    }
    private fun entrar(usuario:UsuarioRemoto) {
        compose.runOnIdle {
            actual?.viewModelScope?.cancel();SesionBackend.abrir(usuario,"Prueba2026!")
            actual=MensajesViewModel(MensajeRepository(api))
        }
    }
    @After fun limpiar(){compose.runOnIdle {actual?.viewModelScope?.cancel();SesionBackend.cerrar()}}
    @Test fun pacienteYCentroIntercambianMensajes() {
        compose.setContent {actual?.let {key(it){MensajesScreen(it)}}}
        entrar(paciente)
        compose.onNodeWithText("Escribe un mensaje").performTextInput("Hola al centro")
        compose.onNodeWithText("Enviar mensaje").performClick()
        compose.waitUntil(10000){compose.onAllNodesWithText("Hola al centro").fetchSemanticsNodes().isNotEmpty()}
        entrar(admin)
        compose.waitUntil(10000){compose.onAllNodesWithText("Ana Paciente").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Ana Paciente").performClick()
        compose.onNodeWithText("Escribe un mensaje").performTextInput("Hola, te ayudamos")
        compose.onNodeWithText("Enviar mensaje").performClick()
        compose.waitUntil(10000){compose.onAllNodesWithText("Hola, te ayudamos").fetchSemanticsNodes().isNotEmpty()}
        entrar(paciente)
        compose.waitUntil(10000){compose.onAllNodesWithText("Hola, te ayudamos").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("Hola al centro").assertExists()
        compose.onNodeWithText("Hola, te ayudamos").assertExists()
    }
}
