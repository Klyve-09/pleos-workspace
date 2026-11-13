package dev.klyves.pleos.gildongi.app.entry

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.os.Parcel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryPhase
import dev.klyves.pleos.gildongi.context.journey.JourneyEntryState
import dev.klyves.pleos.gildongi.context.journey.JourneyPersistence
import dev.klyves.pleos.gildongi.context.journey.RecentJourney
import dev.klyves.pleos.gildongi.context.journey.RecentJourneyStore
import dev.klyves.pleos.gildongi.data.journey.FileRecentJourneyStore
import dev.klyves.pleos.gildongi.input.command.ContinueFailure
import dev.klyves.pleos.gildongi.input.gleo.JourneyGleoAction
import dev.klyves.pleos.gleo.GleoTransport
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

// 범위: 실제 ViewModel·Gleo Action을 Android 메인 스레드에서 검사한다.
// 시각과 저장소 완료 순서를 주입하며 마지막 항목만 격리한 실제 파일 저장소를 사용한다.
@RunWith(AndroidJUnit4::class)
class JourneyEntryModelTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val models = mutableListOf<JourneyContextViewModel>()
    private val now = 1_800_000_000_000L
    private val previous = RecentJourney("previous", "안양으로 출근 중", now - 1000)

    @After
    fun close() = main { models.forEach { it.viewModelScope.cancel() } }

    // 검증: 두 이동 상황 접수 뒤 이전 기록 조회와 첫 저장 실패가 늦게 끝나도 최신 문장·revision·저장 상태를 유지한다.
    @Test
    fun lateReadAndOldSaveFailureCannotOverwriteTheNewJourney() = runBlocking {
        val store = ControlledStore()
        val model = model(store)
        main {
            model.applySituation("군산으로 여행 중")
            model.applySituation("안양으로 출근 중")
        }
        store.read.complete(previous)
        assertEquals("군산으로 여행 중", store.writes.receive().situationText)
        store.results.send(false)
        assertEquals("안양으로 출근 중", store.writes.receive().situationText)
        assertEquals(JourneyPersistence.SAVING, model.state.value.persistence)
        store.results.send(true)
        await(model) { it.persistence == JourneyPersistence.SAVED }
        assertEquals("안양으로 출근 중", model.state.value.active?.situationText)
        assertEquals(2L, model.state.value.active?.revision)
    }

    // 검증: 저장소 조회 대기 중 새 Gleo 이동 상황이 오면 오래된 계속하기는 fail Callback을 보내고 새 맥락과 경로 초기화 횟수를 유지한다.
    // 범위: Action을 직접 호출하고 앱의 응답 Broadcast를 수신한다. 실제 Gleo 음성 인식·최종 Callback 수락은 검증하지 않는다.
    @Test
    fun continueWaitsForDiskButNewGleoRequestSupersedesIt() = runBlocking {
        val store = ControlledStore()
        val model = model(store)
        val context = instrumentation.targetContext
        val result = CompletableDeferred<JSONObject>()
        var navigationResets = 0
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                val callback = JSONObject(requireNotNull(intent.getStringExtra("response")))
                if (callback.getString("functionName") == JourneyGleoAction.CONTINUE_FUNCTION) {
                    result.complete(callback)
                }
            }
        }
        val filter = IntentFilter(GleoTransport.RESPONSE_ACTION)
        if (Build.VERSION.SDK_INT >= 33) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            @Suppress("UnspecifiedRegisterReceiverFlag")
            context.registerReceiver(receiver, filter)
        }
        try {
            main {
                model.applySituation("안양으로 출근 중")
                JourneyGleoAction.handle(
                    context,
                    Intent(JourneyGleoAction.CONTINUE_FUNCTION),
                    model,
                ) { navigationResets++ }
                JourneyGleoAction.handle(
                    context,
                    Intent(JourneyGleoAction.FUNCTION)
                        .putExtra(JourneyGleoAction.SITUATION_TEXT, "군산으로 여행 중"),
                    model,
                ) { navigationResets++ }
            }
            store.read.complete(previous)
            assertEquals("fail", withTimeout(3000) { result.await() }.getString("status"))
            assertEquals("군산으로 여행 중", model.state.value.active?.situationText)
            assertEquals(
                "A stale continue response must not clear the new route",
                1,
                navigationResets,
            )
        } finally {
            context.unregisterReceiver(receiver)
        }
    }

    // 검증: 끝나지 않는 기록 조회가 제한 시간 후 READ_FAILED로 끝나고 새 이동 대기 상태가 되는지 5초 이내에 확인한다.
    // 검토: ViewModel 콜백만 기다리므로 Gleo 전송 완료의 7초 계약이나 정확한 2초 조회 경계는 직접 측정하지 않는다.
    @Test
    fun readTimeoutReturnsAnErrorWithinTheGleoDeadline() = runBlocking {
        val model = model(ControlledStore())
        val result = CompletableDeferred<ContinueFailure>()
        main {
            model.receivedGleoRequest()
            model.continueJourney { context, failure ->
                assertNull(context)
                result.complete(failure)
            }
        }
        assertEquals(ContinueFailure.READ_FAILED, withTimeout(5000) { result.await() })
        assertEquals(JourneyEntryPhase.AWAITING_NEW, model.state.value.phase)
    }

    // 검증: 준비/확인/활성 단계의 저장 상태와 시작 안내 처리 여부를 복원하고, 활성 상태 복원 시 저장소를 다시 읽지 않는다.
    // 범위: SavedStateHandle의 Bundle을 Parcel 바이트로 왕복 직렬화해 새 ViewModel에 전달한다.
    // 실제 Activity 재생성·프로세스 종료는 이 항목에서 재현하지 않는다.
    @Test
    fun taskSnapshotRestoresActiveContextAndPromptClaimWithoutReadingDisk() = runBlocking {
        val preparingHandle = SavedStateHandle()
        val preparing = model(ControlledStore(), preparingHandle)
        main { preparing.receivedGleoRequest() }
        val reloadingStore = ControlledStore()
        val reloading = model(reloadingStore, snapshot(preparingHandle))
        reloadingStore.read.complete(previous)
        await(reloading) { it.phase == JourneyEntryPhase.CONFIRMING_PREVIOUS }
        main { assertNull(reloading.claimStartupPrompt()) }
        val handle = SavedStateHandle()
        val store = ControlledStore()
        store.read.complete(previous)
        val model = model(store, handle)
        await(model) { it.phase == JourneyEntryPhase.CONFIRMING_PREVIOUS }
        main {
            assertNotNull(model.claimStartupPrompt())
            assertNull(model.claimStartupPrompt())
        }
        val confirming = model(ControlledStore(), snapshot(handle))
        assertEquals(previous, confirming.state.value.record)
        main { assertNull(confirming.claimStartupPrompt()) }
        main { model.continueJourney { _, _ -> } }
        store.writes.receive()
        store.results.send(true)
        await(model) { it.persistence == JourneyPersistence.SAVED }
        val restoredStore = ControlledStore()
        val restored = model(restoredStore, snapshot(handle))
        assertEquals(model.state.value, restored.state.value)
        assertEquals(0, restoredStore.readCount)
        main { assertNull(restored.claimStartupPrompt()) }
    }

    // 검증: 저장 중 복원은 UNCONFIRMED로 표시하고, 저장 실패 뒤에도 현재 활성 이동 상황을 유지하며 FAILED를 표시한다.
    @Test
    fun writeFailureKeepsTheCurrentContextButDoesNotClaimItWasSaved() = runBlocking {
        val store = ControlledStore()
        store.read.complete(null)
        val handle = SavedStateHandle()
        val model = model(store, handle)
        main { model.applySituation("군산으로 여행 중") }
        store.writes.receive()
        val restored = model(ControlledStore(), snapshot(handle))
        assertEquals(JourneyPersistence.UNCONFIRMED, restored.state.value.persistence)
        assertEquals(model.state.value.active, restored.state.value.active)
        store.results.send(false)
        await(model) { it.persistence == JourneyPersistence.FAILED }
        assertEquals(JourneyEntryPhase.ACTIVE, model.state.value.phase)
        assertEquals("군산으로 여행 중", model.state.value.active?.situationText)
    }

    // 검증: 격리한 실제 파일 저장소에서 기록·종료 상태를 왕복 저장하고 손상 JSON·미지원 버전·과대 본문·잘못된 ID 타입을 거절한다.
    // 범위: AtomicFile 쓰기 중단/실패 복구나 사용자별 저장 분리는 검사하지 않는다.
    @Test
    fun fileStoreRoundTripsAndRejectsCorruptAndUnsupportedRecords() = runBlocking {
        val context = instrumentation.targetContext
        // 실제 사용자의 최근 이동 기록을 건드리지 않도록 cacheDir 아래 별도 파일 저장소를 사용한다.
        val directory = java.io.File(context.cacheDir, "entry-store-test").apply { mkdirs() }
        val isolated = object : android.content.ContextWrapper(context) {
            override fun getFilesDir(): java.io.File = directory
        }
        val file = java.io.File(directory, FileRecentJourneyStore.FILE_NAME)
        file.delete()
        val store = FileRecentJourneyStore(isolated)
        assertNull(store.read())
        store.write(previous)
        assertEquals(previous, store.read())
        for (invalid in listOf(
            "{",
            "{\"version\":99}",
            "x".repeat(5000),
            "{\"version\":1,\"id\":1}",
        )) {
            file.writeText(invalid)
            assertTrue(runCatching { store.read() }.isFailure)
        }
        store.write(previous.copy(ended = true))
        assertTrue(requireNotNull(store.read()).ended)
        directory.deleteRecursively()
        Unit
    }

    private fun model(
        store: RecentJourneyStore,
        handle: SavedStateHandle = SavedStateHandle(),
    ): JourneyContextViewModel {
        lateinit var result: JourneyContextViewModel
        main { result = JourneyContextViewModel(handle, store) { now }.also(models::add) }
        return result
    }
    private fun snapshot(handle: SavedStateHandle): SavedStateHandle {
        lateinit var snapshot: SavedStateHandle
        main {
            // 단순 참조 복사가 아니라 Android 직렬화를 통과한 별도 Bundle로 복원한다.
            val state = Bundle().apply {
                handle.keys().forEach { key ->
                    putBundle(key, requireNotNull(handle.get<Bundle>(key)))
                }
            }
            val writer = Parcel.obtain()
            val reader = Parcel.obtain()
            try {
                writer.writeBundle(state)
                val bytes = writer.marshall()
                reader.unmarshall(bytes, 0, bytes.size)
                reader.setDataPosition(0)
                val restored = requireNotNull(
                    reader.readBundle(JourneyContextViewModel::class.java.classLoader),
                )
                snapshot = SavedStateHandle(
                    restored.keySet().associateWith { key ->
                        requireNotNull(restored.getBundle(key)).also {
                            assertNotSame(handle.get<Bundle>(key), it)
                        }
                    },
                )
            } finally {
                writer.recycle()
                reader.recycle()
            }
        }
        return snapshot
    }
    private suspend fun await(
        model: JourneyContextViewModel,
        predicate: (JourneyEntryState) -> Boolean,
    ) = withTimeout(5000) { model.state.first(predicate) }
    private fun main(block: () -> Unit) = instrumentation.runOnMainSync(block)

    // 범위: 지연·실패를 직접 제어하는 메모리 저장소다. 실제 파일 권한·IO 지연·AtomicFile 복구를 재현하지 않는다.
    private class ControlledStore : RecentJourneyStore {
        val read = CompletableDeferred<RecentJourney?>()
        val writes = Channel<RecentJourney>(Channel.UNLIMITED)
        val results = Channel<Boolean>(Channel.UNLIMITED)
        var readCount = 0
        override suspend fun read(): RecentJourney? {
            readCount++
            return read.await()
        }
        override suspend fun write(record: RecentJourney) {
            writes.send(record)
            if (!results.receive()) throw IOException("simulated write failure")
        }
    }
}
