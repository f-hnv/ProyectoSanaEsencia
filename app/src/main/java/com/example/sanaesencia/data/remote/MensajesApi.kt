package com.example.sanaesencia.data.remote
import retrofit2.http.*
data class ConversacionRemota(val pacienteId:Long,val pacienteNombre:String,val ultimoTexto:String,val actualizadaEn:String)
data class MensajeRemoto(val id:Long,val pacienteId:Long,val remitenteId:Long,val remitenteNombre:String,
    val remitenteRol:String,val texto:String,val creadoEn:String,val envioId:String)
data class MensajeSolicitud(val texto:String,val envioId:String)
interface MensajesApi {
    @GET("api/mensajes/conversaciones") suspend fun conversaciones(@Query("despues") despues:Long,
        @Header("Authorization") auth:String):List<ConversacionRemota>
    @GET("api/mensajes/{id}") suspend fun mensajes(@Path("id") paciente:Long,
        @Query("despues") despues:Long?,@Query("antes") antes:Long?,@Header("Authorization") auth:String):List<MensajeRemoto>
    @POST("api/mensajes/{id}") suspend fun enviar(@Path("id") paciente:Long,
        @Body mensaje:MensajeSolicitud,@Header("Authorization") auth:String):MensajeRemoto
}
