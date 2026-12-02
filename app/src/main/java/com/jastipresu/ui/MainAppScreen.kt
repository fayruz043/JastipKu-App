package com.jastipresu.ui

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Build
import android.os.Looper
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.jastipresu.R
import com.jastipresu.data.notification.AppNotificationAction
import com.jastipresu.data.notification.NotificationCoordinationState
import com.jastipresu.data.preferences.NotificationPreferences
import com.jastipresu.data.preferences.NotificationPreferencesRepository
import com.jastipresu.domain.model.UserMode
import com.jastipresu.navigation.Screen
import com.jastipresu.ui.components.GlassBackground
import com.jastipresu.ui.components.JastipKuAlertDialog
import com.jastipresu.ui.components.VoiceCallOverlay
import kotlinx.coroutines.launch
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.LiquidGlassBorder
import com.jastipresu.ui.theme.LiquidGlassSurface
import com.jastipresu.ui.theme.LiquidGlassSurfaceLight
import com.jastipresu.ui.theme.LiquidTextMuted
import com.jastipresu.ui.theme.LiquidTextPrimary
import com.jastipresu.ui.theme.LiquidTextPrimaryLight
import com.jastipresu.ui.theme.LiquidTextSecondaryLight
import com.jastipresu.ui.theme.PresUBlue
import com.jastipresu.ui.theme.PresUBlueLight
import com.jastipresu.ui.theme.PresURose
import com.jastipresu.ui.theme.PresUSkyBlue
import com.jastipresu.ui.theme.rememberReducedMotionEnabled
import com.jastipresu.viewmodel.ExploreViewModel
import com.jastipresu.viewmodel.HomeViewModel
import com.jastipresu.viewmodel.MessagesViewModel
import com.jastipresu.viewmodel.OrdersViewModel
import com.jastipresu.viewmodel.ProfileViewModel
import com.jastipresu.viewmodel.VoiceCallViewModel

@Composable
fun MainAppScreen(
    homeViewModel: HomeViewModel,
    exploreViewModel: ExploreViewModel,
    messagesViewModel: MessagesViewModel,
    profileViewModel: ProfileViewModel,
    ordersViewModel: OrdersViewModel,
    navController: NavHostController = rememberNavController(),
    voiceCallViewModel: VoiceCallViewModel? = null,
    modifier: Modifier = Modifier,
) {
    MainAppScreenContent(
        homeViewModel = homeViewModel,
        exploreViewModelProvider = remember(exploreViewModel) { { exploreViewModel } },
        messagesViewModel = messagesViewModel,
        profileViewModelProvider = remember(profileViewModel) { { profileViewModel } },
        ordersViewModelProvider = remember(ordersViewModel) { { ordersViewModel } },
        navController = navController,
        voiceCallViewModel = voiceCallViewModel,
        modifier = modifier
    )
}

@Composable
fun MainAppScreen(
    homeViewModel: HomeViewModel,
    exploreViewModelProvider: () -> ExploreViewModel,
    messagesViewModel: MessagesViewModel,
    profileViewModelProvider: () -> ProfileViewModel,
    ordersViewModelProvider: () -> OrdersViewModel,
    navController: NavHostController = rememberNavController(),
    voiceCallViewModel: VoiceCallViewModel? = null,
    pendingNotificationAction: AppNotificationAction? = null,
    onConsumeNotificationAction: () -> Unit = {},
    notificationPreferencesRepository: NotificationPreferencesRepository? = null,
    modifier: Modifier = Modifier,
) {
    MainAppScreenContent(
        homeViewModel = homeViewModel,
        exploreViewModelProvider = exploreViewModelProvider,
        messagesViewModel = messagesViewModel,
        profileViewModelProvider = profileViewModelProvider,
        ordersViewModelProvider = ordersViewModelProvider,
        navController = navController,
        voiceCallViewModel = voiceCallViewModel,
        pendingNotificationAction = pendingNotificationAction,
        onConsumeNotificationAction = onConsumeNotificationAction,
        notificationPreferencesRepository = notificationPreferencesRepository,
        modifier = modifier
    )
}

@Composable
private fun MainAppScreenContent(
    homeViewModel: HomeViewModel,
    exploreViewModelProvider: () -> ExploreViewModel,
    messagesViewModel: MessagesViewModel,
    profileViewModelProvider: () -> ProfileViewModel,
    ordersViewModelProvider: () -> OrdersViewModel,
    navController: NavHostController = rememberNavController(),
    voiceCallViewModel: VoiceCallViewModel? = null,
    pendingNotificationAction: AppNotificationAction? = null,
    onConsumeNotificationAction: () -> Unit = {},
    notificationPreferencesRepository: NotificationPreferencesRepository? = null,
    modifier: Modifier = Modifier,
) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Home.route

    // Narrow selectors prevent chat typing or message updates from recomposing the whole root & nav bar
    val currentUserId by remember(messagesViewModel) {
        messagesViewModel.uiState
            .map { it.currentUserId }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = messagesViewModel.uiState.value.currentUserId)

    val selectedConversationId by remember(messagesViewModel) {
        messagesViewModel.uiState
            .map { it.selectedConversation?.id }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = messagesViewModel.uiState.value.selectedConversation?.id)

    val hasSelectedConversation = selectedConversationId != null

    val unreadCount by remember(messagesViewModel) {
        messagesViewModel.uiState
            .map { state -> state.conversations.sumOf { it.unreadCount } }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(initialValue = messagesViewModel.uiState.value.conversations.sumOf { it.unreadCount })

    val isChatDetailOpen = currentRoute == Screen.Messages.route && hasSelectedConversation
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(currentRoute, selectedConversationId) {
        NotificationCoordinationState.activeChatConversationId =
            if (currentRoute == Screen.Messages.route) selectedConversationId else null
    }

    val voiceCallUiStateState = voiceCallViewModel?.uiState?.collectAsStateWithLifecycle()
    val voiceCallUiState = voiceCallUiStateState?.value

    LaunchedEffect(currentUserId, voiceCallViewModel) {
        if (voiceCallViewModel != null && currentUserId.isNotBlank()) {
            voiceCallViewModel.startListeningForIncomingCalls(currentUserId)
        }
    }

    JastiperLiveLocationCoordinator(homeViewModel = homeViewModel)

    var pendingAcceptCall by remember { mutableStateOf(false) }
    val acceptCallPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        val shouldAccept = pendingAcceptCall
        pendingAcceptCall = false
        if (isGranted && shouldAccept) {
            voiceCallViewModel?.acceptIncomingCall(context)
        } else if (!isGranted) {
            voiceCallViewModel?.showFeedback(context.getString(R.string.permission_mic_required_incoming_call))
        }
    }

    LaunchedEffect(pendingNotificationAction, currentUserId) {
        val action = pendingNotificationAction ?: return@LaunchedEffect
        if (currentUserId.isBlank()) return@LaunchedEffect

        when (action) {
            is AppNotificationAction.OpenChat -> {
                navController.navigateToTab(Screen.Messages.route)
                messagesViewModel.openConversationById(action.conversationId)
            }
            is AppNotificationAction.IncomingCall -> {
                val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (action.autoAccept && !hasMic) {
                    pendingAcceptCall = true
                    voiceCallViewModel?.handleNotificationCallAction(
                        context = context,
                        conversationId = action.conversationId,
                        callId = action.callId,
                        expectedUserId = currentUserId,
                        autoAccept = false
                    )
                    acceptCallPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                } else {
                    voiceCallViewModel?.handleNotificationCallAction(
                        context = context,
                        conversationId = action.conversationId,
                        callId = action.callId,
                        expectedUserId = currentUserId,
                        autoAccept = action.autoAccept
                    )
                }
            }
        }
        onConsumeNotificationAction()
    }

    val savedNotifPrefsState = notificationPreferencesRepository?.preferences?.collectAsStateWithLifecycle(
        initialValue = null
    )
    val savedNotifPrefs = savedNotifPrefsState?.value
    var dismissedNotifRationaleThisSession by remember { mutableStateOf(false) }
    val postNotificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Respect user grant or denial gracefully without forcing */ }

    val shouldShowNotifPermissionRationale = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
        currentUserId.isNotBlank() &&
        savedNotifPrefs != null &&
        !savedNotifPrefs.hasPromptedNotificationPermission &&
        !dismissedNotifRationaleThisSession &&
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) != PackageManager.PERMISSION_GRANTED

    val reducedMotion = rememberReducedMotionEnabled()

    GlassBackground(modifier = modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWideScreen = maxWidth >= 600.dp

            if (isWideScreen) {
                // Adaptive wide layout for tablets
                Row(modifier = Modifier.fillMaxSize()) {
                    TabletNavigationRail(
                        currentRoute = currentRoute,
                        unreadCount = unreadCount,
                        onNavigate = { screen ->
                            navController.navigateToTab(screen.route)
                        }
                    )

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        AppNavHost(
                            navController = navController,
                            homeViewModel = homeViewModel,
                            exploreViewModelProvider = exploreViewModelProvider,
                            messagesViewModel = messagesViewModel,
                            profileViewModelProvider = profileViewModelProvider,
                            ordersViewModelProvider = ordersViewModelProvider,
                            voiceCallViewModel = voiceCallViewModel,
                            reducedMotion = reducedMotion
                        )
                    }
                }
            } else {
                // Standard phone layout with stationary frosted floating Bottom Navigation Bar
                Box(modifier = Modifier.fillMaxSize()) {
                    AppNavHost(
                        navController = navController,
                        homeViewModel = homeViewModel,
                        exploreViewModelProvider = exploreViewModelProvider,
                        messagesViewModel = messagesViewModel,
                        profileViewModelProvider = profileViewModelProvider,
                        ordersViewModelProvider = ordersViewModelProvider,
                        voiceCallViewModel = voiceCallViewModel,
                        reducedMotion = reducedMotion,
                        modifier = Modifier.fillMaxSize()
                    )

                    AnimatedVisibility(
                        visible = !isChatDetailOpen,
                        enter = if (reducedMotion) EnterTransition.None else {
                            slideInVertically(
                                animationSpec = tween(JastipKuTokens.Duration.nav, easing = LinearOutSlowInEasing)
                            ) { it } + fadeIn(tween(JastipKuTokens.Duration.fast))
                        },
                        exit = if (reducedMotion) ExitTransition.None else {
                            slideOutVertically(
                                animationSpec = tween(JastipKuTokens.Duration.fast, easing = FastOutLinearInEasing)
                            ) { it } + fadeOut(tween(JastipKuTokens.Duration.fast))
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        FloatingBottomNavBar(
                            currentRoute = currentRoute,
                            unreadCount = unreadCount,
                            reducedMotion = reducedMotion,
                            onNavigate = { screen ->
                                navController.navigateToTab(screen.route)
                            }
                        )
                    }
                }
            }
        }
    }

    if (voiceCallViewModel != null && voiceCallUiState != null) {
        VoiceCallOverlay(
            uiState = voiceCallUiState,
            currentUserId = currentUserId,
            onAcceptCall = {
                val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (hasMic) {
                    voiceCallViewModel.acceptIncomingCall(context)
                } else {
                    pendingAcceptCall = true
                    acceptCallPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            onRejectCall = { voiceCallViewModel.rejectIncomingCall() },
            onEndCall = { voiceCallViewModel.endActiveCall() },
            onToggleMute = { voiceCallViewModel.toggleMute() },
            onToggleSpeaker = { voiceCallViewModel.toggleSpeaker() }
        )
    }

    if (shouldShowNotifPermissionRationale) {
        JastipKuAlertDialog(
            onDismissRequest = {
                dismissedNotifRationaleThisSession = true
                coroutineScope.launch {
                    notificationPreferencesRepository?.markNotificationPermissionPrompted()
                }
            },
            modifier = Modifier.testTag("post_notifications_rationale_dialog"),
            title = {
                Text(
                    text = stringResource(R.string.notif_permission_prompt_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.notif_permission_prompt_desc),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        dismissedNotifRationaleThisSession = true
                        coroutineScope.launch {
                            notificationPreferencesRepository?.markNotificationPermissionPrompted()
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            postNotificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("notif_permission_allow_btn")
                ) {
                    Text(stringResource(R.string.notif_permission_prompt_allow))
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        dismissedNotifRationaleThisSession = true
                        coroutineScope.launch {
                            notificationPreferencesRepository?.markNotificationPermissionPrompted()
                        }
                    },
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("notif_permission_later_btn")
                ) {
                    Text(stringResource(R.string.notif_permission_prompt_later))
                }
            }
        )
    }
}

private fun NavHostController.navigateToTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
private fun AppNavHost(
    navController: NavHostController,
    homeViewModel: HomeViewModel,
    exploreViewModelProvider: () -> ExploreViewModel,
    messagesViewModel: MessagesViewModel,
    profileViewModelProvider: () -> ProfileViewModel,
    ordersViewModelProvider: () -> OrdersViewModel,
    voiceCallViewModel: VoiceCallViewModel? = null,
    reducedMotion: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val enterDuration = if (reducedMotion) 0 else JastipKuTokens.Duration.nav
    val exitDuration = if (reducedMotion) 0 else JastipKuTokens.Duration.fast

    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        enterTransition = {
            if (reducedMotion ||
                targetState.destination.route == Screen.Explore.route ||
                initialState.destination.route == Screen.Explore.route
            ) {
                EnterTransition.None
            } else {
                fadeIn(animationSpec = tween(enterDuration, easing = LinearOutSlowInEasing)) +
                    slideInVertically(animationSpec = tween(enterDuration, easing = LinearOutSlowInEasing)) { it / 48 }
            }
        },
        exitTransition = {
            if (reducedMotion ||
                initialState.destination.route == Screen.Explore.route ||
                targetState.destination.route == Screen.Explore.route
            ) {
                ExitTransition.None
            } else {
                fadeOut(animationSpec = tween(exitDuration, easing = FastOutLinearInEasing))
            }
        },
        popEnterTransition = {
            if (reducedMotion ||
                targetState.destination.route == Screen.Explore.route ||
                initialState.destination.route == Screen.Explore.route
            ) {
                EnterTransition.None
            } else {
                fadeIn(animationSpec = tween(enterDuration, easing = LinearOutSlowInEasing))
            }
        },
        popExitTransition = {
            if (reducedMotion ||
                initialState.destination.route == Screen.Explore.route ||
                targetState.destination.route == Screen.Explore.route
            ) {
                ExitTransition.None
            } else {
                fadeOut(animationSpec = tween(exitDuration, easing = FastOutLinearInEasing)) +
                    slideOutVertically(animationSpec = tween(exitDuration, easing = FastOutLinearInEasing)) { it / 48 }
            }
        },
        modifier = modifier
    ) {
        composable(Screen.Home.route) {
            HomeScreen(
                viewModel = homeViewModel,
                showBackground = false,
                onNavigateToExplore = {
                    navController.navigateToTab(Screen.Explore.route)
                },
                onNavigateToMessages = {
                    navController.navigateToTab(Screen.Messages.route)
                },
                onNavigateToProfile = {
                    navController.navigateToTab(Screen.Profile.route)
                }
            )
        }

        composable(Screen.Explore.route) {
            val exploreVm = remember(exploreViewModelProvider) { exploreViewModelProvider() }
            ExploreScreen(
                viewModel = exploreVm,
                showBackground = false,
                manageGpsUpdatesInParent = true,
                onNavigateToMessages = {
                    navController.navigateToTab(Screen.Messages.route)
                }
            )
        }

        composable(Screen.Messages.route) {
            MessagesScreen(
                viewModel = messagesViewModel,
                showBackground = false,
                voiceCallViewModel = voiceCallViewModel,
                showVoiceCallOverlay = (voiceCallViewModel == null)
            )
        }

        composable(Screen.Orders.route) {
            val ordersVm = remember(ordersViewModelProvider) { ordersViewModelProvider() }
            OrdersScreen(
                ordersViewModel = ordersVm,
                showBackground = false,
                onNavigateToMessages = {
                    navController.navigateToTab(Screen.Messages.route)
                },
                onNavigateToExplore = {
                    navController.navigateToTab(Screen.Explore.route)
                },
                onNavigateToHome = {
                    navController.navigateToTab(Screen.Home.route)
                }
            )
        }

        composable(Screen.Profile.route) {
            val profileVm = remember(profileViewModelProvider) { profileViewModelProvider() }
            ProfileScreen(
                viewModel = profileVm,
                showBackground = false
            )
        }
    }
}

/**
 * Floating & subtly frosted bottom navigation bar for JastipKu:
 * - Translucent frosted surface keeping underlying content readable
 * - Clear blue active pill and bold compact typography
 * - 5 fixed tabs: Home, Explore, Messages, Pesanan, Profile
 * - Respects WindowInsets.navigationBars and >= 48dp accessible touch targets
 */
@Composable
private fun FloatingBottomNavBar(
    currentRoute: String,
    unreadCount: Int,
    reducedMotion: Boolean = false,
    onNavigate: (Screen) -> Unit,
) {
    val isDark = isSystemInDarkTheme()

    val navBg = remember(isDark) {
        if (isDark) {
            Brush.verticalGradient(
                listOf(Color(0xF0102038), Color(0xEB0A1628))
            )
        } else {
            Brush.verticalGradient(
                listOf(Color(0xF5FFFFFF), Color(0xE8F8FAFC))
            )
        }
    }
    val navBorder = if (isDark) LiquidGlassBorder else Color(0xFFD9E2EF)
    val navBarShape = remember { RoundedCornerShape(JastipKuTokens.Radius.navBar) }
    val navBorderStroke = remember(navBorder) {
        BorderStroke(JastipKuTokens.Surface.hairlineWidth, navBorder)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = JastipKuTokens.Spacing.lg, vertical = 10.dp)
            .testTag("floating_bottom_nav_bar"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 560.dp)
                .fillMaxWidth()
                .shadow(
                    elevation = JastipKuTokens.Elevation.floating,
                    shape = navBarShape,
                    ambientColor = if (isDark) Color(0x80000000) else Color(0x170B1220),
                    spotColor = Color(0x240066FF)
                )
                .clip(navBarShape)
                .background(navBg)
                .border(navBorderStroke, navBarShape)
                .padding(horizontal = 6.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Screen.bottomNavDestinations.forEach { destination ->
                    val selected = currentRoute == destination.route

                    FloatingNavItem(
                        destination = destination,
                        selected = selected,
                        badgeCount = if (destination == Screen.Messages) unreadCount else 0,
                        reducedMotion = reducedMotion,
                        onClick = { onNavigate(destination) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

private val FloatingNavItemShape = RoundedCornerShape(24.dp)

@Composable
private fun FloatingNavItem(
    destination: Screen,
    selected: Boolean,
    badgeCount: Int = 0,
    reducedMotion: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()
    val activeColor = if (isDark) PresUSkyBlue else PresUBlue
    val inactiveColor = if (isDark) LiquidTextMuted else JastipKuTokens.Colors.Light.inkSecondary
    val animDuration = if (reducedMotion) 0 else JastipKuTokens.Duration.fast

    val icon = if (selected) {
        destination.selectedIcon ?: destination.unselectedIcon
    } else {
        destination.unselectedIcon ?: destination.selectedIcon
    }

    val selectedBgState = animateColorAsState(
        targetValue = if (selected) {
            if (isDark) PresUSkyBlue.copy(alpha = 0.18f) else Color(0x160066FF)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = animDuration, easing = FastOutSlowInEasing),
        label = "nav_item_bg_${destination.route}"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) activeColor else inactiveColor,
        animationSpec = tween(durationMillis = animDuration, easing = FastOutSlowInEasing),
        label = "nav_item_tint_${destination.route}"
    )

    val destinationTitle = stringResource(destination.titleRes)

    Box(
        modifier = modifier
            .heightIn(min = JastipKuTokens.Surface.minTouchTarget)
            .clip(FloatingNavItemShape)
            .drawBehind {
                val bg = selectedBgState.value
                if (bg.alpha > 0f) drawRect(bg)
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(color = activeColor),
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 6.dp)
            .testTag("nav_item_${destination.route}"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (icon != null) {
                BadgedBox(
                    badge = {
                        if (badgeCount > 0) {
                            Badge(
                                containerColor = PresURose,
                                contentColor = Color.White
                            ) {
                                Text(
                                    text = "$badgeCount",
                                    fontFamily = JastipKuFontFamilies.mono,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = destinationTitle,
                        tint = contentColor,
                        modifier = Modifier.size(JastipKuTokens.IconSize.nav)
                    )
                }
            }
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = destinationTitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JastipKuFontFamilies.compact,
                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 11.sp
                ),
                color = contentColor,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TabletNavigationRail(
    currentRoute: String,
    unreadCount: Int,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isDark = isSystemInDarkTheme()

    NavigationRail(
        modifier = modifier
            .fillMaxHeight()
            .testTag("tablet_navigation_rail"),
        containerColor = if (isDark) LiquidGlassSurface else LiquidGlassSurfaceLight,
        contentColor = if (isDark) LiquidTextPrimary else LiquidTextPrimaryLight
    ) {
        Spacer(modifier = Modifier.height(24.dp))

        Screen.bottomNavDestinations.forEach { destination ->
            val selected = currentRoute == destination.route
            val destinationTitle = stringResource(destination.titleRes)
            val icon = if (selected) {
                destination.selectedIcon ?: destination.unselectedIcon
            } else {
                destination.unselectedIcon ?: destination.selectedIcon
            }

            NavigationRailItem(
                selected = selected,
                onClick = { onNavigate(destination) },
                icon = {
                    if (icon != null) {
                        BadgedBox(
                            badge = {
                                if (destination == Screen.Messages && unreadCount > 0) {
                                    Badge(containerColor = PresURose, contentColor = Color.White) {
                                        Text("$unreadCount", fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = destinationTitle,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                },
                label = {
                    Text(
                        text = destinationTitle,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = JastipKuFontFamilies.compact,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                },
                colors = NavigationRailItemDefaults.colors(
                    selectedIconColor = PresUBlue,
                    selectedTextColor = PresUBlue,
                    indicatorColor = if (isDark) PresUBlue.copy(alpha = 0.2f) else PresUBlueLight,
                    unselectedIconColor = if (isDark) LiquidTextMuted else LiquidTextSecondaryLight,
                    unselectedTextColor = if (isDark) LiquidTextMuted else LiquidTextSecondaryLight
                ),
                modifier = Modifier.testTag("tablet_nav_${destination.route}")
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun JastiperLiveLocationCoordinator(
    homeViewModel: HomeViewModel,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val homeState by remember(homeViewModel) {
        homeViewModel.uiState
            .map { state ->
                Triple(
                    state.user?.id.orEmpty(),
                    state.currentMode,
                    state.activeTrip
                )
            }
            .distinctUntilChanged()
    }.collectAsStateWithLifecycle(
        initialValue = Triple(
            homeViewModel.uiState.value.user?.id.orEmpty(),
            homeViewModel.uiState.value.currentMode,
            homeViewModel.uiState.value.activeTrip
        )
    )

    val userId = homeState.first
    val currentMode = homeState.second
    val activeTrip = homeState.third

    fun checkPermission(): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    var hasLocationPermission by remember { mutableStateOf(checkPermission()) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasLocationPermission = checkPermission()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val isEligibleForSharing = userId.isNotBlank() &&
        currentMode == UserMode.JASTIPER &&
        activeTrip != null &&
        activeTrip.status.isActive &&
        activeTrip.isLocationSharingEnabled

    // Ensure non-eligible sessions never keep stale active markers in Firestore
    LaunchedEffect(userId, isEligibleForSharing) {
        if (userId.isNotBlank() && !isEligibleForSharing) {
            homeViewModel.stopJastiperLocationSharing()
        }
    }

    val activeTripId = activeTrip?.id.orEmpty()
    val shouldBroadcast = isEligibleForSharing && hasLocationPermission && activeTripId.isNotBlank()

    DisposableEffect(shouldBroadcast, userId, activeTripId) {
        if (!shouldBroadcast) {
            onDispose { }
        } else {
            val fusedClient = LocationServices.getFusedLocationProviderClient(context)
            val cts = CancellationTokenSource()
            val locationRequest = LocationRequest.Builder(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                12_000L
            )
                .setMinUpdateIntervalMillis(6_000L)
                .setMinUpdateDistanceMeters(0f)
                .build()

            var lastPublishedLoc: Location? = null
            var lastPublishTimeMs = 0L

            fun maybePublish(loc: Location) {
                if (!loc.latitude.isFinite() || !loc.longitude.isFinite()) return
                if (kotlin.math.abs(loc.latitude) < 1e-6 && kotlin.math.abs(loc.longitude) < 1e-6) return
                val now = System.currentTimeMillis()
                val prev = lastPublishedLoc
                val movedFarEnough = prev == null || prev.distanceTo(loc) >= 15f
                val keepaliveDue = (now - lastPublishTimeMs) >= 90_000L
                if (movedFarEnough || keepaliveDue) {
                    lastPublishedLoc = loc
                    lastPublishTimeMs = now
                    val accuracy = if (loc.hasAccuracy()) loc.accuracy.toDouble() else null
                    homeViewModel.publishJastiperLocation(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        isSharing = true,
                        tripId = activeTripId,
                        accuracyMeters = accuracy
                    )
                }
            }

            val locationCallback = object : LocationCallback() {
                override fun onLocationResult(result: LocationResult) {
                    val loc = result.lastLocation ?: return
                    maybePublish(loc)
                }
            }

            try {
                fusedClient.requestLocationUpdates(locationRequest, locationCallback, Looper.getMainLooper())
                fusedClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, cts.token)
                    .addOnSuccessListener { freshLoc: Location? ->
                        if (freshLoc != null) {
                            maybePublish(freshLoc)
                        } else {
                            fusedClient.lastLocation.addOnSuccessListener { cached: Location? ->
                                if (cached != null) maybePublish(cached)
                            }
                        }
                    }
                    .addOnFailureListener {
                        fusedClient.lastLocation.addOnSuccessListener { cached: Location? ->
                            if (cached != null) maybePublish(cached)
                        }
                    }
            } catch (_: SecurityException) {
                hasLocationPermission = false
            }

            onDispose {
                cts.cancel()
                runCatching { fusedClient.removeLocationUpdates(locationCallback) }
            }
        }
    }
}
