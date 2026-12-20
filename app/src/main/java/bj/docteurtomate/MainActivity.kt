package bj.docteurtomate

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import java.io.File

class MainActivity : AppCompatActivity() {

    private var photoFile: File? = null

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val f = photoFile
        if (ok && f != null && f.length() > 0) openResult(f)
    }

    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        if (uri == null) return@registerForActivityResult
        try {
            val f = newImageFile()
            contentResolver.openInputStream(uri)!!.use { input ->
                f.outputStream().use { input.copyTo(it) }
            }
            openResult(f)
        } catch (e: Exception) {
            Toast.makeText(this, R.string.erreur_image, Toast.LENGTH_LONG).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        savedInstanceState?.getString("photo")?.let { photoFile = File(it) }

        findViewById<Button>(R.id.btnPhoto).setOnClickListener {
            val f = newImageFile()
            photoFile = f
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", f)
            try {
                takePicture.launch(uri)
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, R.string.pas_de_camera, Toast.LENGTH_LONG).show()
            }
        }
        findViewById<Button>(R.id.btnGalerie).setOnClickListener { pickImage.launch("image/*") }
        findViewById<Button>(R.id.btnGuide).setOnClickListener {
            startActivity(Intent(this, GuideActivity::class.java))
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        photoFile?.let { outState.putString("photo", it.absolutePath) }
    }

    private fun newImageFile(): File {
        val dir = File(cacheDir, "images").apply { mkdirs() }
        // Garde seulement les 5 dernières photos pour ne pas remplir le téléphone
        dir.listFiles()?.sortedByDescending { it.lastModified() }?.drop(5)?.forEach { it.delete() }
        return File(dir, "photo_${System.currentTimeMillis()}.jpg")
    }

    private fun openResult(f: File) {
        startActivity(Intent(this, ResultActivity::class.java).putExtra("image", f.absolutePath))
    }
}
