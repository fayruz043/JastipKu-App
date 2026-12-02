package com.jastipresu

import com.google.firebase.auth.FirebaseUser
import com.jastipresu.data.remote.OsrmDeliveryRouteEngine
import com.jastipresu.data.repository.AuthResult
import com.jastipresu.data.repository.JastipDataRepositoryImpl
import com.jastipresu.data.repository.UserRepository
import com.jastipresu.domain.model.ActiveJastiper
import com.jastipresu.domain.model.DeliveryAddressSnapshot
import com.jastipresu.domain.model.DropOffLocation
import com.jastipresu.domain.model.JastipOrder
import com.jastipresu.domain.model.OrderStatus
import com.jastipresu.domain.model.TripStatus
import com.jastipresu.domain.model.User
import com.jastipresu.domain.model.UserMode
import com.jastipresu.domain.route.CoordinateAuditStatus
import com.jastipresu.domain.route.DeliveryRouteAccessDenialReason
import com.jastipresu.domain.route.DeliveryRoutePlanner
import com.jastipresu.domain.route.PolylineSource
import com.jastipresu.domain.route.RouteCalculationSource
import com.jastipresu.domain.route.RouteCoordinate
import com.jastipresu.viewmodel.ExploreViewModel
import com.jastipresu.viewmodel.OrdersViewModel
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
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
class Phase417BRouteOptimizationTest {

    private val testDispatcher = StandardTestDispatcher()

    private class FakeRouteUserRepository(
        initialMode: UserMode = UserMode.JASTIPER,
        userId: String = "jastiper_owner",
    ) : UserRepository {
        val userFlow = MutableStateFlow<User?>(
            User(
                id = userId,
                fullName = "Raka Jastiper",
                studentEmail = "raka@student.president.ac.id",
                currentMode = initialMode,
                defaultDropOff = DropOffLocation.SBH,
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

    private fun makeOrder(
        id: String,
        tripId: String = "trip_aeon_1",
        jastiperId: String = "jastiper_owner",
        buyerId: String = "buyer_$id",
        buyerName: String = "Buyer $id",
        status: OrderStatus = OrderStatus.READY,
        isArchived: Boolean = false,
        handoverConfirmedByJastiper: Boolean = false,
        lat: Double? = -6.3168,
        lng: Double? = 107.1725,
        includeSnapshot: Boolean = true,
    ): JastipOrder {
        val snapshot = if (includeSnapshot) {
            DeliveryAddressSnapshot(
                addressId = "addr_$id",
                label = "Kos $id",
                recipientName = buyerName,
                phoneNumber = "081234567890",
                fullAddress = "Jl. Kampus $id",
                landmark = "Depan gerbang $id",
                latitude = lat,
                longitude = lng,
            )
        } else {
            null
        }
        return JastipOrder(
            id = id,
            buyerId = buyerId,
            buyerName = buyerName,
            jastiperId = jastiperId,
            jastiperName = "Raka Jastiper",
            tripId = tripId,
            destinationId = "spot_aeon",
            destinationName = "AEON Mall Deltamas",
            itemName = "Matcha Latte",
            quantity = 1,
            status = status,
            isArchived = isArchived,
            handoverConfirmedByJastiper = handoverConfirmedByJastiper,
            deliveryAddress = snapshot,
            shippingLatitude = lat,
            shippingLongitude = lng,
        )
    }

    @Test
    fun openTripSequenceOptimizesAsymmetricRoadDurationWithoutAssumingReturnToStart() {
        // Matrix nodes: 0 = Start, 1 = StopA (index 0), 2 = StopB (index 1)
        // Open trip durations:
        // Start -> A = 120s, A -> B = 60s  => Start->A->B = 180s (return B->Start = 900s expensive, irrelevant in open trip!)
        // Start -> B = 150s, B -> A = 80s  => Start->B->A = 230s (return A->Start = 20s cheap, would fool closed TSP!)
        val durations = listOf(
            listOf(0.0, 120.0, 150.0),
            listOf(20.0, 0.0, 60.0),
            listOf(900.0, 80.0, 0.0),
        )

        val sequence = DeliveryRoutePlanner.optimizeOpenTripSequence(
            stopsCount = 2,
            durationMatrixSeconds = durations,
        )

        // Open trip MUST choose [0, 1] (Start -> A -> B = 180s), ignoring costly B -> Start (900s) return leg.
        assertEquals(listOf(0, 1), sequence)

        // Now flip durations so straight-line closer StopA takes longer by road (one-way detour = 400s),
        // while StopB takes 90s + B->A 100s = 190s total.
        val detourDurations = listOf(
            listOf(0.0, 400.0, 90.0),
            listOf(400.0, 0.0, 350.0),
            listOf(90.0, 100.0, 0.0),
        )
        val detourSeq = DeliveryRoutePlanner.optimizeOpenTripSequence(
            stopsCount = 2,
            durationMatrixSeconds = detourDurations,
        )
        assertEquals(listOf(1, 0), detourSeq)
    }

    @Test
    fun tripIsolationEligibilityAndAccessControlRejectUnauthorizedAndOtherTripOrders() {
        val readyConfirmed = makeOrder(id = "ORD-READY-OK", tripId = "trip_A", status = OrderStatus.READY)
        val otherTripReady = makeOrder(id = "ORD-OTHER-TRIP", tripId = "trip_B", status = OrderStatus.READY)
        val shoppingOrder = makeOrder(id = "ORD-SHOPPING", tripId = "trip_A", status = OrderStatus.SHOPPING)
        val handedOrder = makeOrder(id = "ORD-HANDED", tripId = "trip_A", status = OrderStatus.READY, handoverConfirmedByJastiper = true)
        val archivedOrder = makeOrder(id = "ORD-ARCHIVED", tripId = "trip_A", status = OrderStatus.READY, isArchived = true)
        val otherJastiperOrder = makeOrder(id = "ORD-OTHER-JASTIPER", tripId = "trip_A", jastiperId = "another_jastiper", status = OrderStatus.READY)
        val orders = listOf(readyConfirmed, otherTripReady, shoppingOrder, handedOrder, archivedOrder, otherJastiperOrder)

        // 1. Buyer mode is completely denied and exposes zero stops/addresses
        val buyerAccess = DeliveryRoutePlanner.partitionTripDeliveryOrders(
            orders = orders,
            selectedTripId = "trip_A",
            currentUserId = "jastiper_owner",
            currentUserMode = UserMode.BUYER,
        )
        assertFalse(buyerAccess.isAuthorized)
        assertEquals(DeliveryRouteAccessDenialReason.NOT_JASTIPER_MODE, buyerAccess.denialReason)
        assertTrue(buyerAccess.confirmedStops.isEmpty())
        assertTrue(buyerAccess.unconfirmedStops.isEmpty())

        // 2. Wrong jastiper only sees nothing from jastiper_owner's trip
        val wrongJastiperAccess = DeliveryRoutePlanner.partitionTripDeliveryOrders(
            orders = orders,
            selectedTripId = "trip_A",
            currentUserId = "intruder_jastiper",
            currentUserMode = UserMode.JASTIPER,
        )
        assertTrue(wrongJastiperAccess.isAuthorized)
        assertTrue(wrongJastiperAccess.confirmedStops.isEmpty())
        assertTrue(wrongJastiperAccess.unconfirmedStops.isEmpty())

        // 3. Authorized jastiper sees ONLY trip_A READY non-archived non-handed orders
        val authorizedResult = DeliveryRoutePlanner.partitionTripDeliveryOrders(
            orders = orders,
            selectedTripId = "trip_A",
            currentUserId = "jastiper_owner",
            currentUserMode = UserMode.JASTIPER,
        )
        assertTrue(authorizedResult.isAuthorized)
        assertEquals(listOf("ORD-READY-OK"), authorizedResult.confirmedStops.map { it.orderId })
        assertEquals(1, authorizedResult.nonReadyActiveCount)
        assertEquals(1, authorizedResult.otherTripSkippedCount)
    }

    @Test
    fun coordinateAuditFlagsMissingOrInvalidCoordsAndCheckoutNeverFabricatesDefaultPins() = runTest(testDispatcher) {
        val noSnapshot = makeOrder(id = "ORD-NO-SNAP", includeSnapshot = false, lat = null, lng = null)
        val missingLat = makeOrder(id = "ORD-NULL-COORD", includeSnapshot = true, lat = null, lng = 107.17)
        val zeroCoord = makeOrder(id = "ORD-ZERO-COORD", includeSnapshot = true, lat = 0.0, lng = 0.0)
        val outOfBounds = makeOrder(id = "ORD-BAD-COORD", includeSnapshot = true, lat = 123.0, lng = 107.17)
        val validOrder = makeOrder(id = "ORD-VALID", includeSnapshot = true, lat = -6.3182, lng = 107.1712)

        val partition = DeliveryRoutePlanner.partitionTripDeliveryOrders(
            orders = listOf(noSnapshot, missingLat, zeroCoord, outOfBounds, validOrder),
            selectedTripId = "trip_aeon_1",
            currentUserId = "jastiper_owner",
            currentUserMode = UserMode.JASTIPER,
        )
        assertEquals(listOf("ORD-VALID"), partition.confirmedStops.map { it.orderId })
        assertEquals(4, partition.unconfirmedStops.size)
        val byId = partition.unconfirmedStops.associateBy { it.orderId }
        assertEquals(CoordinateAuditStatus.MISSING_DELIVERY_SNAPSHOT, byId["ORD-NO-SNAP"]?.auditStatus)
        assertEquals(CoordinateAuditStatus.MISSING_COORDINATES, byId["ORD-NULL-COORD"]?.auditStatus)
        assertEquals(CoordinateAuditStatus.INVALID_COORDINATES, byId["ORD-ZERO-COORD"]?.auditStatus)
        assertEquals(CoordinateAuditStatus.INVALID_COORDINATES, byId["ORD-BAD-COORD"]?.auditStatus)

        // Ensure null coordinates stay omitted in Firestore map & checkout does not inject -6.3156 / 107.1706
        val serialized = noSnapshot.toFirestoreMap()
        assertFalse(serialized.containsKey("shippingLatitude"))
        assertFalse(serialized.containsKey("shippingLongitude"))

        val userRepo = FakeRouteUserRepository(initialMode = UserMode.BUYER, userId = "buyer_1")
        val dataRepo = JastipDataRepositoryImpl()
        val exploreVm = ExploreViewModel(dataRepo, userRepo)
        advanceUntilIdle()

        val jastiper = ActiveJastiper(
            id = "jastiper_owner",
            tripId = "trip_checkout_check",
            name = "Raka",
            headingTo = "AEON Mall",
            destinationId = "spot_aeon",
            status = TripStatus.AT_DESTINATION,
            jastipFee = "Rp 5.000",
        )
        val createdWithoutAddress = exploreVm.submitJastipRequest(
            jastiper = jastiper,
            itemName = "Onigiri",
            quantity = 1,
            photoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.SBH,
            selectedAddress = null,
        )
        assertNull(createdWithoutAddress.deliveryAddress)
        assertNull(createdWithoutAddress.shippingLatitude)
        assertNull(createdWithoutAddress.shippingLongitude)
        val postCheckoutAudit = DeliveryRoutePlanner.auditOrderCoordinates(createdWithoutAddress)
        assertEquals(CoordinateAuditStatus.MISSING_DELIVERY_SNAPSHOT, postCheckoutAudit.status)
        assertNull(postCheckoutAudit.coordinate)
    }

    @Test
    fun osrmEngineParsesTableAndRoutePolylineSupportsManualReorderAndFallsBackHonestlyWhenOffline() = runTest {
        val requests = mutableListOf<String>()
        val engine = OsrmDeliveryRouteEngine(
            baseUrl = "https://mock.osrm.local",
            httpGet = { url ->
                requests.add(url)
                if (url.contains("/table/v1/driving/")) {
                    // Stop 1 (closer geo) takes 420s by road, Stop 2 takes 110s and then 130s to Stop 1 => Stop 2 -> Stop 1 wins!
                    """
                    {
                      "code": "Ok",
                      "durations": [
                        [0.0, 420.0, 110.0],
                        [420.0, 0.0, 300.0],
                        [110.0, 130.0, 0.0]
                      ],
                      "distances": [
                        [0.0, 2200.0, 1400.0],
                        [2200.0, 0.0, 1800.0],
                        [1400.0, 900.0, 0.0]
                      ]
                    }
                    """.trimIndent()
                } else {
                    """
                    {
                      "code": "Ok",
                      "routes": [
                        {
                          "distance": 2300.0,
                          "duration": 240.0,
                          "geometry": {
                            "type": "LineString",
                            "coordinates": [
                              [107.1700, -6.3150],
                              [107.1710, -6.3160],
                              [107.1725, -6.3180],
                              [107.1695, -6.3145]
                            ]
                          },
                          "legs": [
                            {"distance": 1400.0, "duration": 110.0},
                            {"distance": 900.0, "duration": 130.0}
                          ]
                        }
                      ]
                    }
                    """.trimIndent()
                }
            }
        )

        val start = RouteCoordinate(-6.3150, 107.1700)
        val stopA = DeliveryRoutePlanner.partitionTripDeliveryOrders(
            orders = listOf(makeOrder("A", lat = -6.3145, lng = 107.1695)),
            selectedTripId = "trip_aeon_1",
            currentUserId = "jastiper_owner",
            currentUserMode = UserMode.JASTIPER,
        ).confirmedStops.first()
        val stopB = DeliveryRoutePlanner.partitionTripDeliveryOrders(
            orders = listOf(makeOrder("B", lat = -6.3180, lng = 107.1725)),
            selectedTripId = "trip_aeon_1",
            currentUserId = "jastiper_owner",
            currentUserMode = UserMode.JASTIPER,
        ).confirmedStops.first()

        val optimized = engine.computeOptimizedRoute("trip_aeon_1", start, listOf(stopA, stopB))
        assertEquals(RouteCalculationSource.OSRM_ROAD, optimized.calculationSource)
        assertEquals(PolylineSource.OSRM_ROAD_GEOMETRY, optimized.polylineSource)
        assertEquals(listOf("B", "A"), optimized.orderedStops.map { it.orderId })
        assertEquals(2300.0, optimized.totalDistanceMeters ?: 0.0, 0.1)
        assertEquals(240.0, optimized.totalDurationSeconds ?: 0.0, 0.1)
        assertEquals(4, optimized.polylinePoints.size)
        assertEquals(110.0, optimized.orderedStops[0].legDurationSeconds ?: 0.0, 0.1)
        assertEquals(130.0, optimized.orderedStops[1].legDurationSeconds ?: 0.0, 0.1)

        // Manual reorder calls /route with [A, B]
        val manual = engine.computeRouteForOrderedStops(
            tripId = "trip_aeon_1",
            start = start,
            orderedStops = listOf(stopA, stopB),
            optimalOrderIds = optimized.optimalOrderIds,
            isManualOrder = true,
        )
        assertTrue(manual.isManualOrder)
        assertEquals(listOf("A", "B"), manual.orderedStops.map { it.orderId })
        assertTrue(requests.last().contains("/route/v1/driving/"))

        // Offline failure never fabricates driving ETA
        val offlineEngine = OsrmDeliveryRouteEngine(
            baseUrl = "https://mock.osrm.local",
            httpGet = { throw IOException("Network unreachable") }
        )
        val offlineRoute = offlineEngine.computeOptimizedRoute("trip_aeon_1", start, listOf(stopA, stopB))
        assertEquals(RouteCalculationSource.OFFLINE_DIRECT_FALLBACK, offlineRoute.calculationSource)
        assertEquals(PolylineSource.STRAIGHT_LINE_FALLBACK, offlineRoute.polylineSource)
        assertNull(offlineRoute.totalDurationSeconds)
        assertNull(offlineRoute.totalDistanceMeters)
        assertTrue(offlineRoute.totalDirectDistanceMeters > 0.0)
        assertTrue(offlineRoute.orderedStops.all { it.legDurationSeconds == null })
        assertNotNull(offlineRoute.fallbackReason)
    }

    @Test
    fun ordersViewModelRouteSheetNeverAutoMutatesOrderStatusAndSupportsManualMoveAndRecalculate() = runTest(testDispatcher) {
        val userRepo = FakeRouteUserRepository(initialMode = UserMode.JASTIPER, userId = "jastiper_owner")
        val dataRepo = JastipDataRepositoryImpl()

        val ord1 = dataRepo.createJastipOrder(
            jastiperId = "jastiper_owner",
            jastiperName = "Raka",
            tripId = "trip_vm_route",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall",
            itemName = "Takoyaki",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.CUSTOM,
            shippingLatitude = -6.3168,
            shippingLongitude = 107.1725,
            deliveryAddress = DeliveryAddressSnapshot(
                addressId = "addr_1",
                label = "SBH Lobby",
                recipientName = "Fayruz",
                phoneNumber = "081211112222",
                fullAddress = "Lobby SBH Blok A",
                latitude = -6.3168,
                longitude = 107.1725,
            )
        )
        val ord2 = dataRepo.createJastipOrder(
            jastiperId = "jastiper_owner",
            jastiperName = "Raka",
            tripId = "trip_vm_route",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall",
            itemName = "Matcha",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.CUSTOM,
            shippingLatitude = -6.3182,
            shippingLongitude = 107.1712,
            deliveryAddress = DeliveryAddressSnapshot(
                addressId = "addr_2",
                label = "NBH Gate",
                recipientName = "Nabila",
                phoneNumber = "081233334444",
                fullAddress = "Gerbang NBH Timur",
                latitude = -6.3182,
                longitude = 107.1712,
            )
        )
        val ordUnconfirmed = dataRepo.createJastipOrder(
            jastiperId = "jastiper_owner",
            jastiperName = "Raka",
            tripId = "trip_vm_route",
            destinationId = "spot_aeon",
            destinationName = "AEON Mall",
            itemName = "Croissant",
            quantity = 1,
            productPhotoPreset = null,
            notes = "",
            dropOffLocation = DropOffLocation.ELVIS,
            deliveryAddress = null,
        )

        listOf(ord1.id, ord2.id, ordUnconfirmed.id).forEach { id ->
            dataRepo.updateOrderStatus(id, OrderStatus.ACCEPTED)
            dataRepo.updateOrderStatus(id, OrderStatus.SHOPPING)
            dataRepo.updateOrderStatus(id, OrderStatus.READY)
        }

        val mockEngine = OsrmDeliveryRouteEngine(
            httpGet = { url ->
                if (url.contains("/table/v1/driving/")) {
                    """{"code":"Ok","durations":[[0,200,90],[200,0,150],[90,110,0]],"distances":[[0,1000,500],[1000,0,800],[500,700,0]]}"""
                } else {
                    """{"code":"Ok","routes":[{"distance":1200,"duration":200,"geometry":{"type":"LineString","coordinates":[[107.170, -6.315],[107.1712,-6.3182],[107.1725,-6.3168]]},"legs":[{"distance":500,"duration":90},{"distance":700,"duration":110}]}]}"""
                }
            }
        )

        val vm = OrdersViewModel(userRepo, dataRepo, mockEngine)
        advanceUntilIdle()

        vm.openDeliveryRouteForTrip(
            tripId = "trip_vm_route",
            fallbackDestinationName = "AEON Mall",
            initialStartCoordinate = RouteCoordinate(-6.3150, 107.1700),
            initialAccuracyMeters = 8.0,
        )
        advanceUntilIdle()

        val initialRoute = vm.uiState.value.deliveryRouteState
        assertNotNull(initialRoute)
        assertTrue(initialRoute!!.isAuthorized)
        assertEquals(2, initialRoute.confirmedStops.size)
        assertEquals(listOf(ord1.id, ord2.id), initialRoute.orderedIdsForTest())
        assertEquals(listOf(ordUnconfirmed.id), initialRoute.unconfirmedStops.map { it.orderId })

        // Even when GPS equals stop's exact coordinate, order status MUST remain READY (never auto-completed)
        vm.recalculateDeliveryRoute(RouteCoordinate(-6.3182, 107.1712), 5.0)
        advanceUntilIdle()
        assertEquals(OrderStatus.READY, dataRepo.getOrderById(ord1.id)?.status)
        assertEquals(OrderStatus.READY, dataRepo.getOrderById(ord2.id)?.status)

        // Manual move down on first stop swaps order and marks manualOrder
        val firstBeforeMove = vm.uiState.value.deliveryRouteState!!.orderedIdsForTest().first()
        vm.moveDeliveryStop(firstBeforeMove, +1)
        advanceUntilIdle()
        val afterMove = vm.uiState.value.deliveryRouteState!!
        assertEquals(firstBeforeMove, afterMove.orderedIdsForTest().last())
        assertTrue(afterMove.computedRoute?.isManualOrder == true)

        // Switching to Buyer mode immediately revokes route state
        userRepo.toggleUserMode()
        advanceUntilIdle()
        assertNull(vm.uiState.value.deliveryRouteState)
    }

    private fun com.jastipresu.viewmodel.DeliveryRouteUiState.orderedIdsForTest(): List<String> {
        return (computedRoute?.orderedStops ?: confirmedStops).map { it.orderId }
    }
}
