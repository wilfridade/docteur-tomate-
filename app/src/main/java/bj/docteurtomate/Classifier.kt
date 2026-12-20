package bj.docteurtomate

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import androidx.exifinterface.media.ExifInterface
import org.tensorflow.lite.Interpreter
import java.io.File
import java.io.FileInputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.MappedByteBuffer
import java.nio.channels.FileChannel

/** Modèle de reconnaissance qui tourne dans le téléphone, sans internet. */
class Classifier(context: Context) {

    private val interpreter: Interpreter
    val labels: List<String>
    private val size: Int

    init {
        interpreter = Interpreter(loadModel(context), Interpreter.Options().setNumThreads(4))
        labels = context.assets.open("labels.txt").bufferedReader().readLines()
            .map { it.trim() }.filter { it.isNotEmpty() }
        size = interpreter.getInputTensor(0).shape()[1]
    }

    private fun loadModel(context: Context): MappedByteBuffer {
        val fd = context.assets.openFd("model.tflite")
        FileInputStream(fd.fileDescriptor).use { input ->
            return input.channel.map(FileChannel.MapMode.READ_ONLY, fd.startOffset, fd.declaredLength)
        }
    }

    /** Renvoie les probabilités de chaque classe, triées de la plus probable à la moins probable. */
    fun classify(bitmap: Bitmap): List<Pair<String, Float>> {
        val square = centerCrop(bitmap)
        val scaled = Bitmap.createScaledBitmap(square, size, size, true)
        val input = ByteBuffer.allocateDirect(4 * size * size * 3).order(ByteOrder.nativeOrder())
        val pixels = IntArray(size * size)
        scaled.getPixels(pixels, 0, size, 0, 0, size, size)
        for (p in pixels) {
            input.putFloat(((p shr 16) and 0xFF).toFloat())
            input.putFloat(((p shr 8) and 0xFF).toFloat())
            input.putFloat((p and 0xFF).toFloat())
        }
        input.rewind()
        val output = Array(1) { FloatArray(labels.size) }
        interpreter.run(input, output)
        return labels.indices.map { labels[it] to output[0][it] }.sortedByDescending { it.second }
    }

    private fun centerCrop(b: Bitmap): Bitmap {
        val side = minOf(b.width, b.height)
        val x = (b.width - side) / 2
        val y = (b.height - side) / 2
        return Bitmap.createBitmap(b, x, y, side, side)
    }

    companion object {
        /** Lit une photo en réduisant sa taille et en corrigeant l'orientation. */
        fun loadBitmap(file: File, maxSide: Int = 1024): Bitmap? {
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, opts)
            if (opts.outWidth <= 0 || opts.outHeight <= 0) return null
            var sample = 1
            while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= maxSide) sample *= 2
            val bmp = BitmapFactory.decodeFile(
                file.absolutePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return null
            val rotation = try {
                when (ExifInterface(file.absolutePath).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } catch (e: Exception) {
                0f
            }
            if (rotation == 0f) return bmp
            val m = Matrix().apply { postRotate(rotation) }
            return Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, m, true)
        }
    }
}
