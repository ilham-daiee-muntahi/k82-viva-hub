package com.k82.vivahub.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Redo
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.k82.vivahub.model.HighlightColor

@Composable
fun HighlighterDock(
    visible: Boolean,
    controller: HighlighterController,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically { it } + fadeIn(),
        exit = slideOutVertically { it } + fadeOut(),
        modifier = modifier
    ) {
        val cs = MaterialTheme.colorScheme
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = cs.surfaceContainerHighest,
            tonalElevation = 6.dp,
            shadowElevation = 8.dp,
            border = BorderStroke(1.dp, cs.outlineVariant.copy(alpha = 0.7f))
        ) {
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                HighlighterTool.entries.forEach { t ->
                    val selected = controller.tool == t
                    FilterChip(
                        selected = selected,
                        onClick = { controller.tool = t },
                        label = { Text(t.label, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = if (t == HighlighterTool.ERASER) {
                            {
                                Icon(
                                    Icons.Rounded.AutoFixHigh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else null
                    )
                }

                VerticalDivider(modifier = Modifier.height(24.dp))

                HighlightColor.entries.forEach { c ->
                    val selected = controller.color == c && controller.tool != HighlighterTool.ERASER
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(c.swatchColor())
                            .then(
                                if (selected) {
                                    Modifier.border(2.5.dp, cs.onSurface, CircleShape)
                                } else {
                                    Modifier.border(1.dp, cs.outlineVariant, CircleShape)
                                }
                            )
                            .clickable {
                                controller.color = c
                                if (controller.tool == HighlighterTool.ERASER) {
                                    controller.tool = HighlighterTool.PHRASE
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        if (selected) {
                            Icon(
                                Icons.Rounded.Check,
                                contentDescription = c.label,
                                tint = cs.surface,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                VerticalDivider(modifier = Modifier.height(24.dp))

                FilterChip(
                    selected = controller.stylusOnly,
                    onClick = { controller.stylusOnly = !controller.stylusOnly },
                    label = { Text("Stylus", style = MaterialTheme.typography.labelMedium) },
                    leadingIcon = {
                        Icon(
                            Icons.Rounded.Draw,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )

                VerticalDivider(modifier = Modifier.height(24.dp))

                IconButton(
                    onClick = { controller.undo() },
                    enabled = controller.canUndo
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Undo,
                        contentDescription = "Undo highlight"
                    )
                }

                IconButton(
                    onClick = { controller.redo() },
                    enabled = controller.canRedo
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Redo,
                        contentDescription = "Redo highlight"
                    )
                }

                Spacer(Modifier.width(2.dp))

                FilledTonalButton(
                    onClick = { controller.active = false }
                ) {
                    Text("Done")
                }
            }
        }
    }
}
