package com.jastipresu

import android.content.ComponentName
import android.content.pm.PackageManager
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.IntSize
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.ui.MessagesScreen
import com.jastipresu.ui.theme.JastiPresTheme
import com.jastipresu.viewmodel.MessagesViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class ChatKeyboardLayoutTest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun mainActivityManifestConfiguresAdjustResize() {
        val context = composeTestRule.activity
        val componentName = ComponentName(context, MainActivity::class.java)
        val activityInfo = context.packageManager.getActivityInfo(
            componentName,
            PackageManager.GET_META_DATA
        )
        val adjustMode =
            activityInfo.softInputMode and WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST
        assertEquals(
            "MainActivity must declare android:windowSoftInputMode=\"adjustResize\"",
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
            adjustMode
        )
    }

    @Test
    fun chatComposerSitsDirectlyAboveKeyboardWithoutGapAndRestoresOnClose() {
        val repository = JastipDataRepositoryImpl()
        val viewModel = MessagesViewModel(repository)

        runBlocking {
            val conv = repository.getOrCreateConversation(
                otherUserId = "usr_jastiper_test",
                otherUserName = "Zahara Amalia",
                orderContext = "AEON Mall Deltamas",
                relatedOrderId = "JP-999"
            )
            for (i in 1..15) {
                repository.sendMessage(
                    conversationId = conv.id,
                    text = "Pesan uji coba #$i",
                    messageId = "test_msg_$i"
                )
            }
            viewModel.openConversation(conv)
        }

        val activity = composeTestRule.activity
        activity.runOnUiThread {
            activity.enableEdgeToEdge()
        }

        composeTestRule.setContent {
            JastiPresTheme {
                Box(modifier = Modifier.fillMaxSize().testTag("test_window_root")) {
                    MessagesScreen(viewModel = viewModel)
                }
            }
        }
        composeTestRule.waitForIdle()

        val decorView = activity.window.decorView
        val statusBarTopPx = 72
        val navBarBottomPx = 144
        val imeHeightPx = 840

        // 1. Dispatch initial edge-to-edge insets with keyboard hidden
        dispatchSystemAndImeInsets(
            rootView = decorView,
            statusBarTop = statusBarTopPx,
            navBarBottom = navBarBottomPx,
            imeBottom = 0,
            imeVisible = false
        )
        composeTestRule.waitForIdle()

        val windowRootBounds = boundsInRoot("test_window_root")
        val listBoundsClosed = boundsInRoot("chat_message_list")
        val composerBoundsClosed = boundsInRoot("chat_composer_bar")

        // Composer bottom should sit flush above navigation bar (no extra bottom space)
        val expectedComposerBottomClosed = windowRootBounds.bottom - navBarBottomPx
        assertTrue(
            "Expected composer bottom (${composerBoundsClosed.bottom}) near windowBottom - navBar ($expectedComposerBottomClosed)",
            abs(composerBoundsClosed.bottom - expectedComposerBottomClosed) <= 4f
        )
        assertTrue(
            "Message list must end above composer",
            listBoundsClosed.bottom <= composerBoundsClosed.top + 2f
        )
        composeTestRule.onNodeWithText("Pesan uji coba #15").assertIsDisplayed()

        // 2. Open software keyboard (IME = 840px)
        dispatchSystemAndImeInsets(
            rootView = decorView,
            statusBarTop = statusBarTopPx,
            navBarBottom = navBarBottomPx,
            imeBottom = imeHeightPx,
            imeVisible = true
        )
        composeTestRule.waitForIdle()

        val composerBoundsOpen = boundsInRoot("chat_composer_bar")
        val listBoundsOpen = boundsInRoot("chat_message_list")

        // Composer bottom must equal windowBottom - imeHeightPx (NO double-counting navBar or extra gap)
        val expectedComposerBottomWithIme = windowRootBounds.bottom - imeHeightPx
        assertTrue(
            "Composer must sit immediately above keyboard at $expectedComposerBottomWithIme, actual=${composerBoundsOpen.bottom}",
            abs(composerBoundsOpen.bottom - expectedComposerBottomWithIme) <= 4f
        )

        // Message list must dynamically shrink to accommodate keyboard and stay above composer
        assertTrue(
            "Message list height (${listBoundsOpen.height}) must shrink when keyboard opens (was ${listBoundsClosed.height})",
            listBoundsOpen.height < listBoundsClosed.height - 200f
        )
        assertTrue(
            "Message list bottom (${listBoundsOpen.bottom}) must sit above composer top (${composerBoundsOpen.top})",
            listBoundsOpen.bottom <= composerBoundsOpen.top + 2f
        )

        // Verify composer input (multi-line), attachment, and send buttons remain functional while keyboard is open
        composeTestRule.onNodeWithTag("chat_attachment_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("send_message_button").assertIsDisplayed()
        composeTestRule.onNodeWithTag("message_input_field").performTextInput("Halo Jastiper,\nsudah sampai?\nTitip 2 item ya")
        composeTestRule.waitForIdle()

        val composerBoundsMultiLine = boundsInRoot("chat_composer_bar")
        assertTrue(
            "Composer bottom must remain flush above keyboard during multi-line input ($expectedComposerBottomWithIme), actual=${composerBoundsMultiLine.bottom}",
            abs(composerBoundsMultiLine.bottom - expectedComposerBottomWithIme) <= 4f
        )

        composeTestRule.onNodeWithTag("send_message_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Halo Jastiper,\nsudah sampai?\nTitip 2 item ya").assertIsDisplayed()

        // Verify attachment button opens image picker rather than sending placeholder text
        composeTestRule.onNodeWithTag("chat_attachment_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("📷 Mengirim foto produk / struk pembelian").assertDoesNotExist()

        // 3. Close software keyboard
        dispatchSystemAndImeInsets(
            rootView = decorView,
            statusBarTop = statusBarTopPx,
            navBarBottom = navBarBottomPx,
            imeBottom = 0,
            imeVisible = false
        )
        composeTestRule.waitForIdle()

        val composerBoundsRestored = boundsInRoot("chat_composer_bar")
        val listBoundsRestored = boundsInRoot("chat_message_list")

        assertTrue(
            "Composer must return to original bottom (${composerBoundsClosed.bottom}), actual=${composerBoundsRestored.bottom}",
            abs(composerBoundsRestored.bottom - composerBoundsClosed.bottom) <= 4f
        )
        assertTrue(
            "Message list height (${listBoundsRestored.height}) must restore to original (${listBoundsClosed.height})",
            abs(listBoundsRestored.height - listBoundsClosed.height) <= 4f
        )

        // 4. Reopen keyboard and verify no blank vertical gap appears
        dispatchSystemAndImeInsets(
            rootView = decorView,
            statusBarTop = statusBarTopPx,
            navBarBottom = navBarBottomPx,
            imeBottom = imeHeightPx,
            imeVisible = true
        )
        composeTestRule.waitForIdle()

        val composerBoundsReopened = boundsInRoot("chat_composer_bar")
        assertTrue(
            "Composer bottom must sit immediately above keyboard on reopen ($expectedComposerBottomWithIme), actual=${composerBoundsReopened.bottom}",
            abs(composerBoundsReopened.bottom - expectedComposerBottomWithIme) <= 4f
        )

        // 5. Switch to gesture-navigation insets (navBar = 48px) and close keyboard
        val gestureNavBottomPx = 48
        dispatchSystemAndImeInsets(
            rootView = decorView,
            statusBarTop = statusBarTopPx,
            navBarBottom = gestureNavBottomPx,
            imeBottom = 0,
            imeVisible = false
        )
        composeTestRule.waitForIdle()

        val composerBoundsGestureClosed = boundsInRoot("chat_composer_bar")
        val expectedGestureClosedBottom = windowRootBounds.bottom - gestureNavBottomPx
        assertTrue(
            "Composer bottom must adapt to gesture navigation bar ($expectedGestureClosedBottom), actual=${composerBoundsGestureClosed.bottom}",
            abs(composerBoundsGestureClosed.bottom - expectedGestureClosedBottom) <= 4f
        )
    }

    private fun boundsInRoot(testTag: String): Rect {
        return composeTestRule.onNodeWithTag(testTag)
            .fetchSemanticsNode()
            .boundsInRoot
    }

    private fun dispatchSystemAndImeInsets(
        rootView: View,
        statusBarTop: Int,
        navBarBottom: Int,
        imeBottom: Int,
        imeVisible: Boolean
    ) {
        composeTestRule.runOnUiThread {
            val builder = WindowInsetsCompat.Builder()
                .setInsets(
                    WindowInsetsCompat.Type.statusBars(),
                    Insets.of(0, statusBarTop, 0, 0)
                )
                .setInsets(
                    WindowInsetsCompat.Type.navigationBars(),
                    Insets.of(0, 0, 0, navBarBottom)
                )
                .setInsets(
                    WindowInsetsCompat.Type.ime(),
                    Insets.of(0, 0, 0, imeBottom)
                )
                .setVisible(WindowInsetsCompat.Type.statusBars(), true)
                .setVisible(WindowInsetsCompat.Type.navigationBars(), true)
                .setVisible(WindowInsetsCompat.Type.ime(), imeVisible)

            val compatInsets = builder.build()
            val windowInsets = compatInsets.toWindowInsets()
            if (windowInsets != null) {
                rootView.dispatchApplyWindowInsets(windowInsets)
            } else {
                ViewCompat.dispatchApplyWindowInsets(rootView, compatInsets)
            }
            rootView.requestLayout()
        }
    }
}
