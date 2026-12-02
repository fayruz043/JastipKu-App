package com.jastipresu

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.User
import com.jastipresu.ui.WelcomeScreen
import com.jastipresu.ui.theme.JastiPresTheme
import com.jastipresu.viewmodel.WelcomeViewModel
import com.github.takahirom.roborazzi.RobolectricDeviceQualifiers
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = RobolectricDeviceQualifiers.Pixel8, sdk = [36])
class GreetingScreenshotTest {

  @get:Rule val composeTestRule = createComposeRule()

  @Test
  fun greeting_screenshot() {
    val stubRepo = object : UserRepository {
      override fun getCurrentUser(): Flow<User?> = flowOf(null)
      override fun getFirebaseUser(): Flow<FirebaseUser?> = flowOf(null)
      override fun isUserSignedIn(): Boolean = false
      override fun toggleUserMode() {}
      override fun updateDefaultDropOff(location: DropOffLocation) {}
      override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult = AuthResult.Success
      override fun signOut() {}
    }
    composeTestRule.setContent {
      JastiPresTheme {
        WelcomeScreen(viewModel = WelcomeViewModel(stubRepo))
      }
    }

    composeTestRule.onRoot().captureRoboImage(filePath = "src/test/screenshots/greeting.png")
  }
}

