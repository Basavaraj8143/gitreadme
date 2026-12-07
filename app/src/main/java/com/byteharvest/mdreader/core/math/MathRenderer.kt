package com.byteharvest.mdreader.core.math

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.util.LruCache

/**
 * Android Math Renderer: Renders LaTeX math equations onto Android Canvas & Bitmap.
 * Supports fractions (\frac), superscripts/subscripts (^ / _), square roots (\sqrt),
 * Greek symbols, integrals, sums, and operators.
 */
object MathRenderer {
    private val bitmapCache = LruCache<String, Bitmap>(64)

    fun renderToBitmap(
        latex: String,
        textSizePx: Float = 44f,
        colorInt: Int = Color.BLACK,
        isDisplay: Boolean = true,
    ): Bitmap? {
        val cleanLatex = latex.trim()
        if (cleanLatex.isEmpty()) return null
        val cacheKey = "$cleanLatex|$textSizePx|$colorInt|$isDisplay"
        bitmapCache.get(cacheKey)?.let { return it }

        return try {
            val rootNode = parseLatex(cleanLatex)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = textSizePx
                color = colorInt
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            }

            val bounds = rootNode.measure(paint)
            val padX = (textSizePx * 0.25f).toInt()
            val padY = (textSizePx * 0.25f).toInt()
            val width = (bounds.width() + padX * 2).toInt().coerceAtLeast(1)
            val height = (bounds.height() + padY * 2).toInt().coerceAtLeast(1)

            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)

            val x = padX.toFloat() - bounds.left
            val y = padY.toFloat() - bounds.top
            rootNode.draw(canvas, x, y, paint)

            bitmapCache.put(cacheKey, bitmap)
            bitmap
        } catch (e: Throwable) {
            e.printStackTrace()
            null
        }
    }

    private interface MathNode {
        fun measure(paint: Paint): RectF
        fun draw(canvas: Canvas, x: Float, y: Float, paint: Paint)
    }

    private class RowNode(val children: List<MathNode>) : MathNode {
        override fun measure(paint: Paint): RectF {
            if (children.isEmpty()) return RectF(0f, 0f, 0f, 0f)
            var totalWidth = 0f
            var topY = 0f
            var bottomY = 0f
            for (c in children) {
                val b = c.measure(paint)
                totalWidth += b.width() + (paint.textSize * 0.05f)
                if (b.top < topY) topY = b.top
                if (b.bottom > bottomY) bottomY = b.bottom
            }
            return RectF(0f, topY, totalWidth, bottomY)
        }

        override fun draw(canvas: Canvas, x: Float, y: Float, paint: Paint) {
            var currX = x
            for (c in children) {
                c.draw(canvas, currX, y, paint)
                val b = c.measure(paint)
                currX += b.width() + (paint.textSize * 0.05f)
            }
        }
    }

    private class SymbolNode(val text: String, val isUpright: Boolean = false) : MathNode {
        override fun measure(paint: Paint): RectF {
            val oldTypeface = paint.typeface
            if (isUpright) paint.typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            val w = paint.measureText(text)
            val fm = paint.fontMetrics
            if (isUpright) paint.typeface = oldTypeface
            return RectF(0f, fm.ascent, w, fm.descent)
        }

        override fun draw(canvas: Canvas, x: Float, y: Float, paint: Paint) {
            val oldTypeface = paint.typeface
            if (isUpright) paint.typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            canvas.drawText(text, x, y, paint)
            if (isUpright) paint.typeface = oldTypeface
        }
    }

    private class FracNode(val num: MathNode, val den: MathNode) : MathNode {
        override fun measure(paint: Paint): RectF {
            val smallPaint = Paint(paint).apply { textSize *= 0.8f }
            val numB = num.measure(smallPaint)
            val denB = den.measure(smallPaint)
            val width = maxOf(numB.width(), denB.width()) + paint.textSize * 0.3f
            val height = numB.height() + denB.height() + paint.textSize * 0.4f
            val halfH = height / 2f
            return RectF(0f, -halfH, width, halfH)
        }

        override fun draw(canvas: Canvas, x: Float, y: Float, paint: Paint) {
            val smallPaint = Paint(paint).apply { textSize *= 0.8f }
            val numB = num.measure(smallPaint)
            val denB = den.measure(smallPaint)
            val b = measure(paint)

            val numX = x + (b.width() - numB.width()) / 2f
            val numY = y - paint.textSize * 0.3f
            num.draw(canvas, numX, numY, smallPaint)

            val denX = x + (b.width() - denB.width()) / 2f
            val denY = y + denB.height() * 0.7f + paint.textSize * 0.1f
            den.draw(canvas, denX, denY, smallPaint)

            val barY = y - paint.textSize * 0.2f
            val linePaint = Paint(paint).apply { strokeWidth = (paint.textSize * 0.06f).coerceAtLeast(2f) }
            canvas.drawLine(x + paint.textSize * 0.05f, barY, x + b.width() - paint.textSize * 0.05f, barY, linePaint)
        }
    }

    private class ScriptNode(val base: MathNode, val sub: MathNode?, val sup: MathNode?) : MathNode {
        override fun measure(paint: Paint): RectF {
            val baseB = base.measure(paint)
            val scriptPaint = Paint(paint).apply { textSize *= 0.65f }
            val subB = sub?.measure(scriptPaint)
            val supB = sup?.measure(scriptPaint)

            val scriptW = maxOf(subB?.width() ?: 0f, supB?.width() ?: 0f)
            val w = baseB.width() + scriptW
            val topY = minOf(baseB.top, supB?.let { it.top - paint.textSize * 0.35f } ?: baseB.top)
            val botY = maxOf(baseB.bottom, subB?.let { it.bottom + paint.textSize * 0.25f } ?: baseB.bottom)
            return RectF(0f, topY, w, botY)
        }

        override fun draw(canvas: Canvas, x: Float, y: Float, paint: Paint) {
            base.draw(canvas, x, y, paint)
            val baseB = base.measure(paint)
            val scriptPaint = Paint(paint).apply { textSize *= 0.65f }
            val scriptX = x + baseB.width() + paint.textSize * 0.05f

            sup?.draw(canvas, scriptX, y - paint.textSize * 0.38f, scriptPaint)
            sub?.draw(canvas, scriptX, y + paint.textSize * 0.22f, scriptPaint)
        }
    }

    private class SqrtNode(val expr: MathNode) : MathNode {
        override fun measure(paint: Paint): RectF {
            val innerB = expr.measure(paint)
            val w = innerB.width() + paint.textSize * 0.6f
            return RectF(0f, innerB.top - paint.textSize * 0.2f, w, innerB.bottom)
        }

        override fun draw(canvas: Canvas, x: Float, y: Float, paint: Paint) {
            val innerB = expr.measure(paint)
            val exprX = x + paint.textSize * 0.45f
            expr.draw(canvas, exprX, y, paint)

            val strokeP = Paint(paint).apply {
                style = Paint.Style.STROKE
                strokeWidth = (paint.textSize * 0.05f).coerceAtLeast(2f)
            }
            val path = Path()
            val topY = y + innerB.top - paint.textSize * 0.1f
            val botY = y + innerB.bottom
            val endX = x + measure(paint).width()

            path.moveTo(x, y)
            path.lineTo(x + paint.textSize * 0.15f, botY)
            path.lineTo(x + paint.textSize * 0.35f, topY)
            path.lineTo(endX, topY)
            canvas.drawPath(path, strokeP)
        }
    }

    // --- Parser logic ---
    private fun parseLatex(input: String): MathNode {
        val tokens = tokenize(input)
        val idx = intArrayOf(0)
        return parseSequence(tokens, idx)
    }

    private fun parseSequence(tokens: List<String>, idx: IntArray): MathNode {
        val nodes = ArrayList<MathNode>()
        while (idx[0] < tokens.size) {
            val tok = tokens[idx[0]]
            if (tok == "}" || tok == ")") break
            val node = parseItem(tokens, idx)
            if (node != null) nodes.add(node)
        }
        return if (nodes.size == 1) nodes.first() else RowNode(nodes)
    }

    private fun parseItem(tokens: List<String>, idx: IntArray): MathNode? {
        if (idx[0] >= tokens.size) return null
        val tok = tokens[idx[0]++]
        val baseNode = when {
            tok == "{" -> {
                val group = parseSequence(tokens, idx)
                if (idx[0] < tokens.size && tokens[idx[0]] == "}") idx[0]++
                group
            }
            tok == "\\frac" -> {
                val num = parseArg(tokens, idx)
                val den = parseArg(tokens, idx)
                FracNode(num, den)
            }
            tok == "\\sqrt" -> {
                val inner = parseArg(tokens, idx)
                SqrtNode(inner)
            }
            tok.startsWith("\\") -> parseSymbol(tok)
            else -> SymbolNode(tok, isUpright = tok in listOf("+", "-", "=", "(", ")", "[", "]", ",", ";", ".", ":", "<", ">"))
        }

        // Lookahead for ^ and _
        var sub: MathNode? = null
        var sup: MathNode? = null
        while (idx[0] < tokens.size) {
            val nextTok = tokens[idx[0]]
            if (nextTok == "_") {
                idx[0]++
                sub = parseArg(tokens, idx)
            } else if (nextTok == "^") {
                idx[0]++
                sup = parseArg(tokens, idx)
            } else {
                break
            }
        }

        return if (sub != null || sup != null) ScriptNode(baseNode, sub, sup) else baseNode
    }

    private fun parseArg(tokens: List<String>, idx: IntArray): MathNode {
        if (idx[0] >= tokens.size) return SymbolNode("")
        val tok = tokens[idx[0]]
        return if (tok == "{") {
            idx[0]++
            val node = parseSequence(tokens, idx)
            if (idx[0] < tokens.size && tokens[idx[0]] == "}") idx[0]++
            node
        } else {
            parseItem(tokens, idx) ?: SymbolNode("")
        }
    }

    private fun parseSymbol(cmd: String): MathNode = when (cmd) {
        "\\alpha" -> SymbolNode("α", true)
        "\\beta" -> SymbolNode("β", true)
        "\\gamma" -> SymbolNode("γ", true)
        "\\delta" -> SymbolNode("δ", true)
        "\\epsilon" -> SymbolNode("ε", true)
        "\\theta" -> SymbolNode("θ", true)
        "\\lambda" -> SymbolNode("λ", true)
        "\\mu" -> SymbolNode("μ", true)
        "\\pi" -> SymbolNode("π", true)
        "\\sigma" -> SymbolNode("σ", true)
        "\\tau" -> SymbolNode("τ", true)
        "\\phi" -> SymbolNode("φ", true)
        "\\omega" -> SymbolNode("ω", true)
        "\\Delta" -> SymbolNode("Δ", true)
        "\\Omega" -> SymbolNode("Ω", true)
        "\\infty" -> SymbolNode("∞", true)
        "\\int" -> SymbolNode("∫", true)
        "\\sum" -> SymbolNode("∑", true)
        "\\prod" -> SymbolNode("∏", true)
        "\\approx" -> SymbolNode("≈", true)
        "\\neq" -> SymbolNode("≠", true)
        "\\le", "\\leq" -> SymbolNode("≤", true)
        "\\ge", "\\geq" -> SymbolNode("≥", true)
        "\\times" -> SymbolNode("×", true)
        "\\div" -> SymbolNode("÷", true)
        "\\pm" -> SymbolNode("±", true)
        "\\cdot" -> SymbolNode("·", true)
        "\\quad" -> SymbolNode("  ", true)
        "\\qquad" -> SymbolNode("    ", true)
        "\\," -> SymbolNode(" ", true)
        else -> SymbolNode(cmd.removePrefix("\\"), true)
    }

    private fun tokenize(s: String): List<String> {
        val result = ArrayList<String>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isWhitespace() -> i++
                c == '\\' -> {
                    val sb = StringBuilder()
                    sb.append(c)
                    i++
                    if (i < s.length && !s[i].isLetter()) {
                        sb.append(s[i])
                        i++
                    } else {
                        while (i < s.length && s[i].isLetter()) {
                            sb.append(s[i])
                            i++
                        }
                    }
                    result.add(sb.toString())
                }
                c in "{}()^_+-=*[]<>,;.:" -> {
                    result.add(c.toString())
                    i++
                }
                else -> {
                    result.add(c.toString())
                    i++
                }
            }
        }
        return result
    }
}
