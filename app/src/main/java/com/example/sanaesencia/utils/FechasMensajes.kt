package com.example.sanaesencia.utils
import com.example.sanaesencia.domain.model.HorariosAgenda
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/** El servidor envía Instant en UTC; compatible también con Android 7 (API 24). */
object FechasMensajes {
    fun mostrar(iso:String):String {
        require(Regex("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d{1,9})?Z").matches(iso))
        val formato=SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss",Locale.ROOT).apply {
            timeZone=TimeZone.getTimeZone("UTC");isLenient=false
        }
        val instante=requireNotNull(formato.parse(iso.take(19))).time
        return HorariosAgenda.formatear(instante,"dd/MM HH:mm")
    }
}
