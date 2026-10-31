package dev.pleosws.voiceprobe

import ai.pleos.playground.location.fused.FusedLocation
import ai.pleos.playground.location.fused.listener.FusedLocationListener
import ai.pleos.playground.location.fused.model.LocationData
import ai.pleos.playground.navi.constants.NaviErrorCode
import ai.pleos.playground.navi.constants.NavigationStatus
import ai.pleos.playground.navi.constants.RouteOption
import ai.pleos.playground.navi.data.CurrentLocationInfo
import ai.pleos.playground.navi.data.DrivingInfo
import ai.pleos.playground.navi.data.RouteInfo
import ai.pleos.playground.navi.data.RouteStartInfo
import ai.pleos.playground.navi.data.RouteStateInfo
import ai.pleos.playground.navi.data.TBTInfo
import ai.pleos.playground.navi.data.TripInfo
import ai.pleos.playground.navi.data.TripRequest
import ai.pleos.playground.navi.helper.NaviHelper
import ai.pleos.playground.navi.helper.listener.NaviHelperEventListener
import ai.pleos.playground.stt.SpeechToText
import ai.pleos.playground.stt.listener.ResultListener
import ai.pleos.playground.tts.TextToSpeech
import ai.pleos.playground.tts.listener.EventListener
import ai.pleos.playground.vehicle.Vehicle
import ai.pleos.playground.vehicle.api.model.area.SeatArea
import ai.pleos.playground.vehicle.constant.area.SeatValue
import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale
import ai.pleos.playground.stt.constant.ErrorType as SttError
import ai.pleos.playground.stt.constant.Mode as SttMode
import ai.pleos.playground.stt.listener.OnInitializeListener as SttInit
import ai.pleos.playground.tts.constant.ErrorType as TtsError
import ai.pleos.playground.tts.constant.Mode as TtsMode
import ai.pleos.playground.tts.listener.OnInitializeListener as TtsInit

/** Throwaway probe. Drive with: adb shell am start -n dev.pleosws.voiceprobe/.MainActivity --es cmd <name> */
class MainActivity : Activity() {
    private val main = Handler(Looper.getMainLooper())
    private lateinit var out: TextView

    private var tts: TextToSpeech? = null
    private var stt: SpeechToText? = null
    private var navi: NaviHelper? = null
    private var fused: FusedLocation? = null
    private var vehicle: Vehicle? = null

    private val commands = linkedMapOf(
        "tts" to { tts("안녕하세요. 목적지까지 남은 시간은 십오 분입니다.") },
        "tts-hybrid" to { ttsHybrid() },
        "stt-file" to { sttFile(withRequest = false) },
        "stt-file-req" to { sttFile(withRequest = true) },
        "stt-mic" to { sttMic() },
        "stt-stop" to { stt?.stop(); log("STT stop() called") },
        "navi" to { naviInfo() },
        "navi-route" to { naviRoute() },
        "navi-trip" to { naviTrip() },
        "navi-cancel" to { navi?.cancelRoute(); log("NAVI cancelRoute()") },
        "loc" to { loc() },
        "seat" to { seat() },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        out = TextView(this).apply { textSize = 14f }
        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        commands.forEach { (name, action) ->
            column.addView(Button(this).apply { text = name; setOnClickListener { action() } })
        }
        column.addView(out)
        setContentView(ScrollView(this).apply { addView(column) })
        handle(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handle(intent)
    }

    private fun handle(intent: Intent?) {
        val cmd = intent?.getStringExtra("cmd") ?: return
        log("cmd=$cmd")
        commands[cmd]?.invoke() ?: log("unknown cmd")
    }

    private fun log(msg: String) {
        Log.i(TAG, msg)
        main.post { out.append("$msg\n") }
    }

    // --- TTS ---
    private val ttsListener = object : EventListener {
        override fun onStart() = log("TTS onStart")
        override fun onReady() = log("TTS onReady")
        override fun onDone() = log("TTS onDone")
        override fun onError(type: TtsError) = log("TTS onError $type")
        override fun onStop() = log("TTS onStop")
        override fun onUpdatedRms(rms: Double) {}
    }

    private fun tts(text: String) {
        val existing = tts
        if (existing != null) {
            existing.speak(text, true); log("TTS speak() called"); return
        }
        val t = TextToSpeech(applicationContext, TtsMode.ON_DEVICE)
        tts = t
        t.initialize(object : TtsInit {
            override fun onSuccess() {
                log("TTS init onSuccess")
                t.addEventListener(ttsListener)
                t.setLocale(Locale.KOREA)
                t.speak(text, true)
                log("TTS speak() called")
            }
            override fun onFailure(type: TtsError) = log("TTS init onFailure $type")
        })
        log("TTS initialize() called (ON_DEVICE)")
    }

    private fun ttsHybrid() {
        val t = TextToSpeech(applicationContext, TtsMode.HYBRID)
        t.initialize(object : TtsInit {
            override fun onSuccess() {
                log("TTS(HYBRID) init onSuccess")
                t.addEventListener(ttsListener)
                t.setLocale(Locale.KOREA)
                t.speak("하이브리드 모드 시험입니다.", true)
                log("TTS(HYBRID) speak() called without registerApp")
            }
            override fun onFailure(type: TtsError) = log("TTS(HYBRID) init onFailure $type")
        })
    }

    // --- STT ---
    private val sttListener = object : ResultListener {
        override fun onUpdated(text: String, isFinal: Boolean) = log("STT onUpdated final=$isFinal text=$text")
        override fun onUpdatedEpdData(start: Long, end: Long) = log("STT epd $start..$end")
        override fun onStartedRecognition() = log("STT onStartedRecognition")
        override fun onEndedRecognition() = log("STT onEndedRecognition")
        override fun onError(type: SttError) = log("STT onError $type")
        override fun onReady() = log("STT onReady")
        override fun onUpdatedRms(rms: Double) { if (rms > maxRms) { maxRms = rms; log("STT rms max=$rms") } }
    }

    private fun withStt(block: (SpeechToText) -> Unit) {
        stt?.let { block(it); return }
        val s = SpeechToText(applicationContext, SttMode.ON_DEVICE)
        stt = s
        s.initialize(object : SttInit {
            override fun onSuccess() {
                log("STT init onSuccess")
                s.addListener(sttListener)
                s.setLocale(Locale.KOREA)
                block(s)
            }
            override fun onFailure(type: SttError) = log("STT init onFailure $type")
        })
        log("STT initialize() called (ON_DEVICE)")
    }

    private fun sttFile(withRequest: Boolean) = withStt { s ->
        val pcm = assets.open("test.pcm").use { it.readBytes() }
        log("STT sending ${pcm.size} bytes (request=$withRequest)")
        if (withRequest) s.request()
        Thread {
            pcm.asList().chunked(3_200).forEach { s.sendAudio(it.toByteArray()); Thread.sleep(100) }
            s.completeAudioSend()
            log("STT completeAudioSend() called")
        }.start()
    }

    private var maxRms = -1.0

    private fun sttMic() = withStt { s ->
        maxRms = -1.0
        s.request(); log("STT request() called (mic)")
        main.postDelayed({ s.stop(); log("STT stop() after 8s") }, 8_000)
    }

    // --- NaviHelper ---
    private val naviListener = object : NaviHelperEventListener {
        override fun onRouteStarted(info: RouteStartInfo) =
            log("NAVI onRouteStarted name=${info.name} duration=${info.duration} distance=${info.distance} toll=${info.tollFare}")
        override fun onRouteEnded() = log("NAVI onRouteEnded")
        override fun onRoutingCompleted() = log("NAVI onRoutingCompleted")
        override fun onRouteCancelled() = log("NAVI onRouteCancelled")
        override fun onError(code: NaviErrorCode) = log("NAVI onError $code")
        override fun onCurrentLocationInfo(info: CurrentLocationInfo) =
            log("NAVI onCurrentLocationInfo ${info.latitude},${info.longitude} addr=${info.address}")
        override fun onRouteStateInfo(info: RouteStateInfo) =
            log("NAVI onRouteStateInfo routing=${info.isRouting} mode=${info.naviMode} terms=${info.termsAgreement}")
        override fun onCurrentRoadSpeedLimit(limit: Int) = log("NAVI speedLimit $limit")
        override fun onCameraAlert(list: List<ai.pleos.playground.navi.data.CameraAlert>) = log("NAVI cameraAlert $list")
        override fun onDrivingInfo(info: DrivingInfo) =
            log("NAVI onDrivingInfo dest=${info.destination?.name} remainSec=${info.destination?.duration} remainM=${info.destination?.distance}")
        override fun onNavigationStatus(status: NavigationStatus) = log("NAVI onNavigationStatus $status")
        override fun onTBTInfo(list: List<TBTInfo>) = log("NAVI TBT ${list.take(2).map { "${it.type} ${it.distance} ${it.description}" }}")
        override fun onCautionPointInfo(list: List<ai.pleos.playground.navi.data.CautionPoint>) = log("NAVI caution ${list.size}")
        override fun onTripInfo(info: TripInfo) = log("NAVI onTripInfo distance=${info.distance} eta=${info.eta} soc=${info.estimatedSocAtDest}")
        override fun onDestinationArrived(info: ai.pleos.playground.navi.data.DestinationArrivedInfo) = log("NAVI arrived $info")
    }

    private fun withNavi(block: (NaviHelper) -> Unit) {
        navi?.let { block(it); return }
        val n = NaviHelper(applicationContext)
        navi = n
        n.initialize({
            log("NAVI init success")
            n.addListener(naviListener)
            block(n)
        }, { e -> log("NAVI init failure $e") })
        log("NAVI initialize() called")
    }

    private fun naviInfo() = withNavi { n ->
        n.getRouteStateInfo(); n.getCurrentLocationInfo(); n.getDestinationInfo()
        log("NAVI info queries sent")
    }

    // 서울역 근처
    private val dest = 37.5547 to 126.9707

    private fun naviRoute() = withNavi { n ->
        n.requestRoute(RouteInfo(dest.first, dest.second, null, null, "서울역", "", "", "", RouteOption.RECOMMENDED, "", false))
        log("NAVI requestRoute() sent")
    }

    private fun naviTrip() = withNavi { n ->
        n.requestTrip(TripRequest(dest.first, dest.second, "", "서울역", ""))
        log("NAVI requestTrip() sent")
    }

    // --- FusedLocation ---
    private val locListener = object : FusedLocationListener {
        override fun onChanged(data: LocationData?) =
            log("LOC onChanged ${data?.latitude},${data?.longitude} heading=${data?.heading} conf=${data?.confidence}")
        override fun onError(e: Exception) = log("LOC onError $e")
    }

    private fun loc() {
        val f = fused ?: FusedLocation(applicationContext).also { fused = it }
        val supported = f.isSupported()
        log("LOC isSupported=$supported")
        if (!supported) return
        f.initialize()
        main.postDelayed({
            f.getLastKnownLocation(locListener)
            f.registerFusedLocationCallback(locListener)
            log("LOC last+register called")
        }, 1_500)
    }

    // --- Vehicle seat ---
    private fun seat() {
        val v = vehicle ?: Vehicle(applicationContext).also { vehicle = it; it.initialize() }
        main.postDelayed({
            val s = v.getSeat()
            s.checkSeatOccupancyCapabilities({ cfg, areas -> log("SEAT occupancy cap $cfg areas=${areas.map { it.values.toList() }}") }, { log("SEAT occupancy cap fail $it") })
            s.checkSeatBeltBuckledCapabilities({ cfg, areas -> log("SEAT belt cap $cfg areas=${areas.map { it.values.toList() }}") }, { log("SEAT belt cap fail $it") })
            SeatValue.entries.forEach { sv ->
                val a = SeatArea(sv)
                s.getCurrentSeatOccupancy(a, { log("SEAT $sv occupied=$it") }, { log("SEAT $sv occupied fail ${it.message}") })
                s.getCurrentSeatBeltBuckledState(a, { log("SEAT $sv belt=$it") }, { log("SEAT $sv belt fail ${it.message}") })
            }
        }, 1_500)
    }

    companion object { const val TAG = "VoiceProbe" }
}
