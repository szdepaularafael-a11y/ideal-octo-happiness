package art.nexus
import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import java.util.Locale
import kotlinx.coroutines.delay
import kotlin.math.*

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    private var ready = false
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) { tts?.language = Locale("pt", "BR"); ready = true } }
        val store = getSharedPreferences("progresso", Context.MODE_PRIVATE)
        setContent { MaterialTheme(darkColorScheme()) { Surface(Modifier.fillMaxSize()) {
            Root(store) { if (ready) tts?.speak(it, TextToSpeech.QUEUE_FLUSH, null, "aula") }
        } } }
    }
    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}

@Composable
fun App(store: android.content.SharedPreferences, say: (String) -> Unit) {
    var id by remember { mutableIntStateOf(store.getInt("aula", 0)) }
    val lesson = Lesson(id)
    val target = remember(id) { render(lesson.form, lesson.azimuth, lesson.height) }
    val paint = remember(id) { FloatArray(N * N) { 1f } }
    var version by remember(id) { mutableIntStateOf(0) }
    var result by remember(id) { mutableStateOf<Int?>(null) }
    var tone by remember { mutableFloatStateOf(.5f) }
    var turn by remember(id) { mutableFloatStateOf(lesson.azimuth.toFloat()) }
    var playing by remember(id) { mutableStateOf(false) }
    LaunchedEffect(playing, id) { while (playing) { delay(60); turn = (turn + 3f) % 360f } }
    fun open(next: Int) { id = Math.floorMod(next, TOTAL); store.edit().putInt("aula", id).apply() }
    // Revisão vencida tem prioridade
    fun due(): Int? = store.all.entries.firstOrNull {
        it.key.startsWith("rev") && (it.value as Long) <= System.currentTimeMillis()
    }?.key?.removePrefix("rev")?.toInt()
    fun check() {
        val s = score(target, paint)
        result = s
        master(store, "luz", s)
        val days = if (s >= 70) max(1, store.getInt("dias$id", 0) * 2) else 1
        store.edit().putInt("dias$id", days).putLong("rev$id", System.currentTimeMillis() + days * 86400000L).apply()
        say(if (s >= 70) "Muito bem. Os tons seguem a luz." else "Veja o mapa. Laranja precisa escurecer. Azul precisa clarear.")
    }
    Column(Modifier.safeDrawingPadding().verticalScroll(rememberScrollState(), enabled = lesson.mode == 0).padding(12.dp)) {
        Text("${id + 1}/$TOTAL  ${MODES[lesson.mode]}: ${FORMS[lesson.form]}")
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(id) {
            fun brush(p: Offset) {
                if (Lesson(id).mode == 0) return
                val cx = p.x / size.width * N
                val cy = p.y / size.height * N
                for (i in paint.indices) if (hypot(i % N + .5f - cx, i / N + .5f - cy) < 2.5f) paint[i] = tone
                result = null
                version++
            }
            awaitEachGesture {
                val down = awaitFirstDown()
                brush(down.position)
                drag(down.id) { brush(it.position); it.consume() }
            }
        }) {
            version // redesenha a cada pincelada
            drawRect(Color.White)
            val cell = size.width / N
            val view = if (lesson.mode == 0) render(lesson.form, turn.toInt(), lesson.height) else target
            for (i in 0 until N * N) {
                val at = Offset((i % N) * cell, (i / N) * cell)
                val box = Size(cell + 1, cell + 1)
                val t = view[i]
                val v = if (lesson.mode == 0) t ?: 1f else paint[i]
                drawRect(Color(v, v, v), at, box)
                if (lesson.mode != 0 && t != null) {
                    if (result != null && abs(paint[i] - t) > .2f)
                        drawRect(if (paint[i] > t) Color(0xAAFF8800) else Color(0xAA2277FF), at, box)
                    else if (paint[i] == 1f) drawRect(Color(0x18000000), at, box) // silhueta guia
                }
            }
            val a = (if (lesson.mode == 0) turn else lesson.azimuth.toFloat()) * PI.toFloat() / 180
            drawCircle(Color(0xFFFFC53D), cell * 1.8f, center + Offset(cos(a), sin(a)) * (size.width * .45f))
        }
        Text("Altura da luz: ${lesson.height}°" + (result?.let { "   Acerto de tons: $it%" } ?: ""))
        if (lesson.mode == 0) {
            Slider(turn, { turn = it }, valueRange = 0f..360f)
            Button({ say("Gire a luz. As áreas viradas para ela clareiam. Depois toque em continuar."); }) { Text("🔊 Ouvir") }
            Button({ playing = !playing }) { Text(if (playing) "⏸ Pausar" else "▶ Animar a luz") }
            Button({ open(id + 1) }) { Text("Continuar ▶") }
        } else {
            Row { listOf(.15f, .35f, .55f, .75f, 1f).forEach { v ->
                TextButton({ tone = v }) { Text((if (tone == v) "●" else "") + if (v == 1f) "⌫" else "${((1 - v) * 100).toInt()}") }
            } }
            Row {
                Button(::check) { Text("👁 Comparar") }
                Spacer(Modifier.width(8.dp))
                // Acertou: avança. Errou: volta à demonstração.
                Button({ open(if ((result ?: 0) >= 70) id + 1 else id - lesson.mode) }, enabled = result != null) { Text("Seguir ▶") }
            }
        }
        Row {
            TextButton({ open(id - 3) }) { Text("⏮") }
            TextButton({ open(id + 3) }) { Text("⏭") }
            TextButton({ open(id + 360) }) { Text("Luz +alta") }
            TextButton({ due()?.let { if (it == id) { result = null; paint.fill(1f); version++ } else open(it) } }) { Text("↻ Revisar") }
        }
    }
}
