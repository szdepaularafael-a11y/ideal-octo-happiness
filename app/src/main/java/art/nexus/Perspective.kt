package art.nexus
import android.content.SharedPreferences
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/** Média móvel do desempenho em cada competência (0..100). */
fun master(store: SharedPreferences, key: String, score: Int) =
    store.edit().putInt(key, (store.getInt(key, 0) * 2 + score) / 3).apply()

@Composable
fun Root(store: SharedPreferences, say: (String) -> Unit) {
    var screen by remember { mutableIntStateOf(0) }
    BackHandler(screen != 0) { screen = 0 }
    when (screen) {
        1 -> App(store, say)
        2 -> PerspectiveLab(store, say)
        else -> Column(Modifier.safeDrawingPadding().padding(20.dp), Arrangement.spacedBy(16.dp)) {
            Text("NEXUS ART MIND ∞", style = MaterialTheme.typography.headlineMedium)
            listOf("luz" to "◐ Luz e volume", "persp" to "⬚ Perspectiva").forEachIndexed { i, (key, name) ->
                val m = store.getInt(key, 0)
                Button({ screen = i + 1 }, Modifier.fillMaxWidth().height(96.dp)) { Text("$name   $m%") }
                LinearProgressIndicator(progress = { m / 100f }, modifier = Modifier.fillMaxWidth())
            }
            // Diretor adaptativo: abre a competência mais fraca
            OutlinedButton({ screen = if (store.getInt("luz", 0) <= store.getInt("persp", 0)) 1 else 2 }, Modifier.fillMaxWidth()) {
                Text("✦ Treino inteligente")
            }
        }
    }
}

/** Caixa em um ponto de fuga. Nível 0: guias. 1: só o ponto. 2: só o horizonte. */
@Composable
fun PerspectiveLab(store: SharedPreferences, say: (String) -> Unit) {
    var round by remember { mutableIntStateOf(store.getInt("rodada", 0)) }
    var level by remember { mutableIntStateOf(store.getInt("nivel", 0)) }
    val shownLevel = remember(round) { level }
    val r = remember(round) { Random(round) }
    val scene = remember(round) {
        val v = Offset(.2f + r.nextFloat() * .6f, .12f + r.nextFloat() * .15f)
        val x = .08f + r.nextFloat() * .5f
        val y = .55f + r.nextFloat() * .1f
        val front = listOf(Offset(x, y), Offset(x + .3f, y), Offset(x + .3f, y + .25f), Offset(x, y + .25f))
        val depth = .25f + r.nextFloat() * .3f
        Triple(v, front, front.map { it + (v - it) * depth })
    }
    val (v, front, back) = scene
    var taps by remember(round) { mutableStateOf(listOf<Offset>()) }
    var result by remember(round) { mutableStateOf<Int?>(null) }
    Column(Modifier.safeDrawingPadding().padding(12.dp)) {
        Text("Nível ${shownLevel + 1}: toque os cantos de trás 2, 3 e 4")
        Canvas(Modifier.fillMaxWidth().aspectRatio(1f).pointerInput(round) {
            detectTapGestures { p -> if (result == null && taps.size < 3) taps = taps + Offset(p.x / size.width, p.y / size.height) }
        }) {
            fun px(o: Offset) = Offset(o.x * size.width, o.y * size.height)
            fun line(a: Offset, b: Offset, c: Color) = drawLine(c, px(a), px(b), 4f)
            drawRect(Color.White)
            line(Offset(0f, v.y), Offset(1f, v.y), Color.LightGray)
            if (shownLevel < 2 || result != null) drawCircle(Color(0xFFE0A000), 12f, px(v))
            if (shownLevel == 0 || result != null) front.forEach { line(it, v, Color(0x44000000)) }
            for (i in 0..3) line(front[i], front[(i + 1) % 4], Color.Black)
            // canto 1 é dado: define a profundidade
            val mine = listOf(back[0]) + taps
            line(front[0], mine[0], Color.Black)
            mine.forEachIndexed { i, p ->
                drawCircle(Color(0xFFFF7700), 10f, px(p))
                if (i > 0) { line(mine[i - 1], p, Color(0xFFFF7700)); line(front[i], p, Color(0xFFFF7700)) }
            }
            if (result != null) for (i in 0..3) {
                line(back[i], back[(i + 1) % 4], Color(0xFF008844))
                line(front[i], back[i], Color(0xFF008844))
            }
        }
        Text(result?.let { "Acerto: $it%. Verde é a construção correta." } ?: "Cantos marcados: ${taps.size}/3, em sentido horário")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ taps = taps.dropLast(1) }, enabled = result == null) { Text("↶") }
            Button({
                val error = taps.indices.map { (taps[it] - back[it + 1]).getDistance() }.average()
                val s = (100 - error * 600).toInt().coerceIn(0, 100)
                result = s
                master(store, "persp", s)
                level = if (s >= 80) minOf(2, shownLevel + 1) else maxOf(0, shownLevel - 1)
                store.edit().putInt("nivel", level).putInt("rodada", round + 1).apply()
                say(if (s >= 80) "Ótimo. A profundidade segue o ponto de fuga." else "Observe: cada aresta de profundidade aponta para o ponto de fuga.")
            }, enabled = taps.size == 3 && result == null) { Text("👁 Comparar") }
            Button({ round++ }, enabled = result != null) { Text("Seguir ▶") }
        }
    }
}
