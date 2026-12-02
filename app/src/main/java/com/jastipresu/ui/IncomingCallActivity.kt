package com.jastipresu.ui

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.google.firebase.auth.FirebaseAuth
import com.jastipresu.MainActivity
import com.jastipresu.R
import com.jastipresu.data.notification.AndroidLocalNotificationDispatcher
import com.jastipresu.data.notification.NotificationCoordinationState
import com.jastipresu.data.notification.NotificationIntentContract
import com.jastipresu.data.preferences.AppLocaleManager
import com.jastipresu.data.repository.FirestoreVoiceCallRepository
import com.jastipresu.domain.model.CallStatus
import com.jastipresu.ui.theme.JastipKuFontFamilies
import com.jastipresu.ui.theme.JastipKuTheme
import com.jastipresu.ui.theme.ProvideJastipKuLocale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class IncomingCallActivity : ComponentActivity() {

    private val voiceCallRepo by lazy(LazyThreadSafetyMode.NONE) {
        FirestoreVoiceCallRepository(applicationContext)
    }
    private val dispatcher by lazy(LazyThreadSafetyMode.NONE) {
        AndroidLocalNotificationDispatcher(applicationContext)
    }

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppLocaleManager.wrapAttachBaseContext(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        configureLockScreenBehavior()
        super.onCreate(savedInstanceState)
        AppLocaleManager.syncFromSystem(this)
        enableEdgeToEdge()

        val conversationId = intent.getStringExtra(NotificationIntentContract.EXTRA_CONVERSATION_ID)?.trim().orEmpty()
        val callId = intent.getStringExtra(NotificationIntentContract.EXTRA_CALL_ID)?.trim().orEmpty()
        val initialCallerName = intent.getStringExtra(NotificationIntentContract.EXTRA_CALLER_NAME)?.trim().orEmpty()

        val currentUid = FirebaseAuth.getInstance().currentUser?.uid
        if (conversationId.isBlank() || callId.isBlank() || currentUid.isNullOrBlank()) {
            finish()
            return
        }

        val callFlow = voiceCallRepo.observeCall(conversationId, callId).distinctUntilChanged()

        setContent {
            JastipKuTheme {
                ProvideJastipKuLocale {
                    val liveSession by callFlow.collectAsStateWithLifecycle(initialValue = null)
                    val resolvedCaller = liveSession?.callerName?.takeIf { it.isNotBlank() }
                        ?: initialCallerName.ifBlank { stringResource(R.string.voice_call_caller_fallback) }

                    LaunchedEffect(liveSession) {
                        val session = liveSession ?: return@LaunchedEffect
                        if (session.calleeId != currentUid ||
                            (session.status != CallStatus.OFFERING && session.status != CallStatus.RINGING)
                        ) {
                            NotificationCoordinationState.markCallDismissed(callId)
                            dispatcher.cancelIncomingCallNotification(callId)
                            finish()
                        }
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color(0xFF08101E), Color(0xFF0E1B33), Color(0xFF040914))
                                )
                            )
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .testTag("incoming_call_lockscreen_activity"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            modifier = Modifier
                                .widthIn(max = 460.dp)
                                .fillMaxSize()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = stringResource(R.string.voice_call_brand_overline),
                                    color = Color(0xFF38BDF8),
                                    fontFamily = JastipKuFontFamilies.compact,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.8.sp
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.notif_call_incoming_title),
                                    color = Color.White.copy(alpha = 0.85f),
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium
                                )
                            }

                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Surface(
                                    modifier = Modifier.size(112.dp),
                                    shape = CircleShape,
                                    color = Color(0x2438BDF8),
                                    border = BorderStroke(1.5.dp, Color(0x5538BDF8))
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = resolvedCaller,
                                            tint = Color.White,
                                            modifier = Modifier.size(54.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(20.dp))
                                Text(
                                    text = resolvedCaller,
                                    color = Color.White,
                                    fontFamily = JastipKuFontFamilies.primary,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(R.string.voice_call_campus_subtitle),
                                    color = Color.White.copy(alpha = 0.65f),
                                    fontFamily = JastipKuFontFamilies.compact,
                                    fontSize = 13.sp
                                )
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = { declineAndClose(conversationId, callId, currentUid) },
                                        modifier = Modifier
                                            .requiredSize(68.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFFEF4444))
                                            .testTag("lockscreen_call_decline_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CallEnd,
                                            contentDescription = stringResource(R.string.notif_call_action_decline),
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.notif_call_action_decline),
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }

                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    IconButton(
                                        onClick = { acceptAndLaunchMain(conversationId, callId, resolvedCaller) },
                                        modifier = Modifier
                                            .requiredSize(68.dp)
                                            .clip(CircleShape)
                                            .background(Color(0xFF10B981))
                                            .testTag("lockscreen_call_accept_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Call,
                                            contentDescription = stringResource(R.string.notif_call_action_accept),
                                            tint = Color.White,
                                            modifier = Modifier.size(30.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = stringResource(R.string.notif_call_action_accept),
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    private fun acceptAndLaunchMain(conversationId: String, callId: String, callerName: String) {
        NotificationCoordinationState.markCallDismissed(callId)
        dispatcher.cancelIncomingCallNotification(callId)

        val launchMain = {
            val intent = Intent(this, MainActivity::class.java).apply {
                action = NotificationIntentContract.ACTION_INCOMING_CALL_ACCEPT
                putExtra(NotificationIntentContract.EXTRA_CONVERSATION_ID, conversationId)
                putExtra(NotificationIntentContract.EXTRA_CALL_ID, callId)
                putExtra(NotificationIntentContract.EXTRA_CALLER_NAME, callerName)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            startActivity(intent)
            finish()
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val keyguardManager = getSystemService(KeyguardManager::class.java)
            if (keyguardManager != null && keyguardManager.isKeyguardLocked) {
                keyguardManager.requestDismissKeyguard(
                    this,
                    object : KeyguardManager.KeyguardDismissCallback() {
                        override fun onDismissSucceeded() = launchMain()
                        override fun onDismissCancelled() = finish()
                        override fun onDismissError() = launchMain()
                    }
                )
                return
            }
        }
        launchMain()
    }

    private fun declineAndClose(conversationId: String, callId: String, currentUid: String) {
        NotificationCoordinationState.markCallDismissed(callId)
        dispatcher.cancelIncomingCallNotification(callId)
        lifecycleScope.launch(Dispatchers.IO + NonCancellable) {
            withTimeoutOrNull(4_000L) {
                val session = voiceCallRepo.getCall(conversationId, callId)
                if (session != null && session.calleeId == currentUid &&
                    (session.status == CallStatus.OFFERING || session.status == CallStatus.RINGING)
                ) {
                    val reason = AppLocaleManager.getString(R.string.voice_call_btn_reject, "Ditolak")
                    voiceCallRepo.rejectCall(conversationId, callId, reason = reason)
                    voiceCallRepo.recordCallHistoryMessage(
                        session.copy(status = CallStatus.REJECTED, endReason = reason)
                    )
                }
            }
        }
        finish()
    }
}
