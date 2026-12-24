package com.mynotes.app.ui

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.ink.brush.Brush
import androidx.ink.brush.BrushBehavior
import androidx.ink.brush.BrushCoat
import androidx.ink.brush.BrushFamily
import androidx.ink.brush.BrushPaint
import androidx.ink.brush.BrushTip
import androidx.ink.brush.SelfOverlap
import androidx.ink.brush.StockBrushes
import androidx.ink.brush.TextureBitmapStore
import androidx.ink.brush.behavior.DampingNode
import androidx.ink.brush.behavior.NoiseNode
import androidx.ink.brush.behavior.OutOfRange
import androidx.ink.brush.behavior.ProgressDomain
import androidx.ink.brush.behavior.SourceNode
import androidx.ink.brush.behavior.TargetNode
import androidx.ink.brush.compose.createWithComposeColor
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

/**
 * Generates and caches seamless procedural grain textures in memory for custom
 * Jetpack Ink brushes (graphite pencil tooth, coarse 2B sketch tooth, wax crayon,
 * dusty charcoal, and bristle wash) — zero external PNGs needed.
 */
class CustomBrushTextureStore : TextureBitmapStore {

    private val textures: Map<String, Bitmap> by lazy {
        mapOf(
            TEX_PENCIL_GRAIN to createPencilGrainBitmap(256),
            TEX_SKETCH_TOOTH to createSketchToothBitmap(256),
            TEX_CRAYON_WAX to createCrayonWaxBitmap(256),
            TEX_CHARCOAL_DUST to createCharcoalDustBitmap(256),
            TEX_BRUSH_WASH to createBrushWashBitmap(256)
        )
    }

    override operator fun get(clientTextureId: String): Bitmap? = textures[clientTextureId]

    private fun createPencilGrainBitmap(size: Int): Bitmap {
        val pixels = IntArray(size * size)
        val rng = Random(202612)
        // Fine graphite tooth with subtle directional sheen
        for (y in 0 until size) {
            val rowWave = ((y * 13) % size) / size.toFloat()
            val rowStreak = 0.86f + 0.14f * abs(rowWave * 2f - 1f)
            for (x in 0 until size) {
                val n1 = rng.nextFloat()
                val n2 = rng.nextFloat()
                val alpha = when {
                    n1 < 0.22f -> 0.12f + n2 * 0.22f
                    n1 < 0.45f -> 0.45f + n2 * 0.28f
                    else -> (0.76f + n2 * 0.24f) * rowStreak
                }.coerceIn(0f, 1f)
                pixels[y * size + x] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    private fun createSketchToothBitmap(size: Int): Bitmap {
        val pixels = IntArray(size * size)
        val rng = Random(515022)
        // Diagonal cold-press paper hatching grain for 2B shading pencil
        for (y in 0 until size) {
            for (x in 0 until size) {
                val diag = abs(sin((x * 0.19 + y * 0.13))).toFloat()
                val grain = rng.nextFloat()
                val alpha = when {
                    diag < 0.30f && grain < 0.65f -> 0.10f + grain * 0.22f
                    grain < 0.28f -> 0.24f + grain * 0.35f
                    else -> 0.58f + diag * 0.32f + (grain * 0.10f)
                }.coerceIn(0f, 1f)
                pixels[y * size + x] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    private fun createCrayonWaxBitmap(size: Int): Bitmap {
        val pixels = IntArray(size * size)
        val rng = Random(778899)
        // Coarse waxy clusters with crisp white paper dropouts — unmistakable crayon look
        val coarseGrid = 64
        val coarse = FloatArray(coarseGrid * coarseGrid) { rng.nextFloat() }
        for (y in 0 until size) {
            val gy = (y / 4) % coarseGrid
            for (x in 0 until size) {
                val gx = (x / 4) % coarseGrid
                val lump = coarse[gy * coarseGrid + gx]
                val speck = rng.nextFloat()
                val combined = lump * 0.65f + speck * 0.35f
                val alpha = when {
                    combined < 0.36f -> 0.04f
                    combined < 0.54f -> 0.34f + speck * 0.28f
                    else -> 0.88f + speck * 0.12f
                }.coerceIn(0f, 1f)
                pixels[y * size + x] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    private fun createCharcoalDustBitmap(size: Int): Bitmap {
        val pixels = IntArray(size * size)
        val rng = Random(314159)
        // Powdery mottled charcoal dust with dry streaks across the stick width
        for (y in 0 until size) {
            val band = 0.72f + 0.28f * abs(sin(y * 0.11)).toFloat()
            for (x in 0 until size) {
                val n = rng.nextFloat()
                val m = rng.nextFloat()
                val wave = 0.55f + 0.45f * abs(sin(x * 0.09 + y * 0.05)).toFloat()
                val alpha = when {
                    n < 0.30f -> 0.05f + m * 0.15f
                    n < 0.58f -> (0.30f + m * 0.32f) * band
                    else -> (0.68f + m * 0.32f) * wave * band
                }.coerceIn(0f, 1f)
                pixels[y * size + x] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    private fun createBrushWashBitmap(size: Int): Bitmap {
        val pixels = IntArray(size * size)
        val rng = Random(991177)
        // Soft longitudinal bristle striations for expressive dry-brush & watercolor feel
        val colStrength = FloatArray(size) { col ->
            val phase = (col % 19) / 19f
            0.62f + 0.38f * abs(phase * 2f - 1f)
        }
        for (y in 0 until size) {
            for (x in 0 until size) {
                val noise = rng.nextFloat()
                val streak = colStrength[x]
                val alpha = (streak * (0.70f + 0.30f * noise)).coerceIn(0.32f, 1f)
                pixels[y * size + x] = AndroidColor.argb((alpha * 255f).toInt(), 255, 255, 255)
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    companion object {
        const val TEX_PENCIL_GRAIN = "pencil-grain"
        const val TEX_SKETCH_TOOTH = "sketch-tooth"
        const val TEX_CRAYON_WAX = "crayon-wax"
        const val TEX_CHARCOAL_DUST = "charcoal-dust"
        const val TEX_BRUSH_WASH = "brush-wash"
    }
}

/**
 * Samsung Notes–inspired Jetpack Ink BrushFamily collection. Every pen, pencil,
 * and art brush draws with a genuinely distinct tip shape, texture, wobble,
 * speed taper, or multi-coat layering — clearly distinguishable even with a finger.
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

    // ─── PENS SECTION ──────────────────────────────────────────────────────────

    // 1. Fountain Pen: crisp elliptical nib + noticeable speed tapering + pressure response
    val fountainFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.52f,
                        scaleY = 1.08f,
                        cornerRounding = 0.6f,
                        rotationDegrees = 35f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 14f,
                                target = TargetNode.Target.SIZE_MULTIPLIER,
                                targetStart = 1.32f,
                                targetEnd = 0.48f,
                                dampingSeconds = 0.09f
                            ),
                            smoothedBehavior(
                                source = SourceNode.Source.NORMALIZED_PRESSURE,
                                sourceStart = 0f,
                                sourceEnd = 1f,
                                target = TargetNode.Target.WIDTH_MULTIPLIER,
                                targetStart = 0.65f,
                                targetEnd = 1.35f,
                                dampingSeconds = 0.08f
                            )
                        )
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

    // 2. Calligraphy Pen: dramatic flat angled chisel ribbon (thick downstroke, razor-thin upstroke)
    val calligraphyFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.20f,
                        scaleY = 1.75f,
                        cornerRounding = 0.06f,
                        rotationDegrees = 42f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.TILT_IN_RADIANS,
                                sourceStart = 0f,
                                sourceEnd = (Math.PI / 2).toFloat(),
                                target = TargetNode.Target.WIDTH_MULTIPLIER,
                                targetStart = 1.0f,
                                targetEnd = 1.85f,
                                dampingSeconds = 0.08f
                            )
                        )
                    ),
                    paint = BrushPaint(selfOverlap = SelfOverlap.DISCARD)
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 18L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 3. Ballpoint Pen: ultra-consistent, crisp, uniform everyday writing line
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
                windowDurationMillis = 12L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 4. Gel Pen: silky-smooth wet rollerball with gentle ink pooling at slow curves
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
                                dampingSeconds = 0.10f
                            ),
                            smoothedBehavior(
                                source = SourceNode.Source.NORMALIZED_PRESSURE,
                                sourceStart = 0f,
                                sourceEnd = 1f,
                                target = TargetNode.Target.SIZE_MULTIPLIER,
                                targetStart = 0.85f,
                                targetEnd = 1.18f,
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

    // 5. Fineliner: ultra-precise rigid technical liner (zero taper, minimal lag)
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
                windowDurationMillis = 9L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 6. Marker: broad angled opaque felt-tip chisel marker
    val markerFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.50f,
                        scaleY = 1.55f,
                        cornerRounding = 0.14f,
                        rotationDegrees = 12f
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

    // 6b. Marker (soft overlapping blend variant)
    val markerSoftFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.50f,
                        scaleY = 1.55f,
                        cornerRounding = 0.14f,
                        rotationDegrees = 12f
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.78f))
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 16L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 7. Dashed Line Pen: crisp dashed strokes for diagrams, borders, and underlines
    val dashedFamily: BrushFamily by lazy { StockBrushes.dashedLine() }

    // ─── PENCILS & ART SECTION ─────────────────────────────────────────────────

    // 8. Classic Graphite Pencil
    val pencilTexturedFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.90f,
                        scaleY = 1.05f,
                        cornerRounding = 0.78f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.TILT_IN_RADIANS,
                                sourceStart = 0f,
                                sourceEnd = (Math.PI / 2).toFloat(),
                                target = TargetNode.Target.WIDTH_MULTIPLIER,
                                targetStart = 1.0f,
                                targetEnd = 2.1f,
                                dampingSeconds = 0.1f
                            ),
                            smoothedBehavior(
                                source = SourceNode.Source.NORMALIZED_PRESSURE,
                                sourceStart = 0f,
                                sourceEnd = 1f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 0.42f,
                                targetEnd = 1.0f,
                                dampingSeconds = 0.08f
                            ),
                            noiseBehavior(
                                target = TargetNode.Target.SLANT_OFFSET_IN_RADIANS,
                                targetStart = -0.22f,
                                targetEnd = 0.22f,
                                basePeriodCm = 0.24f,
                                seed = 42
                            ),
                            noiseBehavior(
                                target = TargetNode.Target.POSITION_OFFSET_LATERAL_IN_MULTIPLES_OF_BRUSH_SIZE,
                                targetStart = -0.09f,
                                targetEnd = 0.09f,
                                basePeriodCm = 0.18f,
                                seed = 77
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.84f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_PENCIL_GRAIN,
                                sizeX = 1.25f,
                                sizeY = 1.25f,
                                sizeUnit = BrushPaint.TextureLayer.SizeUnit.BRUSH_SIZE,
                                blendMode = BrushPaint.TextureLayer.BlendMode.MODULATE
                            )
                        )
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 15L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val pencilSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.90f,
                        scaleY = 1.05f,
                        cornerRounding = 0.78f,
                        behaviors = listOf(
                            noiseBehavior(
                                target = TargetNode.Target.SLANT_OFFSET_IN_RADIANS,
                                targetStart = -0.14f,
                                targetEnd = 0.14f,
                                basePeriodCm = 0.28f,
                                seed = 42
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.86f))
                    )
                )
            )
        )
    }

    // 9. 2B Sketch Pencil: wide flat angled shading lead with coarse diagonal paper tooth
    val sketchPencilFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.50f,
                        scaleY = 0.58f,
                        cornerRounding = 0.28f,
                        rotationDegrees = 32f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.TILT_IN_RADIANS,
                                sourceStart = 0f,
                                sourceEnd = (Math.PI / 2).toFloat(),
                                target = TargetNode.Target.WIDTH_MULTIPLIER,
                                targetStart = 1.0f,
                                targetEnd = 2.4f,
                                dampingSeconds = 0.1f
                            ),
                            smoothedBehavior(
                                source = SourceNode.Source.NORMALIZED_PRESSURE,
                                sourceStart = 0f,
                                sourceEnd = 1f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 0.35f,
                                targetEnd = 0.95f,
                                dampingSeconds = 0.08f
                            ),
                            noiseBehavior(
                                target = TargetNode.Target.SLANT_OFFSET_IN_RADIANS,
                                targetStart = -0.20f,
                                targetEnd = 0.20f,
                                basePeriodCm = 0.26f,
                                seed = 109
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.76f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_SKETCH_TOOTH,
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
                windowDurationMillis = 16L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val sketchPencilSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.50f,
                        scaleY = 0.58f,
                        cornerRounding = 0.28f,
                        rotationDegrees = 32f
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.78f))
                    )
                )
            )
        )
    }

    // 10. Crayon: thick waxy broken-paper texture with organic hand wobble
    val crayonFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.12f,
                        scaleY = 0.96f,
                        cornerRounding = 0.52f,
                        behaviors = listOf(
                            noiseBehavior(
                                target = TargetNode.Target.POSITION_OFFSET_LATERAL_IN_MULTIPLES_OF_BRUSH_SIZE,
                                targetStart = -0.14f,
                                targetEnd = 0.14f,
                                basePeriodCm = 0.16f,
                                seed = 201
                            ),
                            noiseBehavior(
                                target = TargetNode.Target.SLANT_OFFSET_IN_RADIANS,
                                targetStart = -0.26f,
                                targetEnd = 0.26f,
                                basePeriodCm = 0.20f,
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
                windowDurationMillis = 14L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val crayonSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.12f,
                        scaleY = 0.96f,
                        cornerRounding = 0.52f,
                        behaviors = listOf(
                            noiseBehavior(
                                target = TargetNode.Target.POSITION_OFFSET_LATERAL_IN_MULTIPLES_OF_BRUSH_SIZE,
                                targetStart = -0.10f,
                                targetEnd = 0.10f,
                                basePeriodCm = 0.18f,
                                seed = 201
                            )
                        )
                    ),
                    paint = BrushPaint(selfOverlap = SelfOverlap.DISCARD)
                )
            )
        )
    }

    // 11. Charcoal: wide rough stick with dusty texture and heavy organic grit
    val charcoalFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.38f,
                        scaleY = 0.72f,
                        cornerRounding = 0.34f,
                        rotationDegrees = 20f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 12f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 0.95f,
                                targetEnd = 0.42f,
                                dampingSeconds = 0.14f
                            ),
                            noiseBehavior(
                                target = TargetNode.Target.POSITION_OFFSET_LATERAL_IN_MULTIPLES_OF_BRUSH_SIZE,
                                targetStart = -0.18f,
                                targetEnd = 0.18f,
                                basePeriodCm = 0.22f,
                                seed = 419
                            ),
                            noiseBehavior(
                                target = TargetNode.Target.SIZE_MULTIPLIER,
                                targetStart = 0.84f,
                                targetEnd = 1.20f,
                                basePeriodCm = 0.28f,
                                seed = 523
                            )
                        )
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.76f)),
                        textureLayers = listOf(
                            BrushPaint.TilingTexture(
                                clientTextureId = CustomBrushTextureStore.TEX_CHARCOAL_DUST,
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
                windowDurationMillis = 18L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val charcoalSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.38f,
                        scaleY = 0.72f,
                        cornerRounding = 0.34f,
                        rotationDegrees = 20f
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.72f))
                    )
                )
            )
        )
    }

    // 12. Brush Pen: broad expressive strokes with strong speed-to-size & dry-brush opacity fade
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
                                targetEnd = 0.34f,
                                dampingSeconds = 0.12f
                            ),
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 14f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 1.0f,
                                targetEnd = 0.48f,
                                dampingSeconds = 0.16f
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
                windowDurationMillis = 26L,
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
                                targetEnd = 0.34f,
                                dampingSeconds = 0.12f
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

    // 13. Watercolor: two-coat soft wet-edge bleed wash with speed-to-opacity pooling
    val watercolorFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                // Coat 0: Wider translucent wet bleed halo underneath
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 1.38f,
                        scaleY = 1.38f,
                        cornerRounding = 1.0f,
                        behaviors = listOf(
                            smoothedBehavior(
                                source = SourceNode.Source.SPEED_IN_MULTIPLES_OF_BRUSH_SIZE_PER_SECOND,
                                sourceStart = 0f,
                                sourceEnd = 9f,
                                target = TargetNode.Target.OPACITY_MULTIPLIER,
                                targetStart = 0.95f,
                                targetEnd = 0.25f,
                                dampingSeconds = 0.25f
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
                // Coat 1: Core translucent pigment wash on top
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
                windowDurationMillis = 28L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    val watercolorSolidFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(scaleX = 1.38f, scaleY = 1.38f, cornerRounding = 1.0f),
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
                windowDurationMillis = 28L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // 14. Neon Glow: two-coat luminous aura halo underneath a sharp solid center core
    val neonFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                // Coat 0: Wide soft outer glow aura
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 2.15f,
                        scaleY = 2.15f,
                        cornerRounding = 1.0f
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.ANY,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(0.26f))
                    )
                ),
                // Coat 1: Crisp solid luminous inner tube
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.62f,
                        scaleY = 0.62f,
                        cornerRounding = 1.0f
                    ),
                    paint = BrushPaint(
                        selfOverlap = SelfOverlap.DISCARD,
                        colorFunctions = listOf(BrushPaint.ColorFunction.OpacityMultiplier(1.0f))
                    )
                )
            ),
            inputModel = BrushFamily.InputModel.SlidingWindowModel(
                windowDurationMillis = 20L,
                upsamplingFrequencyHz = 180
            )
        )
    }

    // Highlighter: authentic flat chisel translucent marker
    val highlighterFamily: BrushFamily by lazy {
        BrushFamily(
            coats = listOf(
                BrushCoat(
                    tip = BrushTip(
                        scaleX = 0.40f,
                        scaleY = 1.55f,
                        cornerRounding = 0.16f,
                        rotationDegrees = 0f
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
                PenStyle.PENCIL -> 3.5f + state.penThickness * 0.28f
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
}
