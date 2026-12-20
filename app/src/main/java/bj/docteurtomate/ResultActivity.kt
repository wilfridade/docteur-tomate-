package bj.docteurtomate

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.io.File
import kotlin.concurrent.thread
import kotlin.math.roundToInt

class ResultActivity : AppCompatActivity() {

    private lateinit var contenu: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_page)
        findViewById<TextView>(R.id.titre).text = getString(R.string.app_name)
        contenu = findViewById(R.id.contenu)

        val path = intent.getStringExtra("image")
        if (path == null) { finish(); return }

        contenu.addView(text(getString(R.string.analyse), 18f, bold = true))
        contenu.addSpaced(ProgressBar(this))

        thread {
            val result = try {
                val bmp = Classifier.loadBitmap(File(path))
                if (bmp == null) null else bmp to Classifier(this).classify(bmp)
            } catch (e: Exception) {
                null
            }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                contenu.removeAllViews()
                if (result == null) showError() else show(result.first, result.second)
            }
        }
    }

    private fun fiches(): JSONObject =
        JSONObject(assets.open("fiches.json").bufferedReader().use { it.readText() })

    private fun showError() {
        contenu.addView(text(getString(R.string.erreur_image), 17f))
        addBottomButtons(null)
    }

    private fun show(bmp: Bitmap, preds: List<Pair<String, Float>>) {
        val all = fiches()
        val (label, prob) = preds[0]
        val pct = (prob * 100).roundToInt()
        val fiche = all.optJSONObject(label)

        contenu.addView(ImageView(this).apply {
            setImageBitmap(bmp)
            adjustViewBounds = true
            maxHeight = dp(260)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, dp(220)))

        // Ce n'est pas une feuille de tomate
        if (label == "Autre" && prob >= 0.5f) {
            val c = box(R.color.alerte)
            c.addView(text("Ce n'est pas une feuille de tomate", 22f, bold = true))
            c.addSpaced(text(
                "L'application ne reconnaît que les feuilles de tomate. Photographiez une seule feuille " +
                    "de tomate, de près, à la lumière du jour, posée sur votre main ou un fond uni.", 15f
            ), 8)
            contenu.addSpaced(c)
            addBottomButtons(null)
            return
        }

        // Résultat incertain : on ne donne pas de traitement au hasard
        if (prob < 0.6f || fiche == null) {
            val c = box(R.color.alerte)
            c.addView(text("Résultat incertain", 22f, bold = true))
            c.addSpaced(text(
                "L'application n'est pas sûre (confiance $pct %). La photo est peut-être floue, " +
                    "trop sombre, ou ce n'est pas une feuille de tomate. Reprenez une photo d'une seule " +
                    "feuille, de près, à la lumière du jour.", 15f
            ), 8)
            val pistes = preds.take(3).mapNotNull { (l, p) ->
                all.optJSONObject(l)?.let { "${it.getString("nom")} (${(p * 100).roundToInt()} %)" }
            }
            c.addSpaced(text("Pistes possibles : " + pistes.joinToString(", "), 15f), 8)
            contenu.addSpaced(c)
            addBottomButtons(null)
            return
        }

        val nom = fiche.getString("nom")
        val gravite = fiche.getString("gravite")
        val head = box(R.color.doux)
        head.addView(text(nom, 24f, bold = true, color = R.color.tomate_fonce))
        head.addSpaced(text(fiche.getString("type"), 15f, color = R.color.gris), 4)
        head.addSpaced(text("Confiance : $pct %" +
            if (gravite != "aucune") "   ·   Gravité : $gravite" else "", 15f, bold = true), 8)
        head.addSpaced(ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = pct
        }, 6)
        contenu.addSpaced(head)

        val urg = box(if (label.endsWith("healthy")) R.color.doux else R.color.alerte)
        urg.addView(text("À faire tout de suite", 18f, bold = true))
        urg.addSpaced(text(fiche.getString("urgence"), 15f), 6)
        contenu.addSpaced(urg)

        contenu.addSpaced(section("Ce qu'on voit", listOf(fiche.getString("symptomes"))))
        val bio = fiche.getJSONArray("bio").toList()
        if (bio.isNotEmpty()) contenu.addSpaced(section("Traitement naturel", bio))
        val chim = fiche.getJSONArray("chimique").toList()
        if (chim.isNotEmpty()) {
            contenu.addSpaced(section("Traitement chimique", chim))
            contenu.addSpaced(text(
                "Respectez la dose écrite sur l'étiquette. Portez gants et masque. " +
                    "Attendez le délai avant récolte indiqué.", 14f, color = R.color.gris
            ), 6)
        }
        contenu.addSpaced(section("Prévention", fiche.getJSONArray("prevention").toList()))

        val second = preds.getOrNull(1)
        if (second != null && second.second >= 0.15f) {
            all.optJSONObject(second.first)?.let {
                contenu.addSpaced(text(
                    "Autre possibilité : ${it.getString("nom")} (${(second.second * 100).roundToInt()} %). " +
                        "Si le traitement ne marche pas, vérifiez aussi cette piste.", 14f, color = R.color.gris
                ))
            }
        }

        val partage = "Docteur Tomate – diagnostic : $nom (confiance $pct %)\n\n" +
            "À faire : ${fiche.getString("urgence")}\n\n" +
            (if (bio.isNotEmpty()) "Naturel : ${bio.joinToString("; ")}\n\n" else "") +
            (if (chim.isNotEmpty()) "Chimique : ${chim.joinToString("; ")}\n\n" else "") +
            "Prévention : ${fiche.getJSONArray("prevention").toList().joinToString("; ")}"
        addBottomButtons(partage)
    }

    private fun addBottomButtons(shareText: String?) {
        if (shareText != null) {
            contenu.addSpaced(button(getString(R.string.partager), R.drawable.bouton_vert, R.color.blanc) {
                startActivity(Intent.createChooser(
                    Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, shareText),
                    getString(R.string.partager)
                ))
            }, 20)
        }
        contenu.addSpaced(button(getString(R.string.nouvelle_photo), R.drawable.bouton_rouge, R.color.blanc) {
            finish()
        }, 12)
        contenu.addSpaced(text(getString(R.string.avertissement), 13f, color = R.color.gris), 16)
    }

    private fun button(label: String, bg: Int, fg: Int, onClick: () -> Unit) = Button(this).apply {
        text = label
        isAllCaps = false
        textSize = 17f
        setTextColor(col(fg))
        setBackgroundResource(bg)
        minHeight = dp(56)
        setOnClickListener { onClick() }
    }
}
