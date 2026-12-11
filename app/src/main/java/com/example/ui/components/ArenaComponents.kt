package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.R
import com.example.data.cloud.CloudSyncStatus
import com.example.data.model.MembershipStatus
import com.example.data.model.PaymentEntity
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalArenaColors
import com.example.util.ArenaFormatters
import com.example.util.PhotoStorageHelper
import java.io.File

@Composable
fun gymTextFieldColors(): TextFieldColors {
    val arenaColors = LocalArenaColors.current
    return OutlinedTextFieldDefaults.colors(
        focusedContainerColor = arenaColors.charcoal,
        unfocusedContainerColor = arenaColors.charcoal,
        disabledContainerColor = arenaColors.matteBlack,
        focusedBorderColor = arenaColors.gymRed,
        unfocusedBorderColor = arenaColors.border,
        disabledBorderColor = arenaColors.border.copy(alpha = 0.5f),
        focusedLabelColor = arenaColors.gymRedBright,
        unfocusedLabelColor = arenaColors.textMuted,
        focusedLeadingIconColor = arenaColors.gymRedBright,
        unfocusedLeadingIconColor = arenaColors.textMuted,
        focusedTrailingIconColor = arenaColors.gymRedBright,
        unfocusedTrailingIconColor = arenaColors.textMuted,
        cursorColor = arenaColors.gymRedBright,
        focusedTextColor = MaterialTheme.colorScheme.onSurface,
        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
    )
}

@Composable
fun ArenaBrandLogo(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp
) {
    val arenaColors = LocalArenaColors.current
    val cornerRadius = (size.value * 0.24f).coerceIn(8f, 20f).dp
    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .size(size)
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            arenaColors.gymRed.copy(alpha = 0.34f),
                            Color.Transparent
                        )
                    ),
                    radius = this.size.maxDimension * 0.72f
                )
            }
            .clip(shape)
            .border(
                width = if (size >= 52.dp) 1.5.dp else 1.dp,
                color = arenaColors.gymRed.copy(alpha = 0.55f),
                shape = shape
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_cfa_icon_fg),
            contentDescription = "Chauhan Fitness Arena Logo",
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(size)
        )
    }
}

@Composable
fun DumbbellStickerBadge(
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    useHexCrest: Boolean = false
) {
    if (useHexCrest) {
        ArenaBrandLogo(modifier = modifier, size = size)
        return
    }
    val arenaColors = LocalArenaColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = if (isHovered) 1.07f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "sticker_scale"
    )
    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .drawBehind {
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(
                            arenaColors.gymRed.copy(alpha = 0.36f),
                            Color.Transparent
                        )
                    ),
                    radius = this.size.maxDimension * 0.68f
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_dumbbell_sticker),
            contentDescription = "Fitness dumbbell emblem",
            modifier = Modifier.size(size)
        )
    }
}

@Composable
fun DumbbellSectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val arenaColors = LocalArenaColors.current
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .width(4.dp)
                .height(if (subtitle != null) 28.dp else 18.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(
                    Brush.verticalGradient(
                        listOf(arenaColors.gymRedBright, arenaColors.gymRedDeep)
                    )
                )
        )
        Spacer(modifier = Modifier.width(10.dp))
        Icon(
            imageVector = Icons.Rounded.FitnessCenter,
            contentDescription = null,
            tint = arenaColors.gymRed,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = arenaColors.textMuted
                )
            }
        }
    }
}

@Composable
fun GymActionButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isBlackRedOutlineStyle: Boolean = false,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit
) {
    val arenaColors = LocalArenaColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val isHovered by interactionSource.collectIsHoveredAsState()
    val scale by animateFloatAsState(
        targetValue = when {
            !enabled -> 1f
            isPressed -> 0.97f
            isHovered -> 1.015f
            else -> 1f
        },
        animationSpec = spring(stiffness = Spring.StiffnessMedium),
        label = "btn_scale"
    )
    val glowAlpha by animateFloatAsState(
        targetValue = if (isHovered && enabled) 0.45f else if (enabled) 0.28f else 0f,
        label = "btn_glow"
    )

    if (isBlackRedOutlineStyle) {
        OutlinedButton(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(
                1.2.dp,
                if (enabled) arenaColors.gymRed.copy(alpha = if (isHovered) 0.95f else 0.65f)
                else arenaColors.border
            ),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = arenaColors.matteBlack,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
            contentPadding = contentPadding,
            modifier = modifier
                .defaultMinSize(minHeight = 48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                },
            content = content
        )
    } else {
        Button(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, arenaColors.gymRedBright.copy(alpha = if (enabled) 0.5f else 0f)),
            colors = ButtonDefaults.buttonColors(
                containerColor = arenaColors.gymRed,
                contentColor = Color.White,
                disabledContainerColor = arenaColors.cardHigh,
                disabledContentColor = arenaColors.textMuted
            ),
            contentPadding = contentPadding,
            modifier = modifier
                .defaultMinSize(minHeight = 48.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .shadow(
                    elevation = if (enabled) 10.dp else 0.dp,
                    shape = RoundedCornerShape(14.dp),
                    ambientColor = arenaColors.gymRed.copy(alpha = glowAlpha),
                    spotColor = arenaColors.gymRed.copy(alpha = glowAlpha)
                ),
            content = content
        )
    }
}

@Composable
fun GymPremiumCard(
    modifier: Modifier = Modifier,
    highlightBorder: Boolean = false,
    showDumbbellWatermark: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val arenaColors = LocalArenaColors.current
    val interactionSource = remember { MutableInteractionSource() }
    val isHovered by interactionSource.collectIsHoveredAsState()
    val isPressed by interactionSource.collectIsPressedAsState()

    val borderColor by animateColorAsState(
        targetValue = when {
            isHovered || isPressed -> arenaColors.gymRedBright.copy(alpha = 0.85f)
            highlightBorder -> arenaColors.gymRed.copy(alpha = 0.55f)
            else -> arenaColors.gymRed.copy(alpha = 0.26f)
        },
        label = "card_border"
    )
    val elevation by animateDpAsState(
        targetValue = if (isHovered) 10.dp else if (highlightBorder) 6.dp else 2.dp,
        label = "card_elev"
    )
    val shape = RoundedCornerShape(20.dp)
    val cardMod = modifier.shadow(
        elevation = elevation,
        shape = shape,
        ambientColor = arenaColors.gymRed.copy(alpha = 0.25f),
        spotColor = arenaColors.gymRed.copy(alpha = 0.25f)
    )

    val cardContent: @Composable ColumnScope.() -> Unit = {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        listOf(
                            arenaColors.charcoal,
                            arenaColors.cardElevated
                        )
                    )
                )
                .drawBehind {
                    // Top-right subtle crimson glow
                    drawCircle(
                        brush = Brush.radialGradient(
                            listOf(
                                arenaColors.gymRed.copy(alpha = if (highlightBorder) 0.14f else 0.07f),
                                Color.Transparent
                            ),
                            center = Offset(size.width * 0.92f, size.height * 0.08f),
                            radius = size.maxDimension * 0.55f
                        ),
                        center = Offset(size.width * 0.92f, size.height * 0.08f),
                        radius = size.maxDimension * 0.55f
                    )
                    if (showDumbbellWatermark) {
                        drawMiniDumbbellWatermark(
                            color = arenaColors.gymRed.copy(alpha = 0.08f),
                            center = Offset(size.width * 0.86f, size.height * 0.72f),
                            scale = 1.0f
                        )
                    }
                }
        ) {
            Column(content = content)
        }
    }

    if (onClick != null) {
        Card(
            onClick = onClick,
            interactionSource = interactionSource,
            modifier = cardMod,
            colors = CardDefaults.cardColors(containerColor = arenaColors.charcoal),
            border = BorderStroke(1.dp, borderColor),
            shape = shape,
            content = cardContent
        )
    } else {
        Card(
            modifier = cardMod,
            colors = CardDefaults.cardColors(containerColor = arenaColors.charcoal),
            border = BorderStroke(1.dp, borderColor),
            shape = shape,
            content = cardContent
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawMiniDumbbellWatermark(
    color: Color,
    center: Offset,
    scale: Float
) {
    rotate(degrees = -26f, pivot = center) {
        val barW = 74f * scale
        val barH = 8f * scale
        drawRoundRect(
            color = color,
            topLeft = Offset(center.x - barW / 2f, center.y - barH / 2f),
            size = Size(barW, barH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        // Inner plates
        val innerW = 11f * scale
        val innerH = 44f * scale
        drawRoundRect(
            color = color,
            topLeft = Offset(center.x - barW / 2f + 8f * scale, center.y - innerH / 2f),
            size = Size(innerW, innerH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(center.x + barW / 2f - 19f * scale, center.y - innerH / 2f),
            size = Size(innerW, innerH),
            cornerRadius = CornerRadius(4f, 4f)
        )
        // Outer plates
        val outerW = 9f * scale
        val outerH = 30f * scale
        drawRoundRect(
            color = color,
            topLeft = Offset(center.x - barW / 2f - 3f * scale, center.y - outerH / 2f),
            size = Size(outerW, outerH),
            cornerRadius = CornerRadius(3f, 3f)
        )
        drawRoundRect(
            color = color,
            topLeft = Offset(center.x + barW / 2f - 6f * scale, center.y - outerH / 2f),
            size = Size(outerW, outerH),
            cornerRadius = CornerRadius(3f, 3f)
        )
    }
}

@Composable
fun ArenaAvatar(
    fullName: String,
    photoPath: String?,
    size: Dp = 48.dp,
    modifier: Modifier = Modifier,
    fallbackDrawableRes: Int? = null,
    photoThumbBase64: String? = null
) {
    val arenaColors = LocalArenaColors.current
    val initials = fullName
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .joinToString("") { it.first().uppercase() }
        .ifBlank { "CF" }

    val validFile = photoPath?.let { File(it) }?.takeIf { it.exists() }
    val thumbBitmap = remember(photoThumbBase64) {
        if (validFile == null) {
            PhotoStorageHelper.decodeThumbnailBitmap(photoThumbBase64)?.asImageBitmap()
        } else {
            null
        }
    }
    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(arenaColors.matteBlack, arenaColors.gymRedSoft)
                )
            )
            .border(1.8.dp, arenaColors.gymRed.copy(alpha = 0.85f), CircleShape),
        contentAlignment = Alignment.Center
    ) {
        when {
            validFile != null -> {
                AsyncImage(
                    model = validFile,
                    contentDescription = "$fullName profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape)
                )
            }
            thumbBitmap != null -> {
                Image(
                    bitmap = thumbBitmap,
                    contentDescription = "$fullName profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape)
                )
            }
            fallbackDrawableRes != null -> {
                Image(
                    painter = painterResource(id = fallbackDrawableRes),
                    contentDescription = "$fullName profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(size)
                        .clip(CircleShape)
                )
            }
            else -> {
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
fun MemberIdChip(
    memberId: String,
    modifier: Modifier = Modifier
) {
    val arenaColors = LocalArenaColors.current
    Surface(
        modifier = modifier,
        color = arenaColors.matteBlack,
        shape = RoundedCornerShape(7.dp),
        border = BorderStroke(1.dp, arenaColors.gymRed.copy(alpha = 0.6f))
    ) {
        Text(
            text = memberId,
            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = arenaColors.gymRedBright,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
        )
    }
}

@Composable
fun StatusBadge(
    status: MembershipStatus,
    modifier: Modifier = Modifier
) {
    val arenaColors = LocalArenaColors.current
    val (bgColor, fgColor) = when (status) {
        MembershipStatus.ACTIVE -> arenaColors.emeraldSoft to arenaColors.emerald
        MembershipStatus.EXPIRING_SOON -> arenaColors.amberSoft to arenaColors.amber
        MembershipStatus.OVERDUE -> arenaColors.crimsonSoft to arenaColors.gymRedBright
        MembershipStatus.DEACTIVATED -> arenaColors.cardHigh to arenaColors.textMuted
    }
    Surface(
        modifier = modifier,
        color = bgColor,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, fgColor.copy(alpha = 0.55f))
    ) {
        Text(
            text = status.label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = fgColor,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun ArenaStatCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color = LocalArenaColors.current.gymRed,
    modifier: Modifier = Modifier
) {
    val arenaColors = LocalArenaColors.current
    GymPremiumCard(
        modifier = modifier,
        highlightBorder = accentColor == arenaColors.gymRed || accentColor == arenaColors.gymRedBright,
        showDumbbellWatermark = true
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = arenaColors.textMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = accentColor.copy(alpha = 0.16f),
                    shape = CircleShape,
                    border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f))
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = accentColor,
                        modifier = Modifier
                            .padding(5.dp)
                            .size(16.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.displaySmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun CollectionBarChart(
    labels: List<String>,
    values: List<Int>,
    modifier: Modifier = Modifier
) {
    val arenaColors = LocalArenaColors.current
    val maxVal = (values.maxOrNull() ?: 0).coerceAtLeast(1000)

    Column(modifier = modifier) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
        ) {
            val barCount = values.size.coerceAtLeast(1)
            val totalSpacing = size.width * 0.35f
            val barWidth = (size.width - totalSpacing) / barCount
            val gap = totalSpacing / (barCount + 1)

            val gridColor = Color(0xFF2C1B1C)
            drawLine(gridColor, Offset(0f, size.height * 0.25f), Offset(size.width, size.height * 0.25f), 1f)
            drawLine(gridColor, Offset(0f, size.height * 0.55f), Offset(size.width, size.height * 0.55f), 1f)
            drawLine(gridColor, Offset(0f, size.height - 2f), Offset(size.width, size.height - 2f), 1.5f)

            values.forEachIndexed { idx, amount ->
                val x = gap + idx * (barWidth + gap)
                val fraction = (amount.toFloat() / maxVal.toFloat()).coerceIn(0.06f, 1f)
                val barHeight = (size.height - 12f) * fraction
                val top = size.height - barHeight - 2f
                val isToday = idx == values.lastIndex

                if (amount == 0) {
                    drawRoundRect(
                        color = Color(0xFF232327),
                        topLeft = Offset(x, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                } else {
                    val brush = if (isToday) {
                        Brush.verticalGradient(
                            listOf(arenaColors.gymRedBright, arenaColors.gymRed, arenaColors.gymRedDeep)
                        )
                    } else {
                        Brush.verticalGradient(
                            listOf(arenaColors.silverMetal.copy(alpha = 0.9f), arenaColors.gymRed.copy(alpha = 0.65f))
                        )
                    }
                    drawRoundRect(
                        brush = brush,
                        topLeft = Offset(x, top),
                        size = Size(barWidth, barHeight),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            labels.forEachIndexed { idx, label ->
                Text(
                    text = label.substringBefore(" "),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (idx == labels.lastIndex) arenaColors.gymRedBright else arenaColors.textMuted
                )
            }
        }
    }
}

@Composable
fun LocalSyncNoticeBanner(
    text: String,
    modifier: Modifier = Modifier
) {
    val arenaColors = LocalArenaColors.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        color = arenaColors.charcoal,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, arenaColors.gymRed.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = "Storage mode info",
                tint = arenaColors.gymRedBright,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                color = arenaColors.textMuted
            )
        }
    }
}

@Composable
fun CloudSyncStatusBanner(
    status: CloudSyncStatus,
    modifier: Modifier = Modifier,
    onRetryClick: (() -> Unit)? = null
) {
    val arenaColors = LocalArenaColors.current
    val (iconVec, tintColor, bgColor, titleText, subtitleText) = when (status) {
        is CloudSyncStatus.Connected -> listOf(
            Icons.Rounded.CloudDone,
            arenaColors.emerald,
            arenaColors.emeraldSoft.copy(alpha = 0.45f),
            "${status.scopeLabel} · Connected",
            "Server confirmed (${ArenaFormatters.formatDateTime(status.lastSyncedAt)}). Multi-device sync active."
        )
        is CloudSyncStatus.Syncing -> listOf(
            Icons.Rounded.CloudSync,
            arenaColors.gymRedBright,
            arenaColors.gymRedSoft.copy(alpha = 0.55f),
            "Syncing (${status.pendingWrites} pending)...",
            "Uploading changes to central Firebase Firestore. Waiting for server confirmation."
        )
        CloudSyncStatus.Connecting -> listOf(
            Icons.Rounded.CloudSync,
            arenaColors.gymRedBright,
            arenaColors.gymRedSoft.copy(alpha = 0.55f),
            "Connecting to Arena Cloud...",
            "Syncing records between Firestore cloud and Room local SQLite."
        )
        is CloudSyncStatus.Offline -> listOf(
            Icons.Rounded.CloudOff,
            arenaColors.amber,
            arenaColors.amberSoft.copy(alpha = 0.38f),
            if (status.pendingWrites > 0) "Offline · ${status.pendingWrites} Change(s) Queued" else "Offline · Local Device Cache",
            "Internet unavailable. Saved safely in Room & queued to auto-sync once reconnected."
        )
        CloudSyncStatus.Disconnected -> listOf(
            Icons.Rounded.CloudOff,
            arenaColors.amber,
            arenaColors.charcoal,
            "Cloud Disconnected · Local Cache",
            "Saved locally in Room database. Sign in with Google to sync live across devices."
        )
        is CloudSyncStatus.Error -> listOf(
            Icons.Rounded.CloudOff,
            arenaColors.gymRedBright,
            arenaColors.crimsonSoft.copy(alpha = 0.55f),
            "Sync Failed (Room Saved Locally)",
            status.message
        )
    }

    val icon = iconVec as ImageVector
    val tint = tintColor as Color
    val bg = bgColor as Color
    val title = titleText as String
    val subtitle = subtitleText as String

    Surface(
        modifier = modifier.fillMaxWidth().testTag("cloud_sync_status_banner"),
        color = bg,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, tint.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = tint,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = tint
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = arenaColors.textMuted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (status is CloudSyncStatus.Error && onRetryClick != null) {
                Spacer(modifier = Modifier.width(6.dp))
                TextButton(
                    onClick = onRetryClick,
                    modifier = Modifier.testTag("cloud_sync_retry_button")
                ) {
                    Text("Retry", color = tint)
                }
            }
        }
    }
}

@Composable
fun CloudSyncStatusPill(
    status: CloudSyncStatus,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val arenaColors = LocalArenaColors.current
    val (label, tint, bg) = when (status) {
        is CloudSyncStatus.Connected -> Triple("LIVE", arenaColors.emerald, arenaColors.emeraldSoft.copy(alpha = 0.65f))
        is CloudSyncStatus.Syncing -> Triple("SYNC", arenaColors.gymRedBright, arenaColors.gymRedSoft.copy(alpha = 0.75f))
        CloudSyncStatus.Connecting -> Triple("SYNC", arenaColors.gymRedBright, arenaColors.gymRedSoft.copy(alpha = 0.75f))
        is CloudSyncStatus.Offline -> Triple("OFFLINE", arenaColors.amber, arenaColors.amberSoft.copy(alpha = 0.6f))
        CloudSyncStatus.Disconnected -> Triple("LOCAL", arenaColors.amber, arenaColors.charcoal)
        is CloudSyncStatus.Error -> Triple("RETRY", arenaColors.gymRedBright, arenaColors.crimsonSoft.copy(alpha = 0.7f))
    }
    Surface(
        onClick = { onClick?.invoke() },
        enabled = onClick != null,
        color = bg,
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.6f)),
        modifier = modifier.testTag("cloud_sync_status_pill")
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(tint)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun ReceiptPreviewDialog(
    payment: PaymentEntity,
    onDismiss: () -> Unit,
    onDownloadPdf: (PaymentEntity) -> Unit,
    onSharePdf: (PaymentEntity) -> Unit
) {
    val arenaColors = LocalArenaColors.current
    Dialog(onDismissRequest = onDismiss) {
        Card(
            colors = CardDefaults.cardColors(containerColor = arenaColors.charcoal),
            border = BorderStroke(1.2.dp, arenaColors.gymRed.copy(alpha = 0.6f)),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        DumbbellStickerBadge(size = 36.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "CHAUHAN FITNESS ARENA",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = "OFFICIAL PAYMENT RECEIPT",
                                style = MaterialTheme.typography.labelSmall,
                                color = arenaColors.gymRedBright
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close receipt", tint = Color.White)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = arenaColors.matteBlack,
                    shape = MaterialTheme.shapes.small,
                    border = BorderStroke(1.dp, arenaColors.gymRed.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "AMOUNT PAID",
                                style = MaterialTheme.typography.labelSmall,
                                color = arenaColors.textMuted
                            )
                            Text(
                                text = ArenaFormatters.formatInr(payment.amountInr),
                                style = MaterialTheme.typography.displaySmall,
                                color = arenaColors.gymRedBright
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Rounded.Verified,
                                contentDescription = "Verified",
                                tint = arenaColors.emerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = payment.paymentStatus.replace("_", " "),
                                style = MaterialTheme.typography.labelMedium,
                                color = arenaColors.emerald
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))
                ReceiptLine("Receipt #", payment.receiptNumber, mono = true)
                ReceiptLine("Member", "${payment.memberName} (${payment.memberId})")
                ReceiptLine("Plan", payment.planName)
                ReceiptLine(
                    "Validity",
                    "${ArenaFormatters.formatDate(payment.periodStartDate)} – ${ArenaFormatters.formatDate(payment.periodEndDate)}"
                )
                ReceiptLine("Date", ArenaFormatters.formatDateTime(payment.paymentDate))
                ReceiptLine("Method", payment.paymentMethod.replace("_", " "))
                ReceiptLine("Txn Ref", payment.transactionRef, mono = true)
                ReceiptLine("Recorded By", "${payment.recordedByName} (${payment.recordedByRole})")

                Spacer(modifier = Modifier.height(16.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    GymActionButton(
                        onClick = { onSharePdf(payment) },
                        isBlackRedOutlineStyle = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("share_receipt_button")
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp), tint = arenaColors.gymRedBright)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                    GymActionButton(
                        onClick = { onDownloadPdf(payment) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("download_receipt_button")
                    ) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save PDF")
                    }
                }
            }
        }
    }
}

@Composable
private fun ReceiptLine(label: String, value: String, mono: Boolean = false) {
    val arenaColors = LocalArenaColors.current
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                color = arenaColors.textMuted
            )
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                style = if (mono) {
                    MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily)
                } else {
                    MaterialTheme.typography.labelMedium
                },
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        HorizontalDivider(color = arenaColors.border.copy(alpha = 0.6f))
    }
}
