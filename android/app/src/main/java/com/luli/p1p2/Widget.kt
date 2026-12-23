package com.luli.p1p2

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.compose.runtime.remember
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontFamily
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.concurrent.TimeUnit

private val NIGHT = Color(0xFF1B1840)
private val FACE = Color(0xFF2A2563)
private val INK = Color(0xFFF4F1FF)
private val SOFT = Color(0xB3F4F1FF)
private val PINK = Color(0xFFFF7AB0)
private val GOLD = Color(0xFFFFD166)
private val FADED = Color(0x59FF7AB0)

// El \uFE0E pide el corazón como texto, así sale rosa y no como emoji rojo
private const val HEART_FULL = "\u2665\uFE0E"
private const val HEART_EMPTY = "\u2661\uFE0E"

private fun txt(color: Color, size: Int, bold: Boolean = false, mono: Boolean = false) = TextStyle(
    color = ColorProvider(color),
    fontSize = size.sp,
    fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
    fontFamily = if (mono) FontFamily.Monospace else null,
)

private class Art(val digits: Bitmap, val luli: Bitmap, val ben: Bitmap, val perra: Bitmap, val hug: Bitmap?)

class P1P2Widget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            // Cada vez que cambia VER se vuelve a leer todo: la notita nueva, la página, el corazón
            val ver = currentState(VER) ?: 0L
            val v = remember(ver) { build(context) }
            Content(v.snap, v.foto, v.cd, v.art, v.page)
        }
    }

    private class View(val snap: Snapshot?, val foto: Bitmap?, val cd: Countdown, val art: Art, val page: Int)

    private fun build(context: Context): View {
        val snap = Store.load(context)
        val foto = Store.photo(context)
        val cd = countdown(snap)
        // Los muñequitos reaccionan: abrazadas el día del encuentro, Luli caminando a menos de una semana
        val art = Art(
            Pixel.digits(cd.days.toString(), 10),
            Pixel.sprite(context, if (cd.days <= 7) R.drawable.luli_walk else R.drawable.luli, 4),
            Pixel.sprite(context, R.drawable.ben, 4),
            Pixel.sprite(context, R.drawable.perra, 4),
            if (cd.days == 0L) Pixel.sprite(context, R.drawable.hug, 2) else null,
        )
        return View(snap, foto, cd, art, Store.page(context))
    }
}

private val VER = longPreferencesKey("ver")

// Redibuja todos los widgets con lo último guardado
object Ui {
    suspend fun refresh(ctx: Context) {
        val ids = GlanceAppWidgetManager(ctx).getGlanceIds(P1P2Widget::class.java)
        for (id in ids) {
            updateAppWidgetState(ctx, id) { it[VER] = System.nanoTime() }
            P1P2Widget().update(ctx, id)
        }
    }
}

// Alto en dp manteniendo la proporción del bitmap
private fun GlanceModifier.fitHeight(b: Bitmap, h: Int) = this.size((h * b.width / b.height).dp, h.dp)

@Composable
private fun Content(snap: Snapshot?, foto: Bitmap?, cd: Countdown, art: Art, page: Int) {
    val size = LocalSize.current
    val today = LocalDate.now()
    val sent = snap?.mine(today) == true
    val nota = when {
        snap == null -> "Cargando…"
        !snap.hayNota -> "Todavía no te escribió"
        else -> snap.texto ?: "Te mandó una foto"
    }
    val open = actionStartActivity<MainActivity>()
    val heart = actionRunCallback<HeartAction>()

    Column(GlanceModifier.fillMaxSize().background(NIGHT).padding(14.dp)) {
        if (size.height < 200.dp) {
            // Tamaño chico: contador, nota y botón
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(OTHER, style = txt(PINK, 14, bold = true, mono = true))
                Spacer(GlanceModifier.defaultWeight())
                if ((snap?.racha ?: 0) > 0) Text("🔥${snap?.racha}  ", style = txt(GOLD, 13, bold = true))
                Text(if (cd.days == 0L) "${cd.emoji} ¡hoy!" else "${cd.emoji} ${cd.days} ${cd.palabra}", style = txt(GOLD, 14, bold = true))
            }
            Spacer(GlanceModifier.height(6.dp))
            Text("$nota  ✎", modifier = GlanceModifier.fillMaxWidth().clickable(open), style = txt(INK, 14), maxLines = 3)
            Spacer(GlanceModifier.defaultWeight())
            Pill(sent, heart)
        } else {
            // Tamaño grande: contador, muñequitos, nota con foto, semana y botón
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                Column(GlanceModifier.defaultWeight()) {
                    if (cd.days == 0L) {
                        Text(cd.emoji, style = txt(GOLD, 16))
                        Text("¡Hoy!", style = txt(GOLD, 28, bold = true))
                        Text(if (cd.viaje) "nos vemos" else "aniversario", style = txt(GOLD, 15, bold = true))
                    } else {
                        Text("${cd.emoji} faltan", style = txt(SOFT, 13))
                        Spacer(GlanceModifier.height(4.dp))
                        Image(ImageProvider(art.digits), "${cd.days} ${cd.palabra}", GlanceModifier.fitHeight(art.digits, 44), contentScale = ContentScale.Fit)
                        Spacer(GlanceModifier.height(4.dp))
                        Text("${cd.palabra} ${cd.para}", style = txt(INK, 14, bold = true), maxLines = 2)
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Image(ImageProvider(art.ben), "Ben", GlanceModifier.fitHeight(art.ben, 34), contentScale = ContentScale.Fit)
                        Spacer(GlanceModifier.width(4.dp))
                        val hug = art.hug
                        if (hug != null) {
                            Image(ImageProvider(hug), "Abrazadas", GlanceModifier.fitHeight(hug, 64), contentScale = ContentScale.Fit)
                        } else {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                // Si hoy escribieron las dos, un corazoncito arriba de Luli
                                if (snap?.both(today) == true) Text(HEART_FULL, style = txt(PINK, 13, bold = true))
                                Image(ImageProvider(art.luli), OTHER, GlanceModifier.fitHeight(art.luli, if (snap?.both(today) == true) 50 else 64), contentScale = ContentScale.Fit)
                            }
                        }
                        Spacer(GlanceModifier.width(4.dp))
                        Image(ImageProvider(art.perra), "La perrita", GlanceModifier.fitHeight(art.perra, 34), contentScale = ContentScale.Fit)
                    }
                    Spacer(GlanceModifier.height(4.dp))
                    // La hora de Luli y su estado, en un solo renglón
                    val sobre = listOfNotNull(snap?.hora()?.let { "$it allá" }, snap?.estadoTxt()).joinToString(" · ")
                    if (sobre.isNotEmpty()) Text(sobre, style = txt(SOFT, 12), maxLines = 1)
                }
            }
            Spacer(GlanceModifier.height(10.dp))
            // La caja de diálogo con 3 páginas: notita, pregunta del día y recuerdo del día. La flechita pasa de una a otra
            val next = actionRunCallback<NextAction>()
            Box(GlanceModifier.fillMaxWidth().defaultWeight().background(INK).padding(3.dp)) {
                Row(GlanceModifier.fillMaxSize().background(FACE).padding(10.dp)) {
                    Column(GlanceModifier.defaultWeight()) {
                        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            when (page) {
                                0 -> {
                                    Text(OTHER, style = txt(PINK, 13, bold = true, mono = true))
                                    Text("  " + (snap?.cuando() ?: ""), style = txt(SOFT, 12, mono = true))
                                }
                                1 -> Text("Pregunta del día", style = txt(GOLD, 13, bold = true, mono = true))
                                else -> Text("Un recuerdo", style = txt(GOLD, 13, bold = true, mono = true))
                            }
                            Spacer(GlanceModifier.defaultWeight())
                            Text(listOf(0, 1, 2).joinToString("") { if (it == page) "●" else "○" }, style = txt(GOLD, 9))
                            Box(GlanceModifier.size(36.dp).clickable(next), contentAlignment = Alignment.Center) {
                                Text("▶", style = txt(GOLD, 16, bold = true))
                            }
                            if (page == 0) Box(GlanceModifier.size(32.dp).clickable(open), contentAlignment = Alignment.Center) {
                                Text("✎", style = txt(GOLD, 16, bold = true))
                            }
                        }
                        Spacer(GlanceModifier.height(4.dp))
                        Column(GlanceModifier.fillMaxWidth().defaultWeight().clickable(open)) {
                            when (page) {
                                0 -> Text(nota, style = txt(if (snap?.hayNota == true) INK else SOFT, 14), maxLines = 4)
                                1 -> {
                                    val p = snap?.pregunta
                                    if (p == null) Text("Todavía no llegó", style = txt(SOFT, 14))
                                    else if (p.mia != null && p.suya != null) {
                                        Text(p.texto, style = txt(SOFT, 12), maxLines = 2)
                                        Text("$OTHER: ${p.suya}", style = txt(INK, 14), maxLines = 2)
                                    } else {
                                        Text(p.texto, style = txt(INK, 14), maxLines = 2)
                                        Text(
                                            when { p.contesto -> "$OTHER contestó · respondé para verla"; p.mia != null -> "Falta que conteste $OTHER"; else -> "Tocá para responder" },
                                            style = txt(SOFT, 12), maxLines = 1,
                                        )
                                    }
                                }
                                else -> Text(snap?.recuerdoDelDia() ?: "Todavía no hay recuerdos. Guardá uno en la app.", style = txt(if (snap?.recuerdos.isNullOrEmpty()) SOFT else INK, 14), maxLines = 4)
                            }
                        }
                    }
                    if (page == 0 && foto != null) {
                        Spacer(GlanceModifier.width(8.dp))
                        Image(ImageProvider(foto), "Foto de $OTHER", GlanceModifier.size(84.dp).clickable(open), contentScale = ContentScale.Fit)
                    }
                }
            }
            Spacer(GlanceModifier.height(10.dp))
            Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                // La semana va de lunes a domingo; los días que todavía no llegaron van más tenues
                val monday = today.with(DayOfWeek.MONDAY)
                listOf("L", "M", "M", "J", "V", "S", "D").forEachIndexed { k, letra ->
                    val day = monday.plusDays(k.toLong())
                    val both = !day.isAfter(today) && snap?.both(day) == true
                    Column(GlanceModifier.width(20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (both) HEART_FULL else HEART_EMPTY, style = txt(if (day.isAfter(today)) FADED else PINK, 15))
                        Text(letra, style = txt(SOFT, 11))
                    }
                }
                // La racha va con los corazones, que es de donde sale
                Column(GlanceModifier.width(28.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🔥", style = txt(GOLD, 13))
                    Text("${snap?.racha ?: 0}", style = txt(GOLD, 11, bold = true))
                }
                Spacer(GlanceModifier.defaultWeight())
                Pill(sent, heart)
            }
        }
    }
}

@Composable
private fun Pill(sent: Boolean, action: Action) {
    Box(
        GlanceModifier.background(PINK).cornerRadius(20.dp).padding(horizontal = 16.dp, vertical = 8.dp).clickable(action),
        contentAlignment = Alignment.Center,
    ) {
        Text(if (sent) "$HEART_FULL Te pensé" else "$HEART_EMPTY Te pienso", style = txt(NIGHT, 14, bold = true))
    }
}

// "Te pienso" desde el widget: un toque lo manda, otro lo saca
class HeartAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        withContext(Dispatchers.IO) {
            val today = LocalDate.now()
            val on = Store.load(context)?.mine(today) == true
            runCatching {
                Api.post(JSONObject().put("tipo", "corazon").put("autora", ME).put("dia", today.toString()).put("quitar", on), withKey = false)
                Store.refresh(context)
            }
        }
        Ui.refresh(context)
    }
}

// La flechita de la caja: pasa a la página siguiente
class NextAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        withContext(Dispatchers.IO) { Store.nextPage(context) }
        Ui.refresh(context)
    }
}

class P1P2Receiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = P1P2Widget()

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        Sync.schedule(context)
        Sync.now(context)
    }
}

// Cada 15 minutos (lo mínimo que permite Android) trae lo nuevo de Supabase
class SyncWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result = try {
        withContext(Dispatchers.IO) { Store.refresh(applicationContext) }
        Ui.refresh(applicationContext)
        Result.success()
    } catch (e: Exception) {
        Result.retry()
    }
}

object Sync {
    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    fun schedule(ctx: Context) {
        val req = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).setConstraints(online).build()
        WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("p1p2-sync", ExistingPeriodicWorkPolicy.KEEP, req)
    }

    fun now(ctx: Context) {
        WorkManager.getInstance(ctx).enqueue(OneTimeWorkRequestBuilder<SyncWorker>().setConstraints(online).build())
    }
}
