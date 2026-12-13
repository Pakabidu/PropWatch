package uk.dx.propwatch

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Christmas on the set (see [Season.christmas]): an old string of painted C7 bulbs wound
 * round the leather handle and laid along the top of the case, a sprig of holly at each
 * handle mount and a faded glass bauble hanging from the middle of the handle. The bulbs
 * have seen many Christmases: paint rubbed thin at the tips, one bulb dead, one an
 * old-fashioned flasher, and the rest glowing a little unevenly.
 *
 * [HandleView] owns this: it calls [layout] when it's sized, [drawBehind] before the
 * strap (the wire where it passes behind it) and [drawFront] after.
 */
class ChristmasLights(private val d: Float) {
    /** One bulb: where its socket is, which way it points (1 down, -1 up), its paint and its quirks. */
    private class Bulb(val x: Float, val y: Float, val dir: Float, val colour: Int, val phase: Float,
                       val dead: Boolean, val flasher: Boolean, var b: Float = 1f)

    private val bulbs = ArrayList<Bulb>()
    private val wireBack = Path()
    private val wireFront = Path()
    private var baubleX = 0f
    private var baubleTop = 0f
    private var baubleR = 0f
    private val holly = ArrayList<FloatArray>()   // x, y, mirror

    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val wire = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE; strokeWidth = 1.3f * d; color = Color.rgb(0x1C, 0x30, 0x1E); strokeCap = Paint.Cap.ROUND
    }
    private val glass = Path()

    /**
     * Lays the string out for a handle whose strap runs as a cubic from (l, base) up to
     * (r, base) with control points at height [top], on a case top at [base], [w] wide.
     */
    fun layout(w: Float, l: Float, r: Float, base: Float, top: Float) {
        bulbs.clear(); holly.clear()
        wireBack.reset(); wireFront.reset()
        fun strap(u: Float): Pair<Float, Float> {
            val a = 1 - u
            val x = a * a * a * l + 3 * a * a * u * l + 3 * a * u * u * r + u * u * u * r
            val y = a * a * a * base + 3 * a * a * u * top + 3 * a * u * u * top + u * u * u * base
            return x to y
        }
        // Wound round the strap: the wire spirals, passing behind and in front of it.
        val turns = 7; val steps = 140; val half = 5.5f * d
        var prevFront: Boolean? = null
        for (i in 0..steps) {
            val v = i / steps.toFloat(); val u = 0.04f + 0.92f * v
            val (x, y) = strap(u)
            val (x2, y2) = strap((u + 0.005f).coerceAtMost(1f))
            val len = sqrt((x2 - x) * (x2 - x) + (y2 - y) * (y2 - y)).coerceAtLeast(0.001f)
            val nx = -(y2 - y) / len; val ny = (x2 - x) / len   // normal, pointing down-ish inside the arch
            val ph = v * turns * 2 * PI.toFloat()
            val off = sin(ph) * half
            val front = cos(ph) > 0
            val px = x + nx * off; val py = y + ny * off
            val path = if (front) wireFront else wireBack
            if (prevFront != front) path.moveTo(px, py) else path.lineTo(px, py)
            prevFront = front
        }
        var k = 0
        // Bulbs hang from the wire where it comes round underneath the strap, wherever
        // there's room under the arch.
        for (j in 0 until turns) {
            val u = 0.04f + 0.92f * (j + 0.25f) / turns
            val (x, y) = strap(u)
            if (y + half + 15 * d > base + 2 * d) continue
            if (kotlin.math.abs(x - (l + r) / 2) < 11 * d) continue   // leave the middle to the bauble
            bulbs += bulb(x, y + half, 1f, k++)
        }
        // And along the top of the case, from each corner latch to the handle mount, standing up.
        val gap = 21 * d
        for ((a, b) in listOf(32 * d to l - 22 * d, r + 22 * d to w - 32 * d)) {
            if (b - a < gap) continue
            val n = ((b - a) / gap).toInt()
            val y = base - 1.5f * d
            wireFront.moveTo(a - 8 * d, y + 1.5f * d)
            for (i in 0..n) {
                val x = a + (b - a) * i / n
                wireFront.quadTo(x - (b - a) / n / 2, y + 2.5f * d, x, y)
                bulbs += bulb(x, y, -1f, k++)
            }
            wireFront.lineTo(b + 8 * d, y + 1.5f * d)
        }
        val (bx, by) = strap(0.5f)
        baubleX = bx; baubleTop = by + 6 * d; baubleR = 6.5f * d
        holly += floatArrayOf(l - 9 * d, base - 7 * d, -1f)
        holly += floatArrayOf(r + 9 * d, base - 7 * d, 1f)
    }

    private fun bulb(x: Float, y: Float, dir: Float, i: Int) =
        Bulb(x, y, dir, COLOURS[i % COLOURS.size], (i * 2.39f) % 6.28f, dead = i == 4, flasher = i == 9)

    /** Moves the glow on: an uneven warm flicker, and the flasher blinking on its bimetal strip. */
    fun tick(ms: Long) {
        val s = ms / 1000f
        for (bl in bulbs) bl.b = when {
            bl.dead -> 0f
            bl.flasher -> if ((s * 0.62f + bl.phase) % 1f < 0.58f) 1f else 0.12f
            else -> 0.8f + 0.12f * sin(s * 1.3f + bl.phase) + 0.08f * sin(s * 3.7f + bl.phase * 2)
        }
    }

    fun drawBehind(c: Canvas) {
        wire.color = Color.rgb(0x10, 0x1C, 0x12)
        c.drawPath(wireBack, wire)
    }

    fun drawFront(c: Canvas) {
        // Light thrown onto the leather and the case top first, then the bulbs over it.
        for (bl in bulbs) if (bl.b > 0.05f) {
            val cx = bl.x; val cy = bl.y + bl.dir * 7 * d
            p.shader = RadialGradient(cx, cy, 13 * d, alpha(bl.colour, (0x58 * bl.b).toInt()), alpha(bl.colour, 0), Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, 13 * d, p)
        }
        p.shader = null
        wire.color = Color.rgb(0x1C, 0x30, 0x1E)
        c.drawPath(wireFront, wire)
        drawBauble(c)
        for (bl in bulbs) drawBulb(c, bl)
        for (h in holly) drawHolly(c, h[0], h[1], h[2])
    }

    /** The lit bulbs, for the mood light. */
    fun glows(): List<Glow> = bulbs.filter { it.b > 0.3f }.map {
        val cy = it.y + it.dir * 7 * d
        Glow(RectF(it.x - 4 * d, cy - 4 * d, it.x + 4 * d, cy + 4 * d), it.colour, 0.5f * it.b)
    }

    private fun drawBulb(c: Canvas, bl: Bulb) {
        val x = bl.x; val dir = bl.dir
        val y0 = bl.y + dir * 3.5f * d   // where the glass leaves the socket
        // Bakelite socket, dark green, with a little shine.
        p.shader = LinearGradient(x - 2.4f * d, 0f, x + 2.4f * d, 0f,
            intArrayOf(Color.rgb(0x2E, 0x4A, 0x30), Color.rgb(0x16, 0x26, 0x18), Color.rgb(0x0A, 0x12, 0x0B)), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(x - 2.4f * d, minOf(bl.y, y0), x + 2.4f * d, maxOf(bl.y, y0), 1 * d, 1 * d, p)
        // A C7 bulb: a fat teardrop of painted glass.
        glass.reset()
        glass.moveTo(x - 2.2f * d, y0)
        glass.cubicTo(x - 4.6f * d, y0 + dir * 3 * d, x - 3.6f * d, y0 + dir * 8 * d, x, y0 + dir * 11 * d)
        glass.cubicTo(x + 3.6f * d, y0 + dir * 8 * d, x + 4.6f * d, y0 + dir * 3 * d, x + 2.2f * d, y0)
        glass.close()
        val lit = bl.b
        val base = if (bl.dead) Radio.mix(bl.colour, Color.rgb(0x40, 0x3A, 0x34), 0.7f) else Radio.mix(dim(bl.colour), bl.colour, lit)
        val core = if (bl.dead) base else Radio.mix(base, Color.rgb(0xFF, 0xF2, 0xD8), 0.55f * lit)
        val cy = y0 + dir * 5 * d
        p.shader = RadialGradient(x, cy, 6 * d, intArrayOf(core, base, Radio.mix(base, Color.BLACK, 0.45f)),
            floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        c.drawPath(glass, p)
        p.shader = null
        // Paint rubbed thin at the tip: the filament shows through brighter there.
        if (!bl.dead) {
            p.color = Color.argb((0x90 * lit).toInt().coerceIn(0, 255), 0xFF, 0xF0, 0xC8)
            c.drawCircle(x + 0.8f * d, y0 + dir * 9 * d, 1.1f * d, p)
            c.drawCircle(x - 1.2f * d, y0 + dir * 7.6f * d, 0.6f * d, p)
        }
        // A glint on the glass.
        p.color = Color.argb(0x70, 0xFF, 0xFF, 0xFF)
        c.drawOval(x - 2.6f * d, cy - 2.2f * d, x - 1.2f * d, cy + 0.6f * d, p)
    }

    /** A faded glass bauble: silvered red with a white band, its silvering worn through in spots. */
    private fun drawBauble(c: Canvas) {
        val x = baubleX; val r = baubleR; val cy = baubleTop + 3 * d + r
        p.color = Color.rgb(0x9A, 0x8A, 0x6A); p.strokeWidth = 0.7f * d
        c.drawLine(x, baubleTop - 6 * d, x, baubleTop, p)
        p.shader = RadialGradient(x - r * 0.35f, cy - r * 0.35f, r * 1.3f,
            intArrayOf(Color.rgb(0xF0, 0x9C, 0x90), Color.rgb(0xA8, 0x2A, 0x22), Color.rgb(0x40, 0x0C, 0x0A)),
            floatArrayOf(0f, 0.5f, 1f), Shader.TileMode.CLAMP)
        c.drawCircle(x, cy, r, p)
        p.shader = null
        c.save()
        val clip = Path().apply { addCircle(x, cy, r, Path.Direction.CW) }
        c.clipPath(clip)
        p.color = Color.argb(0xB0, 0xEE, 0xE4, 0xD0)
        c.drawRect(x - r, cy - r * 0.18f, x + r, cy + r * 0.18f, p)
        p.color = Color.argb(0x70, 0x2A, 0x1A, 0x14)   // silvering gone
        c.drawCircle(x + r * 0.45f, cy + r * 0.5f, r * 0.16f, p)
        c.drawCircle(x - r * 0.2f, cy + r * 0.65f, r * 0.1f, p)
        c.restore()
        p.color = Color.argb(0x90, 0xFF, 0xFF, 0xFF)
        c.drawCircle(x - r * 0.4f, cy - r * 0.4f, r * 0.2f, p)
        // The crimped cap.
        p.shader = LinearGradient(x - 2.2f * d, 0f, x + 2.2f * d, 0f,
            intArrayOf(Color.rgb(0x8A, 0x6A, 0x3A), Color.rgb(0xE0, 0xC0, 0x80), Color.rgb(0x6A, 0x4A, 0x24)), null, Shader.TileMode.CLAMP)
        c.drawRoundRect(x - 2.2f * d, baubleTop, x + 2.2f * d, baubleTop + 3.5f * d, 0.8f * d, 0.8f * d, p)
        p.shader = null
    }

    /** Two prickly holly leaves and three berries. */
    private fun drawHolly(c: Canvas, x: Float, y: Float, m: Float) {
        for ((ang, len) in listOf(-0.5f to 11f, 0.45f to 9.5f)) {
            val a = ang * m
            c.save(); c.rotate(Math.toDegrees((a + if (m < 0) PI.toFloat() else 0f).toDouble()).toFloat(), x, y)
            leaf(c, x, y, len * d)
            c.restore()
        }
        for ((bx, by) in listOf(0f to 0f, 2.6f to 1.4f, -0.6f to 2.8f)) {
            val cx = x + bx * d * m; val cy = y + by * d
            p.shader = RadialGradient(cx - 0.6f * d, cy - 0.6f * d, 2.2f * d,
                intArrayOf(Color.rgb(0xFF, 0x80, 0x70), Color.rgb(0xB8, 0x16, 0x12), Color.rgb(0x5A, 0x06, 0x06)), null, Shader.TileMode.CLAMP)
            c.drawCircle(cx, cy, 1.9f * d, p)
        }
        p.shader = null
    }

    private fun leaf(c: Canvas, x: Float, y: Float, len: Float) {
        glass.reset()
        val w = len * 0.34f
        glass.moveTo(x, y)
        val n = 4
        for (i in 1..n) {   // top edge, spiky
            val t = i / n.toFloat(); val px = x + len * t
            val py = y - w * sin(PI.toFloat() * t)
            glass.lineTo(px - len / n / 2, py + w * 0.25f * sin(PI.toFloat() * t))
            glass.lineTo(px, py - 0.8f * d)
        }
        for (i in n - 1 downTo 0) {   // bottom edge back
            val t = i / n.toFloat(); val px = x + len * t
            val py = y + w * sin(PI.toFloat() * t)
            glass.lineTo(px + len / n / 2, py - w * 0.25f * sin(PI.toFloat() * (t + 0.5f / n)))
            glass.lineTo(px, py + 0.8f * d)
        }
        glass.close()
        p.shader = LinearGradient(x, y - w, x, y + w, Color.rgb(0x3E, 0x6A, 0x38), Color.rgb(0x16, 0x30, 0x18), Shader.TileMode.CLAMP)
        c.drawPath(glass, p)
        p.shader = null
        p.color = Color.argb(0x80, 0x9A, 0xB8, 0x70); p.strokeWidth = 0.6f * d
        c.drawLine(x, y, x + len * 0.92f, y, p)
    }

    private fun alpha(col: Int, a: Int) = Color.argb(a.coerceIn(0, 255), Color.red(col), Color.green(col), Color.blue(col))
    private fun dim(col: Int) = Radio.mix(col, Color.rgb(0x20, 0x14, 0x0C), 0.65f)

    private companion object {
        /** Ceramic-painted C7 colours, a little faded: red, green, amber, blue, pink. */
        val COLOURS = intArrayOf(Color.rgb(0xE0, 0x34, 0x24), Color.rgb(0x3A, 0xB0, 0x52), Color.rgb(0xFF, 0x9C, 0x24),
            Color.rgb(0x3C, 0x70, 0xE0), Color.rgb(0xF4, 0x9C, 0xB0))
    }
}
