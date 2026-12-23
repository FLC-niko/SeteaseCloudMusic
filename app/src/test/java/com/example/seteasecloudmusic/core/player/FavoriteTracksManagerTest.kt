package com.example.seteasecloudmusic.core.player

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class FavoriteTracksManagerTest {

    @Before
    fun setUp() {
        FavoriteTracksManager.resetForTest()
        FavoriteTracksManager.syncDebounceMs = 40L
    }

    @After
    fun tearDown() {
        FavoriteTracksManager.resetForTest()
    }

    @Test
    fun rapidEvenTogglesCoalesceAndSendZeroNetworkCalls() = runBlocking {
        val calls = CopyOnWriteArrayList<Pair<Long, Boolean>>()
        FavoriteTracksManager.setLikeApiHandler { id, like ->
            calls.add(id to like)
            Result.success(like)
        }

        // 连续点击 6 次（偶数次）：本地每次即时反转，最终回到未喜欢且不打网络接口
        repeat(6) { index ->
            val expected = index % 2 == 0
            assertEquals(expected, FavoriteTracksManager.toggleLiked(1001L))
            assertEquals(expected, FavoriteTracksManager.isLiked(1001L))
        }
        delay(100L)
        assertFalse(FavoriteTracksManager.isLiked(1001L))
        assertTrue("连续偶数次点击回到原状态不应触发网络请求: $calls", calls.isEmpty())
    }

    @Test
    fun rapidOddTogglesCoalesceIntoSingleFinalRequest() = runBlocking {
        val calls = CopyOnWriteArrayList<Pair<Long, Boolean>>()
        FavoriteTracksManager.setLikeApiHandler { id, like ->
            calls.add(id to like)
            Result.success(like)
        }

        // 连续点击 5 次（奇数次）：仅在防抖后发出 1 次最终状态请求
        repeat(5) {
            FavoriteTracksManager.toggleLiked(1002L)
        }
        assertTrue(FavoriteTracksManager.isLiked(1002L))
        delay(120L)
        assertTrue(FavoriteTracksManager.isLiked(1002L))
        assertEquals(listOf(1002L to true), calls)

        // 再点击一次取消红心，能够正常取消
        assertFalse(FavoriteTracksManager.toggleLiked(1002L))
        delay(120L)
        assertFalse(FavoriteTracksManager.isLiked(1002L))
        assertEquals(listOf(1002L to true, 1002L to false), calls)
    }

    @Test
    fun staleInFlightFailureDoesNotOverwriteNewerLocalToggle() = runBlocking {
        FavoriteTracksManager.syncDebounceMs = 10L
        val firstCallStarted = CompletableDeferred<Unit>()
        val releaseFirstCall = CompletableDeferred<Result<Boolean>>()
        val calls = CopyOnWriteArrayList<Pair<Long, Boolean>>()

        FavoriteTracksManager.setLikeApiHandler { id, like ->
            calls.add(id to like)
            if (calls.size == 1) {
                firstCallStarted.complete(Unit)
                releaseFirstCall.await()
            } else {
                Result.success(like)
            }
        }

        // 第一次点击：红心（开始网络请求）
        assertTrue(FavoriteTracksManager.toggleLiked(1003L))
        firstCallStarted.await()

        // 第一次请求尚未返回时，用户再次点击取消红心
        assertFalse(FavoriteTracksManager.toggleLiked(1003L))

        // 让已过时的第一次请求以失败返回
        releaseFirstCall.complete(Result.failure(RuntimeException("rate limited")))
        delay(100L)

        // 本地必须保持用户最新的取消状态，不会被过时失败结果错乱覆盖
        assertFalse(FavoriteTracksManager.isLiked(1003L))
    }

    @Test
    fun latestRequestFailureRollsBackToPreBurstBaseline() = runBlocking {
        FavoriteTracksManager.setLiked(1004L, true)
        FavoriteTracksManager.setLikeApiHandler { _, _ ->
            Result.failure(RuntimeException("network error"))
        }

        assertFalse(FavoriteTracksManager.toggleLiked(1004L))
        delay(120L)

        // 取消喜欢失败后回滚到操作前的已喜欢基准状态
        assertTrue(FavoriteTracksManager.isLiked(1004L))
    }
}
