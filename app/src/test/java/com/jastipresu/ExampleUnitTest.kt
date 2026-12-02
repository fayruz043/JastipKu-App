package com.jastipresu

import com.jastipresu.navigation.Screen
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun addition_isCorrect() {
        assertEquals(4, 2 + 2)
    }

    @Test
    fun screenDestinations_areNonNullAndValid() {
        val destinations = Screen.bottomNavDestinations
        assertEquals(5, destinations.size)
        assertEquals(listOf(Screen.Home, Screen.Explore, Screen.Messages, Screen.Orders, Screen.Profile), destinations)
        destinations.forEach { dest ->
            assertNotNull("Destination should not be null", dest)
            assertNotNull("Route should not be null", dest.route)
            assertTrue(dest.route.isNotEmpty())
            assertNotNull("Title should not be null", dest.title)
        }
    }

    @Test
    fun repository_sendMessage_updatesMessagesList(): Unit = runBlocking {
        val repo = com.jastipresu.data.repository.JastipDataRepositoryImpl()
        var messages: List<com.jastipresu.domain.model.ChatMessage> = emptyList()
        val job = launch(kotlinx.coroutines.Dispatchers.Unconfined) {
            repo.getChatMessages("conv_1").collect {
                messages = it
            }
        }
        val initialCount = messages.size
        assertTrue(initialCount > 0)
        repo.sendMessage("conv_1", "Test message")
        assertEquals(initialCount + 1, messages.size)
        assertEquals("Test message", messages.last().text)
        job.cancel()
    }
}
