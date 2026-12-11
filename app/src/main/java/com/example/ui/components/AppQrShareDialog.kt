package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalArenaColors
import com.example.util.BarcodeQrEncoder
import com.example.util.QrPosterExporter
import kotlinx.coroutines.launch

@Composable
fun ScannableQrCanvas(
    matrix: BarcodeQrEncoder.QrMatrix,
    modifier: Modifier = Modifier,
    darkColor: Color = Color(0xFF000000)
) {
    Canvas(modifier = modifier) {
        val count = matrix.size
        if (count <= 0) return@Canvas
        val cellSize = size.minDimension / count
        val offsetX = (size.width - cellSize * count) / 2f
        val offsetY = (size.height - cellSize * count) / 2f

        for (r in 0 until count) {
            for (c in 0 until count) {
                if (matrix.get(r, c)) {
                    drawRect(
                        color = darkColor,
                        topLeft = Offset(offsetX + c * cellSize, offsetY + r * cellSize),
                        size = Size(cellSize + 0.5f, cellSize + 0.5f)
                    )
                }
            }
        }
    }
}

@Composable
fun AppQrShareDialog(
    appUrl: String = BarcodeQrEncoder.ARENA_APP_URL,
    onDismiss: () -> Unit,
    onStatusMessage: (String) -> Unit = {}
) {
    val arenaColors = LocalArenaColors.current
    val context = LocalContext.current
    @Suppress("DEPRECATION")
    val clipboardManager = LocalClipboardManager.current
    val scope = rememberCoroutineScope()

    val qrMatrix = remember(appUrl) { BarcodeQrEncoder.encodeQr(appUrl) }
    val qrVersion = remember(qrMatrix.size) { (qrMatrix.size - 17) / 4 }
    var copiedFeedback by remember { mutableStateOf(false) }
    var localStatus by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Card(
            colors = CardDefaults.cardColors(containerColor = arenaColors.charcoal),
            border = BorderStroke(1.5.dp, arenaColors.gymRed.copy(alpha = 0.7f)),
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 16.dp)
                .testTag("app_qr_share_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        ArenaBrandLogo(size = 40.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.app_qr_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = stringResource(R.string.app_qr_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = arenaColors.gymRedBright
                            )
                        }
                    }
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("app_qr_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close App QR", tint = Color.White)
                    }
                }

                // Pure white quiet-zone container (>= 4 modules border) for effortless camera scanning
                Surface(
                    color = Color.White,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.5.dp, arenaColors.gymRed.copy(alpha = 0.65f)),
                    shadowElevation = 6.dp
                ) {
                    Box(
                        modifier = Modifier
                            .padding(20.dp)
                            .size(224.dp)
                            .aspectRatio(1f)
                            .testTag("app_qr_canvas")
                    ) {
                        ScannableQrCanvas(
                            matrix = qrMatrix,
                            modifier = Modifier.fillMaxSize(),
                            darkColor = Color.Black
                        )
                    }
                }

                Text(
                    text = "QR Version $qrVersion-M · ${qrMatrix.size}×${qrMatrix.size} · Ready to Scan",
                    style = MaterialTheme.typography.labelSmall,
                    color = arenaColors.emerald
                )

                Surface(
                    color = arenaColors.matteBlack,
                    border = BorderStroke(1.dp, arenaColors.border),
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = appUrl,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = arenaColors.textMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                localStatus?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = arenaColors.emerald,
                        textAlign = TextAlign.Center
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GymActionButton(
                        onClick = {
                            clipboardManager.setText(AnnotatedString(appUrl))
                            copiedFeedback = true
                            localStatus = "App link copied to clipboard"
                            onStatusMessage("App link copied to clipboard")
                        },
                        isBlackRedOutlineStyle = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("app_qr_copy_link_button")
                    ) {
                        Icon(
                            imageVector = if (copiedFeedback) Icons.Rounded.Check else Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = arenaColors.gymRedBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (copiedFeedback) "Copied" else "Copy Link", maxLines = 1)
                    }

                    GymActionButton(
                        onClick = {
                            scope.launch {
                                QrPosterExporter.exportQrPoster(
                                    context = context,
                                    url = appUrl,
                                    saveToPublicGallery = true
                                ).fold(
                                    onSuccess = { res ->
                                        localStatus = "Saved to ${res.displayLocation}"
                                        onStatusMessage("QR Poster saved to ${res.displayLocation}")
                                    },
                                    onFailure = { e ->
                                        localStatus = e.message ?: "Unable to save QR PNG"
                                    }
                                )
                            }
                        },
                        isBlackRedOutlineStyle = true,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("app_qr_save_png_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = arenaColors.gymRedBright,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save PNG", maxLines = 1)
                    }
                }

                GymActionButton(
                    onClick = {
                        scope.launch {
                            QrPosterExporter.exportQrPoster(
                                context = context,
                                url = appUrl,
                                saveToPublicGallery = false
                            ).fold(
                                onSuccess = { res ->
                                    QrPosterExporter.launchShareQrPoster(context, res.fileUri, appUrl)
                                },
                                onFailure = { e ->
                                    localStatus = e.message ?: "Unable to share QR poster"
                                }
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("app_qr_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Share App QR Code")
                }
            }
        }
    }
}
