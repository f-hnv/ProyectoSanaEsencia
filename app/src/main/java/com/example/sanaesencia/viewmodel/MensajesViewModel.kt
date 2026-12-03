package com.example.sanaesencia.viewmodel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.*
import com.example.sanaesencia.data.remote.*
import com.example.sanaesencia.data.repository.MensajeRepository
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID

class MensajesViewModel(private val repo:MensajeRepository=MensajeRepository()):ViewModel() {
    val usuario=SesionBackend.actual()?.usuario
    var pacientes by mutableStateOf<List<ConversacionRemota>>(emptyList());private set
    var seleccionado by mutableStateOf<Long?>(if(usuario?.rol=="PACIENTE")usuario.id else null);private set
    var mensajes by mutableStateOf<List<MensajeRemoto>>(emptyList());private set
    var texto by mutableStateOf("");private set
    var error by mutableStateOf<String?>(null);private set
    var enviando by mutableStateOf(false);private set
    var cargando by mutableStateOf(false);private set
    var hayAnteriores by mutableStateOf(false);private set
    var masConversaciones by mutableStateOf(false);private set
    private var observacion:Job?=null
    private val lectura=Mutex()
    private var envio:Triple<Long,String,String>?=null
    fun escribir(valor:String) {if(!enviando) texto=valor.take(2000)}
    fun activar() {
        if(observacion?.isActive==true) return
        observacion=viewModelScope.launch {while(isActive) {actualizarAhora();delay(5000)}}
    }
    fun desactivar() {observacion?.cancel();observacion=null}
    fun seleccionar(id:Long) {
        if(enviando || seleccionado==id || (usuario?.rol=="PACIENTE" && usuario.id!=id)) return
        seleccionado=id;mensajes=emptyList();error=null;texto="";envio=null;hayAnteriores=false
        actualizar()
    }
    fun actualizar() {viewModelScope.launch {actualizarAhora()}}
    private suspend fun actualizarAhora()=lectura.withLock {
        if(usuario==null) {error="Inicia sesión para ver tus mensajes";return@withLock}
        val paciente=seleccionado;cargando=true
        try {
            val pagina=repo.conversaciones()
            pacientes=(pagina+pacientes.filter {previo -> pagina.none {it.pacienteId==previo.pacienteId}})
                .sortedByDescending {it.actualizadaEn}
            masConversaciones=pagina.size==100
            if(paciente!=null) {
                val inicial=mensajes.isEmpty()
                val nuevos=repo.mensajes(paciente,despues=mensajes.lastOrNull()?.id)
                if(seleccionado==paciente) {
                    mensajes=(mensajes+nuevos).distinctBy {it.id}.sortedBy {it.id}
                    if(inicial) hayAnteriores=nuevos.size==100
                }
            }
            error=null
        }catch(e:CancellationException){throw e}
        catch(e:Exception){if(seleccionado==paciente) error=e.message ?: "No se pudieron actualizar los mensajes"}
        finally{cargando=false}
    }
    fun anteriores() {val paciente=seleccionado ?: return
        if(cargando || mensajes.isEmpty()) return
        viewModelScope.launch {lectura.withLock {
            cargando=true
            try {
                val anteriores=repo.mensajes(paciente,antes=mensajes.first().id)
                if(seleccionado==paciente) {
                    mensajes=(anteriores+mensajes).distinctBy {it.id}.sortedBy {it.id}
                    hayAnteriores=anteriores.size==100;error=null
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){error=e.message ?: "No se pudo cargar el historial"}
            finally{cargando=false}
        }}
    }
    fun masPacientes() {if(cargando || pacientes.isEmpty()) return
        viewModelScope.launch {lectura.withLock {
            cargando=true
            try {
                val pagina=repo.conversaciones(pacientes.maxOf {it.pacienteId})
                pacientes=(pacientes+pagina).distinctBy {it.pacienteId}.sortedByDescending {it.actualizadaEn}
                masConversaciones=pagina.size==100;error=null
            }catch(e:CancellationException){throw e}
            catch(e:Exception){error=e.message ?: "No se pudo cargar la bandeja"}
            finally{cargando=false}
        }}
    }
    fun enviar() {
        val paciente=seleccionado ?: return
        if(enviando || texto.isBlank()) return
        val contenido=texto.trim()
        // Conserva el UUID ante un fallo para no duplicar el mismo envío al reintentar.
        val pendiente=envio?.takeIf {it.first==paciente && it.second==contenido}
            ?: Triple(paciente,contenido,UUID.randomUUID().toString()).also {envio=it}
        enviando=true
        viewModelScope.launch {
            try {
                repo.enviar(paciente,contenido,pendiente.third)
                if(seleccionado==paciente) {
                    texto="";error=null;envio=null
                    // Leer desde el último cursor conocido evita saltar respuestas simultáneas del centro.
                    actualizar()
                }
            }catch(e:CancellationException){throw e}
            catch(e:Exception){error=(e.message ?: "No se pudo enviar")+". Reintenta sin cambiar el texto para comprobar el envío."}
            finally{enviando=false}
        }
    }
}
