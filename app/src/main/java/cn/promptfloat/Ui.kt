package cn.promptfloat

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.widget.*

object Ui {
    const val INK = 0xff24243a.toInt()
    const val MUTED = 0xff85859b.toInt()
    const val PURPLE = 0xff7169e8.toInt()
    const val LINE = 0x19716de0

    fun bg(color: Int, radius: Float, stroke: Int = 0): GradientDrawable = GradientDrawable().apply {
        setColor(color); cornerRadius = radius
        if (stroke != 0) setStroke(1, stroke)
    }
    fun gradient(radius: Float) = GradientDrawable(GradientDrawable.Orientation.TL_BR,
        intArrayOf(0xf5ffffff.toInt(), 0xe8f3f1ff.toInt(), 0xeaf7f4ff.toInt())).apply {
        cornerRadius = radius; setStroke(1, 0x88ffffff.toInt())
    }
    fun text(context: android.content.Context, value: String, size: Float, color: Int = INK, bold: Boolean = false): TextView = android.widget.TextView(context).apply {
        text = value; textSize = size; setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
        includeFontPadding = false
    }
    fun button(context: android.content.Context, value: String, primary: Boolean = false): TextView = text(context, value, 14f, if (primary) Color.WHITE else INK, true).apply {
        gravity = Gravity.CENTER; setPadding(16, 12, 16, 12)
        background = bg(if (primary) PURPLE else 0xfff0eff8.toInt(), 18f)
    }
    fun dp(context: android.content.Context, v: Int): Int = (v * context.resources.displayMetrics.density).toInt()
}
