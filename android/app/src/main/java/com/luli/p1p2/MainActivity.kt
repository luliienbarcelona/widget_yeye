package com.luli.p1p2

import android.Manifest
import android.app.DatePickerDialog
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDate

private val Night = Color(0xFF1B1840)
private val Face = Color(0xFF2A2563)
private val Ink = Color(0xFFF4F1FF)
private val Soft = Color(0xB3F4F1FF)
private val Pink = Color(0xFFFF7AB0)
private val Gold = Color(0xFFFFD166)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Sync.schedule(this)
        // Para avisarle cuando Luli escribe
        if (android.os.Build.VERSION.SDK_INT >= 33) requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Pink, background = Night, surface = Face)) { App() }
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().border(3.dp, Ink).background(Face).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text(title, color = Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
        content()
    }
}

@Composable
private fun App() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var snap by remember { mutableStateOf(Store.load(ctx)) }
    var foto by remember { mutableStateOf(Store.photo(ctx)) }
    var texto by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<Bitmap?>(null) }
    var recuerdo by remember { mutableStateOf("") }
    var respuesta by remember { mutableStateOf("") }
    var album by remember { mutableStateOf<List<NotaAlbum>?>(null) }
    var albumMas by remember { mutableStateOf(false) }
    var miEstado by remember { mutableStateOf<String?>(null) }
    var msg by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val luli = remember { Pixel.sprite(ctx, R.drawable.luli, 4).asImageBitmap() }

    // Hace algo en Supabase, trae lo nuevo y actualiza el widget
    fun act(ok: String, onOk: () -> Unit = {}, block: () -> Unit) {
        if (busy) return
        busy = true
        if (ok.isNotEmpty()) msg = "Un segundo…"
        scope.launch {
            msg = try {
                withContext(Dispatchers.IO) { block(); Store.refresh(ctx) }
                snap = Store.load(ctx)
                foto = Store.photo(ctx)
                P1P2Widget().updateAll(ctx)
                onOk()
                ok
            } catch (e: Exception) {
                e.message ?: "Algo falló. Probá de nuevo."
            }
            busy = false
        }
    }

    // Al abrir: avisa la zona horaria de Yeye (para que Luli vea su hora) y trae lo nuevo
    LaunchedEffect(Unit) {
        act("") { runCatching { Api.post(JSONObject().put("tipo", "zona").put("zona", java.time.ZoneId.systemDefault().id)) } }
    }
    LaunchedEffect(snap?.pregunta?.mia) { snap?.pregunta?.mia?.let { if (respuesta.isEmpty()) respuesta = it } }

    fun cargarAlbum(mas: Boolean) {
        val antes = if (mas) album?.lastOrNull()?.creada else null
        scope.launch {
            try {
                val items = withContext(Dispatchers.IO) { Api.album(antes) }
                album = if (mas) album.orEmpty() + items else items
                albumMas = items.size == 30
            } catch (e: Exception) { msg = e.message ?: "No se pudo cargar el álbum" }
        }
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
        if (uri != null) {
            picked = try {
                val b = ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri)) { d, _, _ ->
                    d.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
                Api.scale(b, 1080)
            } catch (e: Exception) {
                msg = "No pude leer esa foto"
                null
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Ink, unfocusedTextColor = Ink,
        focusedBorderColor = Gold, unfocusedBorderColor = Soft,
        cursorColor = Gold, focusedContainerColor = Night, unfocusedContainerColor = Night,
    )
    val pinkButton = ButtonDefaults.buttonColors(containerColor = Pink, contentColor = Night)
    val goldOutline = ButtonDefaults.outlinedButtonColors(contentColor = Gold)

    Column(
        Modifier.fillMaxSize().background(Night).systemBarsPadding().imePadding()
            .verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        Row(verticalAlignment = Alignment.Bottom) {
            Image(luli, "Luli en pixel art", Modifier.size(48.dp, 90.dp), contentScale = ContentScale.Fit, filterQuality = FilterQuality.None)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Player 2 → Player 1", color = Pink, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                Text("Mandale algo a $OTHER", color = Ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (msg.isNotEmpty()) Text(msg, color = Gold, fontSize = 15.sp)

        Section("Lo último de $OTHER") {
            val s = snap
            when {
                s == null -> Text("Cargando…", color = Soft)
                !s.hayNota -> Text("Todavía no te escribió.", color = Soft)
                else -> {
                    Text(s.cuando(), color = Soft, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
                    Text(s.texto ?: "Te mandó una foto", color = Ink, fontSize = 17.sp)
                    foto?.let {
                        Image(it.asImageBitmap(), "Foto de $OTHER", Modifier.fillMaxWidth().heightIn(max = 320.dp), contentScale = ContentScale.Fit)
                    }
                }
            }
            // Su hora, su estado y la racha
            val info = listOfNotNull(snap?.hora()?.let { "Allá son las $it" }, snap?.estadoTxt()).joinToString(" · ")
            if (info.isNotEmpty()) Text(info, color = Soft, fontSize = 14.sp)
            if ((snap?.racha ?: 0) > 0) Text("🔥 ${snap?.racha} ${if (snap?.racha == 1) "día seguido" else "días seguidas"}", color = Gold, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            val on = snap?.mine(LocalDate.now()) == true
            Button(
                onClick = {
                    act(if (on) "Corazón sacado" else "Le llegó tu Te pienso ♥") {
                        Api.post(JSONObject().put("tipo", "corazon").put("autora", ME).put("dia", LocalDate.now().toString()).put("quitar", on), withKey = false)
                    }
                },
                colors = pinkButton,
            ) { Text(if (on) "\u2665\uFE0E Te pensé hoy" else "\u2661\uFE0E Te pienso", fontWeight = FontWeight.Bold) }
        }

        Section("¿Cómo estás?") {
            Text("$OTHER lo ve en su widget.", color = Soft, fontSize = 14.sp)
            ESTADOS.chunked(2).forEach { fila ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    fila.forEach { (code, label, _) ->
                        val sel = miEstado == code
                        OutlinedButton(
                            onClick = { act("Listo: $label") { Api.post(JSONObject().put("tipo", "estado").put("autora", ME).put("estado", code), withKey = false) }; miEstado = code },
                            colors = ButtonDefaults.outlinedButtonColors(containerColor = if (sel) Pink else Color.Transparent, contentColor = if (sel) Night else Ink),
                            modifier = Modifier.weight(1f),
                        ) { Text(label, maxLines = 1) }
                    }
                }
            }
        }

        Section("Pregunta del día") {
            val p = snap?.pregunta
            Text(p?.texto ?: "Cargando…", color = Ink, fontSize = 17.sp)
            OutlinedTextField(
                value = respuesta,
                onValueChange = { respuesta = it.take(80) },
                placeholder = { Text("Tu respuesta", color = Soft) },
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors,
                singleLine = true,
            )
            Button(
                onClick = {
                    val t = respuesta.trim()
                    if (t.isEmpty()) msg = "Escribí tu respuesta primero." else act("Respuesta guardada") { Api.post(JSONObject().put("tipo", "respuesta").put("texto", t)) }
                },
                colors = pinkButton,
                modifier = Modifier.fillMaxWidth(),
            ) { Text(if (p?.mia != null) "Cambiar respuesta" else "Responder", fontWeight = FontWeight.Bold) }
            val estado = when {
                p == null -> ""
                p.mia != null && p.suya != null -> "$OTHER: ${p.suya}"
                p.mia != null -> "$OTHER todavía no contestó."
                p.contesto -> "$OTHER ya contestó. Respondé para ver lo que puso."
                else -> ""
            }
            if (estado.isNotEmpty()) Text(estado, color = if (p?.suya != null) Pink else Soft, fontSize = 15.sp)
        }

        Section("La nota de hoy") {
            OutlinedTextField(
                value = texto,
                onValueChange = { texto = it.take(80) },
                placeholder = { Text("Hoy pasé por la panadería y me acordé de vos", color = Soft) },
                modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
                colors = fieldColors,
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, colors = goldOutline) {
                    Text(if (picked == null) "Elegir foto" else "Cambiar foto")
                }
                Spacer(Modifier.weight(1f))
                Text("${texto.length} / 80", color = Soft, fontSize = 14.sp)
            }
            picked?.let { p ->
                Image(p.asImageBitmap(), "Foto elegida", Modifier.size(140.dp), contentScale = ContentScale.Fit)
                TextButton(onClick = { picked = null }) { Text("Sacar foto", color = Ink) }
            }
            Button(
                onClick = {
                    val t = texto.trim()
                    val p = picked
                    if (t.isEmpty() && p == null) {
                        msg = "Escribí algo o elegí una foto."
                    } else {
                        act("Mandado. Le llega a $OTHER en un rato ♥", onOk = { texto = ""; picked = null }) {
                            Api.post(JSONObject().put("tipo", "nota").put("texto", t).put("foto", p?.let { Api.jpegBase64(it) } ?: JSONObject.NULL))
                        }
                    }
                },
                colors = pinkButton,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Mandar", fontWeight = FontWeight.Bold) }
        }

        Section("Próximo encuentro") {
            val cd = countdown(snap)
            Text(
                if (cd.viaje) "Faltan ${cd.days} ${cd.palabra}: ${cd.fecha}" else "Sin fecha: el contador va al aniversario (${cd.days} ${cd.palabra}).",
                color = Soft,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = {
                        val now = LocalDate.now()
                        DatePickerDialog(ctx, { _, y, m, d ->
                            val f = LocalDate.of(y, m + 1, d).toString()
                            act("Fecha guardada. El contador pasa al viaje ✈️") { Api.post(JSONObject().put("tipo", "encuentro").put("fecha", f)) }
                        }, now.year, now.monthValue - 1, now.dayOfMonth).show()
                    },
                    colors = pinkButton,
                ) { Text("Elegir fecha", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { act("Listo, vuelve a contar para el aniversario") { Api.post(JSONObject().put("tipo", "encuentro").put("fecha", JSONObject.NULL)) } },
                    colors = goldOutline,
                ) { Text("Sin fecha") }
            }
        }

        Section("Nuestros recuerdos") {
            Text("Los ven las dos: cada día el widget muestra uno.", color = Soft, fontSize = 14.sp)
            OutlinedTextField(
                value = recuerdo,
                onValueChange = { recuerdo = it.take(80) },
                placeholder = { Text("Primer café juntas en Friedrichshain", color = Soft) },
                modifier = Modifier.fillMaxWidth(),
                colors = fieldColors,
                singleLine = true,
            )
            Button(
                onClick = {
                    val t = recuerdo.trim()
                    if (t.isEmpty()) msg = "Escribí el recuerdo primero." else act("Recuerdo guardado", onOk = { recuerdo = "" }) {
                        Api.post(JSONObject().put("tipo", "recuerdo").put("texto", t))
                    }
                },
                colors = pinkButton,
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Guardar recuerdo", fontWeight = FontWeight.Bold) }
            snap?.recuerdos?.forEach { r ->
                Row {
                    Spacer(Modifier.width(3.dp).heightIn(min = 22.dp).background(Pink))
                    Spacer(Modifier.width(10.dp))
                    Text(r, color = Ink, fontSize = 15.sp)
                }
            }
        }

        Section("Nuestras notitas") {
            Text("Todo lo que se mandaron, de la más nueva a la más vieja.", color = Soft, fontSize = 14.sp)
            val a = album
            if (a == null) {
                OutlinedButton(onClick = { cargarAlbum(false) }, colors = goldOutline, modifier = Modifier.fillMaxWidth()) { Text("Ver el álbum") }
            } else {
                if (a.isEmpty()) Text("Todavía no hay notitas.", color = Soft)
                a.forEach { n -> AlbumItem(n) }
                if (albumMas) OutlinedButton(onClick = { cargarAlbum(true) }, colors = goldOutline, modifier = Modifier.fillMaxWidth()) { Text("Ver más") }
            }
        }
    }
}

@Composable
private fun AlbumItem(n: NotaAlbum) {
    var img by remember(n.creada) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(n.foto) { n.foto?.let { url -> img = withContext(Dispatchers.IO) { Api.bitmap(url, 720) } } }
    val cuando = runCatching {
        java.time.OffsetDateTime.parse(n.creada).atZoneSameInstant(java.time.ZoneId.systemDefault())
            .format(java.time.format.DateTimeFormatter.ofPattern("d MMM, HH:mm", java.util.Locale.forLanguageTag("es-AR")))
    }.getOrDefault("")
    Column(
        Modifier.fillMaxWidth().background(Night).border(2.dp, Color(0x33F4F1FF)).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row {
            Text(if (n.autora == ME) "Vos" else OTHER, color = if (n.autora == ME) Gold else Pink, fontSize = 13.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
            Spacer(Modifier.width(8.dp))
            Text(cuando, color = Soft, fontSize = 13.sp, fontFamily = FontFamily.Monospace)
        }
        n.texto?.let { Text(it, color = Ink, fontSize = 15.sp) }
        img?.let { Image(it.asImageBitmap(), "Foto", Modifier.fillMaxWidth().heightIn(max = 300.dp), contentScale = ContentScale.Fit) }
    }
}
