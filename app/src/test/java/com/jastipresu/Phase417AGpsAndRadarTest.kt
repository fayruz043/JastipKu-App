package com.jastipresu

import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.JastiperLiveLocation
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.TripStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.viewmodel.ExploreViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.Date

@OptIn(ExperimentalCoroutinesApi::class)
class Phase417AGpsAndRadarTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeUserRepository(
        initialMode: UserMode = UserMode.BUYER,
        userId: String = "usr_1"
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = userId,
                fullName = "Fayruz Novarendi",
                studentEmail = "fayruz@student.president.ac.id",
                currentMode = initialMode,
                defaultDropOff = DropOffLocation.SBH
            )
        )

        override fun getCurrentUser(): Flow<User?> = userFlow
        override fun getFirebaseUser(): Flow<FirebaseUser?> = flowOf(null)
        override fun isUserSignedIn(): Boolean = true
        override fun toggleUserMode() {
            val cur = userFlow.value ?: return
            userFlow.value = cur.copy(
                currentMode = if (cur.currentMode == UserMode.BUYER) UserMode.JASTIPER else UserMode.BUYER
            )
        }

        override fun updateDefaultDropOff(location: DropOffLocation) {
            userFlow.value = userFlow.value?.copy(defaultDropOff = location)
        }

        override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult = AuthResult.Success
        override fun signOut() {}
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
    fun jastiperLiveLocation_fromFirestoreMap_parsesIsPrefixAndMetadataAccurately() {
        val nowSeconds = 1_730_000_000L
        val rawMap = mapOf<String, Any>(
            "userId" to "jas_uid_99",
            "displayName" to "Zahara Amalia",
            "latitude" to -6.2849,
            "longitude" to 107.1707,
            "isSharingLocation" to true,
            "tripId" to "trip_aeon_1",
            "accuracyMeters" to 12.5,
            "updatedAt" to Timestamp(nowSeconds, 0)
        )

        val parsed = JastiperLiveLocation.fromFirestoreMap(rawMap, documentId = "jas_uid_99")
        assertNotNull(parsed)
        parsed!!
        assertEquals("jas_uid_99", parsed.userId)
        assertEquals("Zahara Amalia", parsed.displayName)
        assertEquals(-6.2849, parsed.latitude, 0.0001)
        assertEquals(107.1707, parsed.longitude, 0.0001)
        assertTrue(parsed.isSharingLocation)
        assertEquals("trip_aeon_1", parsed.tripId)
        assertEquals(12.5, parsed.accuracyMeters ?: -1.0, 0.001)
        assertEquals(nowSeconds * 1000L, parsed.effectiveUpdatedAtEpoch)

        // Fallback if Firestore legacy doc used "sharingLocation" from un-annotated Kotlin serialization
        val legacyMap = mapOf<String, Any>(
            "displayName" to "Nabila",
            "latitude" to -6.30,
            "longitude" to 107.16,
            "sharingLocation" to true,
            "updatedAtEpoch" to nowSeconds * 1000L
        )
        val parsedLegacy = JastiperLiveLocation.fromFirestoreMap(legacyMap, documentId = "jas_legacy")
        assertNotNull(parsedLegacy)
        assertEquals("jas_legacy", parsedLegacy!!.userId)
        assertTrue(parsedLegacy.isSharingLocation)
    }

    @Test
    fun jastiperLiveLocation_freshnessAndCoordinateValidation_rejectStaleAndInvalidPoints() {
        val nowMs = 1_730_000_000_000L

        val fresh = JastiperLiveLocation(
            userId = "u1",
            latitude = -6.2849,
            longitude = 107.1707,
            isSharingLocation = true,
            updatedAt = Timestamp(Date(nowMs - 60_000L))
        )
        assertTrue(fresh.hasValidCoordinates())
        assertTrue(fresh.isFresh(nowMs))
        assertEquals(1, fresh.ageMinutes(nowMs))

        val stale = fresh.copy(updatedAt = Timestamp(Date(nowMs - (5 * 60_000L + 5_000L))))
        assertFalse(stale.isFresh(nowMs))

        val missingTimestamp = fresh.copy(updatedAt = null, updatedAtEpoch = 0L)
        assertFalse(missingTimestamp.isFresh(nowMs))

        val zeroIsland = fresh.copy(latitude = 0.0, longitude = 0.0)
        assertFalse(zeroIsland.hasValidCoordinates())

        val outOfBounds = fresh.copy(latitude = 92.0, longitude = 107.1707)
        assertFalse(outOfBounds.hasValidCoordinates())

        val nanCoords = fresh.copy(latitude = Double.NaN, longitude = 107.1707)
        assertFalse(nanCoords.hasValidCoordinates())
    }

    @Test
    fun exploreViewModel_gatesGpsSharingByJastiperModeAndActiveTrip_andStopsOnCompletionOrBuyerSwitch() =
        runTest(testDispatcher) {
            val userRepo = FakeUserRepository(initialMode = UserMode.BUYER, userId = "usr_1")
            val dataRepo = JastipDataRepositoryImpl()
            val exploreVm = ExploreViewModel(dataRepository = dataRepo, userRepository = userRepo)
            advanceUntilIdle()

            // 1. Buyer mode cannot share Jastiper GPS and publishLocation must not leak into live locations
            assertEquals(UserMode.BUYER, exploreVm.uiState.value.currentUserMode)
            assertFalse(exploreVm.uiState.value.canShareJastiperLocation)
            assertFalse(exploreVm.uiState.value.isJastiperGpsSharingActive)

            exploreVm.publishLocation(-6.2849, 107.1707, isSharing = true, accuracyMeters = 10.0)
            advanceUntilIdle()
            assertTrue(exploreVm.uiState.value.liveJastiperLocations.isEmpty())

            // 2. Switching to Jastiper without an active trip disables GPS sharing
            dataRepo.deleteTrip("trip_aeon_1")
            userRepo.toggleUserMode()
            advanceUntilIdle()
            assertEquals(UserMode.JASTIPER, exploreVm.uiState.value.currentUserMode)
            assertNull(exploreVm.uiState.value.activeOwnTrip)
            assertFalse(exploreVm.uiState.value.canShareJastiperLocation)

            // 3. Creating an active trip with GPS enabled makes Jastiper eligible & visible when publishing
            val trip = dataRepo.createTrip(
                destinationId = "spot_aeon",
                destinationName = "AEON Mall Deltamas",
                departureEstimate = "15:00",
                returnEstimate = "17:00",
                maxOrders = 5,
                jastipFee = "Rp 5.000",
                notes = "Titip kopi",
                enableLocationSharing = true
            )
            advanceUntilIdle()

            assertTrue(exploreVm.uiState.value.canShareJastiperLocation)
            assertTrue(exploreVm.uiState.value.isJastiperGpsSharingActive)

            exploreVm.publishLocation(-6.3105, 107.1695, isSharing = true, accuracyMeters = 15.0)
            advanceUntilIdle()

            val activeLocs = exploreVm.uiState.value.liveJastiperLocations
            assertEquals(1, activeLocs.size)
            assertEquals(trip.id, activeLocs.first().tripId)
            assertEquals(15.0, activeLocs.first().accuracyMeters ?: -1.0, 0.001)
            assertTrue(activeLocs.first().isSharingLocation)

            // 4. Stopping sharing clears live radar location immediately
            exploreVm.setJastiperLocationSharingEnabled(false)
            advanceUntilIdle()
            assertFalse(exploreVm.uiState.value.isJastiperGpsSharingActive)
            assertTrue(exploreVm.uiState.value.liveJastiperLocations.isEmpty())

            // 5. Re-enabling, republishing, then switching to Buyer clears sharing eligibility
            exploreVm.setJastiperLocationSharingEnabled(true)
            advanceUntilIdle()
            exploreVm.publishLocation(-6.3110, 107.1700, isSharing = true, accuracyMeters = 8.0)
            advanceUntilIdle()
            assertEquals(1, exploreVm.uiState.value.liveJastiperLocations.size)

            userRepo.toggleUserMode()
            advanceUntilIdle()
            assertEquals(UserMode.BUYER, exploreVm.uiState.value.currentUserMode)
            assertFalse(exploreVm.uiState.value.canShareJastiperLocation)
            assertFalse(exploreVm.uiState.value.isJastiperGpsSharingActive)

            // 6. Returning to Jastiper and completing trip clears eligibility & stops live radar
            userRepo.toggleUserMode()
            advanceUntilIdle()
            dataRepo.updateTripStatus(TripStatus.COMPLETED)
            advanceUntilIdle()
            assertFalse(exploreVm.uiState.value.canShareJastiperLocation)
            assertFalse(exploreVm.uiState.value.isJastiperGpsSharingActive)
            assertTrue(exploreVm.uiState.value.liveJastiperLocations.isEmpty())
        }
}
