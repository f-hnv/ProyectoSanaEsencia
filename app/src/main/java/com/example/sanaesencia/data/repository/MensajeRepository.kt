package com.example.sanaesencia.data.repository
import com.example.sanaesencia.data.remote.*
import kotlinx.coroutines.CancellationException

/** Mensajes del servidor. No confirma envíos utilizando la antigua bandeja local. */
class MensajeRepository(private val api:MensajesApi=ConexionBackend.mensajes,
    private val sesion:()->SesionBackend.Sesion?=SesionBackend::actual) {
    private suspend fun <T> consultar(paciente:Long?=null,bloque:suspend (SesionBackend.Sesion)->T):T {
        val s=sesion() ?: throw ErrorBackend(401,"Inicia sesión para ver tus mensajes")
        require(paciente==null || paciente>0)
        require(s.usuario.rol!="PACIENTE" || paciente==null || paciente==s.usuario.id) {"No puedes abrir otra conversación"}
        val resultado=llamadaBackend {bloque(s)}
        if(sesion()!=s) throw CancellationException("La sesión cambió")
        return resultado
    }
    suspend fun conversaciones(despues:Long=0)=consultar {api.conversaciones(despues,it.autorizacion)}
    suspend fun mensajes(paciente:Long,despues:Long?=null,antes:Long?=null)=consultar(paciente) {s ->
        api.mensajes(paciente,despues,antes,s.autorizacion).also {lista ->
            require(lista.all {it.pacienteId==paciente && it.id>0}) {"El servidor devolvió otra conversación"}
        }
    }
    suspend fun enviar(paciente:Long,texto:String,envioId:String):MensajeRemoto {
        val contenido=texto.trim()
        require(contenido.length in 1..2000) {"El mensaje debe tener entre 1 y 2000 caracteres"}
        java.util.UUID.fromString(envioId)
        return consultar(paciente) {s -> api.enviar(paciente,MensajeSolicitud(contenido,envioId),s.autorizacion).also {
            require(it.pacienteId==paciente && it.remitenteId==s.usuario.id && it.envioId==envioId && it.texto==contenido)
                {"No se pudo verificar el mensaje enviado"}
        }}
    }
}
