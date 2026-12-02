package com.jastipresu

import android.Manifest
import android.app.Application
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.test.core.app.ApplicationProvider
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.notification.AndroidLocalNotificationDispatcher
import com.jastipresu.data.notification.LocalNotificationDispatcher
import com.jastipresu.data.preferences.DataStoreNotificationPreferencesRepository
import com.jastipresu.data.preferences.NotificationPreferences
import com.jastipresu.data.preferences.NotificationPreferencesRepository
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepository
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.ChatMessage
import com.jastipresu.domain.model.Conversation
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.ui.MessagesScreen
import com.jastipresu.ui.ProfileScreen
import com.jastipresu.ui.theme.JastipKuTheme
import com.jastipresu.viewmodel.MessagesViewModel
import com.jastipresu.viewmodel.ProfileViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w360dp-h740dp-xxhdpi")
class Phase415F2MessagesFilterAndNotificationPrefsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val testDispatcher = UnconfinedTestDispatcher()

    private class FakeUserRepository(
        uid: String = "buyer_415f2",
        mode: UserMode = UserMode.BUYER,
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = uid,
                fullName = "Zahara Nabila",
                studentEmail = "zahara.nabila@student.president.ac.id",
                currentMode = mode,
                defaultDropOff = DropOffLocation.SBH
            )
        )

        override fun getCurrentUser(): Flow<User?> = userFlow
        override fun getFirebaseUser(): Flow<FirebaseUser?> = flowOf(null)
        override fun isUserSignedIn(): Boolean = true
        override fun toggleUserMode() {}
        override fun updateDefaultDropOff(location: DropOffLocation) {}
        override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult = AuthResult.Success
        override fun signOut() {}
    }

    private class FakeMessagesAndOrdersRepository(
        initialConversations: List<Conversation>,
        initialOrders: List<JastipOrder>,
    ) : JastipDataRepository by JastipDataRepositoryImpl() {
        val convFlow = MutableStateFlow(initialConversations)
        val ordersFlow = MutableStateFlow(initialOrders)

        override fun getConversations(): Flow<List<Conversation>> = convFlow
        override fun getAllOrders(): Flow<List<JastipOrder>> = ordersFlow
        override fun getChatMessages(conversationId: String): Flow<List<ChatMessage>> = flowOf(emptyList())
    }

    private class RecordingNotificationDispatcher : LocalNotificationDispatcher {
        data class ChatEvent(val convId: String, val sender: String, val prefs: NotificationPreferences)
        data class OrderEvent(val orderId: String, val status: String, val prefs: NotificationPreferences)

        val chatEvents = mutableListOf<ChatEvent>()
        val orderEvents = mutableListOf<OrderEvent>()

        override fun notifyNewChatMessage(
            conversationId: String,
            senderName: String,
            messagePreview: String,
            preferences: NotificationPreferences,
        ): Boolean {
            if (!preferences.chatNotificationsEnabled) return false
            chatEvents += ChatEvent(conversationId, senderName, preferences)
            return true
        }

        override fun notifyOrderStatusChanged(
            orderId: String,
            itemName: String,
            statusDisplayName: String,
            preferences: NotificationPreferences,
        ): Boolean {
            if (!preferences.orderUpdateNotificationsEnabled) return false
            orderEvents += OrderEvent(orderId, statusDisplayName, preferences)
            return true
        }
    }

    private class InMemoryNotificationPreferencesRepository(
        initial: NotificationPreferences = NotificationPreferences()
    ) : NotificationPreferencesRepository {
        private val state = MutableStateFlow(initial)
        override val preferences: Flow<NotificationPreferences> = state

        override suspend fun savePreferences(preferences: NotificationPreferences) {
            state.value = preferences
        }

        override suspend fun updateChatNotifications(enabled: Boolean) {
            state.value = state.value.copy(chatNotificationsEnabled = enabled)
        }

        override suspend fun updateOrderUpdateNotifications(enabled: Boolean) {
            state.value = state.value.copy(orderUpdateNotificationsEnabled = enabled)
        }

        override suspend fun updateSoundAndVibration(enabled: Boolean) {
            state.value = state.value.copy(soundAndVibrationEnabled = enabled)
        }
    }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun messagesFilterUsesStructuredOrderStatusAndPreservesMixedMultiOrderConversations() {
        val currentUid = "buyer_415f2"
        val conversations = listOf(
            // 1. Active order with NO "Shopping"/"AEON"/"Living" keyword and unreadCount == 0
            Conversation(
                id = "conv_active_grand",
                participantId = "jastiper_a",
                participantName = "Jastiper Active Grand",
                orderContext = "Order #JP-200 · Grand Wisata",
                relatedOrderId = "JP-200",
                participantIds = listOf(currentUid, "jastiper_a"),
                latestMessage = "Otw beli di Grand Wisata ya",
                timestamp = "10:30",
                timestampEpoch = 3000L,
                unreadCount = 0
            ),
            // 2. Completed order whose old orderContext says "Shopping · AEON Mall" and unreadCount = 2
            Conversation(
                id = "conv_completed_aeon",
                participantId = "jastiper_b",
                participantName = "Jastiper Completed AEON",
                orderContext = "Order #JP-201 · AEON Mall Shopping",
                relatedOrderId = "JP-201",
                participantIds = listOf(currentUid, "jastiper_b"),
                latestMessage = "Makasih ya sudah diterima",
                timestamp = "09:15",
                timestampEpoch = 2000L,
                unreadCount = 2
            ),
            // 3. Mixed multi-order conversation: relatedOrderId points to COMPLETED JP-202,
            //    while participant pair also has active SHOPPING JP-203
            Conversation(
                id = "conv_mixed_orders",
                participantId = "jastiper_c",
                participantName = "Jastiper Mixed Orders",
                orderContext = "Selesai",
                relatedOrderId = "JP-202",
                participantIds = listOf(currentUid, "jastiper_c"),
                latestMessage = "Titipan kedua lagi antre kasir",
                timestamp = "11:00",
                timestampEpoch = 4000L,
                unreadCount = 0
            ),
            // 4. Chat without any linked order
            Conversation(
                id = "conv_no_orders",
                participantId = "jastiper_d",
                participantName = "Jastiper Tanpa Order",
                orderContext = "Tanya dulu",
                relatedOrderId = null,
                participantIds = listOf(currentUid, "jastiper_d"),
                latestMessage = "Buka titip jam berapa?",
                timestamp = "08:00",
                timestampEpoch = 1000L,
                unreadCount = 0
            )
        )

        val initialOrders = listOf(
            JastipOrder(
                id = "JP-200",
                buyerId = currentUid,
                jastiperId = "jastiper_a",
                destinationName = "Grand Wisata",
                status = OrderStatus.PENDING
            ),
            JastipOrder(
                id = "JP-201",
                buyerId = currentUid,
                jastiperId = "jastiper_b",
                destinationName = "AEON Mall Deltamas",
                status = OrderStatus.COMPLETED,
                isConfirmedByBuyer = true,
                isArchived = true
            ),
            JastipOrder(
                id = "JP-202",
                buyerId = currentUid,
                jastiperId = "jastiper_c",
                destinationName = "Mall Lippo Cikarang",
                status = OrderStatus.COMPLETED,
                isConfirmedByBuyer = true
            ),
            JastipOrder(
                id = "JP-203",
                buyerId = currentUid,
                jastiperId = "jastiper_c",
                destinationName = "Farmers Market",
                status = OrderStatus.SHOPPING
            )
        )

        val userRepo = FakeUserRepository(uid = currentUid)
        val dataRepo = FakeMessagesAndOrdersRepository(conversations, initialOrders)
        val vm = MessagesViewModel(dataRepo, userRepo)

        // Verify descending timestamp order + unread count preserved
        assertEquals(
            listOf("conv_mixed_orders", "conv_active_grand", "conv_completed_aeon", "conv_no_orders"),
            vm.uiState.value.conversations.map { it.id }
        )
        assertEquals(2, vm.uiState.value.conversations.first { it.id == "conv_completed_aeon" }.unreadCount)

        composeTestRule.setContent {
            JastipKuTheme {
                MessagesScreen(viewModel = vm, showBackground = false)
            }
        }
        composeTestRule.waitForIdle()

        // Tap "Aktif Belanja" -> conv_active_grand and conv_mixed_orders visible; completed/no-order hidden
        composeTestRule.onNodeWithTag("messages_filter_aktif").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("conversation_item_conv_active_grand").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_item_conv_mixed_orders").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_item_conv_completed_aeon").assertDoesNotExist()
        composeTestRule.onNodeWithTag("conversation_item_conv_no_orders").assertDoesNotExist()

        // Tap "Selesai" -> ONLY conv_completed_aeon visible (unreadCount==0 active & mixed NOT falsely in Selesai)
        composeTestRule.onNodeWithTag("messages_filter_selesai").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("conversation_item_conv_completed_aeon").assertIsDisplayed()
        composeTestRule.onNodeWithTag("conversation_item_conv_active_grand").assertDoesNotExist()
        composeTestRule.onNodeWithTag("conversation_item_conv_mixed_orders").assertDoesNotExist()
        composeTestRule.onNodeWithTag("conversation_item_conv_no_orders").assertDoesNotExist()

        // When JP-203 in conv_mixed_orders also completes, conv_mixed_orders transitions to "Selesai"
        dataRepo.ordersFlow.value = initialOrders.map { ord ->
            if (ord.id == "JP-203") ord.copy(status = OrderStatus.COMPLETED, isArchived = true) else ord
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("conversation_item_conv_mixed_orders").assertIsDisplayed()
    }

    @Test
    fun dataStorePersistsNotificationPreferencesAcrossFreshRepositoryInstances() = runTest(testDispatcher) {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsFile = File(context.filesDir, "datastore/test_notif_restart_${System.nanoTime()}.preferences_pb")
        prefsFile.parentFile?.mkdirs()

        // Session 1: write customized preferences and close scope
        val scope1 = CoroutineScope(SupervisorJob() + testDispatcher)
        val ds1 = PreferenceDataStoreFactory.create(scope = scope1) { prefsFile }
        val repo1 = DataStoreNotificationPreferencesRepository(ds1)

        val defaults = repo1.preferences.first()
        assertTrue(defaults.chatNotificationsEnabled)
        assertTrue(defaults.orderUpdateNotificationsEnabled)
        assertTrue(defaults.soundAndVibrationEnabled)

        repo1.savePreferences(
            NotificationPreferences(
                chatNotificationsEnabled = false,
                orderUpdateNotificationsEnabled = true,
                soundAndVibrationEnabled = false
            )
        )
        scope1.cancel()

        // Session 2: simulate cold restart with brand new DataStore + Repository reading same disk file
        val scope2 = CoroutineScope(SupervisorJob() + testDispatcher)
        val ds2 = PreferenceDataStoreFactory.create(scope = scope2) { prefsFile }
        val repo2 = DataStoreNotificationPreferencesRepository(ds2)

        val restored = repo2.preferences.first()
        assertFalse(restored.chatNotificationsEnabled)
        assertTrue(restored.orderUpdateNotificationsEnabled)
        assertFalse(restored.soundAndVibrationEnabled)

        scope2.cancel()
        prefsFile.delete()
    }

    @Test
    fun notificationSettingsDialogSavesRestoresAndDiscardsDraftsCleanly() {
        val userRepo = FakeUserRepository()
        val prefsRepo = InMemoryNotificationPreferencesRepository()
        val vm = ProfileViewModel(userRepo, prefsRepo)

        composeTestRule.setContent {
            JastipKuTheme {
                ProfileScreen(viewModel = vm, showBackground = false)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_screen_content")
            .performScrollToNode(hasTestTag("profile_notifications_row"))
        composeTestRule.onNodeWithTag("profile_notifications_row").performClick()
        composeTestRule.waitForIdle()

        // Initially all switches ON
        composeTestRule.onNodeWithTag("notif_switch_chat").assertIsOn()
        composeTestRule.onNodeWithTag("notif_switch_order_update").assertIsOn()
        composeTestRule.onNodeWithTag("notif_switch_sound").assertIsOn()

        // Toggle chat + sound OFF and save
        composeTestRule.onNodeWithTag("notif_switch_chat").performClick()
        composeTestRule.onNodeWithTag("notif_switch_sound").performClick()
        composeTestRule.onNodeWithTag("notif_save_button").performClick()
        composeTestRule.waitForIdle()

        // Reopen dialog -> saved state is restored
        composeTestRule.onNodeWithTag("profile_notifications_row").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notif_switch_chat").assertIsOff()
        composeTestRule.onNodeWithTag("notif_switch_order_update").assertIsOn()
        composeTestRule.onNodeWithTag("notif_switch_sound").assertIsOff()

        // Toggle order update OFF, then tap Batal -> change must NOT be saved
        composeTestRule.onNodeWithTag("notif_switch_order_update").performClick()
        composeTestRule.onNodeWithTag("notif_cancel_button").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_notifications_row").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("notif_switch_order_update").assertIsOn()
    }

    @Test
    fun localNotificationDispatcherRespectsPreferencesAndTriggersOnNewUpdatesOnly() = runTest(testDispatcher) {
        val currentUid = "buyer_415f2"
        val userRepo = FakeUserRepository(uid = currentUid)
        val initialConv = Conversation(
            id = "conv_1",
            participantId = "jastiper_1",
            participantName = "Nabila",
            participantIds = listOf(currentUid, "jastiper_1"),
            lastSenderId = "jastiper_1",
            latestMessage = "Halo",
            unreadCount = 0,
            timestampEpoch = 1000L
        )
        val initialOrder = JastipOrder(
            id = "JP-900",
            buyerId = currentUid,
            jastiperId = "jastiper_1",
            itemName = "Matcha Latte",
            status = OrderStatus.PENDING
        )
        val dataRepo = FakeMessagesAndOrdersRepository(listOf(initialConv), listOf(initialOrder))
        val prefsRepo = InMemoryNotificationPreferencesRepository()
        val recorder = RecordingNotificationDispatcher()

        val vm = MessagesViewModel(
            dataRepository = dataRepo,
            userRepository = userRepo,
            notificationPreferencesRepository = prefsRepo,
            localNotificationDispatcher = recorder
        )

        // Baseline emission must NOT trigger notifications
        assertEquals(0, recorder.chatEvents.size)
        assertEquals(0, recorder.orderEvents.size)

        // New incoming unread message while chat notifications enabled -> dispatched
        dataRepo.convFlow.value = listOf(
            initialConv.copy(unreadCount = 1, latestMessage = "Sudah dibeli kak!", lastSenderId = "jastiper_1")
        )
        assertEquals(1, recorder.chatEvents.size)
        assertEquals("conv_1", recorder.chatEvents[0].convId)
        assertTrue(recorder.chatEvents[0].prefs.soundAndVibrationEnabled)

        // Disable chat & sound preferences -> subsequent message suppressed, order update uses silent
        prefsRepo.savePreferences(
            NotificationPreferences(
                chatNotificationsEnabled = false,
                orderUpdateNotificationsEnabled = true,
                soundAndVibrationEnabled = false
            )
        )
        dataRepo.convFlow.value = listOf(
            initialConv.copy(unreadCount = 2, latestMessage = "Pesan kedua", lastSenderId = "jastiper_1")
        )
        assertEquals(1, recorder.chatEvents.size)

        dataRepo.ordersFlow.value = listOf(initialOrder.copy(status = OrderStatus.SHOPPING))
        assertEquals(1, recorder.orderEvents.size)
        assertEquals("Shopping", recorder.orderEvents[0].status)
        assertFalse(recorder.orderEvents[0].prefs.soundAndVibrationEnabled)

        // Also verify real AndroidLocalNotificationDispatcher gates on preferences and posts channels when granted
        val app = ApplicationProvider.getApplicationContext<Application>()
        Shadows.shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        val androidDispatcher = AndroidLocalNotificationDispatcher(app)
        assertFalse(
            androidDispatcher.notifyNewChatMessage(
                conversationId = "conv_1",
                senderName = "Nabila",
                messagePreview = "Test",
                preferences = NotificationPreferences(chatNotificationsEnabled = false)
            )
        )
        assertTrue(
            androidDispatcher.notifyNewChatMessage(
                conversationId = "conv_1",
                senderName = "Nabila",
                messagePreview = "Test",
                preferences = NotificationPreferences(chatNotificationsEnabled = true, soundAndVibrationEnabled = false)
            )
        )
    }
}
