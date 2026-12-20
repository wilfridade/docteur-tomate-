package bj.docteurtomate

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import org.json.JSONArray

/** Petites fonctions pour construire les écrans. */
fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

fun Context.col(id: Int): Int = ContextCompat.getColor(this, id)

fun Context.text(s: String, sizeSp: Float = 16f, bold: Boolean = false, color: Int = R.color.texte): TextView =
    TextView(this).apply {
        text = s
        textSize = sizeSp
        setTextColor(col(color))
        setLineSpacing(dp(3).toFloat(), 1f)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

fun Context.box(bg: Int, radius: Int = 16, strokeColor: Int? = null): LinearLayout =
    LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(14), dp(16), dp(14))
        background = GradientDrawable().apply {
            setColor(col(bg))
            cornerRadius = dp(radius).toFloat()
            if (strokeColor != null) setStroke(dp(1), col(strokeColor))
        }
    }

fun LinearLayout.addSpaced(v: View, topDp: Int = 12) {
    val lp = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT
    )
    lp.topMargin = context.dp(topDp)
    addView(v, lp)
}

/** Une carte avec un titre et une liste à puces. */
fun Context.section(title: String, items: List<String>, bg: Int = R.color.blanc): LinearLayout {
    val c = box(bg, strokeColor = if (bg == R.color.blanc) R.color.doux else null)
    c.addView(text(title, 18f, bold = true))
    items.forEach { c.addSpaced(text("• $it", 15f), 6) }
    return c
}

fun JSONArray.toList(): List<String> = (0 until length()).map { getString(it) }
