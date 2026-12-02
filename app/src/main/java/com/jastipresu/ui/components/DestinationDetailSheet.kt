package com.jastipresu.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import android.content.Intent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jastipresu.R
import com.jastipresu.domain.model.ActiveJastiper
import com.jastipresu.domain.model.ShoppingSpot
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
fun DestinationDetailSheet(
    spot: ShoppingSpot,
    activeJastipers: List<ActiveJastiper>,
    onDismiss: () -> Unit,
    onSelectJastiper: (ActiveJastiper) -> Unit,
    onRequestJastip: (ActiveJastiper) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isDark = isSystemInDarkTheme()
    val textPrimary = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    val textSecondary = if (isDark) LiquidTextSecondary else LiquidTextSecondaryLight
    val cardBg = if (isDark) Color(0xCC132644) else Color.White
    val cardBorder = if (isDark) LiquidGlassBorder else Color(0xFFE2EAF4)

    val popularStores = listOf(
        Pair("AEON", "Supermarket"),
        Pair("Uniqlo", "Fashion"),
        Pair("Starbucks", "F&B"),
        Pair("Gramedia", "Books")
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = if (isDark) LiquidGlassSurface else Color(0xFFF7FAFD),
        modifier = Modifier.testTag("destination_detail_sheet")
    ) {
        ProvideJastipKuLocale {
        val localizedStores = listOf(
            Pair("AEON", stringResource(R.string.dest_detail_store_supermarket)),
            Pair("Uniqlo", stringResource(R.string.dest_detail_store_fashion)),
            Pair("Starbucks", stringResource(R.string.dest_detail_store_fnb)),
            Pair("Gramedia", stringResource(R.string.dest_detail_store_books))
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 36.dp)
                .verticalScroll(rememberScrollState())
        ) {
            // TOP BAR OVER HERO
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(210.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_aeon_deltamas),
                    contentDescription = spot.name,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back),
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    val context = LocalContext.current
                    val shareSubject = stringResource(R.string.dest_detail_share_subject_fmt, spot.name)
                    val shareBody = stringResource(
                        R.string.dest_detail_share_body_fmt,
                        spot.name,
                        spot.area,
                        spot.distance,
                        spot.description
                    )
                    val shareChooser = stringResource(R.string.dest_detail_share_chooser)
                    IconButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, shareSubject)
                                putExtra(Intent.EXTRA_TEXT, shareBody)
                            }
                            context.startActivity(Intent.createChooser(sendIntent, shareChooser))
                        },
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = stringResource(R.string.jastiper_detail_share_desc),
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // CONTENT
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // TITLE & DISTANCE ROW
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = spot.name,
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 22.sp
                            ),
                            color = textPrimary
                        )
                        Text(
                            text = spot.area,
                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 13.sp),
                            color = textSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isDark) Color(0x330066FF) else PresUBlueLight)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = PresUBlue,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = spot.distance,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            ),
                            color = PresUBlue
                        )
                    }
                }

                // DESCRIPTION
                Text(
                    text = spot.description,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 13.sp,
                        lineHeight = 19.sp
                    ),
                    color = textSecondary
                )

                // CATEGORY CHIPS
                val catFashion = stringResource(R.string.dest_detail_cat_fashion)
                val catFnb = stringResource(R.string.dest_detail_cat_fnb)
                val catLifestyle = stringResource(R.string.dest_detail_cat_lifestyle)
                val catGroceries = stringResource(R.string.dest_detail_cat_groceries)
                val categories = remember(catFashion, catFnb, catLifestyle, catGroceries) {
                    listOf(catFashion, catFnb, catLifestyle, catGroceries)
                }
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(categories) { cat ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isDark) Color(0x33000000) else Color(0xFFF1F5FB))
                                .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(14.dp))
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = cat,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp
                                ),
                                color = textPrimary
                            )
                        }
                    }
                }

                // HIGHLIGHT STATS 3 COLUMNS
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(cardBg)
                        .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(18.dp))
                        .padding(vertical = 14.dp, horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "12",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp),
                            color = PresUBlue
                        )
                        Text(
                            text = stringResource(R.string.dest_detail_stat_jastipers),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = textSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(cardBorder)
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "50+",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp),
                            color = PresUBlue
                        )
                        Text(
                            text = stringResource(R.string.dest_detail_stat_stores),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = textSecondary
                        )
                    }

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(28.dp)
                            .background(cardBorder)
                    )

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "± 2.4 km",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold, fontSize = 17.sp),
                            color = PresUBlue
                        )
                        Text(
                            text = stringResource(R.string.dest_detail_stat_distance_pu),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                            color = textSecondary
                        )
                    }
                }

                // TOKO POPULER SECTION
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.dest_detail_popular_stores_title),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                            color = textPrimary
                        )
                        Text(
                            text = "${stringResource(R.string.common_see_all)} >",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 12.sp),
                            color = PresUBlue
                        )
                    }

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(localizedStores) { (name, cat) ->
                            Box(
                                modifier = Modifier
                                    .width(110.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(cardBg)
                                    .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(16.dp))
                                    .padding(12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(if (isDark) Color.White.copy(alpha = 0.08f) else PresUBlueLight),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Store,
                                            contentDescription = null,
                                            tint = PresUBlue,
                                            modifier = Modifier.size(22.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    Text(
                                        text = name,
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        ),
                                        color = textPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = textSecondary,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }

                // JASTIPER DI DESTINASI INI
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = stringResource(R.string.dest_detail_jastipers_here_title),
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold, fontSize = 16.sp),
                        color = textPrimary
                    )

                    activeJastipers.take(3).forEach { jastiper ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(cardBg)
                                .border(BorderStroke(1.dp, cardBorder), RoundedCornerShape(18.dp))
                                .clickable { onSelectJastiper(jastiper) }
                                .padding(14.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                GlassAvatar(
                                    name = jastiper.name,
                                    imageRes = if (jastiper.name.contains("Zahara", ignoreCase = true)) R.drawable.img_avatar_zahara else null,
                                    size = 46.dp,
                                    isOnline = true
                                )

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = jastiper.name,
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp
                                        ),
                                        color = textPrimary
                                    )

                                    Spacer(modifier = Modifier.height(2.dp))

                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Default.Star,
                                            contentDescription = null,
                                            tint = PresUAmber,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(2.dp))
                                        Text(
                                            text = stringResource(
                                                R.string.dest_detail_rating_orders_fmt,
                                                jastiper.rating.toString(),
                                                jastiper.completedOrders
                                            ),
                                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                                            color = textSecondary
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    GlassBadge(
                                        text = jastiper.status.localizedDisplayName(),
                                        color = if (jastiper.status == com.jastipresu.domain.model.TripStatus.AT_DESTINATION) PresUBlue else PresUEmerald,
                                        backgroundColor = if (jastiper.status == com.jastipresu.domain.model.TripStatus.AT_DESTINATION) PresUBlueLight else PresUEmeraldLight
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = "${jastiper.currentOrders}/${jastiper.maxOrders}",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        color = textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        }
    }
}
