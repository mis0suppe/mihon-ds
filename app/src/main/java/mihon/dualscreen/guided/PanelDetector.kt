package mihon.dualscreen.guided

import android.content.res.AssetManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okio.BufferedSource
import org.tensorflow.lite.Interpreter
import tachiyomi.core.common.util.system.ImageUtil
import tachiyomi.decoder.ImageDecoder
import java.io.Closeable
import java.nio.ByteBuffer
import java.nio.ByteOrder
import eu.kanade.tachiyomi.data.coil.ImageDecoder as CoilImageDecoder

/** Finds panels with the model in the assets, which is loaded for the first page. For one page at a time. */
internal class PanelDetector(private val assets: AssetManager) : Closeable {

    private val interpreter = lazy(LazyThreadSafetyMode.NONE) {
        Interpreter(readModel(), Interpreter.Options().setNumThreads(THREADS))
    }
    private val pixels = IntArray(DetectionRules.INPUT_SIZE * DetectionRules.INPUT_SIZE)
    private val input = floats(pixels.size * 3)
    private val output = floats(DetectionRules.MAX_PANELS * DetectionRules.PANEL_FIELDS)

    /**
     * The model and the reading order need the page as it was drawn, so it is turned back for them.
     *
     * @param source The picture as the reader shows it, so after splitting and rotating.
     * @param turn How far the reader has turned it to the right, in degrees: 0, 90 or -90.
     */
    suspend fun detect(
        source: BufferedSource,
        cropBorders: Boolean,
        turn: Int = 0,
    ): PagePanels = withContext(Dispatchers.Default) {
        if (ImageUtil.isAnimatedAndSupported(source)) return@withContext PagePanels(0, 0, emptyList())
        val decoder = checkNotNull(
            // The same decoder as in the image view, so both crop the same borders
            ImageDecoder.newInstance(source.inputStream(), cropBorders, CoilImageDecoder.displayProfile),
        ) { "Failed to initialize decoder" }
        val width = decoder.width
        val height = decoder.height
        val bitmap = try {
            decoder.decode(sampleSize = DetectionRules.sampleSize(width, height))
        } finally {
            decoder.recycle()
        }
        checkNotNull(bitmap) { "Failed to decode image" }
        try {
            // The bitmap can be smaller than the page
            val page = Letterbox(width, height)
            draw(bitmap, page, turn)
            val upright = if (turn == 0) page else Letterbox(height, width)
            PagePanels(upright.width, upright.height, DetectionRules.panels(run(), upright), turn)
        } finally {
            bitmap.recycle()
        }
    }

    override fun close() {
        if (interpreter.isInitialized()) interpreter.value.close()
    }

    /** Draws the page as the model wants it, black around it. */
    private fun draw(bitmap: Bitmap, page: Letterbox, turn: Int) {
        val size = DetectionRules.INPUT_SIZE
        val picture = createBitmap(size, size)
        val target = RectF(page.padX, page.padY, size - page.padX, size - page.padY)
        Canvas(picture).apply {
            drawColor(Color.BLACK)
            rotate(-turn.toFloat(), size / 2f, size / 2f)
            drawBitmap(bitmap, null, target, Paint(Paint.FILTER_BITMAP_FLAG))
        }
        picture.getPixels(pixels, 0, size, 0, 0, size, size)
        picture.recycle()
    }

    private fun run(): FloatArray {
        input.rewind()
        pixels.forEach {
            input.putFloat(Color.red(it) / 255f)
            input.putFloat(Color.green(it) / 255f)
            input.putFloat(Color.blue(it) / 255f)
        }
        input.rewind()
        output.rewind()
        interpreter.value.run(input, output)
        output.rewind()
        return FloatArray(output.capacity() / Float.SIZE_BYTES).also { output.asFloatBuffer().get(it) }
    }

    private fun readModel(): ByteBuffer {
        val bytes = assets.open(MODEL).use { it.readBytes() }
        return ByteBuffer.allocateDirect(bytes.size).order(ByteOrder.nativeOrder()).put(bytes).apply { rewind() }
    }

    private fun floats(count: Int) = ByteBuffer.allocateDirect(count * Float.SIZE_BYTES).order(ByteOrder.nativeOrder())

    private companion object {
        const val MODEL = "panel/manga_panel_detector_int8.tflite"
        const val THREADS = 2
    }
}
