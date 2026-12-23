package com.luli.p1p2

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

    LaunchedEffect(Unit) { act("") {} }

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

        Section("Guardar un recuerdo") {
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
        }
    }
}
