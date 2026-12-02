package com.jastipresu.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.ui.graphics.vector.ImageVector
import com.jastipresu.R

/**
 * Screen destinations for JastiPres-U.
 * Main five destinations in order: Home, Explore, Messages, Orders (List Pesanan), Profile.
 */
sealed class Screen(
    val route: String,
    val title: String,
    @StringRes val titleRes: Int,
    val selectedIcon: ImageVector? = null,
    val unselectedIcon: ImageVector? = null,
) {
    data object Welcome : Screen("welcome", "Welcome", R.string.nav_welcome)
    data object Home : Screen("home", "Home", R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home)
    data object Explore : Screen("explore", "Explore", R.string.nav_explore, Icons.Filled.Explore, Icons.Outlined.Explore)
    data object Messages : Screen("messages", "Messages", R.string.nav_messages, Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline)
    data object Orders : Screen("orders", "Pesanan", R.string.nav_orders, Icons.AutoMirrored.Filled.ReceiptLong, Icons.AutoMirrored.Outlined.ReceiptLong)
    data object Profile : Screen("profile", "Profile", R.string.nav_profile, Icons.Filled.Person, Icons.Outlined.PersonOutline)

    companion object {
        val bottomNavDestinations: List<Screen>
            get() = listOf(Home, Explore, Messages, Orders, Profile)
    }
}

