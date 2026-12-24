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
import kotlin.random.Random

/**
 * Generates and caches seamless procedural grain textures in memory for custom
 * Jetpack Ink brushes (graphite pencil tooth & soft ink wash) — zero external PNGs needed.
 */
class CustomBrushTextureStore : TextureBitmapStore {

    private val textures: Map<String, Bitmap> by lazy {
        mapOf(
            TEX_PENCIL_GRAIN to createPencilGrainBitmap(256),
            TEX_BRUSH_WASH to createBrushWashBitmap(256)
        )
    }

    override operator fun get(clientTextureId: String): Bitmap? = textures[clientTextureId]

    private fun createPencilGrainBitmap(size: Int): Bitmap {
        val pixels = IntArray(size * size)
        val rng = Random(202612)
        // Base fine grain with periodic horizontal tooth so pencil strokes look unmistakably grainy
        for (y in 0 until size) {
            val rowWave = ((y * 13) % size) / size.toFloat()
            val rowStreak = 0.86f + 0.14f * abs(rowWave * 2f - 1f)
            for (x in 0 until size) {
                val n1 = rng.nextFloat()
                val n2 = rng.nextFloat()
                // Specks of paper tooth (transparent gaps) mixed with rich graphite peaks
                val alpha = when {
                    n1 < 0.22f -> 0.12f + n2 * 0.22f
                    n1 < 0.45f -> 0.45f + n2 * 0.28f
                    else -> (0.76f + n2 * 0.24f) * rowStreak
                }.coerceIn(0f, 1f)
                val a = (alpha * 255f).toInt()
                pixels[y * size + x] = AndroidColor.argb(a, 255, 255, 255)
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
                val a = (alpha * 255f).toInt()
                pixels[y * size + x] = AndroidColor.argb(a, 255, 255, 255)
            }
        }
        return Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
    }

    companion object {
        const val TEX_PENCIL_GRAIN = "pencil-grain"
        const val TEX_BRUSH_WASH = "brush-wash"
    }
}

/**
 * Genuinely distinct Jetpack Ink BrushFamily definitions crafted so every pen and pencil
 * writes differently even with a plain finger (via tip geometry, chisel angle, speed tapering,
 * procedural noise wobble, and tiling textures) AND responds to stylus pressure/tilt.
 */
object NoteBrushes {

    const val KEY_FOUNTAIN = "custom_fountain"
    const val KEY_CALLIGRAPHY = "custom_calligraphy"
    const val KEY_BALLPOINT = "custom_ballpoint"
    const val KEY_PENCIL = "custom_pencil"
    const val KEY_PENCIL_SOLID = "custom_pencil_solid"
    const val KEY_BRUSH = "custom_brush"
    const val KEY_BRUSH_SOLID = "custom_brush_solid"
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

    // 4. Pencil (textured): real graphite grain texture + subtle distance noise wobble + overlapping buildup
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

    // 4b. Pencil (solid toggle variant): subtle graphite wobble without grain cutouts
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

    // 5. Brush Pen (textured): broad expressive strokes with strong speed-to-size & dry-brush opacity fade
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

    // 5b. Brush Pen (solid toggle variant): expressive thick-to-thin brush without bristle grain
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

    // 6. Highlighter: authentic flat chisel translucent marker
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
            pencilTexturedFamily to KEY_PENCIL,
            pencilSolidFamily to KEY_PENCIL_SOLID,
            brushTexturedFamily to KEY_BRUSH,
            brushSolidFamily to KEY_BRUSH_SOLID,
            highlighterFamily to KEY_HIGHLIGHTER,
            StockBrushes.pressurePen() to "pressure_pen",
            StockBrushes.marker() to "marker",
            legacyHighlighter to "highlighter",
            StockBrushes.dashedLine() to "dashed_line"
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
        penStyle == PenStyle.PENCIL -> if (texture == StrokeTexture.SOFT) pencilTexturedFamily else pencilSolidFamily
        penStyle == PenStyle.BRUSH -> if (texture == StrokeTexture.SOFT) brushTexturedFamily else brushSolidFamily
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
                PenStyle.PENCIL -> 3.5f + state.penThickness * 0.28f
                PenStyle.BRUSH -> 5.0f + state.penThickness * 0.44f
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
