package com.example.sanaesencia

import com.example.sanaesencia.data.remote.*
import com.example.sanaesencia.data.repository.MensajeRepository
import com.example.sanaesencia.viewmodel.MensajesViewModel
import androidx.lifecycle.viewModelScope
import io.mockk.*
import kotlinx.coroutines.*
import kotlinx.coroutines.test.*
import okhttp3.mockwebserver.*
import org.junit.*
import org.junit.Assert.*
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class MensajesTest {
    @Test fun fechaEnHoraDeChile() {
        assertEquals("03/12 12:00",com.example.sanaesencia.utils.FechasMensajes.mostrar("2026-12-03T15:00:00.123456Z"))
        assertEquals("03/12 12:00",com.example.sanaesencia.utils.FechasMensajes.mostrar("2026-12-03T15:00:00Z"))
        try{com.example.sanaesencia.utils.FechasMensajes.mostrar("2026-12-40T15:00:00Z");fail()}catch(_:Exception){}
    }
    private val dispatcher=StandardTestDispatcher()
    private val usuario=UsuarioRemoto(42,"Ana","Prueba","12345678-5","ana@example.com","PACIENTE",null,true)
    private val llave=UUID.randomUUID().toString()
    private val mensaje=MensajeRemoto(1,42,42,"Ana Prueba","PACIENTE","Hola","2026-12-03T15:00:00Z",llave)
    private var vm:MensajesViewModel?=null
    @Before fun preparar(){Dispatchers.setMain(dispatcher);SesionBackend.abrir(usuario,"Prueba2026!")}
    @After fun limpiar(){vm?.viewModelScope?.cancel();SesionBackend.cerrar();Dispatchers.resetMain();unmockkAll()}
    private fun modelo(repo:MensajeRepository)=MensajesViewModel(repo).also {vm=it}
    @Test fun usaServidorYAutorizacion()=runBlocking {
        val server=MockWebServer();server.start()
        try {
            val api=Retrofit.Builder().baseUrl(server.url("/reservas/"))
                .addConverterFactory(GsonConverterFactory.create()).build().create(MensajesApi::class.java)
            val repo=MensajeRepository(api)
            server.enqueue(MockResponse().setBody("[]"))
            assertTrue(repo.mensajes(42,despues=7).isEmpty())
            val peticion=server.takeRequest()
            assertEquals("/reservas/api/mensajes/42?despues=7",peticion.path)
            assertEquals(SesionBackend.actual()!!.autorizacion,peticion.getHeader("Authorization"))
            server.enqueue(MockResponse().setBody("""{"id":1,"pacienteId":42,"remitenteId":42,"remitenteNombre":"Ana","remitenteRol":"PACIENTE","texto":"Hola","creadoEn":"2026-12-03T15:00:00Z","envioId":"$llave"}"""))
            repo.enviar(42," Hola ",llave)
            val envio=server.takeRequest();assertEquals("POST",envio.method)
            assertTrue(envio.body.readUtf8().contains(llave))
        }finally{server.shutdown()}
    }
    @Test fun bloqueaOtraCuenta()=runTest(dispatcher) {
        val api=mockk<MensajesApi>();val repo=MensajeRepository(api)
        try{repo.mensajes(99);fail()}catch(_:IllegalArgumentException){}
        try{repo.enviar(99,"Hola",llave);fail()}catch(_:IllegalArgumentException){}
        coVerify(exactly=0){api.mensajes(any(),any(),any(),any())}
        SesionBackend.cerrar()
        try{repo.mensajes(42);fail()}catch(e:ErrorBackend){assertEquals(401,e.estado)}
    }
    @Test fun reintentaSinDuplicar()=runTest(dispatcher) {
        val repo=mockk<MensajeRepository>()
        coEvery {repo.enviar(42,"Hola",any())} throws ErrorBackend(null,"Sin conexión") andThen mensaje
        coEvery {repo.conversaciones(any())} returns emptyList()
        coEvery {repo.mensajes(42,any(),any())} returns listOf(mensaje)
        val ids=mutableListOf<String>()
        coEvery {repo.enviar(42,"Hola",capture(ids))} coAnswers {
            if(ids.size==1) throw ErrorBackend(null,"Sin conexión")
            mensaje.copy(envioId=ids.last())
        }
        val m=modelo(repo);m.escribir("Hola");m.enviar();m.enviar();runCurrent()
        assertEquals("Hola",m.texto);assertNotNull(m.error)
        m.enviar();runCurrent()
        assertEquals(2,ids.size);assertEquals(ids[0],ids[1]);assertEquals("",m.texto)
    }
    @Test fun detieneActualizacionAlSalir()=runTest(dispatcher) {
        val repo=mockk<MensajeRepository>()
        coEvery {repo.conversaciones(any())} returns emptyList()
        coEvery {repo.mensajes(42,any(),any())} returns emptyList()
        val m=modelo(repo);m.activar();runCurrent()
        advanceTimeBy(5000);runCurrent();m.desactivar()
        advanceTimeBy(15000);runCurrent()
        coVerify(exactly=2){repo.mensajes(42,any(),any())}
    }
    @Test fun ignoraRespuestaDeOtraConversacion()=runTest(dispatcher) {
        SesionBackend.abrir(usuario.copy(rol="ADMIN"),"Prueba2026!")
        val repo=mockk<MensajeRepository>();val espera=CompletableDeferred<List<MensajeRemoto>>()
        coEvery {repo.conversaciones(any())} returns emptyList()
        coEvery {repo.mensajes(1,any(),any())} coAnswers {espera.await()}
        coEvery {repo.mensajes(2,any(),any())} returns listOf(mensaje.copy(id=2,pacienteId=2))
        val m=modelo(repo);m.seleccionar(1);runCurrent();m.seleccionar(2)
        espera.complete(listOf(mensaje.copy(pacienteId=1)));runCurrent()
        assertEquals(2L,m.seleccionado);assertEquals(2L,m.mensajes.single().pacienteId)
    }
    @Test fun cargaHistorialSinDuplicados()=runTest(dispatcher) {
        val repo=mockk<MensajeRepository>()
        coEvery {repo.conversaciones(any())} returns emptyList()
        coEvery {repo.mensajes(42,null,null)} returns (101L..200L).map {mensaje.copy(id=it)}
        coEvery {repo.mensajes(42,null,101)} returns listOf(mensaje)
        coEvery {repo.mensajes(42,200,null)} returns listOf(mensaje.copy(id=201))
        val m=modelo(repo);m.actualizar();runCurrent();assertTrue(m.hayAnteriores)
        m.anteriores();runCurrent();assertFalse(m.hayAnteriores);assertEquals(101,m.mensajes.size)
        m.actualizar();runCurrent();assertEquals(201L,m.mensajes.last().id)
    }
}
