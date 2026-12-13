package com.k82.vivahub.ui.components

import android.graphics.Picture
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.caverock.androidsvg.SVG

private fun Color.toCssHex(): String = String.format("#%06X", 0xFFFFFF and toArgb())

@Composable
fun SvgDiagramCard(
    title: String,
    svgMarkup: String,
    caption: String,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val themedSvg = remember(svgMarkup, cs) {
        svgMarkup
            .replace("var(--bg-surface)", cs.surfaceContainerLow.toCssHex())
            .replace("var(--bg-card)", cs.surfaceContainer.toCssHex())
            .replace("var(--text-primary)", cs.onSurface.toCssHex())
            .replace("var(--text-secondary)", cs.onSurfaceVariant.toCssHex())
            .replace("var(--text-muted)", cs.outline.toCssHex())
            .replace("var(--accent)", cs.primary.toCssHex())
            .replace("var(--border)", cs.outlineVariant.toCssHex())
    }

    val parsed = remember(themedSvg) {
        try {
            val svg = SVG.getFromString(themedSvg)
            val vb = svg.documentViewBox
            val ratio = if (vb != null && vb.height() > 0f) {
                (vb.width() / vb.height()).coerceIn(0.6f, 4f)
            } else {
                2.1f
            }
            val w = vb?.width()?.toInt()?.coerceAtLeast(100) ?: 540
            val h = vb?.height()?.toInt()?.coerceAtLeast(80) ?: 240
            val pic: Picture = svg.renderToPicture(w, h)
            pic to ratio
        } catch (_: Exception) {
            null
        }
    }

    var showZoomDialog by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = cs.surfaceContainerLow,
        tonalElevation = 1.dp,
        border = androidx.compose.foundation.BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.6f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title.ifBlank { "Physiology Diagram" },
                    style = MaterialTheme.typography.titleSmall,
                    color = cs.onSurface,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { showZoomDialog = true }) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = "Zoom diagram",
                        tint = cs.primary
                    )
                }
            }

            if (parsed != null) {
                val (picture, aspectRatio) = parsed
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(aspectRatio)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { showZoomDialog = true }
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        drawIntoCanvas { canvas ->
                            val nc = canvas.nativeCanvas
                            nc.save()
                            val sx = size.width / picture.width.toFloat().coerceAtLeast(1f)
                            val sy = size.height / picture.height.toFloat().coerceAtLeast(1f)
                            nc.scale(sx, sy)
                            nc.drawPicture(picture)
                            nc.restore()
                        }
                    }
                }
            } else {
                Text(
                    text = "Diagram unavailable",
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }

            if (caption.isNotBlank()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant
                )
            }
        }
    }

    if (showZoomDialog && parsed != null) {
        val (picture, aspectRatio) = parsed
        Dialog(
            onDismissRequest = { showZoomDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            var scale by remember { mutableFloatStateOf(1f) }
            var offset by remember { mutableStateOf(Offset.Zero) }
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = cs.surface
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title.ifBlank { "Diagram" },
                            style = MaterialTheme.typography.titleMedium,
                            color = cs.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { showZoomDialog = false }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close")
                        }
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .background(cs.surfaceContainerLow)
                            .pointerInput(Unit) {
                                detectTransformGestures { _, pan, zoom, _ ->
                                    scale = (scale * zoom).coerceIn(1f, 4f)
                                    offset = if (scale > 1f) offset + pan else Offset.Zero
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp)
                                .aspectRatio(aspectRatio)
                                .graphicsLayer {
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offset.x
                                    translationY = offset.y
                                }
                        ) {
                            drawIntoCanvas { canvas ->
                                val nc = canvas.nativeCanvas
                                nc.save()
                                val sx = size.width / picture.width.toFloat().coerceAtLeast(1f)
                                val sy = size.height / picture.height.toFloat().coerceAtLeast(1f)
                                nc.scale(sx, sy)
                                nc.drawPicture(picture)
                                nc.restore()
                            }
                        }
                    }
                    if (caption.isNotBlank()) {
                        Text(
                            text = caption,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }
        }
    }
}
