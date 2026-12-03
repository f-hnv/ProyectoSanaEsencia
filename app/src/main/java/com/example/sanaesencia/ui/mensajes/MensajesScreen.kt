package com.example.sanaesencia.ui.mensajes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.*
import com.example.sanaesencia.viewmodel.MensajesViewModel
import com.example.sanaesencia.utils.FechasMensajes

@Composable
fun MensajesScreen(vm:MensajesViewModel=viewModel()) {
    val teclado=androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    val foco=androidx.compose.ui.platform.LocalFocusManager.current
    val lifecycle=LocalLifecycleOwner.current.lifecycle
    DisposableEffect(vm,lifecycle) {
        val observer=LifecycleEventObserver {_,event ->
            if(event==Lifecycle.Event.ON_START) vm.activar()
            if(event==Lifecycle.Event.ON_STOP) vm.desactivar()
        }
        lifecycle.addObserver(observer)
        if(lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) vm.activar()
        onDispose {lifecycle.removeObserver(observer);vm.desactivar()}
    }
    val lista=rememberLazyListState()
    LaunchedEffect(vm.mensajes.lastOrNull()?.id){if(vm.mensajes.isNotEmpty()) lista.animateScrollToItem(vm.mensajes.lastIndex)}
    Column(Modifier.fillMaxSize().imePadding().padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
        Text("Mensajes con el centro",style=MaterialTheme.typography.headlineSmall)
        Text("Canal compartido con administración y profesionales vinculados a tus citas. No es un servicio de urgencias.",style=MaterialTheme.typography.bodySmall)
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween) {
            Text(if(vm.cargando) "Actualizando…" else "Actualización automática con esta pantalla abierta",style=MaterialTheme.typography.labelSmall,modifier=Modifier.weight(1f))
            TextButton(onClick=vm::actualizar,enabled=!vm.cargando){Text("Actualizar")}
        }
        if(vm.usuario?.rol!="PACIENTE") {
            LazyRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                items(vm.pacientes,key={it.pacienteId}) {p -> FilterChip(selected=vm.seleccionado==p.pacienteId,
                    enabled=!vm.enviando,onClick={vm.seleccionar(p.pacienteId)},label={Text(p.pacienteNombre)})}
            }
            if(vm.masConversaciones) TextButton(onClick=vm::masPacientes,enabled=!vm.cargando){Text("Más conversaciones")}
            if(vm.pacientes.isEmpty() && !vm.cargando) Text("No hay conversaciones disponibles. El paciente debe enviar el primer mensaje.")
        }
        if(vm.seleccionado==null && vm.pacientes.isNotEmpty()) Text("Elige una conversación para responder.")
        if(vm.hayAnteriores) TextButton(onClick=vm::anteriores,enabled=!vm.cargando){Text("Ver mensajes anteriores")}
        LazyColumn(state=lista,modifier=Modifier.weight(1f).fillMaxWidth(),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            if(vm.mensajes.isEmpty() && vm.seleccionado!=null && !vm.cargando) item {Text("Todavía no hay mensajes. Escribe para iniciar la conversación.")}
            items(vm.mensajes,key={it.id}) {m ->
                val propio=m.remitenteId==vm.usuario?.id
                Column(Modifier.fillMaxWidth(),horizontalAlignment=if(propio)Alignment.End else Alignment.Start) {
                    Card(Modifier.widthIn(max=300.dp),colors=CardDefaults.cardColors(containerColor=if(propio)
                        MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)) {
                        Column(Modifier.padding(12.dp)) {
                            Text(m.remitenteNombre,style=MaterialTheme.typography.labelMedium)
                            Text(m.texto)
                            val fecha=runCatching {FechasMensajes.mostrar(m.creadoEn)}.getOrDefault("")
                            Text(fecha,style=MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }
        vm.error?.let {Text(it,color=MaterialTheme.colorScheme.error)}
        if(vm.seleccionado!=null) {
            OutlinedTextField(vm.texto,vm::escribir,label={Text("Escribe un mensaje")},modifier=Modifier.fillMaxWidth(),maxLines=4,enabled=!vm.enviando)
            Button(onClick={teclado?.hide();foco.clearFocus();vm.enviar()},enabled=vm.texto.isNotBlank() && !vm.enviando,modifier=Modifier.fillMaxWidth()) {
                Text(if(vm.enviando) "Enviando…" else "Enviar mensaje")
            }
        }
    }
}
