package com.jastipresu

import android.app.Application
import android.content.Intent
import android.os.Bundle
import android.os.SystemClock
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseApp
import com.jastipresu.data.notification.AndroidLocalNotificationDispatcher
import com.jastipresu.data.notification.AppNotificationAction
import com.jastipresu.data.notification.FirestoreFcmTokenRepository
import com.jastipresu.data.notification.NotificationCoordinationState
import com.jastipresu.data.notification.NotificationIntentContract
import com.jastipresu.data.preferences.DataStoreNotificationPreferencesRepository
import com.jastipresu.data.repository.FirestoreJastipRepository
import com.jastipresu.data.repository.FirestoreVoiceCallRepository
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.repository.UserRepositoryImpl
import com.jastipresu.ui.MainAppScreen
import com.jastipresu.ui.SignInScreen
import com.jastipresu.ui.theme.JastipKuTheme
import com.jastipresu.ui.theme.JastipKuTokens
import com.jastipresu.ui.theme.LiquidSlateBg
import com.jastipresu.ui.theme.rememberReducedMotionEnabled
import com.jastipresu.viewmodel.ExploreViewModel
import com.jastipresu.viewmodel.HomeViewModel
import com.jastipresu.viewmodel.MessagesViewModel
import com.jastipresu.viewmodel.OrdersViewModel
import com.jastipresu.viewmodel.ProfileViewModel
import com.jastipresu.viewmodel.VoiceCallViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface StartupAuthState {
    data object Loading : StartupAuthState
    data class Ready(
        val userRepository: UserRepository,
        val initialAuthenticated: Boolean,
        val resolveDurationMs: Long,
    ) : StartupAuthState
}

internal class AuthenticatedSessionHolder(
    private val application: Application,
    private val userRepository: UserRepository,
    val uid: String?,
) {
    val dataRepository: FirestoreJastipRepository by lazy(LazyThreadSafetyMode.NONE) {
        FirestoreJastipRepository(application.applicationContext)
    }

    val notificationPreferencesRepository: DataStoreNotificationPreferencesRepository by lazy(LazyThreadSafetyMode.NONE) {
        DataStoreNotificationPreferencesRepository.fromContext(application.applicationContext)
    }

    val localNotificationDispatcher: AndroidLocalNotificationDispatcher by lazy(LazyThreadSafetyMode.NONE) {
        AndroidLocalNotificationDispatcher(application.applicationContext)
    }

    val homeViewModel: HomeViewModel by lazy(LazyThreadSafetyMode.NONE) {
        HomeViewModel(userRepository, dataRepository)
    }

    val messagesViewModel: MessagesViewModel by lazy(LazyThreadSafetyMode.NONE) {
        MessagesViewModel(
            dataRepository = dataRepository,
            userRepository = userRepository,
            notificationPreferencesRepository = notificationPreferencesRepository,
            localNotificationDispatcher = localNotificationDispatcher
        )
    }

    val voiceCallViewModel: VoiceCallViewModel by lazy(LazyThreadSafetyMode.NONE) {
        VoiceCallViewModel(
            voiceCallRepository = FirestoreVoiceCallRepository(application.applicationContext),
            localNotificationDispatcher = localNotificationDispatcher
        )
    }

    val exploreViewModel: ExploreViewModel by lazy(LazyThreadSafetyMode.NONE) {
        ExploreViewModel(dataRepository, userRepository)
    }

    val ordersViewModel: OrdersViewModel by lazy(LazyThreadSafetyMode.NONE) {
        OrdersViewModel(userRepository, dataRepository)
    }

    val profileViewModel: ProfileViewModel by lazy(LazyThreadSafetyMode.NONE) {
        ProfileViewModel(
            userRepository = userRepository,
            notificationPreferencesRepository = notificationPreferencesRepository
        )
    }

    fun dispose() {
        runCatching { voiceCallViewModel.cleanup() }
        runCatching { dataRepository.dispose() }
    }
}

class MainSessionViewModel(application: Application) : AndroidViewModel(application) {
    private val _startupState = MutableStateFlow<StartupAuthState>(StartupAuthState.Loading)
    val startupState: StateFlow<StartupAuthState> = _startupState.asStateFlow()

    private var activeSessionHolder: AuthenticatedSessionHolder? = null

    init {
        viewModelScope.launch {
            val startMs = SystemClock.elapsedRealtime()
            val ready = withContext(Dispatchers.IO) {
                val appContext = getApplication<Application>().applicationContext
                if (FirebaseApp.getApps(appContext).isEmpty()) {
                    FirebaseApp.initializeApp(appContext)
                }
                configureEmulatorIfRequested(appContext)
                val repo = UserRepositoryImpl(appContext)
                val signedIn = repo.currentFirebaseUser() != null
                StartupAuthState.Ready(
                    userRepository = repo,
                    initialAuthenticated = signedIn,
                    resolveDurationMs = (SystemClock.elapsedRealtime() - startMs).coerceAtLeast(0L)
                )
            }
            _startupState.value = ready
        }
    }

    internal fun getOrCreateSessionHolder(
        userRepository: UserRepository,
        uid: String?,
    ): AuthenticatedSessionHolder {
        val existing = activeSessionHolder
        if (existing != null && existing.uid == uid) {
            return existing
        }
        existing?.dispose()
        val created = AuthenticatedSessionHolder(
            application = getApplication(),
            userRepository = userRepository,
            uid = uid
        )
        activeSessionHolder = created
        return created
    }

    fun releaseSessionIfLoggedOut(isAuthenticated: Boolean) {
        if (!isAuthenticated) {
            activeSessionHolder?.dispose()
            activeSessionHolder = null
        }
    }

    override fun onCleared() {
        activeSessionHolder?.dispose()
        activeSessionHolder = null
        super.onCleared()
    }

    companion object {
        @Volatile
        private var isEmulatorConfigured = false

        private fun configureEmulatorIfRequested(appContext: android.content.Context) {
            val isEmulatorRequested = shouldUseFirebaseEmulator(
                isDebugBuild = BuildConfig.DEBUG,
                emulatorProperty = System.getProperty("use_firebase_emulator")
            )
            if (!isEmulatorRequested || isEmulatorConfigured) return

            synchronized(this) {
                if (isEmulatorConfigured) return
                val auth = com.google.firebase.auth.FirebaseAuth.getInstance()
                auth.useEmulator("10.0.2.2", 9099)

                val databaseId = appContext.getString(R.string.firestore_database_id)
                val firestoreDb = com.google.firebase.firestore.FirebaseFirestore.getInstance(databaseId)
                firestoreDb.useEmulator("10.0.2.2", 8085)

                val storageInstance = runCatching {
                    val app = FirebaseApp.getInstance()
                    val bucket = app.options.storageBucket?.trim()?.removePrefix("gs://")
                    if (!bucket.isNullOrBlank()) {
                        com.google.firebase.storage.FirebaseStorage.getInstance(app, "gs://$bucket")
                    } else {
                        com.google.firebase.storage.FirebaseStorage.getInstance(app)
                    }
                }.getOrElse { com.google.firebase.storage.FirebaseStorage.getInstance() }
                storageInstance.useEmulator("10.0.2.2", 9199)

                isEmulatorConfigured = true
            }
        }
    }
}

class MainActivity : ComponentActivity() {

    private val frameTimingMonitor by lazy(LazyThreadSafetyMode.NONE) {
        com.jastipresu.ui.performance.FrameTimingMonitor()
    }

    private val pendingNotificationAction = MutableStateFlow<AppNotificationAction?>(null)

    override fun attachBaseContext(newBase: android.content.Context) {
        super.attachBaseContext(com.jastipresu.data.preferences.AppLocaleManager.wrapAttachBaseContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        com.jastipresu.data.preferences.AppLocaleManager.syncFromSystem(this)
        com.jastipresu.ui.performance.JastipKuImageLoader.ensureInstalled(this)
        enableEdgeToEdge()

        pendingNotificationAction.value = NotificationIntentContract.consumeLaunchAction(intent)

        val sessionViewModel = ViewModelProvider(this)[MainSessionViewModel::class.java]
        splashScreen.setKeepOnScreenCondition {
            sessionViewModel.startupState.value is StartupAuthState.Loading
        }

        setContent {
            JastipKuTheme {
                val startupState by sessionViewModel.startupState.collectAsStateWithLifecycle()
                val notificationAction by pendingNotificationAction.collectAsStateWithLifecycle()
                when (val state = startupState) {
                    is StartupAuthState.Loading -> {
                        StartupSplashPlaceholder()
                    }
                    is StartupAuthState.Ready -> {
                        AuthSessionRoot(
                            userRepository = state.userRepository,
                            sessionViewModel = sessionViewModel,
                            pendingNotificationAction = notificationAction,
                            onConsumeNotificationAction = { pendingNotificationAction.value = null }
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        NotificationIntentContract.consumeLaunchAction(intent)?.let { action ->
            pendingNotificationAction.value = action
        }
    }

    override fun onStart() {
        super.onStart()
        NotificationCoordinationState.isAppInForeground = true
        android.util.Log.d("JastipKuLifecycle", "MainActivity onStart: isAppInForeground = true")
        frameTimingMonitor.onStart(this)
    }

    override fun onStop() {
        NotificationCoordinationState.isAppInForeground = false
        android.util.Log.d("JastipKuLifecycle", "MainActivity onStop: isAppInForeground = false")
        frameTimingMonitor.onStop(this)
        super.onStop()
    }
}

@Composable
private fun StartupSplashPlaceholder() {
    val bgColor = if (isSystemInDarkTheme()) LiquidSlateBg else Color.White
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .testTag("startup_splash_placeholder")
    )
}

@Composable
private fun AuthSessionRoot(
    userRepository: UserRepository,
    sessionViewModel: MainSessionViewModel,
    pendingNotificationAction: AppNotificationAction? = null,
    onConsumeNotificationAction: () -> Unit = {},
) {
    val appContext = LocalContext.current.applicationContext
    val initialUser = userRepository.currentFirebaseUser()
    val firebaseUser by userRepository.getFirebaseUser()
        .collectAsStateWithLifecycle(initialValue = initialUser)
    val authenticatedUid = firebaseUser?.uid
    val isAuthenticated = firebaseUser != null
    val reducedMotion = rememberReducedMotionEnabled()

    LaunchedEffect(isAuthenticated) {
        sessionViewModel.releaseSessionIfLoggedOut(isAuthenticated)
    }

    LaunchedEffect(authenticatedUid) {
        val uid = authenticatedUid
        if (!uid.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                FirestoreFcmTokenRepository(appContext).syncTokenForUser(uid)
            }
        }
    }

    AnimatedContent(
        targetState = isAuthenticated,
        transitionSpec = {
            if (reducedMotion) {
                EnterTransition.None togetherWith ExitTransition.None
            } else {
                fadeIn(tween(JastipKuTokens.Duration.nav)) togetherWith
                    fadeOut(tween(JastipKuTokens.Duration.fast))
            }
        },
        label = "AuthSessionState"
    ) { authenticated ->
        if (authenticated) {
            val sessionHolder = sessionViewModel.getOrCreateSessionHolder(
                userRepository = userRepository,
                uid = firebaseUser?.uid
            )
            MainAppScreen(
                homeViewModel = sessionHolder.homeViewModel,
                exploreViewModelProvider = { sessionHolder.exploreViewModel },
                messagesViewModel = sessionHolder.messagesViewModel,
                profileViewModelProvider = { sessionHolder.profileViewModel },
                ordersViewModelProvider = { sessionHolder.ordersViewModel },
                voiceCallViewModel = sessionHolder.voiceCallViewModel,
                pendingNotificationAction = pendingNotificationAction,
                onConsumeNotificationAction = onConsumeNotificationAction,
                notificationPreferencesRepository = sessionHolder.notificationPreferencesRepository,
            )
        } else {
            SignInScreen(
                userRepository = userRepository
            )
        }
    }
}

internal fun shouldUseFirebaseEmulator(
    isDebugBuild: Boolean = BuildConfig.DEBUG,
    emulatorProperty: String? = System.getProperty("use_firebase_emulator")
): Boolean = isDebugBuild && emulatorProperty.equals("true", ignoreCase = true)

@Preview(showBackground = true, showSystemUi = true)
@Composable
fun MainAppPreview() {
    JastipKuTheme {
        // Preview preview mode
    }
}
