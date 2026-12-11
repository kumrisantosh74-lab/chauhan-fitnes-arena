package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.DumbbellStickerBadge
import com.example.ui.components.GymActionButton
import com.example.ui.components.GymPremiumCard
import com.example.ui.theme.LocalArenaColors

@Composable
fun GoogleSignInGateScreen(
    isSigningIn: Boolean,
    errorMessage: String?,
    onGoogleSignInClick: () -> Unit
) {
    val arenaColors = LocalArenaColors.current

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(arenaColors.matteBlack)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Hero Banner with Matte Black & Crimson Gym Aesthetic + Dumbbell Stickers
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(272.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_arena_hero),
                    contentDescription = "Chauhan Fitness Arena studio",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    Color(0x990B0B0B),
                                    Color(0xD8170606),
                                    arenaColors.matteBlack
                                )
                            )
                        )
                        .drawBehind {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(
                                        arenaColors.gymRed.copy(alpha = 0.28f),
                                        Color.Transparent
                                    ),
                                    center = Offset(size.width * 0.85f, size.height * 0.25f),
                                    radius = size.maxDimension * 0.55f
                                ),
                                center = Offset(size.width * 0.85f, size.height * 0.25f),
                                radius = size.maxDimension * 0.55f
                            )
                        }
                )

                // Decorative Dumbbell Crest Sticker top-right
                DumbbellStickerBadge(
                    size = 86.dp,
                    useHexCrest = true,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 14.dp, end = 18.dp)
                )

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.Bottom
                ) {
                    Surface(
                        color = arenaColors.gymRedSoft.copy(alpha = 0.85f),
                        shape = MaterialTheme.shapes.extraSmall,
                        border = BorderStroke(1.dp, arenaColors.gymRed.copy(alpha = 0.65f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FitnessCenter,
                                contentDescription = null,
                                tint = arenaColors.gymRedBright,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "CLOUD + OFFLINE ARENA PORTAL",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "CHAUHAN FITNESS ARENA",
                        style = MaterialTheme.typography.displayMedium,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Owner: Mr. Anku Chauhan  ·  Manager: Kartik Sharma",
                        style = MaterialTheme.typography.bodySmall,
                        color = arenaColors.textMuted
                    )
                }
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 580.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                AnimatedVisibility(visible = errorMessage != null) {
                    Surface(
                        color = arenaColors.crimsonSoft,
                        border = BorderStroke(1.dp, arenaColors.gymRedBright),
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                GymPremiumCard(
                    highlightBorder = true,
                    showDumbbellWatermark = true
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DumbbellStickerBadge(size = 46.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CONNECT ARENA CLOUD",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "Sync Owner, Manager & Members in real time",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = arenaColors.gymRedBright
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = null,
                                tint = arenaColors.gymRedBright,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        Text(
                            text = "Sign in with Google to connect securely to the Chauhan Fitness Arena cloud database. Your local Room database also keeps records saved on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = arenaColors.textMuted
                        )

                        SyncBenefitRow(
                            icon = Icons.Rounded.Groups,
                            title = "Owner & Manager Sync",
                            detail = "Live roster, fee collections, attendance, and staff controls across devices."
                        )
                        SyncBenefitRow(
                            icon = Icons.Rounded.QrCode2,
                            title = "Member Digital Pass & Receipts",
                            detail = "Members view active status, QR ID card, and receipts synced from staff."
                        )
                        SyncBenefitRow(
                            icon = Icons.Rounded.Storage,
                            title = "Room Local Persistence",
                            detail = "Every member and payment record stays safely cached on-device."
                        )

                        GymActionButton(
                            onClick = onGoogleSignInClick,
                            enabled = !isSigningIn,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("google_sign_in_button")
                        ) {
                            if (isSigningIn) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Connecting with Google...")
                            } else {
                                Icon(Icons.AutoMirrored.Rounded.Login, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(modifier = Modifier.width(10.dp))
                                Text("Sign in with Google", style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SyncBenefitRow(
    icon: ImageVector,
    title: String,
    detail: String
) {
    val arenaColors = LocalArenaColors.current
    Surface(
        color = arenaColors.matteBlack,
        shape = MaterialTheme.shapes.small,
        border = BorderStroke(1.dp, arenaColors.gymRed.copy(alpha = 0.28f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                color = arenaColors.gymRedSoft,
                shape = CircleShape,
                border = BorderStroke(1.dp, arenaColors.gymRed.copy(alpha = 0.5f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = arenaColors.gymRedBright,
                    modifier = Modifier
                        .padding(7.dp)
                        .size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = Color.White)
                Text(text = detail, style = MaterialTheme.typography.bodySmall, color = arenaColors.textMuted)
            }
        }
    }
}
