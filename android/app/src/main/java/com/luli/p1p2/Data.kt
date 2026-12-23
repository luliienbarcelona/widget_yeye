package com.luli.p1p2

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

const val API = "https://yodvzsmgfiihtrjduuiz.supabase.co/functions/v1/p1p2"
const val ME = "yeye"        // quién usa esta app
const val OTHER = "Luli"     // de quién son las notas que ve

private val ES = Locale.forLanguageTag("es-AR")

// Los estados rápidos: código, cómo lo ve quien lo pone, cómo lo ve la otra
val ESTADOS = listOf(
    Triple("trabajando", "💼 Trabajando", "💼 trabajando"),
    Triple("durmiendo", "😴 Durmiendo", "😴 durmiendo"),
    Triple("extrano", "🥺 Te extraño", "🥺 te extraña"),
    Triple("comiendo", "🍝 Comiendo", "🍝 comiendo"),
    Triple("calle", "🚶 En la calle", "🚶 en la calle"),
    Triple("tranqui", "🛋️ Tranqui", "🛋️ tranqui"),
)

data class Pregunta(val texto: String, val mia: String?, val suya: String?, val contesto: Boolean)
data class NotaAlbum(val autora: String, val texto: String?, val foto: String?, val creada: String)

// Lo que devuelve la función de Supabase
data class Snapshot(
    val texto: String?,
    val foto: String?,
    val creada: String?,
    val encuentro: String?,
    val aniversario: String,
    val dias: Map<String, List<String>>,
    val recuerdos: List<String>,
    val zona: String?,
    val estado: String?,
    val estadoCambiado: String?,
    val pregunta: Pregunta?,
    val racha: Int,
) {
    // La hora donde está Luli (si está en otra zona)
    fun hora(): String? {
        val z = zona?.let { runCatching { ZoneId.of(it) }.getOrNull() } ?: return null
        if (z.rules == ZoneId.systemDefault().rules) return null
        return java.time.ZonedDateTime.now(z).hour.toString() + " h"
    }

    // Su estado, si lo puso en las últimas 12 horas
    fun estadoTxt(): String? {
        val e = ESTADOS.find { it.first == estado } ?: return null
        val t = estadoCambiado?.let { runCatching { OffsetDateTime.parse(it) }.getOrNull() } ?: return null
        return if (ChronoUnit.HOURS.between(t, OffsetDateTime.now()) < 12) e.third else null
    }

    // Un recuerdo por día, el mismo todo el día
    fun recuerdoDelDia(): String? = if (recuerdos.isEmpty()) null else recuerdos[(LocalDate.now().toEpochDay() % recuerdos.size).toInt()]

    val hayNota get() = texto != null || foto != null
    fun both(day: LocalDate) = dias[day.toString()].orEmpty().let { "luli" in it && "yeye" in it }
    fun mine(day: LocalDate) = ME in dias[day.toString()].orEmpty()

    fun cuando(): String {
        val c = creada ?: return ""
        return try {
            val t = OffsetDateTime.parse(c).atZoneSameInstant(ZoneId.systemDefault())
            val d = t.toLocalDate()
            val hora = t.format(DateTimeFormatter.ofPattern("HH:mm"))
            val hoy = LocalDate.now()
            when (d) {
                hoy -> "hoy $hora"
                hoy.minusDays(1) -> "ayer $hora"
                else -> d.format(DateTimeFormatter.ofPattern("d MMM", ES))
            }
        } catch (e: Exception) { "" }
    }
}

// El contador: al viaje si hay fecha, si no al aniversario
data class Countdown(val days: Long, val viaje: Boolean, val date: LocalDate) {
    val emoji get() = if (viaje) "✈️" else "🥂"
    val palabra get() = if (days == 1L) "día" else "días"
    val para get() = if (viaje) "para vernos" else "para nuestro aniversario"
    val corto get() = if (viaje) "para vernos" else "al aniversario"
    val fecha: String get() = date.format(DateTimeFormatter.ofPattern("EEE d MMM", ES))
}

fun countdown(s: Snapshot?, today: LocalDate = LocalDate.now()): Countdown {
    val meet = s?.encuentro?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
    if (meet != null && !meet.isBefore(today)) return Countdown(ChronoUnit.DAYS.between(today, meet), true, meet)
    val parts = (s?.aniversario ?: "01-29").split("-")
    val m = parts.getOrNull(0)?.toIntOrNull() ?: 1
    val d = parts.getOrNull(1)?.toIntOrNull() ?: 29
    var next = LocalDate.of(today.year, m, d)
    if (next.isBefore(today)) next = next.plusYears(1)
    return Countdown(ChronoUnit.DAYS.between(today, next), false, next)
}

private fun JSONObject.str(k: String): String? = if (!has(k) || isNull(k)) null else optString(k)

object Store {
    private fun prefs(ctx: Context) = ctx.getSharedPreferences("p1p2", Context.MODE_PRIVATE)
    private fun photoFile(ctx: Context) = File(ctx.filesDir, "foto.jpg")

    fun load(ctx: Context): Snapshot? = prefs(ctx).getString("data", null)?.let { runCatching { parse(it) }.getOrNull() }

    // La página de la caja del widget: 0 notita, 1 pregunta, 2 recuerdo
    fun page(ctx: Context) = prefs(ctx).getInt("page", 0)
    fun nextPage(ctx: Context) { prefs(ctx).edit().putInt("page", (page(ctx) + 1) % 3).commit() }

    fun photo(ctx: Context): Bitmap? = photoFile(ctx).takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.path) }

    fun parse(s: String): Snapshot {
        val j = JSONObject(s)
        val n = j.optJSONObject("nota")
        val dias = mutableMapOf<String, List<String>>()
        j.optJSONObject("dias")?.let { o ->
            o.keys().forEach { k -> val a = o.getJSONArray(k); dias[k] = List(a.length()) { a.getString(it) } }
        }
        val rec = j.optJSONArray("recuerdos")
        return Snapshot(
            texto = n?.str("texto")?.takeIf { it.isNotBlank() },
            foto = n?.str("foto"),
            creada = n?.str("creada"),
            encuentro = j.str("encuentro"),
            aniversario = j.str("aniversario") ?: "01-29",
            dias = dias,
            recuerdos = if (rec == null) emptyList() else List(rec.length()) { rec.getString(it) },
            zona = j.str("zona"),
            estado = j.optJSONObject("estado")?.str("estado"),
            estadoCambiado = j.optJSONObject("estado")?.str("cambiado"),
            pregunta = j.optJSONObject("pregunta")?.let { p ->
                Pregunta(p.optString("texto"), p.str("mia"), p.str("suya"), p.optBoolean("contesto"))
            },
            racha = j.optInt("racha", 0),
        )
    }

    // Trae todo de Supabase y lo guarda para el widget. Se llama fuera del hilo principal.
    fun refresh(ctx: Context) {
        val body = Api.get()
        val snap = parse(body)
        val p = prefs(ctx)
        // Aviso cuando Luli escribe algo nuevo (la primera vez solo se anota, sin avisar)
        val visto = p.getString("visto", null)
        if (snap.creada != null && snap.creada != visto) {
            if (visto != null || p.getBoolean("iniciado", false)) Aviso.nota(ctx, snap)
            p.edit().putString("visto", snap.creada).putInt("page", 0).apply()   // notita nueva: se ve primero
        }
        p.edit().putString("data", body).putBoolean("iniciado", true).commit()
        val f = photoFile(ctx)
        if (snap.foto != null) {
            Api.bitmap(snap.foto, 360)?.let { b -> f.outputStream().use { b.compress(Bitmap.CompressFormat.JPEG, 88, it) } }
        } else if (f.exists()) f.delete()
    }
}

object Api {
    private fun open(url: String, method: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        requestMethod = method
        connectTimeout = 15000
        readTimeout = 25000
    }

    private fun errorOf(body: String) = try { JSONObject(body).optString("error", "Algo falló") } catch (e: Exception) { "Algo falló" }

    fun get(): String {
        val c = open("$API?para=$ME", "GET")
        try {
            val ok = c.responseCode in 200..299
            val body = (if (ok) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: ""
            if (!ok) throw Exception(errorOf(body))
            return body
        } finally { c.disconnect() }
    }

    // El álbum de notitas de las dos, de a 30, de la más nueva a la más vieja
    fun album(antes: String?): List<NotaAlbum> {
        val q = if (antes == null) "" else "&antes=" + java.net.URLEncoder.encode(antes, "UTF-8")
        val c = open("$API?album=1$q", "GET")
        c.setRequestProperty("x-clave", BuildConfig.CLAVE)
        try {
            val ok = c.responseCode in 200..299
            val body = (if (ok) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: ""
            if (!ok) throw Exception(if (c.responseCode == 401) "La clave no coincide" else errorOf(body))
            val a = JSONObject(body).getJSONArray("items")
            return List(a.length()) { i ->
                val o = a.getJSONObject(i)
                NotaAlbum(o.optString("autora"), o.str("texto")?.takeIf { it.isNotBlank() }, o.str("foto"), o.optString("creada"))
            }
        } finally { c.disconnect() }
    }

    fun post(json: JSONObject, withKey: Boolean = true) {
        val c = open(API, "POST")
        try {
            c.doOutput = true
            c.setRequestProperty("content-type", "application/json")
            if (withKey) c.setRequestProperty("x-clave", BuildConfig.CLAVE)
            c.outputStream.use { it.write(json.toString().toByteArray()) }
            val code = c.responseCode
            if (code !in 200..299) {
                val body = c.errorStream?.bufferedReader()?.readText() ?: ""
                throw Exception(if (code == 401) "La clave no coincide" else errorOf(body))
            }
        } finally { c.disconnect() }
    }

    fun bitmap(url: String, max: Int): Bitmap? = try {
        val c = open(url, "GET")
        try { c.inputStream.use { BitmapFactory.decodeStream(it) }?.let { scale(it, max) } } finally { c.disconnect() }
    } catch (e: Exception) { null }

    // Achica sin recortar ni estirar: mantiene la proporción
    fun scale(b: Bitmap, max: Int): Bitmap {
        val s = minOf(1f, max.toFloat() / maxOf(b.width, b.height))
        return if (s >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * s).toInt().coerceAtLeast(1), (b.height * s).toInt().coerceAtLeast(1), true)
    }

    fun jpegBase64(b: Bitmap): String {
        val small = scale(b, 1080)
        var q = 85
        var bytes: ByteArray
        do {
            val out = ByteArrayOutputStream()
            small.compress(Bitmap.CompressFormat.JPEG, q, out)
            bytes = out.toByteArray()
            q -= 10
        } while (bytes.size > 1_000_000 && q > 40)
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }
}
