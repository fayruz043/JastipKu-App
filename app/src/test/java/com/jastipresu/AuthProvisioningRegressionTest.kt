package com.jastipresu

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.FirestoreJastipRepository
import com.jastipresu.data.repository.FirestoreVoiceCallRepository
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.data.repository.UserRepositoryImpl
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.ui.SignInScreen
import com.jastipresu.ui.theme.JastiPresTheme
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.atomic.AtomicBoolean

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class AuthProvisioningRegressionTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun provisioningCompletesEvenWhenSignInCompositionLeavesMidFlight() {
        val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val authSucceeded = MutableStateFlow(false)
        val provisioningStarted = CompletableDeferred<Unit>()
        val allowProvisioningToFinish = CompletableDeferred<Unit>()
        val provisioningCompleted = AtomicBoolean(false)
        val unexpectedErrorReported = AtomicBoolean(false)

        val repo = object : UserRepository {
            override fun getCurrentUser(): Flow<User?> = flowOf(null)
            override fun getFirebaseUser(): Flow<FirebaseUser?> = flowOf(null)
            override fun isUserSignedIn(): Boolean = authSucceeded.value
            override fun toggleUserMode() {}
            override fun updateDefaultDropOff(location: DropOffLocation) {}
            override fun signOut() {}

            override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult {
                return withContext(repoScope.coroutineContext + NonCancellable) {
                    // Emulate FirebaseAuth.signInWithCredential succeeding and triggering root UI transition
                    authSucceeded.value = true
                    provisioningStarted.complete(Unit)
                    // Wait until SignInScreen composition has been disposed (rememberCoroutineScope cancelled)
                    allowProvisioningToFinish.await()
                    provisioningCompleted.set(true)
                    AuthResult.Success
                }
            }
        }

        composeTestRule.setContent {
            var isAuthenticated by remember { mutableStateOf(false) }
            val currentAuth = authSucceeded

            // Mirror MainActivity's AnimatedContent auth transition
            androidx.compose.runtime.LaunchedEffect(Unit) {
                currentAuth.collect { signedIn ->
                    isAuthenticated = signedIn
                }
            }

            JastiPresTheme {
                AnimatedContent(targetState = isAuthenticated, label = "test_auth") { authenticated ->
                    if (authenticated) {
                        Text(
                            text = "Authenticated Home",
                            modifier = Modifier.testTag("authenticated_home")
                        )
                    } else {
                        val scope = rememberCoroutineScope()
                        Button(
                            onClick = {
                                scope.launch {
                                    try {
                                        repo.signInWithGoogleIdToken("fake_token")
                                    } catch (e: CancellationException) {
                                        throw e
                                    } catch (e: Exception) {
                                        unexpectedErrorReported.set(true)
                                    }
                                }
                            },
                            modifier = Modifier.testTag("trigger_sign_in")
                        ) {
                            Text("Sign In")
                        }
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag("trigger_sign_in").performClick()
        composeTestRule.waitForIdle()

        // Composition has switched to Authenticated Home, disposing the Sign-In branch and its scope
        composeTestRule.onNodeWithTag("authenticated_home").assertIsDisplayed()

        // Release the suspended provisioning step after composition left
        allowProvisioningToFinish.complete(Unit)
        composeTestRule.waitForIdle()

        assertTrue(
            "Provisioning must complete inside NonCancellable repository context after composition leaves",
            provisioningCompleted.get()
        )
        assertFalse(
            "Composition cancellation must propagate cleanly without triggering unexpected error handling",
            unexpectedErrorReported.get()
        )
    }

    @Test
    fun userAndDataRepositoriesDeferFirestoreInitializationOffMainThread() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val auth = FirebaseAuth.getInstance()
        auth.signOut()

        val firestoreProviderCalledSynchronously = AtomicBoolean(false)
        val userRepo = UserRepositoryImpl(
            firestoreProvider = {
                firestoreProviderCalledSynchronously.set(true)
                FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            },
            auth = auth
        )
        val dataRepo = FirestoreJastipRepository(
            firestoreProvider = {
                firestoreProviderCalledSynchronously.set(true)
                FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            },
            auth = auth
        )

        assertFalse(
            "Repositories must not eagerly construct FirebaseFirestore on the main thread during startup",
            firestoreProviderCalledSynchronously.get()
        )
        assertFalse(userRepo.isUserSignedIn())

        composeTestRule.setContent {
            JastiPresTheme {
                SignInScreen(userRepository = userRepo)
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Masuk dengan Akun Google").assertIsDisplayed()

        dataRepo.dispose()
    }

    @Test
    fun voiceCallRepositoryDefersFirestoreInitializationOffMainThread() = kotlinx.coroutines.runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val auth = FirebaseAuth.getInstance()
        val callerThreadIds = java.util.Collections.synchronizedList(mutableListOf<Long>())
        val mainThreadId = android.os.Looper.getMainLooper().thread.id
        val providerInvoked = CompletableDeferred<Unit>()

        val callRepo = FirestoreVoiceCallRepository(
            firestoreProvider = {
                callerThreadIds.add(Thread.currentThread().id)
                providerInvoked.complete(Unit)
                FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            },
            authProvider = { auth }
        )

        assertTrue(
            "FirestoreVoiceCallRepository must not invoke firestoreProvider during construction",
            callerThreadIds.isEmpty()
        )

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val job = scope.launch {
            callRepo.observeIncomingCalls("usr_test_voice").collect {}
        }

        kotlinx.coroutines.withTimeout(3_000L) {
            providerInvoked.await()
        }
        job.cancel()

        assertTrue(
            "observeIncomingCalls must resolve FirebaseFirestore on a background thread, not main thread",
            callerThreadIds.isNotEmpty() && callerThreadIds.none { it == mainThreadId }
        )
    }
}
