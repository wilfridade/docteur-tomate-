package bj.docteurtomate

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject

/** Guide consultable sans photo : maladies reconnues par l'application + autres problèmes fréquents. */
class GuideActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_page)
        findViewById<TextView>(R.id.titre).text = getString(R.string.guide)
        val contenu = findViewById<LinearLayout>(R.id.contenu)

        contenu.addView(text("Maladies reconnues par la photo", 20f, bold = true, color = R.color.tomate_fonce))
        val fiches = JSONObject(assets.open("fiches.json").bufferedReader().use { it.readText() })
        fiches.keys().forEach { key ->
            if (key.endsWith("healthy")) return@forEach
            val f = fiches.getJSONObject(key)
            val c = box(R.color.blanc, strokeColor = R.color.doux)
            c.addView(text(f.getString("nom"), 17f, bold = true))
            c.addSpaced(text(f.getString("symptomes"), 15f), 6)
            c.addSpaced(text("À faire : " + f.getString("urgence"), 15f, color = R.color.feuille), 6)
            contenu.addSpaced(c)
        }

        contenu.addSpaced(text("Autres problèmes fréquents (à reconnaître à l'œil)", 20f, bold = true,
            color = R.color.tomate_fonce), 24)
        val guide = JSONArray(assets.open("guide.json").bufferedReader().use { it.readText() })
        for (i in 0 until guide.length()) {
            val g = guide.getJSONObject(i)
            val c = box(R.color.blanc, strokeColor = R.color.doux)
            c.addView(text(g.getString("nom"), 17f, bold = true))
            c.addSpaced(text(g.getString("texte"), 15f), 6)
            contenu.addSpaced(c)
        }
        contenu.addSpaced(text(getString(R.string.avertissement), 13f, color = R.color.gris), 16)
    }
}
