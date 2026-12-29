package com.example.kinopoisk

import com.example.kinopoisk.data.CuratedKinopoiskCatalog
import com.example.kinopoisk.data.WishlistItem
import com.example.kinopoisk.data.local.GUEST_OWNER_UID
import com.example.kinopoisk.data.sync.MauveUserSyncRepository
import com.example.kinopoisk.data.sync.SyncStatusMode
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthAndMultiDeviceSyncTest {

    private val interstellar = CuratedKinopoiskCatalog.first { it.kpId == "258687" }
    private val inception = CuratedKinopoiskCatalog.first { it.kpId == "447301" }
    private val dune2 = CuratedKinopoiskCatalog.first { it.kpId == "4540126" }

    @Test
    fun authLifecycle_registerSignOutSignInAndPasswordRecovery() = runTest(UnconfinedTestDispatcher()) {
        val authBackend = FakeAuthBackend()
        val cloudBackend = FakeCloudBackend()
        val store = InMemoryLocalUserStore()
        val now = 10_000L

        val repo = MauveUserSyncRepository(
            localStore = store,
            authService = authBackend.createDeviceClient(),
            cloudRemote = cloudBackend.createDeviceRemote(),
            scope = backgroundScope,
            clock = { now }
        )

        // 1. Registration
        val regRes = repo.register("alex@mauve.app", "secret123", "Алексей")
        advanceUntilIdle()
        assertTrue(regRes.isSuccess)
        assertEquals("Алексей", repo.currentUser.value?.displayName)

        // Duplicate registration must fail
        val dupRes = repo.register("alex@mauve.app", "secret123", "Другой")
        assertTrue(dupRes.isFailure)

        // 2. Sign out
        repo.signOut()
        advanceUntilIdle()
        assertNull(repo.currentUser.value)
        assertEquals(GUEST_OWNER_UID, repo.activeOwnerUid.value)

        // 3. Sign in with wrong password fails, right password succeeds
        assertTrue(repo.signIn("alex@mauve.app", "wrongpass").isFailure)
        val loginRes = repo.signIn("alex@mauve.app", "secret123")
        advanceUntilIdle()
        assertTrue(loginRes.isSuccess)
        assertEquals("alex@mauve.app", repo.currentUser.value?.email)

        // 4. Account recovery (password reset)
        assertTrue(repo.sendPasswordReset("invalid-email").isFailure)
        val resetRes = repo.sendPasswordReset("alex@mauve.app")
        assertTrue(resetRes.isSuccess)
        assertTrue("alex@mauve.app" in authBackend.passwordResetEmailsSent)
    }

    @Test
    fun multiDeviceSync_favoritesHistoryRatingsWishlistAndProgressSyncAcrossTwoDevices() = runTest(UnconfinedTestDispatcher()) {
        val authBackend = FakeAuthBackend()
        val cloudBackend = FakeCloudBackend()

        var clockA = 100_000L
        var clockB = 100_000L

        val storeA = InMemoryLocalUserStore()
        val storeB = InMemoryLocalUserStore()

        val deviceA = MauveUserSyncRepository(
            localStore = storeA,
            authService = authBackend.createDeviceClient(),
            cloudRemote = cloudBackend.createDeviceRemote(initiallyOnline = true),
            scope = backgroundScope,
            clock = { clockA }
        )
        val deviceB = MauveUserSyncRepository(
            localStore = storeB,
            authService = authBackend.createDeviceClient(),
            cloudRemote = cloudBackend.createDeviceRemote(initiallyOnline = true),
            scope = backgroundScope,
            clock = { clockB }
        )

        // Register on Device A, sign in on Device B
        deviceA.register("user@mauve.app", "pass1234", "Мария")
        deviceB.signIn("user@mauve.app", "pass1234")
        advanceUntilIdle()

        // Device A saves favorite, watch history, user rating, wishlist, and playback progress
        clockA = 110_000L
        deviceA.toggleFavorite(interstellar)
        deviceA.setUserRating(interstellar, 10)
        deviceA.recordMovieOpened(inception)
        deviceA.savePlaybackProgress(inception.kpId, positionSeconds = 1245L, durationSeconds = 8880L, forceCloudPush = true)
        deviceA.upsertWishlistItems(listOf(WishlistItem(id = "wl_dune", rawTitle = "Дюна 2", matchedMovie = dune2)))
        advanceUntilIdle()

        // Device B syncs (and receives real-time updates)
        deviceB.syncNow()
        advanceUntilIdle()

        val moviesOnB = deviceB.observeActiveMovies().first()
        val wishlistOnB = deviceB.observeActiveWishlist().first()
        val progressOnB = deviceB.observeActiveProgress().first()

        val interstellarB = moviesOnB.firstOrNull { it.kpId == interstellar.kpId }
        assertNotNull(interstellarB)
        assertTrue(interstellarB!!.isFavorite)
        assertEquals(10, interstellarB.userRating)

        val inceptionHistoryB = moviesOnB.firstOrNull { it.kpId == inception.kpId }
        assertNotNull(inceptionHistoryB)
        assertTrue(inceptionHistoryB!!.lastPlayedAtEpochMs > 0L)

        assertEquals(1245L, progressOnB.firstOrNull { it.kpId == inception.kpId }?.positionSeconds)
        assertEquals(1, wishlistOnB.size)
        assertEquals("wl_dune", wishlistOnB.first().itemId)

        // Device B marks Dune 2 watched and advances Inception progress -> syncs back to Device A
        clockB = 130_000L
        deviceB.markWatched(dune2, "29 дек")
        deviceB.savePlaybackProgress(inception.kpId, positionSeconds = 2600L, durationSeconds = 8880L, forceCloudPush = true)
        advanceUntilIdle()

        deviceA.syncNow()
        advanceUntilIdle()

        val moviesOnA = deviceA.observeActiveMovies().first()
        val progressOnA = deviceA.observeActiveProgress().first()
        assertTrue(moviesOnA.any { it.kpId == dune2.kpId && it.isWatched })
        assertEquals(2600L, progressOnA.first { it.kpId == inception.kpId }.positionSeconds)
    }

    @Test
    fun offlineMode_queuesMutationsLocallyAndFlushesOnReconnect() = runTest(UnconfinedTestDispatcher()) {
        val authBackend = FakeAuthBackend()
        val cloudBackend = FakeCloudBackend()
        val store = InMemoryLocalUserStore()
        val remote = cloudBackend.createDeviceRemote(initiallyOnline = true)
        var now = 200_000L

        val repo = MauveUserSyncRepository(
            localStore = store,
            authService = authBackend.createDeviceClient(),
            cloudRemote = remote,
            scope = backgroundScope,
            clock = { now }
        )

        repo.register("offline@mauve.app", "pass1234", "Олег")
        advanceUntilIdle()

        // Go completely offline
        remote.isOnline = false
        now = 210_000L
        repo.toggleFavorite(interstellar)
        repo.setUserRating(interstellar, 9)
        repo.savePlaybackProgress(interstellar.kpId, positionSeconds = 640L, durationSeconds = 10140L, forceCloudPush = true)
        advanceUntilIdle()

        // Local state is immediately updated even without internet!
        val localMovies = repo.observeActiveMovies().first()
        assertTrue(localMovies.any { it.kpId == interstellar.kpId && it.isFavorite && it.userRating == 9 })
        assertEquals(SyncStatusMode.OFFLINE_PENDING, repo.syncState.value.mode)
        assertTrue(store.getPendingMovieRecords(repo.activeOwnerUid.value).isNotEmpty())
        assertTrue(store.getPendingProgress(repo.activeOwnerUid.value).isNotEmpty())

        // Network returns -> sync flushes everything to cloud!
        remote.isOnline = true
        now = 220_000L
        val syncResult = repo.syncNow()
        advanceUntilIdle()

        assertTrue(syncResult.isSuccess)
        assertEquals(SyncStatusMode.SYNCED, repo.syncState.value.mode)
        assertTrue(store.getPendingMovieRecords(repo.activeOwnerUid.value).isEmpty())
        assertTrue(store.getPendingProgress(repo.activeOwnerUid.value).isEmpty())

        val cloudSnap = cloudBackend.pull(repo.activeOwnerUid.value)
        assertTrue(cloudSnap.movies.any { it.kpId == interstellar.kpId && it.isFavorite && it.userRating == 9 })
        assertEquals(640L, cloudSnap.progress.first { it.kpId == interstellar.kpId }.positionSeconds)
    }

    @Test
    fun reinstallRestore_freshEmptyDatabaseRestoresAllCloudDataOnSignIn() = runTest(UnconfinedTestDispatcher()) {
        val authBackend = FakeAuthBackend()
        val cloudBackend = FakeCloudBackend()
        var now = 300_000L

        // Original installation
        val originalDevice = MauveUserSyncRepository(
            localStore = InMemoryLocalUserStore(),
            authService = authBackend.createDeviceClient(),
            cloudRemote = cloudBackend.createDeviceRemote(initiallyOnline = true),
            scope = backgroundScope,
            clock = { now }
        )

        originalDevice.register("restore@mauve.app", "pass1234", "Анна")
        now = 305_000L
        originalDevice.toggleFavorite(interstellar)
        originalDevice.markWatched(inception, "29 дек")
        originalDevice.setUserRating(inception, 9)
        originalDevice.savePlaybackProgress(dune2.kpId, positionSeconds = 950L, durationSeconds = 9900L, forceCloudPush = true)
        originalDevice.upsertWishlistItems(listOf(WishlistItem(id = "wl_1", rawTitle = "Дюна 2", matchedMovie = dune2)))
        advanceUntilIdle()

        // Simulate full uninstall + fresh reinstall (brand new empty Room store!)
        val freshStore = InMemoryLocalUserStore()
        val reinstalledDevice = MauveUserSyncRepository(
            localStore = freshStore,
            authService = authBackend.createDeviceClient(),
            cloudRemote = cloudBackend.createDeviceRemote(initiallyOnline = true),
            scope = backgroundScope,
            clock = { 350_000L }
        )

        reinstalledDevice.signIn("restore@mauve.app", "pass1234", migrateGuestData = false)
        advanceUntilIdle()

        val restoredMovies = reinstalledDevice.observeActiveMovies().first()
        val restoredWishlist = reinstalledDevice.observeActiveWishlist().first()
        val restoredProgress = reinstalledDevice.observeActiveProgress().first()
        val restoredProfile = reinstalledDevice.observeActiveProfile().first()

        assertEquals("Анна", restoredProfile?.displayName)
        assertTrue(restoredMovies.any { it.kpId == interstellar.kpId && it.isFavorite })
        assertTrue(restoredMovies.any { it.kpId == inception.kpId && it.isWatched && it.userRating == 9 })
        assertEquals(950L, restoredProgress.first { it.kpId == dune2.kpId }.positionSeconds)
        assertEquals(1, restoredWishlist.size)
    }

    @Test
    fun accountSwitching_strictIsolationBetweenAccountAAndAccountB() = runTest(UnconfinedTestDispatcher()) {
        val authBackend = FakeAuthBackend()
        val cloudBackend = FakeCloudBackend()
        val sharedDeviceStore = InMemoryLocalUserStore()
        var now = 400_000L

        val repo = MauveUserSyncRepository(
            localStore = sharedDeviceStore,
            authService = authBackend.createDeviceClient(),
            cloudRemote = cloudBackend.createDeviceRemote(initiallyOnline = true),
            scope = backgroundScope,
            clock = { now }
        )

        // Account A registers and saves Interstellar
        repo.register("alice@mauve.app", "alice123", "Алиса")
        now = 405_000L
        repo.toggleFavorite(interstellar)
        repo.setUserRating(interstellar, 10)
        advanceUntilIdle()
        assertEquals(1, repo.observeActiveMovies().first().size)

        // Sign out and register Account B (without migrating guest data)
        repo.signOut()
        advanceUntilIdle()

        now = 410_000L
        repo.register("bob@mauve.app", "bob12345", "Боб", migrateGuestData = false)
        advanceUntilIdle()

        // Account B MUST NOT see Account A's Interstellar!
        assertTrue(repo.observeActiveMovies().first().isEmpty())

        // Account B saves Inception
        now = 415_000L
        repo.toggleFavorite(inception)
        advanceUntilIdle()
        assertEquals(listOf(inception.kpId), repo.observeActiveMovies().first().map { it.kpId })

        // Switch back to Account A -> sees ONLY Interstellar, never Inception!
        repo.signOut()
        repo.signIn("alice@mauve.app", "alice123", migrateGuestData = false)
        advanceUntilIdle()

        val aliceMovies = repo.observeActiveMovies().first()
        assertEquals(listOf(interstellar.kpId), aliceMovies.map { it.kpId })
        assertEquals(10, aliceMovies.first().userRating)
    }

    @Test
    fun googleSignIn_authenticatesMergesGuestDataAndSyncsToCloud() = runTest(UnconfinedTestDispatcher()) {
        val authBackend = FakeAuthBackend()
        val cloudBackend = FakeCloudBackend()
        val store = InMemoryLocalUserStore()
        var now = 500_000L

        val repo = MauveUserSyncRepository(
            localStore = store,
            authService = authBackend.createDeviceClient(),
            cloudRemote = cloudBackend.createDeviceRemote(initiallyOnline = true),
            scope = backgroundScope,
            clock = { now }
        )

        // User saves a favorite offline as a guest before signing in with Google
        repo.toggleFavorite(interstellar)
        repo.setUserRating(interstellar, 9)
        advanceUntilIdle()
        assertEquals(GUEST_OWNER_UID, repo.activeOwnerUid.value)

        // Sign in with Google ID token -> merges guest items and syncs to Firestore
        now = 510_000L
        val googleRes = repo.signInWithGoogleIdToken("google_token:alex.google@gmail.com|Алексей Google")
        advanceUntilIdle()

        assertTrue(googleRes.isSuccess)
        val user = googleRes.getOrThrow()
        assertEquals("alex.google@gmail.com", user.email)
        assertEquals("Алексей Google", user.displayName)
        assertTrue(user.isEmailVerified)

        val cloudSnap = cloudBackend.pull(user.uid)
        assertTrue(cloudSnap.movies.any { it.kpId == interstellar.kpId && it.isFavorite && it.userRating == 9 })
    }
}
