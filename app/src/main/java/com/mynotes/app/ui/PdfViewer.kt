package com.mynotes.app.ui

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.withSaveLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.withSave
import androidx.ink.rendering.android.canvas.CanvasStrokeRenderer
import androidx.ink.strokes.Stroke
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Multi-page PDF browser supporting continuous Vertical scroll (LazyColumn)
 * with every page's saved Jetpack Ink strokes rendered live on top.
 * Tapping any page opens it directly in the low-latency DrawingSurface.
 */
@Composable
fun VerticalPdfScrollViewer(
    fileName: String,
    pageCount: Int,
    initialPage: Int,
    textureStore: CustomBrushTextureStore,
    loadPageBitmap: suspend (Int) -> Bitmap?,
    strokesForPage: (Int) -> List<Stroke>,
    onVisiblePageChanged: (Int) -> Unit,
    onTapPageToDraw: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)))
    val renderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }

    LaunchedEffect(listState) {
        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { onVisiblePageChanged(it) }
    }

    LazyColumn(
        state = listState,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFE5E7EB)),
        contentPadding = PaddingValues(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(count = pageCount, key = { "$fileName#$it" }) { pageIdx ->
            Surface(
                color = Color.White,
                shadowElevation = 2.dp,
                border = BorderStroke(0.5.dp, Color(0x18000000)),
                modifier = Modifier
                    .fillParentMaxSize()
                    .clickable { onTapPageToDraw(pageIdx) }
            ) {
                PdfPreviewPageItem(
                    fileName = fileName,
                    pageIndex = pageIdx,
                    pageCount = pageCount,
                    renderer = renderer,
                    loadPageBitmap = loadPageBitmap,
                    strokes = strokesForPage(pageIdx)
                )
            }
        }
    }
}

/**
 * Multi-page PDF browser supporting smooth Horizontal swipe paging (HorizontalPager)
 * with saved Jetpack Ink strokes rendered live on top of each page.
 */
@Composable
fun HorizontalPdfPagerViewer(
    fileName: String,
    pageCount: Int,
    initialPage: Int,
    textureStore: CustomBrushTextureStore,
    loadPageBitmap: suspend (Int) -> Bitmap?,
    strokesForPage: (Int) -> List<Stroke>,
    onVisiblePageChanged: (Int) -> Unit,
    onTapPageToDraw: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val safeInitial = initialPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
    val pagerState = rememberPagerState(initialPage = safeInitial, pageCount = { pageCount.coerceAtLeast(1) })
    val renderer = remember(textureStore) { CanvasStrokeRenderer.create(textureStore) }

    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }
            .distinctUntilChanged()
            .collect { onVisiblePageChanged(it) }
    }

    HorizontalPager(
        state = pagerState,
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFE5E7EB))
    ) { pageIdx ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .clickable { onTapPageToDraw(pageIdx) }
        ) {
            PdfPreviewPageItem(
                fileName = fileName,
                pageIndex = pageIdx,
                pageCount = pageCount,
                renderer = renderer,
                loadPageBitmap = loadPageBitmap,
                strokes = strokesForPage(pageIdx)
            )
        }
    }
}

@Composable
private fun PdfPreviewPageItem(
    fileName: String,
    pageIndex: Int,
    pageCount: Int,
    renderer: CanvasStrokeRenderer,
    loadPageBitmap: suspend (Int) -> Bitmap?,
    strokes: List<Stroke>
) {
    var bitmap by remember(fileName, pageIndex) { mutableStateOf<Bitmap?>(null) }
    val identityMatrix = remember { Matrix() }
    val multiplyPaint = remember { Paint().apply { blendMode = BlendMode.Multiply } }

    LaunchedEffect(fileName, pageIndex) {
        bitmap = loadPageBitmap(pageIndex)
    }

    Box(modifier = Modifier.fillMaxSize().background(Color.White)) {
        val bmp = bitmap
        if (bmp != null && !bmp.isRecycled) {
            val img = remember(bmp) { bmp.asImageBitmap() }
            Image(
                bitmap = img,
                contentDescription = "PDF page ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                alignment = Alignment.TopCenter,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center),
                strokeWidth = 2.4.dp
            )
        }

        if (strokes.isNotEmpty()) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val nativeCanvas = drawContext.canvas.nativeCanvas
                val bounds = drawContext.size.toRect()
                for (i in strokes.indices) {
                    val stroke = strokes[i]
                    if (NoteBrushes.isHighlighterFamily(stroke.brush.family)) {
                        drawContext.canvas.withSaveLayer(bounds, multiplyPaint) {
                            nativeCanvas.withSave {
                                renderer.draw(
                                    canvas = this,
                                    stroke = stroke,
                                    strokeToScreenTransform = identityMatrix
                                )
                            }
                        }
                    } else {
                        nativeCanvas.withSave {
                            renderer.draw(
                                canvas = this,
                                stroke = stroke,
                                strokeToScreenTransform = identityMatrix
                            )
                        }
                    }
                }
            }
        }

        Surface(
            shape = RoundedCornerShape(50),
            color = Color(0x99111827),
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
        ) {
            Text(
                text = "${pageIndex + 1} / $pageCount",
                color = Color.White,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }
    }
}
