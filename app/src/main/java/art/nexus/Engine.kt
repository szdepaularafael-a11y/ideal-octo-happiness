package art.nexus
import kotlin.math.*

const val N = 48
const val TOTAL = 2520 // 3 modos x 5 formas x 24 direções x 7 alturas
val FORMS = listOf("Esfera", "Ovo", "Cilindro", "Cone", "Rosca")
val MODES = listOf("Ver", "Lembrar", "Criar")

data class Lesson(val id: Int) {
    val mode = id % 3
    private val base = (id / 3) % 5
    val form = if (mode == 2) (base + 1) % 5 else base
    val azimuth = ((id / 15) % 24 * 15 + 225) % 360
    val height = 15 + (id / 360) * 10
}

/** Brilho 0..1 de cada célula; null = fora da forma. Luz difusa (Lambert), sem sombra projetada. */
fun render(form: Int, azimuth: Int, height: Int): Array<Float?> = Array(N * N) { i ->
    val x = (i % N + .5f) / N * 2 - 1
    val y = (i / N + .5f) / N * 2 - 1
    normal(form, x, y)?.let { (nx, ny, nz) ->
        val a = azimuth * PI.toFloat() / 180
        val h = height * PI.toFloat() / 180
        val dot = nx * cos(a) * cos(h) + ny * sin(a) * cos(h) + nz * sin(h)
        .15f + .85f * max(0f, dot)
    }
}

private fun normal(form: Int, x: Float, y: Float): Triple<Float, Float, Float>? {
    fun z(v: Float) = sqrt(max(0f, 1 - v))
    return when (form) {
        0, 1 -> {
            val u = x / if (form == 0) .85f else .65f
            val v = y / .85f
            val d = u * u + v * v
            if (d > 1) null else Triple(u, v, z(d))
        }
        2 -> if (abs(x) > .55f || abs(y) > .8f) null else (x / .55f).let { Triple(it, 0f, z(it * it)) }
        3 -> {
            val w = (y + .85f) / 1.7f * .75f
            if (abs(y) > .85f || abs(x) > w) null else (x / w).let { Triple(it * .91f, -.4f, z(it * it) * .91f) }
        }
        else -> {
            val r = hypot(x, y)
            val d = (r - .6f) / .28f
            if (abs(d) > 1) null else Triple(d * x / r, d * y / r, z(d * d))
        }
    }
}

fun score(target: Array<Float?>, paint: FloatArray): Int {
    val errors = target.indices.mapNotNull { i -> target[i]?.let { abs(it - paint[i]) } }
    return (100 * (1 - 2 * errors.average())).toInt().coerceIn(0, 100)
}
