# Mensajes remotos - versión 1.4

La bandeja nueva se comunica con `ms-reservas` mediante Retrofit y guarda los mensajes en MySQL. Los mensajes locales de versiones anteriores permanecen en Room, pero no se presentan como mensajes enviados al servidor ni se suben sin consentimiento.

## Uso

1. Instalar la APK 1.4 firmada con la misma llave existente, una vez publicado el backend nuevo.
2. Paciente: entrar a Mensajes y enviar el primer mensaje al centro.
3. Administrador: abrir Mensajes, seleccionar al paciente y responder.
4. Especialista: solo ve conversaciones iniciadas de pacientes con los que tiene citas confirmadas o atendidas.
5. El paciente ve la respuesta desde otro dispositivo con su misma cuenta.

Es una conversación compartida con el equipo autorizado del centro, no un chat privado con un profesional elegido. Actualiza cada 5 segundos mientras la pantalla está visible y permite actualizar manualmente. No se implementan notificaciones push, adjuntos ni confirmaciones de lectura.

## Código

- `data/remote/MensajesApi.kt`: contrato HTTP y DTO.
- `data/remote/ConexionBackend.kt`: cliente Retrofit de reservas con reintentos automáticos desactivados.
- `data/repository/MensajeRepository.kt`: sesión, validación y transporte remoto.
- `viewmodel/MensajesViewModel.kt`: actualización, paginación y conservación del identificador de envío para reintentos.
- `ui/mensajes/MensajesScreen.kt`: bandeja, conversación y controles de envío; detiene la actualización al dejar de estar visible.

Si falla un envío, el borrador se conserva. Reintentar sin cambiar el texto utiliza el mismo UUID y permite recuperar un mensaje aceptado por el servidor aunque su respuesta se haya perdido. El UUID pendiente está en memoria; al cerrar completamente la aplicación no se conserva ese borrador.

Pruebas: `MensajesTest`, `CuentasYPerfilesTest.mensajesRespetanLaCuenta` y `MensajesPantallaTest`. Las pruebas de Android usan transportes simulados; las reglas del backend se prueban con Spring y H2. Esto no sustituye la comprobación del despliegue real en AWS.

## Nombres simplificados de pruebas

- `perfilActualizaServidorYSalirBorraSesion` pasa a `actualizaPerfilYCierraSesion`.
- `claveIncorrectaNoAbreSesionNiUsaCacheRoom` pasa a `rechazaClaveIncorrecta`.

El comportamiento de esas dos pruebas no se cambia al renombrarlas.
