package com.jastipresu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Sell
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jastipresu.R
import com.jastipresu.domain.model.ActiveJastiper
import com.jastipresu.domain.model.TripStatus
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidGlassSurface
import com.jastipresu.ui.theme.LiquidTextPrimary
import com.jastipresu.ui.theme.LiquidTextPrimaryLight
import com.jastipresu.ui.theme.LiquidTextSecondary
import com.jastipresu.ui.theme.LiquidTextSecondaryLight
import com.jastipresu.ui.theme.PresUAmber
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresUEmerald
import com.jastipresu.ui.theme.PresUEmeraldLight
import com.jastipresu.ui.theme.ProvideJastipKuLocale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun JastiperDetailSheet(
    jastiper: ActiveJastiper,
    onDismiss: () -> Unit,
    onRequestJastip: (ActiveJastiper) -> Unit,
    onChatJastiper: (jastiperId: String) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight
    val cardBg = if (isDark) Color(0xCC132644) else Color.White
    val cardBorder = if (isDark) LiquidGlassBorder else Color(0xFFE2EAF4)

    var selectedTabIndex by remember { mutableIntStateOf(0) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) LiquidGlassSurface else Color(0xFFF7FAFD),
        modifier = Modifier.testTag("jastiper_detail_sheet")
    ) {
        ProvideJastipKuLocale {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 36.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // TOP HEADER: Back button | "Profil Jastiper" | Share button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFEFF4FA))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.common_back),
                        tint = textPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.jastiper_detail_header_title),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp
                    ),
                    color = textPrimary
                )

                IconButton(
                    onClick = { /* Share */ },
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(if (isDark) Color.White.copy(alpha = 0.08f) else Color(0xFFEFF4FA))
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = stringResource(R.string.jastiper_detail_share_desc),
                        tint = textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // PROFILE CARD
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(cardBg)
                    .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(22.dp))
                    .padding(18.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    GlassAvatar(
                        name = jastiper.name,
                        imageRes = if (jastiper.name.contains("Zahara", ignoreCase = true)) R.drawable.img_avatar_zahara else null,
                        photoUrl = jastiper.jastiperPhotoUrl,
                        size = 72.dp,
                        isOnline = true
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = jastiper.name,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp
                            ),
                            color = textPrimary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(PresUEmerald)
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = PresUAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = stringResource(
                                R.string.jastiper_detail_reviews_summary_fmt,
                                jastiper.rating.toString(),
                                jastiper.reviewsCount
                            ),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            ),
                            color = textPrimary
                        )
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Text(
                        text = stringResource(R.string.jastiper_detail_default_major),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = textSecondary
                    )
                    Text(
                        text = stringResource(R.string.jastiper_detail_default_campus_batch),
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = textSecondary
                    )

                    Spacer(modifier = Modifier.height(16.dp))

                    // 3 STAT COUNTERS
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(if (isDark) Color(0x33000000) else Color(0xFFF6F9FD))
                            .padding(vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceAround,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${jastiper.completedOrders}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = PresUBlue
                            )
                            Text(
                                text = stringResource(R.string.jastiper_detail_completed_orders),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = textSecondary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(cardBorder)
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${jastiper.completedTrips}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = PresUBlue
                            )
                            Text(
                                text = stringResource(R.string.jastiper_detail_completed_trips),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = textSecondary
                            )
                        }

                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(26.dp)
                                .background(cardBorder)
                        )

                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "${jastiper.rating}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = PresUBlue
                            )
                            Text(
                                text = stringResource(R.string.jastiper_detail_rating_label),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = textSecondary
                            )
                        }
                    }
                }
            }

            // TABS: Info | Ulasan
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isDark) Color(0x33000000) else Color(0xFFEFF4FA))
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selectedTabIndex == 0) (if (isDark) Color(0xFF1B3252) else Color.White) else Color.Transparent)
                        .clickable { selectedTabIndex = 0 }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.jastiper_detail_tab_info),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selectedTabIndex == 0) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selectedTabIndex == 0) PresUBlue else textSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (selectedTabIndex == 1) (if (isDark) Color(0xFF1B3252) else Color.White) else Color.Transparent)
                        .clickable { selectedTabIndex = 1 }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.jastiper_detail_tab_reviews),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (selectedTabIndex == 1) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (selectedTabIndex == 1) PresUBlue else textSecondary
                    )
                }
            }

            if (selectedTabIndex == 0) {
                // INFO DETAILS LIST CARD
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        InfoRowItem(
                            icon = Icons.Default.LocationOn,
                            label = stringResource(R.string.jastiper_detail_current_dest),
                            value = jastiper.headingTo
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Timer,
                                    contentDescription = null,
                                    tint = PresUBlue,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = stringResource(R.string.jastiper_detail_trip_status),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = textSecondary
                                )
                            }
                            GlassBadge(
                                text = TripStatus.AT_DESTINATION.localizedDisplayName(),
                                color = PresUBlue,
                                backgroundColor = PresUBlueLight
                            )
                        }

                        InfoRowItem(
                            icon = Icons.Default.AccessTime,
                            label = stringResource(R.string.jastiper_detail_depart_label),
                            value = jastiper.departureTime
                        )

                        InfoRowItem(
                            icon = Icons.Default.AccessTime,
                            label = stringResource(R.string.jastiper_detail_eta),
                            value = jastiper.returnEstimate
                        )

                        // Capacity Row with progress
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.Group,
                                        contentDescription = null,
                                        tint = PresUBlue,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = stringResource(R.string.jastiper_detail_capacity_label),
                                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                        color = textSecondary
                                    )
                                }
                                Text(
                                    text = stringResource(
                                        R.string.jastiper_detail_ratio_fmt,
                                        jastiper.currentOrders,
                                        jastiper.maxOrders
                                    ),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp
                                    ),
                                    color = textPrimary
                                )
                            }
                            LinearProgressIndicator(
                                progress = { jastiper.currentOrders.toFloat() / jastiper.maxOrders.coerceAtLeast(1) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = PresUEmerald,
                                trackColor = if (isDark) Color.White.copy(alpha = 0.1f) else Color(0xFFE2EAF4)
                            )
                        }

                        InfoRowItem(
                            icon = Icons.Default.Sell,
                            label = stringResource(R.string.jastiper_detail_fee),
                            value = jastiper.jastipFee
                        )

                        // Notes
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
                            Icon(
                                imageVector = Icons.Default.Description,
                                contentDescription = null,
                                tint = PresUBlue,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.jastiper_detail_notes_short),
                                    style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                                    color = textSecondary
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = jastiper.notes,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = 18.sp
                                    ),
                                    color = textPrimary
                                )
                            }
                        }
                    }
                }
            } else {
                // ULASAN TAB CONTENT
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(cardBg)
                        .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(22.dp))
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        ReviewItem("Fayruz Novarendi", "Titipannya aman banget, fast respon dan ramah!", "5.0")
                        ReviewItem("Chinta Carelina", "Makasih ya Zahara, dibeliin sesuai pesanan tepat waktu.", "5.0")
                        ReviewItem("Yoseph Sihite", "Jastiper andalan buat titip belanjaan di AEON Mall.", "4.8")
                    }
                }
            }

            Spacer(modifier = Modifier.height(4.dp))

            // BOTTOM ACTION BUTTONS: [ Chat (outlined) ] [ Request Jastip (filled) ]
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(cardBg)
                        .border(BorderStroke(1.5.dp, PresUBlue), RoundedCornerShape(26.dp))
                        .clickable {
                            onDismiss()
                            onChatJastiper(jastiper.id)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = null,
                            tint = PresUBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.common_chat),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            ),
                            color = PresUBlue
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1.5f)
                        .height(52.dp)
                        .clip(RoundedCornerShape(26.dp))
                        .background(PresUBlue)
                        .clickable {
                            onDismiss()
                            onRequestJastip(jastiper)
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.jastiper_detail_request_short_btn),
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        ),
                        color = Color.White
                    )
                }
            }
        }
        }
    }
}

@Composable
private fun InfoRowItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = PresUBlue,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall.copy(fontSize = 13.sp),
                color = textSecondary
            )
        }

        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            ),
            color = textPrimary
        )
    }
}

@Composable
private fun ReviewItem(name: String, comment: String, rating: String) {
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(text = name, style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold), color = textPrimary)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(imageVector = Icons.Default.Star, contentDescription = null, tint = PresUAmber, modifier = Modifier.size(12.dp))
                Spacer(modifier = Modifier.width(2.dp))
                Text(text = rating, style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold), color = textPrimary)
            }
        }
        Text(text = comment, style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp), color = textSecondary)
    }
}
