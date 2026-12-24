package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Coffee
import androidx.compose.material.icons.filled.EventSeat
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.cloud.ArenaCloudRoom
import com.example.data.cloud.ArenaParticipantState
import com.example.domain.ArenaParticipantStatus
import com.example.domain.ArenaRoomStatus
import com.example.domain.StudyArenaEngine
import com.example.domain.TimeUtils
import com.example.ui.components.FocentraProgressBar
import com.example.ui.theme.FocentraThemeTokens
import com.example.ui.theme.MonoFontFamily

/**
 * Cozy night-study-room desk grid showing connected participants with subtle glowing rings,
 * live status badges, and outlined open-seat slots waiting for study partners.
 */
@Composable
fun NightStudySeatGrid(
    participants: List<Map.Entry<String, ArenaParticipantState>>,
    currentUserId: String,
    hostUid: String,
    nowMillis: Long,
    pulseAlpha: Float,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    val seatCount = maxOf(8, ((participants.size + 3) / 4) * 4).coerceAtMost(12)
    val visible = participants.take(seatCount)
    val rows = (0 until seatCount).chunked(4)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = ext.nightRoomBg,
        border = BorderStroke(1.dp, ext.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(ext.amberHighlight.copy(alpha = 0.08f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.15f),
                            radius = size.width * 0.7f
                        )
                    )
                }
                .padding(horizontal = 14.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${participants.size} studying together",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color(0xFFF5F8F6)
                )
                Text(
                    text = "Silent Room",
                    style = MaterialTheme.typography.labelSmall,
                    color = ext.amberHighlight
                )
            }

            rows.forEach { rowIndices ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rowIndices.forEach { slotIndex ->
                        val entry = visible.getOrNull(slotIndex)
                        if (entry != null) {
                            val (uid, p) = entry
                            val isSelf = uid == currentUserId
                            val active = StudyArenaEngine.isParticipantActive(p.lastSeenMillis, nowMillis)
                            val pStatus = ArenaParticipantStatus.fromId(p.status)
                            val badgeColor = when {
                                !active -> ext.textMuted
                                pStatus == ArenaParticipantStatus.STUDYING -> ext.amberHighlight
                                pStatus == ArenaParticipantStatus.ON_BREAK -> ext.info
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(contentAlignment = Alignment.BottomEnd) {
                                    Box(
                                        modifier = Modifier
                                            .size(54.dp)
                                            .clip(CircleShape)
                                            .border(
                                                width = if (isSelf || uid == hostUid) 2.5.dp else 1.5.dp,
                                                color = if (active) badgeColor.copy(alpha = 0.85f) else Color(0x33FFFFFF),
                                                shape = CircleShape
                                            )
                                            .padding(3.dp)
                                            .clip(CircleShape)
                                            .background(arenaAvatarColor(p.avatarColorIndex.toInt())),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = p.nickname.take(1).uppercase(),
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = Color.White
                                        )
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF131C1E))
                                            .border(1.dp, badgeColor.copy(alpha = 0.8f), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = when (pStatus) {
                                                ArenaParticipantStatus.STUDYING -> Icons.AutoMirrored.Filled.MenuBook
                                                ArenaParticipantStatus.ON_BREAK -> Icons.Default.Coffee
                                                else -> Icons.Default.CheckCircle
                                            },
                                            contentDescription = pStatus.label,
                                            tint = badgeColor,
                                            modifier = Modifier.size(11.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = if (isSelf) "You" else p.nickname,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = if (isSelf) FontWeight.Bold else FontWeight.Medium),
                                    color = Color(0xFFEAF0EC),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(5.dp)
                                            .alpha(if (active && pStatus == ArenaParticipantStatus.STUDYING) pulseAlpha else 1f)
                                            .clip(CircleShape)
                                            .background(badgeColor)
                                    )
                                    Text(
                                        text = if (active) pStatus.label else "Idle",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = Color(0xFF9EAFA8),
                                        maxLines = 1
                                    )
                                }
                            }
                        } else {
                            // Cozy open seat waiting for another student
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier.size(54.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Canvas(modifier = Modifier.size(52.dp)) {
                                        drawCircle(
                                            color = Color(0x38DCEBE5),
                                            style = Stroke(
                                                width = 1.5.dp.toPx(),
                                                pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 7f))
                                            )
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.EventSeat,
                                        contentDescription = "Open study seat",
                                        tint = Color(0x66DCEBE5),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Open Seat",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = Color(0x66DCEBE5),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Centered spotlight night-room timer card with warm golden desk-lamp halo,
 * spaced monospace countdown, and warm golden start/complete action button.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NightRoomSpotlightTimerCard(
    room: ArenaCloudRoom,
    remainingSec: Int,
    roomProgress: Float,
    isHost: Boolean,
    myNickname: String,
    onHostSetTimer: (ArenaCloudRoom, Int, ArenaRoomStatus) -> Unit,
    onOpenFocusTimer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ext = FocentraThemeTokens.colors
    val displayTime = when (room.status) {
        ArenaRoomStatus.ACTIVE.id -> TimeUtils.formatDurationSecondsClock(remainingSec).replace(":", " : ")
        ArenaRoomStatus.COMPLETED.id -> "Done"
        else -> "${room.durationMinutes.toString().padStart(2, '0')} : 00"
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = ext.nightRoomBg,
        border = BorderStroke(
            width = 1.dp,
            color = if (room.status == ArenaRoomStatus.ACTIVE.id) ext.amberHighlight.copy(alpha = 0.55f) else ext.cardBorder
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(ext.amberHighlight.copy(alpha = 0.16f), Color.Transparent),
                            center = Offset(size.width * 0.5f, size.height * 0.18f),
                            radius = size.width * 0.52f
                        )
                    )
                }
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Warm glowing spotlight avatar medallion
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .border(2.dp, ext.amberHighlight, CircleShape)
                    .background(ext.amberContainer),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = myNickname.take(1).uppercase().ifBlank { "S" },
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = ext.amberHighlight
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = displayTime,
                style = MaterialTheme.typography.displayMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 2.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = Color(0xFFF6F9F7),
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = when (room.status) {
                    ArenaRoomStatus.ACTIVE.id -> "Quiet focus together • ${(roomProgress * 100).toInt()}% complete"
                    ArenaRoomStatus.COMPLETED.id -> "Session complete — great dedication!"
                    else -> "Ready for a ${room.durationMinutes}-min session • Host: ${room.hostNickname}"
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color(0xFF9EAFA8),
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            FocentraProgressBar(
                progress = roomProgress,
                height = 7.dp,
                accentColor = ext.amberHighlight
            )
            Spacer(modifier = Modifier.height(16.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isHost) {
                    if (room.status != ArenaRoomStatus.ACTIVE.id) {
                        Button(
                            onClick = {
                                onHostSetTimer(room, room.durationMinutes.toInt() * 60, ArenaRoomStatus.ACTIVE)
                            },
                            shape = RoundedCornerShape(100.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.amberHighlight,
                                contentColor = Color(0xFF14191B)
                            ),
                            modifier = Modifier.height(48.dp).testTag("live_room_start_timer")
                        ) {
                            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Start Session", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = {
                                onHostSetTimer(room, room.durationMinutes.toInt() * 60, ArenaRoomStatus.COMPLETED)
                            },
                            shape = RoundedCornerShape(100.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = ext.amberHighlight,
                                contentColor = Color(0xFF14191B)
                            ),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Complete", fontWeight = FontWeight.Bold)
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            onHostSetTimer(room, room.durationMinutes.toInt() * 60, ArenaRoomStatus.OPEN)
                        },
                        shape = RoundedCornerShape(100.dp),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp), tint = Color(0xFFEAF0EC))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Reset", color = Color(0xFFEAF0EC))
                    }
                }
                OutlinedButton(
                    onClick = onOpenFocusTimer,
                    shape = RoundedCornerShape(100.dp),
                    modifier = Modifier.height(48.dp).testTag("live_room_open_focus_timer")
                ) {
                    Icon(Icons.Default.Timer, contentDescription = null, modifier = Modifier.size(16.dp), tint = ext.amberHighlight)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("My Focus Timer", color = Color(0xFFF5F8F6))
                }
            }
        }
    }
}
