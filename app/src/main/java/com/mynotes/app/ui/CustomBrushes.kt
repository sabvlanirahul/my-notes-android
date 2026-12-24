package com.mynotes.app.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushBehavior
import androidx.ink.brush.BrushCoat
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.BrushPaint
import androidx.ink.brush.BrushTip
import androidx.ink.brush.InputToolType
import androidx.ink.brush.SelfOverlap
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.TextureBitmapStore
import androidx.ink.brush.behavior.BinaryOpNode
import androidx.ink.brush.behavior.ConstantNode
import androidx.ink.brush.behavior.DampingNode
import androidx.ink.brush.behavior.InterpolationNode
import androidx.ink.brush.behavior.NoiseNode
import androidx.ink.brush.behavior.OutOfRange
import androidx.ink.brush.behavior.ProgressDomain
import androidx.ink.brush.behavior.SourceNode
import androidx.ink.brush.behavior.TargetNode
import androidx.ink.brush.behavior.ToolTypeFilterNode
import androidx.ink.brush.compose.createWithComposeColor
import androidx.ink.strokes.MutableStrokeInputBatch
import androidx.ink.strokes.Stroke
import androidx.ink.strokes.StrokeInput
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates smooth, seamless, bilinearly-filtered multi-scale stipple textures
 * engineered to look velvety, soft-edged, and powdery (like the user's purple
 * chalk-pencil reference screenshot) with zero harsh square artifacts.
 */
class CustomBrushTextureStore : TextureBitmapStore {

    private val textures: Map<String, Bitmap> by lazy {
        val pencilHeight = createPencilHeightfield(256)
        mapOf(
            TEX_PENCIL_GRAIN to createVelvetPencilBitmap(256),
            TEX_SOFT_HALO to createFeatheredHaloBitmap(256),
            TEX_PENCIL_TOOTH to createPencilToothBitmap(256, pencilHeight),
            TEX_PENCIL_EDGE to createPencilEdgeMistBitmap(256, pencilHeight),
            TEX_SKETCH_TOOTH to createSketchToothBitmap(256),
            TEX_CRAYON_WAX to createSmoothCrayonBitmap(256),
            TEX_CHARCOAL_DUST to createCharcoalDustBitmap(256),
            TEX_BRUSH_WASH to createBrushWashBitmap(256)
        )
    }

    override operator fun get(clientTextureId: String): Bitmap? = textures[clientTextureId]

    /** Seamless bilinear value noise in [0, 1] — eliminates harsh blocky grid cells. */
    private fun smoothValueNoise(size: Int, cells: Int, seed: Int): FloatArray {
        val rng = Random(seed)
        val grid = FloatArray(cells * cells) { rng.nextFloat() }
        val out = FloatArray(size * size)
        val scale = cells.toFloat() / size.toFloat()
        for (y in 0 until size) {
            val fy = y * scale
            val y0 = fy.toInt() % cells
            val y1 = (y0 + 1) % cells
            val ty = fy - fy.toInt()
            val sy = ty * ty * (3f - 2f * ty) // smoothstep
            for (x in 0 until size) {
                val fx = x * scale
                val x0 = fx.toInt() % cells
                val x1 = (x0 + 1) % cells
                val tx = fx - fx.toInt()
                val sx = tx * tx * (3f - 2f * tx)
                val v00 = grid[y0 * cells + x0]
                val v10 = grid[y0 * cells + x1]
                val v01 = grid[y1 * cells + x0]
                val v11 = grid[y1 * cells + x1]
                val top = v00 + (v10 - v00) * sx
                val bot = v01 + (v11 - v01) * sx
                out[y * size + x] = top + (bot - top) * sy
            }
        }
        return out
    }

    // Velvety chalk-pencil stipple core matching the reference screenshot:
    // silky fine paper tooth + organic micro-specks + soft creamy mid-density
    private fun createVelvetPencilBitmap(size: Int): Bitmap {
        val nLow = smoothValueNoise(size, 16, 1011)
        val nMid = smoothValueNoise(size, 48, 2022)
        val rng = Random(3033)
        val pixels = IntArray(size * size)
        for (i in 0 until size * size) {
            val speck = rng.nextFloat()
            val organic = nLow[i] * 0.35f + nMid[i] * 0.40f + speck * 0.25f
            val alpha = when {
                organic < 0.28f -> organic * 0.35f
                organic < 0.48f -> 0.14f + (organic - 0.28f) * 2.1f
                organic < 0.72f -> 0.56f + (organic - 0.48f) * 1.4f
                else -> (0.86f + speck * 0.14f)
            }.coerceIn(0f, 1f)
            pixels[i] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    // Feathered airy powder mist used on outer Coat 0 for soft pencil/pastel halos
    private fun createFeatheredHaloBitmap(size: Int): Bitmap {
        val nLow = smoothValueNoise(size, 20, 4411)
        val nFine = smoothValueNoise(size, 64, 5522)
        val rng = Random(6633)
        val pixels = IntArray(size * size)
        for (i in 0 until size * size) {
            val dot = rng.nextFloat()
            val density = nLow[i] * 0.30f + nFine[i] * 0.35f + dot * 0.35f
            // Airy translucent powder with lots of delicate misty specks
            val alpha = ((density - 0.34f) * 1.45f).coerceIn(0f, 0.85f)
            pixels[i] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    // Smooth diagonal cold-press paper hatching grain for 2B shading lead
    private fun createSketchToothBitmap(size: Int): Bitmap {
        val nMid = smoothValueNoise(size, 36, 5150)
        val rng = Random(5151)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val i = y * size + x
                val diag = abs(sin(x * 0.15 + y * 0.11)).toFloat()
                val speck = rng.nextFloat()
                val v = diag * 0.32f + nMid[i] * 0.44f + speck * 0.24f
                val alpha = ((v - 0.24f) * 1.38f).coerceIn(0.06f, 0.96f)
                pixels[i] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    // Smooth rounded waxy crayon tooth (no hard square cells!)
    private fun createSmoothCrayonBitmap(size: Int): Bitmap {
        val nCoarse = smoothValueNoise(size, 24, 7788)
        val nFine = smoothValueNoise(size, 64, 7799)
        val rng = Random(7800)
        val pixels = IntArray(size * size)
        for (i in 0 until size * size) {
            val v = nCoarse[i] * 0.48f + nFine[i] * 0.32f + rng.nextFloat() * 0.20f
            val alpha = when {
                v < 0.38f -> 0.03f
                v < 0.56f -> (v - 0.38f) * 3.8f
                else -> 0.84f + (v - 0.56f) * 0.36f
            }.coerceIn(0f, 1f)
            pixels[i] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    // Powdery smoky charcoal texture
    private fun createCharcoalDustBitmap(size: Int): Bitmap {
        val nCoarse = smoothValueNoise(size, 14, 3141)
        val nMid = smoothValueNoise(size, 42, 3142)
        val rng = Random(3143)
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            val band = 0.78f + 0.22f * abs(sin(y * 0.09)).toFloat()
            for (x in 0 until size) {
                val i = y * size + x
                val v = nCoarse[i] * 0.42f + nMid[i] * 0.34f + rng.nextFloat() * 0.24f
                val alpha = (((v - 0.26f) * 1.48f) * band).coerceIn(0f, 0.96f)
                pixels[i] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    // Silky wet bristle striations blended with smooth watercolor bloom
    private fun createBrushWashBitmap(size: Int): Bitmap {
        val nLow = smoothValueNoise(size, 12, 9911)
        val rng = Random(9912)
        val colStrength = FloatArray(size) { col ->
            val phase = (col % 21) / 21f
            0.66f + 0.34f * abs(phase * 2f - 1f)
        }
        val pixels = IntArray(size * size)
        for (y in 0 until size) {
            for (x in 0 until size) {
                val i = y * size + x
                val alpha = (colStrength[x] * (0.62f + 0.26f * nLow[i] + 0.12f * rng.nextFloat()))
                    .coerceIn(0.30f, 1f)
                pixels[i] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    /**
     * Shared seamless 256x256 cold-press paper heightfield tuned so at 1x zoom
     * (200 page px tile) fine white paper pores remain crisp (~2-3 px) even inside
     * heavily pressed strokes, and stay sharp when zoomed.
     */
    private fun createPencilHeightfield(size: Int): FloatArray {
        val nBroad = smoothValueNoise(size, 32, 8101)
        val nTooth = smoothValueNoise(size, 64, 8202)
        val nMicro = smoothValueNoise(size, 112, 8303)
        val rng = Random(8404)
        return FloatArray(size * size) { i ->
            nBroad[i] * 0.22f + nTooth[i] * 0.44f + nMicro[i] * 0.22f + rng.nextFloat() * 0.12f
        }
    }

    // Fine powdery paper-tooth grain for Pencil mid and core coats (white RGB so MODULATE preserves ink color)
    private fun createPencilToothBitmap(size: Int, heightfield: FloatArray): Bitmap {
        val pixels = IntArray(size * size)
        for (i in 0 until size * size) {
            val h = heightfield[i]
            val alpha = when {
                h < 0.34f -> 0.04f + (h / 0.34f) * 0.10f
                h < 0.46f -> 0.14f + ((h - 0.34f) / 0.12f) * 0.50f
                h < 0.60f -> 0.64f + ((h - 0.46f) / 0.14f) * 0.28f
                else -> 0.92f + ((h - 0.60f) / 0.40f) * 0.08f
            }.coerceIn(0f, 1f)
            pixels[i] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    // Sparser dust mist derived from the SAME paper heightfield so outer feathered edge catches only tall ridges
    private fun createPencilEdgeMistBitmap(size: Int, heightfield: FloatArray): Bitmap {
        val pixels = IntArray(size * size)
        for (i in 0 until size * size) {
            val h = heightfield[i]
            val alpha = ((h - 0.42f) / 0.24f).coerceIn(0f, 0.90f)
            pixels[i] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    companion object {
        const val TEX_PENCIL_GRAIN = "pencil-grain"
        const val TEX_SOFT_HALO = "soft-halo"
        const val TEX_PENCIL_TOOTH = "pencil-paper-tooth"
        const val TEX_PENCIL_EDGE = "pencil-edge-mist"
        const val TEX_SKETCH_TOOTH = "sketch-tooth"
        const val TEX_CRAYON_WAX = "crayon-wax"
        const val TEX_CHARCOAL_DUST = "charcoal-dust"
        const val TEX_BRUSH_WASH = "brush-wash"
    }
}

/**
 * Samsung Notes–inspired ultra-smooth Jetpack Ink BrushFamily collection.
 * Includes two-coat feathered soft pencils & chalk/pastel matching the user's
 * reference screenshot, plus silky tuned SlidingWindowModel smoothing across all tools.
 */
object NoteBrushes {

    const val KEY_FOUNTAIN = "custom_fountain"
    const val KEY_CALLIGRAPHY = "custom_calligraphy"
    const val KEY_BALLPOINT = "custom_ballpoint"
    const val KEY_GEL = "custom_gel"
    const val KEY_FINELINER = "custom_fineliner"
    const val KEY_MARKER = "custom_marker"
    const val KEY_MARKER_SOFT = "custom_marker_soft"
    const val KEY_DASHED = "dashed_line"

    const val KEY_PENCIL = "custom_pencil"
    const val KEY_PENCIL_SOLID = "custom_pencil_solid"
    const val KEY_PASTEL = "custom_pastel"
    const val KEY_PASTEL_SOLID = "custom_pastel_solid"
    const val KEY_SKETCH_PENCIL = "custom_sketch_pencil"
    const val KEY_SKETCH_PENCIL_SOLID = "custom_sketch_pencil_solid"
    const val KEY_CRAYON = "custom_crayon"
    const val KEY_CRAYON_SOLID = "custom_crayon_solid"
    const val KEY_CHARCOAL = "custom_charcoal"
    const val KEY_CHARCOAL_SOLID = "custom_charcoal_solid"
    const val KEY_BRUSH = "custom_brush"
    const val KEY_BRUSH_SOLID = "custom_brush_solid"
    const val KEY_WATERCOLOR = "custom_watercolor"
    const val KEY_WATERCOLOR_SOLID = "custom_watercolor_solid"
    const val KEY_NEON = "custom_neon"
    const val KEY_HIGHLIGHTER = "custom_highlighter"

    private fun smoothedBehavior(
        source: SourceNode.Source,
        sourceStart: Float,
        sourceEnd: Float,
        target: TargetNode.Target,
        targetStart: Float,
        targetEnd: Float,
        dampingSeconds: Float,
        outOfRange: OutOfRange = OutOfRange.CLAMP
    ): BrushBehavior = BrushBehavior(
        terminalNode = TargetNode(
            target = target,
            targetModifierRangeStart = targetStart,
            targetModifierRangeEnd = targetEnd,
            input = DampingNode(
                dampingSource = ProgressDomain.TIME_IN_SECONDS,
                dampingGap = dampingSeconds,
                input = SourceNode(
                    source = source,
                    sourceValueRangeStart = sourceStart,
                    sourceValueRangeEnd = sourceEnd,
                    sourceOutOfRangeBehavior = outOfRange
                )
            )
        )
    )

    private fun noiseBehavior(
        target: TargetNode.Target,
        targetStart: Float,
        targetEnd: Float,
        basePeriodCm: Float,
        seed: Int
    ): BrushBehavior = BrushBehavior(
        terminalNode = TargetNode(
            target = target,
            targetModifierRangeStart = targetStart,
            targetModifierRangeEnd = targetEnd,
            input = NoiseNode(
                seed = seed,
                varyOver = ProgressDomain.DISTANCE_IN_CENTIMETERS,
                basePeriod = basePeriodCm
            )
        )
    )

    private fun directBehavior(
        source: SourceNode.Source,
        sourceStart: Float,
        sourceEnd: Float,
        target: TargetNode.Target,
        targetStart: Float,
        targetEnd: Float,
        outOfRange: OutOfRange = OutOfRange.CLAMP
    ): BrushBehavior = BrushBehavior(
        terminalNode = TargetNode(
            target = target,
            targetModifierRangeStart = targetStart,
            targetModifierRangeEnd = targetEnd,
            input = SourceNode(
                source = source,
                sourceValueRangeStart = sourceStart,
                sourceValueRangeEnd = sourceEnd,
                sourceOutOfRangeBehavior = outOfRange
            )
        )
    )

    // ─── PENS SECTION (silky tuned smoothing, zero start blobs!) ───────────────

    // 1. Fountain Pen (DEFAULT): smooth pressure + speed width, tapered start/end, rounded corners
    val fountainFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.72f,
                        scaleY = 1.06f,
                        cornerRounding = 0.94f,
                        rotationDegrees = 35f,
                        behaviors = listOf(
                            // Smooth start taper eliminates any initial ink blob
                            directBehavior(
                                source = SourceNode.Source.DISTANCE_TRAVELED_IN_MULTIPLES_OF_BRUSH_SIZE,
                                sourceStart = 0f,
                                sourceEnd = 2.2f,
                                target = TargetNode.Target.SIZE_MULTIPLIER,
                                targetStart = 0.62f,
                                targetEnd = 1.0f
                            ),
                            // Graceful tapered tail on pen lift
                            directBehavior(
                                source = SourceNode.Source.DISTANCE_REMAINING_IN_MULTIPLES_OF_BRUSH_SIZE,
                                sourceStart = 0f,
                                sourceEnd = 2.8f,
                                target = TargetNode.Target.SIZE_MULTIPLIER,
                                targetStart = 0.42f,
                                targetEnd = 1.0f
                            ),
                            // Gentle speed response (no 1.30x stationary start blob!)
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 24f,
                                target = TargetNode.Target.WIDTH_MULTIPLIER,
                                targetStart = 1.04f,
                                targetEnd = 0.70f,
                                dampingSeconds = 0.11f
                            ),
                            // Smooth pressure sensitivity
                            smoothedBehavior(
                                source = SourceNode.Source.NORMALIZED_PRESSURE,
                                sourceStart = 0f,
                                sourceEnd = 1f,
                                target = TargetNode.Target.WIDTH_MULTIPLIER,
                                targetStart = 0.68f,
                                targetEnd = 1.32f,
                                dampingSeconds = 0.08f
                            )
                        )
                    ),
                    paint = BrushPaint(selfOverlap = SelfOverlap.DISCARD)
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 28L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 2. Calligraphy Pen
    val calligraphyFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.22f,
                        scaleY = 1.72f,
                        cornerRounding = 0.16f,
                        rotationDegrees = 42f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.TILT_IN_RADIANS,
                                sourceStart = 0f,
                                sourceEnd = (Math.PI / 2).toFloat(),
                                target = TargetNode.Target.WIDTH_MULTIPLIER,
                                targetStart = 1.0f,
                                targetEnd = 1.85f,
                                dampingSeconds = 0.10f
                            )
                        )
                    ),
                    paint = BrushPaint(selfOverlap = SelfOverlap.DISCARD)
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 26L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 3. Ball Pen: uniform even width, smooth rounded ends, zero blobs or sharp corners
    val ballpointFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.0f,
                        scaleY = 1.0f,
                        cornerRounding = 1.0f
                    ),
                    paint = BrushPaint(selfOverlap = SelfOverlap.DISCARD)
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 24L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 4. Gel Pen: ultra-silky wet rollerball
    val gelFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.06f,
                        scaleY = 1.06f,
                        cornerRounding = 1.0f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 18f,
                                target = TargetNode.Target.SIZE_MULTIPLIER,
                                targetStart = 1.24f,
                                targetEnd = 0.86f,
                                dampingSeconds = 0.13f
                            ),
                            smoothedBehavior(
                                source = SourceNode.Source.NORMALIZED_PRESSURE,
                                sourceStart = 0f,
                                sourceEnd = 1f,
                                target = TargetNode.Target.SIZE_MULTIPLIER,
                                targetStart = 0.85f,
                                targetEnd = 1.18f,
                                dampingSeconds = 0.10f
                            )
                        )
                    ),
                    paint = BrushPaint(selfOverlap = SelfOverlap.DISCARD)
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 36L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 5. Fineliner
    val finelinerFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.82f,
                        scaleY = 0.82f,
                        cornerRounding = 1.0f
                    ),
                    paint = BrushPaint(selfOverlap = SelfOverlap.DISCARD)
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 16L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 6. Marker
    val markerFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.50f,
                        scaleY = 1.55f,
                        cornerRounding = 0.18f,
                        rotationDegrees = 12f
                    ),
                    paint = BrushPaint(selfOverlap = SelfOverlap.DISCARD)
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 24L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val markerSoftFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.50f,
                        scaleY = 1.55f,
                        cornerRounding = 0.18f,
                        rotationDegrees = 12f
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.78f))
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 24L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 7. Dashed Line Pen
    val dashedFamily: BrushFamily by lazy { StockBrushes.dashedLine() }

    // ─── PENCILS & ART SECTION (two-coat feathery soft edges!) ─────────────────

    private val PENCIL_TILE_SIZE_PAGE_PX = 200f

    private val wetPencilFamilies = object : LinkedHashMap<BrushFamily, Unit>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<BrushFamily, Unit>?): Boolean =
            size > 16
    }

    @Synchronized
    private fun registerWetPencilFamily(family: BrushFamily) {
        wetPencilFamilies[family] = Unit
    }

    @Synchronized
    private fun isWetPencilFamily(family: BrushFamily): Boolean =
        wetPencilFamilies.containsKey(family)

    private fun positiveMod(value: Float, modulus: Float): Float =
        ((value % modulus) + modulus) % modulus

    /**
     * Light pressure = faint, hard pressure = dark for stylus input.
     * Falls back to speed (slow = dark, fast = faint) when no stylus pressure is available
     * (e.g., finger/mouse input or styluses without pressure data).
     */
    private fun pencilOpacityBehavior(): BrushBehavior {
        val stylusPressure = ToolTypeFilterNode(
            enabledToolTypes = setOf(InputToolType.STYLUS),
            input = DampingNode(
                dampingSource = ProgressDomain.TIME_IN_SECONDS,
                dampingGap = 0.06f,
                input = SourceNode(
                    source = SourceNode.Source.NORMALIZED_PRESSURE,
                    sourceValueRangeStart = 0.05f,
                    sourceValueRangeEnd = 0.92f,
                    sourceOutOfRangeBehavior = OutOfRange.CLAMP
                )
            )
        )
        val invertedSpeed = InterpolationNode(
            interpolation = InterpolationNode.Interpolation.LERP,
            paramInput = DampingNode(
                dampingSource = ProgressDomain.TIME_IN_SECONDS,
                dampingGap = 0.08f,
                input = SourceNode(
                    source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                    sourceValueRangeStart = 0f,
                    sourceValueRangeEnd = 16f,
                    sourceOutOfRangeBehavior = OutOfRange.CLAMP
                )
            ),
            startInput = ConstantNode(1f),
            endInput = ConstantNode(0f)
        )
        return BrushBehavior(
            terminalNode = TargetNode(
                target = TargetNode.Target.OPACITY_MULTIPLIER,
                targetModifierRangeStart = 0.25f,
                targetModifierRangeEnd = 1.0f,
                input = BinaryOpNode(
                    operation = BinaryOpNode.BinaryOp.OR_ELSE,
                    firstInput = stylusPressure,
                    secondInput = invertedSpeed
                )
            )
        )
    }

    private fun pencilCoat(
        scale: Float,
        baseOpacity: Float,
        textureId: String,
        tileSize: Float,
        offsetX: Float,
        offsetY: Float
    ): BrushCoat = BrushCoat(
        tip = BrushTip(
            scaleX = scale,
            scaleY = scale,
            cornerRounding = 1.0f,
            behaviors = listOf(
                directBehavior(
                    source = SourceNode.Source.DISTANCE_TRAVELED_IN_MULTIPLES_OF_BRUSH_SIZE,
                    sourceStart = 0f,
                    sourceEnd = 1.4f,
                    target = TargetNode.Target.SIZE_MULTIPLIER,
                    targetStart = 0.84f,
                    targetEnd = 1.0f
                ),
                directBehavior(
                    source = SourceNode.Source.DISTANCE_REMAINING_IN_MULTIPLES_OF_BRUSH_SIZE,
                    sourceStart = 0f,
                    sourceEnd = 1.4f,
                    target = TargetNode.Target.SIZE_MULTIPLIER,
                    targetStart = 0.80f,
                    targetEnd = 1.0f
                ),
                pencilOpacityBehavior()
            )
        ),
        paint = BrushPaint(
            // SelfOverlap.ANY is required so CanvasMeshRenderer renders per-vertex OPACITY_MULTIPLIER
            // (pressure/speed shading) on Android 14+. Continuous circular ribbon (zero particle gap,
            // zero lateral noise jitter) eliminates stamp-overlap dots along the stroke.
            selfOverlap = SelfOverlap.ANY,
            colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(baseOpacity)),
            textureLayers = listOf(
                BrushPaint.TilingTexture(
                    clientTextureId = textureId,
                    sizeX = tileSize,
                    sizeY = tileSize,
                    offsetX = offsetX,
                    offsetY = offsetY,
                    origin = BrushPaint.TilingTexture.Origin.STROKE_SPACE_ORIGIN,
                    sizeUnit = BrushPaint.TextureLayer.SizeUnit.STROKE_COORDINATES,
                    wrapX = BrushPaint.TextureLayer.Wrap.REPEAT,
                    wrapY = BrushPaint.TextureLayer.Wrap.REPEAT,
                    blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                )
            )
        )
    )

    private fun buildPencilTexturedFamily(
        tileSize: Float,
        offsetX: Float = 0f,
        offsetY: Float = 0f
    ): BrushFamily = BrushFamily(
        coats = listOf(
            // Coat 0: Outer soft feathered mist catching only the tallest paper ridges
            pencilCoat(
                scale = 1.28f,
                baseOpacity = 0.32f,
                textureId = CustomBrushTextureStore.TEX_PENCIL_EDGE,
                tileSize = tileSize,
                offsetX = offsetX,
                offsetY = offsetY
            ),
            // Coat 1: Soft mid feather transition locked to the same paper tooth
            pencilCoat(
                scale = 1.06f,
                baseOpacity = 0.46f,
                textureId = CustomBrushTextureStore.TEX_PENCIL_TOOTH,
                tileSize = tileSize,
                offsetX = offsetX,
                offsetY = offsetY
            ),
            // Coat 2: Rich grainy core preserving fine white paper pores even at heavy pressure
            pencilCoat(
                scale = 0.84f,
                baseOpacity = 0.88f,
                textureId = CustomBrushTextureStore.TEX_PENCIL_TOOTH,
                tileSize = tileSize,
                offsetX = offsetX,
                offsetY = offsetY
            )
        ),
        inputModel = BrushFamily.InputModel.SlidingWindowModel(
            windowDurationMillis = 20L,
            upsamplingFrequencyHz = 180
        )
    )

    // 8. Soft Grainy Pencil — fine page-fixed paper tooth, soft feathered edges, rounded ends, pressure/speed opacity
    val pencilTexturedFamily: BrushFamily by lazy {
        buildPencilTexturedFamily(tileSize = PENCIL_TILE_SIZE_PAGE_PX)
    }

    val pencilSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(scaleX = 0.94f, scaleY = 1.0f, cornerRounding = 1.0f),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.86f))
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 30L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 9. Soft Pastel / Chalk Pencil — engineered directly from the user's purple reference screenshot!
    val pastelFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                // Outer airy feathered dust bloom
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.40f,
                        scaleY = 1.42f,
                        cornerRounding = 1.0f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 14f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 1.0f,
                                targetEnd = 0.36f,
                                dampingSeconds = 0.18f
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.30f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_SOFT_HALO,
                                sizeX = 1.85f,
                                sizeY = 1.85f,
                                sizeUnit = BrushPaint.TextureLayer.SizeUnit.BRUSH_SIZE,
                                blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                            )
                        )
                    )
                ),
                // Rich powdery stippled velvet center
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.96f,
                        scaleY = 1.02f,
                        cornerRounding = 1.0f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 16f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 1.0f,
                                targetEnd = 0.48f,
                                dampingSeconds = 0.15f
                            ),
                            smoothedBehavior(
                                source = SourceNode.Source.NORMALIZED_PRESSURE,
                                sourceStart = 0f,
                                sourceEnd = 1f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 0.40f,
                                targetEnd = 1.0f,
                                dampingSeconds = 0.10f
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.88f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_PENCIL_GRAIN,
                                sizeX = 1.6f,
                                sizeY = 1.6f,
                                sizeUnit = BrushPaint.TextureLayer.SizeUnit.BRUSH_SIZE,
                                blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                            )
                        )
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 34L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val pastelSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(scaleX = 1.32f, scaleY = 1.32f, cornerRounding = 1.0f),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.24f))
                    )
                ),
                BrushCoat(
                    tip = BrushTip(scaleX = 0.94f, scaleY = 0.94f, cornerRounding = 1.0f),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.82f))
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 34L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 10. 2B Sketch Pencil — wide angled shading lead with feathered outer coat
    val sketchPencilFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.66f,
                        scaleY = 0.78f,
                        cornerRounding = 0.65f,
                        rotationDegrees = 32f
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.24f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_SOFT_HALO,
                                sizeX = 1.9f,
                                sizeY = 1.9f,
                                sizeUnit = BrushPaint.TextureLayer.SizeUnit.BRUSH_SIZE,
                                blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                            )
                        )
                    )
                ),
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.48f,
                        scaleY = 0.58f,
                        cornerRounding = 0.45f,
                        rotationDegrees = 32f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.TILT_IN_RADIANS,
                                sourceStart = 0f,
                                sourceEnd = (Math.PI / 2).toFloat(),
                                target = TargetNode.Target.WIDTH_MULTIPLIER,
                                targetStart = 1.0f,
                                targetEnd = 2.4f,
                                dampingSeconds = 0.12f
                            ),
                            smoothedBehavior(
                                source = SourceNode.Source.NORMALIZED_PRESSURE,
                                sourceStart = 0f,
                                sourceEnd = 1f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 0.35f,
                                targetEnd = 0.95f,
                                dampingSeconds = 0.10f
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.78f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_SKETCH_TOOTH,
                                sizeX = 1.75f,
                                sizeY = 1.75f,
                                sizeUnit = BrushPaint.TextureLayer.SizeUnit.BRUSH_SIZE,
                                blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                            )
                        )
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 28L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val sketchPencilSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.48f,
                        scaleY = 0.58f,
                        cornerRounding = 0.45f,
                        rotationDegrees = 32f
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.78f))
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 28L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 11. Crayon — smooth organic wax grain (no harsh square cutouts or jitter)
    val crayonFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.12f,
                        scaleY = 0.98f,
                        cornerRounding = 0.78f,
                        behaviors = listOf(
                            noiseBehavior(
                                target = TargetNode.Target.POSITION_OFFSET_LATERAL_IN_MULTIPLES_OF_BRUSH_SIZE,
                                targetStart = -0.055f,
                                targetEnd = 0.055f,
                                basePeriodCm = 0.28f,
                                seed = 201
                            ),
                            noiseBehavior(
                                target = TargetNode.Target.SLANT_OFFSET_IN_RADIANS,
                                targetStart = -0.14f,
                                targetEnd = 0.14f,
                                basePeriodCm = 0.30f,
                                seed = 307
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.90f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_CRAYON_WAX,
                                sizeX = 2.0f,
                                sizeY = 2.0f,
                                sizeUnit = BrushPaint.TextureLayer.SizeUnit.BRUSH_SIZE,
                                blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                            )
                        )
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 26L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val crayonSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(scaleX = 1.12f, scaleY = 0.98f, cornerRounding = 0.78f),
                    paint = BrushPaint(selfOverlap = SelfOverlap.DISCARD)
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 26L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 12. Charcoal — wide powdery dusty stick with soft outer edge halo
    val charcoalFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.56f,
                        scaleY = 0.90f,
                        cornerRounding = 0.70f,
                        rotationDegrees = 20f
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.26f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_SOFT_HALO,
                                sizeX = 2.2f,
                                sizeY = 2.2f,
                                sizeUnit = BrushPaint.TextureLayer.SizeUnit.BRUSH_SIZE,
                                blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                            )
                        )
                    )
                ),
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.34f,
                        scaleY = 0.72f,
                        cornerRounding = 0.50f,
                        rotationDegrees = 20f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 12f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 0.96f,
                                targetEnd = 0.44f,
                                dampingSeconds = 0.16f
                            ),
                            noiseBehavior(
                                target = TargetNode.Target.POSITION_OFFSET_LATERAL_IN_MULTIPLES_OF_BRUSH_SIZE,
                                targetStart = -0.06f,
                                targetEnd = 0.06f,
                                basePeriodCm = 0.30f,
                                seed = 419
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.76f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_CHARCOAL_DUST,
                                sizeX = 2.1f,
                                sizeY = 2.1f,
                                sizeUnit = BrushPaint.TextureLayer.SizeUnit.BRUSH_SIZE,
                                blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                            )
                        )
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 28L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val charcoalSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(scaleX = 1.34f, scaleY = 0.72f, cornerRounding = 0.50f, rotationDegrees = 20f),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.74f))
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 28L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 13. Brush Pen
    val brushTexturedFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.56f,
                        scaleY = 1.42f,
                        cornerRounding = 1.0f,
                        rotationDegrees = 18f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 10f,
                                target = TargetNode.Target.SIZE_MULTIPLIER,
                                targetStart = 1.48f,
                                targetEnd = 0.36f,
                                dampingSeconds = 0.14f
                            ),
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 14f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 1.0f,
                                targetEnd = 0.48f,
                                dampingSeconds = 0.18f
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.88f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_BRUSH_WASH,
                                sizeX = 2.0f,
                                sizeY = 2.0f,
                                sizeUnit = BrushPaint.TextureLayer.SizeUnit.BRUSH_SIZE,
                                blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                            )
                        )
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 36L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val brushSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.56f,
                        scaleY = 1.42f,
                        cornerRounding = 1.0f,
                        rotationDegrees = 18f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 10f,
                                target = TargetNode.Target.SIZE_MULTIPLIER,
                                targetStart = 1.48f,
                                targetEnd = 0.36f,
                                dampingSeconds = 0.14f
                            )
                        )
                    ),
                    paint = BrushPaint(selfOverlap = SelfOverlap.DISCARD)
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 36L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 14. Watercolor
    val watercolorFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.42f,
                        scaleY = 1.42f,
                        cornerRounding = 1.0f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 9f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 0.95f,
                                targetEnd = 0.25f,
                                dampingSeconds = 0.26f
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.24f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_BRUSH_WASH,
                                sizeX = 2.6f,
                                sizeY = 2.6f,
                                sizeUnit = BrushPaint.TextureLayer.SizeUnit.BRUSH_SIZE,
                                blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                            )
                        )
                    )
                ),
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.96f,
                        scaleY = 1.06f,
                        cornerRounding = 1.0f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 10f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 1.0f,
                                targetEnd = 0.32f,
                                dampingSeconds = 0.22f
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.58f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_BRUSH_WASH,
                                sizeX = 1.8f,
                                sizeY = 1.8f,
                                sizeUnit = BrushPaint.TextureLayer.SizeUnit.BRUSH_SIZE,
                                blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                            )
                        )
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 38L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val watercolorSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(scaleX = 1.42f, scaleY = 1.42f, cornerRounding = 1.0f),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.22f))
                    )
                ),
                BrushCoat(
                    tip = BrushTip(scaleX = 0.96f, scaleY = 1.06f, cornerRounding = 1.0f),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.62f))
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 38L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 15. Neon Glow
    val neonFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(scaleX = 2.15f, scaleY = 2.15f, cornerRounding = 1.0f),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.26f))
                    )
                ),
                BrushCoat(
                    tip = BrushTip(scaleX = 0.62f, scaleY = 0.62f, cornerRounding = 1.0f),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.DISCARD,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(1.0f))
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 26L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // Highlighter: wide, see-through, crisp flat tip with zero self-overlap blobs
    val highlighterFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.32f,
                        scaleY = 1.75f,
                        cornerRounding = 0.08f,
                        rotationDegrees = 0f
                    ),
                    paint = BrushPaint(selfOverlap = SelfOverlap.DISCARD)
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 22L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    private val legacyHighlighter: BrushFamily by lazy { StockBrushes.highlighter() }

    val familyToKey: Map<BrushFamily, String> by lazy {
        mapOf(
            fountainFamily to KEY_FOUNTAIN,
            calligraphyFamily to KEY_CALLIGRAPHY,
            ballpointFamily to KEY_BALLPOINT,
            gelFamily to KEY_GEL,
            finelinerFamily to KEY_FINELINER,
            markerFamily to KEY_MARKER,
            markerSoftFamily to KEY_MARKER_SOFT,
            dashedFamily to KEY_DASHED,
            pencilTexturedFamily to KEY_PENCIL,
            pencilSolidFamily to KEY_PENCIL_SOLID,
            pastelFamily to KEY_PASTEL,
            pastelSolidFamily to KEY_PASTEL_SOLID,
            sketchPencilFamily to KEY_SKETCH_PENCIL,
            sketchPencilSolidFamily to KEY_SKETCH_PENCIL_SOLID,
            crayonFamily to KEY_CRAYON,
            crayonSolidFamily to KEY_CRAYON_SOLID,
            charcoalFamily to KEY_CHARCOAL,
            charcoalSolidFamily to KEY_CHARCOAL_SOLID,
            brushTexturedFamily to KEY_BRUSH,
            brushSolidFamily to KEY_BRUSH_SOLID,
            watercolorFamily to KEY_WATERCOLOR,
            watercolorSolidFamily to KEY_WATERCOLOR_SOLID,
            neonFamily to KEY_NEON,
            highlighterFamily to KEY_HIGHLIGHTER,
            StockBrushes.pressurePen() to "pressure_pen",
            StockBrushes.marker() to "marker",
            legacyHighlighter to "highlighter"
        )
    }

    val keyToFamily: Map<String, BrushFamily> by lazy {
        familyToKey.entries.associate { (family, key) -> key to family }
    }

    fun isHighlighterFamily(family: BrushFamily): Boolean =
        family == highlighterFamily || family == legacyHighlighter

    fun familyFor(penStyle: PenStyle, texture: StrokeTexture, isHighlighter: Boolean): BrushFamily = when {
        isHighlighter -> highlighterFamily
        penStyle == PenStyle.FOUNTAIN -> fountainFamily
        penStyle == PenStyle.CALLIGRAPHY -> calligraphyFamily
        penStyle == PenStyle.BALLPOINT -> ballpointFamily
        penStyle == PenStyle.GEL -> gelFamily
        penStyle == PenStyle.FINELINER -> finelinerFamily
        penStyle == PenStyle.MARKER -> if (texture == StrokeTexture.SOFT) markerSoftFamily else markerFamily
        penStyle == PenStyle.DASHED -> dashedFamily
        penStyle == PenStyle.PENCIL -> if (texture == StrokeTexture.SOFT) pencilTexturedFamily else pencilSolidFamily
        penStyle == PenStyle.PASTEL -> if (texture == StrokeTexture.SOFT) pastelFamily else pastelSolidFamily
        penStyle == PenStyle.SKETCH_PENCIL -> if (texture == StrokeTexture.SOFT) sketchPencilFamily else sketchPencilSolidFamily
        penStyle == PenStyle.CRAYON -> if (texture == StrokeTexture.SOFT) crayonFamily else crayonSolidFamily
        penStyle == PenStyle.CHARCOAL -> if (texture == StrokeTexture.SOFT) charcoalFamily else charcoalSolidFamily
        penStyle == PenStyle.BRUSH -> if (texture == StrokeTexture.SOFT) brushTexturedFamily else brushSolidFamily
        penStyle == PenStyle.WATERCOLOR -> if (texture == StrokeTexture.SOFT) watercolorFamily else watercolorSolidFamily
        penStyle == PenStyle.NEON -> neonFamily
        else -> fountainFamily
    }

    fun buildBrush(state: NotesUiState): Brush {
        val isHighlighter = state.activeTool == DrawingTool.HIGHLIGHTER
        val family = familyFor(state.activePenStyle, state.strokeTexture, isHighlighter)
        val baseColor = if (isHighlighter) state.highlighterColor else state.selectedColor
        val opacityPct = if (isHighlighter) state.highlighterOpacity else state.penOpacity
        val alpha = (opacityPct / 100f).coerceIn(0.1f, 1f)
        val rawSize = if (isHighlighter) {
            10f + (state.highlighterThickness / 100f) * 34f
        } else {
            when (state.activePenStyle) {
                PenStyle.FOUNTAIN -> 3.0f + state.penThickness * 0.24f
                PenStyle.CALLIGRAPHY -> 4.5f + state.penThickness * 0.30f
                PenStyle.BALLPOINT -> 1.8f + state.penThickness * 0.13f
                PenStyle.GEL -> 2.8f + state.penThickness * 0.20f
                PenStyle.FINELINER -> 1.5f + state.penThickness * 0.08f
                PenStyle.MARKER -> 6.5f + state.penThickness * 0.34f
                PenStyle.DASHED -> 2.4f + state.penThickness * 0.18f
                PenStyle.PENCIL -> 3.8f + state.penThickness * 0.32f
                PenStyle.PASTEL -> 6.5f + state.penThickness * 0.48f
                PenStyle.SKETCH_PENCIL -> 5.0f + state.penThickness * 0.38f
                PenStyle.CRAYON -> 5.5f + state.penThickness * 0.40f
                PenStyle.CHARCOAL -> 7.0f + state.penThickness * 0.46f
                PenStyle.BRUSH -> 5.0f + state.penThickness * 0.44f
                PenStyle.WATERCOLOR -> 9.0f + state.penThickness * 0.56f
                PenStyle.NEON -> 5.0f + state.penThickness * 0.34f
            }
        }
        val safeSize = rawSize.coerceAtLeast(1.5f)
        val epsilon = (safeSize * 0.02f).coerceIn(0.05f, 0.2f).coerceAtMost(safeSize)
        return Brush.createWithComposeColor(
            family = family,
            color = baseColor.copy(alpha = alpha),
            size = safeSize,
            epsilon = epsilon
        )
    }

    /**
     * Translates all input points of a finished Stroke by (dx, dy) so strokes drawn
     * in continuous document coordinates are saved cleanly in page-local coordinates.
     */
    fun offsetStroke(stroke: Stroke, dx: Float, dy: Float): Stroke {
        if (abs(dx) < 0.001f && abs(dy) < 0.001f) return stroke
        val src = stroke.inputs
        if (src.size == 0) return stroke
        val scratch = StrokeInput()
        val dst = MutableStrokeInputBatch()
        for (i in 0 until src.size) {
            src.populate(i, scratch)
            dst.add(
                type = scratch.toolType,
                x = scratch.x + dx,
                y = scratch.y + dy,
                elapsedTimeMillis = scratch.elapsedTimeMillis,
                pressure = scratch.pressure,
                tiltRadians = scratch.tiltRadians,
                orientationRadians = scratch.orientationRadians
            )
        }
        return Stroke(brush = stroke.brush, inputs = dst)
    }

    /**
     * Scales a brush's size for the current zoom level so wet ink rendered on an
     * IDENTITY InProgressStrokes layer matches zoomed dry ink thickness and size-relative
     * tapers/speeds 1:1 while preserving 0f < epsilon <= size.
     * For Pencil, also scales and offsets the page-fixed paper-tooth tiling texture so the
     * live stroke's grain matches saved page-space strokes pixel-for-pixel.
     */
    fun scaleBrushForZoom(
        brush: Brush,
        zoom: Float,
        panX: Float = 0f,
        panY: Float = 0f,
        pageTopDocY: Float = 0f
    ): Brush {
        val safeZoom = zoom.coerceIn(0.25f, 5f)
        val isIdentityScale = abs(safeZoom - 1f) < 0.001f
        val isPencil = brush.family == pencilTexturedFamily
        if (!isPencil && isIdentityScale) return brush

        val scaledSize = if (isIdentityScale) brush.size else (brush.size * safeZoom).coerceAtLeast(0.05f)
        val scaledEps = if (isIdentityScale) brush.epsilon else (scaledSize * 0.02f).coerceIn(0.01f, 0.2f).coerceAtMost(scaledSize)

        if (isPencil) {
            val screenTile = PENCIL_TILE_SIZE_PAGE_PX * safeZoom
            val offX = positiveMod(-panX / screenTile, 1f)
            val offY = positiveMod(-(panY / screenTile + pageTopDocY / PENCIL_TILE_SIZE_PAGE_PX), 1f)
            val zeroOffX = minOf(offX, 1f - offX) < 0.001f
            val zeroOffY = minOf(offY, 1f - offY) < 0.001f
            if (isIdentityScale && zeroOffX && zeroOffY) return brush
            val wetFamily = buildPencilTexturedFamily(
                tileSize = screenTile,
                offsetX = offX,
                offsetY = offY
            )
            registerWetPencilFamily(wetFamily)
            return brush.copy(family = wetFamily, size = scaledSize, epsilon = scaledEps)
        }

        return brush.copy(size = scaledSize, epsilon = scaledEps)
    }

    /** Computes the vertical center of a stroke directly from its raw input points. */
    fun strokeCenterY(stroke: Stroke): Float {
        val src = stroke.inputs
        if (src.size == 0) {
            val box = stroke.shape.computeBoundingBox()
            return if (box != null) (box.yMin + box.yMax) * 0.5f else 0f
        }
        val scratch = StrokeInput()
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for (i in 0 until src.size) {
            src.populate(i, scratch)
            if (scratch.y < minY) minY = scratch.y
            if (scratch.y > maxY) maxY = scratch.y
        }
        return if (minY.isFinite() && maxY.isFinite()) (minY + maxY) * 0.5f else 0f
    }

    /**
     * Converts a finished stroke captured in raw screen pixels (IDENTITY InProgressStrokes)
     * into page-local coordinates using explicit scalar inverse math:
     *   pageX = (screenX - panX) / zoom
     *   pageY = (screenY - panY) / zoom - pageTopDocY
     * Also restores brush size (and canonical Pencil family) back into page space.
     */
    fun transformScreenStrokeToPage(
        stroke: Stroke,
        zoom: Float,
        panX: Float,
        panY: Float,
        pageTopDocY: Float = 0f
    ): Stroke? {
        val src = stroke.inputs
        if (src.size == 0) return null
        val safeZoom = zoom.coerceIn(0.25f, 5f)
        val canonicalFamily = if (isWetPencilFamily(stroke.brush.family)) pencilTexturedFamily else stroke.brush.family
        val familyChanged = canonicalFamily !== stroke.brush.family
        val isIdentityScale = abs(safeZoom - 1f) < 0.001f
        val isIdentity = isIdentityScale &&
            abs(panX) < 0.001f &&
            abs(panY) < 0.001f &&
            abs(pageTopDocY) < 0.001f

        val pageBrush = if (isIdentityScale) {
            if (familyChanged) stroke.brush.copy(family = canonicalFamily) else stroke.brush
        } else {
            val pageSize = (stroke.brush.size / safeZoom).coerceAtLeast(0.05f)
            val pageEps = (pageSize * 0.02f).coerceIn(0.01f, 0.2f).coerceAtMost(pageSize)
            stroke.brush.copy(family = canonicalFamily, size = pageSize, epsilon = pageEps)
        }

        if (isIdentity) {
            return if (familyChanged) Stroke(brush = pageBrush, inputs = src) else stroke
        }

        val scratch = StrokeInput()
        val dst = MutableStrokeInputBatch()
        for (i in 0 until src.size) {
            src.populate(i, scratch)
            dst.add(
                type = scratch.toolType,
                x = (scratch.x - panX) / safeZoom,
                y = (scratch.y - panY) / safeZoom - pageTopDocY,
                elapsedTimeMillis = scratch.elapsedTimeMillis,
                pressure = scratch.pressure,
                tiltRadians = scratch.tiltRadians,
                orientationRadians = scratch.orientationRadians
            )
        }
        return Stroke(brush = pageBrush, inputs = dst)
    }

    data class PenTestSpec(
        val pageIndex: Int,
        val yFraction: Float,
        val label: String,
        val brushFamily: BrushFamily,
        val color: Color,
        val size: Float,
        val alpha: Float = 1f,
        val usePressureWave: Boolean = true
    )

    /** Ordered showcase rows for the built-in Pen Style Test Page (page 0 + page 1). */
    fun penTestSpecs(): List<PenTestSpec> = listOf(
        // Page 0: Core 4 requested styles + Pens
        PenTestSpec(0, 0.095f, "Fountain Pen (Default) — pressure + speed taper", fountainFamily, Color(0xFF132B3A), 12f),
        PenTestSpec(0, 0.185f, "Ball Pen — uniform width, rounded ends", ballpointFamily, Color(0xFF1D4ED8), 8f, usePressureWave = false),
        PenTestSpec(0, 0.275f, "Pencil — fine page-fixed grain, pressure/speed opacity", pencilTexturedFamily, Color(0xFF334155), 14f, alpha = 0.85f),
        PenTestSpec(0, 0.365f, "Highlighter — wide, see-through, flat tip", highlighterFamily, Color(0xFFFACC15), 34f, alpha = 0.36f, usePressureWave = false),
        PenTestSpec(0, 0.465f, "Calligraphy — flat 42° chisel nib", calligraphyFamily, Color(0xFF7C3AED), 14f),
        PenTestSpec(0, 0.555f, "Gel Pen — silky smooth rollerball", gelFamily, Color(0xFF0F766E), 10f),
        PenTestSpec(0, 0.645f, "Fineliner — ultra-fine technical line", finelinerFamily, Color(0xFF334155), 5f, usePressureWave = false),
        PenTestSpec(0, 0.735f, "Marker — broad felt chisel", markerFamily, Color(0xFF0284C7), 20f, usePressureWave = false),
        PenTestSpec(0, 0.825f, "Dashed — diagram dashed line", dashedFamily, Color(0xFF6D28D9), 9f, usePressureWave = false),
        // Page 1: Pencils & Art
        PenTestSpec(1, 0.115f, "Soft Pastel — feathered chalk mist", pastelFamily, Color(0xFF9333EA), 24f, alpha = 0.88f),
        PenTestSpec(1, 0.225f, "2B Sketch — wide shading lead", sketchPencilFamily, Color(0xFF475569), 18f, alpha = 0.80f),
        PenTestSpec(1, 0.335f, "Crayon — smooth organic wax", crayonFamily, Color(0xFFEA580C), 20f, alpha = 0.90f),
        PenTestSpec(1, 0.445f, "Charcoal — smudged dusty stick", charcoalFamily, Color(0xFF1F2937), 22f, alpha = 0.82f),
        PenTestSpec(1, 0.555f, "Brush — expressive bristle", brushTexturedFamily, Color(0xFF059669), 20f, alpha = 0.90f),
        PenTestSpec(1, 0.665f, "Watercolor — soft wet-edge wash", watercolorFamily, Color(0xFF06B6D4), 28f, alpha = 0.74f),
        PenTestSpec(1, 0.775f, "Neon Glow — two-coat glow aura", neonFamily, Color(0xFFEC4899), 18f, usePressureWave = false)
    )

    /** Builds real Jetpack Ink Stroke samples across pages 0 and 1 for the Pen Style Test Page. */
    fun buildPenTestPageStrokes(pageWidthPx: Float = 1080f): Map<Int, List<Stroke>> {
        val pageHeightPx = pageWidthPx / 0.707f
        val startX = pageWidthPx * 0.08f
        val endX = pageWidthPx * 0.92f
        val spanX = endX - startX
        val ampY = pageHeightPx * 0.017f
        val byPage = mutableMapOf<Int, MutableList<Stroke>>()

        penTestSpecs().forEach { spec ->
            val centerY = pageHeightPx * spec.yFraction
            val steps = 64
            val batch = MutableStrokeInputBatch()
            var elapsedMs = 0L
            for (i in 0..steps) {
                val t = i.toFloat() / steps
                val x = startX + spanX * t
                val y = centerY + sin(t * 2.0 * PI).toFloat() * ampY
                val pressure = if (spec.usePressureWave) {
                    (0.18f + 0.78f * sin(t * PI).toFloat()).coerceIn(0.08f, 0.98f)
                } else {
                    0.55f
                }
                // Faster near the ends, slower at middle peak so speed-sensitive nibs taper nicely
                val dt = if (spec.usePressureWave) {
                    (6L + (14f * sin(t * PI)).toLong())
                } else {
                    12L
                }
                elapsedMs += dt
                val tilt = (0.25f + 0.15f * cos(t * PI).toFloat())
                batch.add(
                    type = InputToolType.STYLUS,
                    x = x,
                    y = y,
                    elapsedTimeMillis = elapsedMs,
                    pressure = pressure,
                    tiltRadians = tilt,
                    orientationRadians = 0.6f
                )
            }
            val eps = (spec.size * 0.02f).coerceIn(0.05f, 0.2f).coerceAtMost(spec.size)
            val brush = Brush.createWithComposeColor(
                family = spec.brushFamily,
                color = spec.color.copy(alpha = spec.alpha),
                size = spec.size,
                epsilon = eps
            )
            val stroke = Stroke(brush = brush, inputs = batch)
            byPage.getOrPut(spec.pageIndex) { mutableListOf() }.add(stroke)
        }
        return byPage
    }
}
