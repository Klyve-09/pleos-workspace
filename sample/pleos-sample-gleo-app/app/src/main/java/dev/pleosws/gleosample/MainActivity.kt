package dev.pleosws.gleosample

import android.app.Activity
import android.content.Intent
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.RippleDrawable
import android.os.Bundle
import android.text.InputType
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import dev.pleosws.gleosample.gleo.GleoActions
import dev.pleosws.gleosample.gleo.GleoContract
import dev.pleosws.gleosample.radio.Band
import dev.pleosws.gleosample.radio.CallbackMode
import dev.pleosws.gleosample.radio.DemoStations
import dev.pleosws.gleosample.radio.RadioActions
import dev.pleosws.gleosample.radio.RadioStore
import dev.pleosws.gleosample.radio.frequencyText
import java.util.Date

/** The UI is optional: broadcasts can update the radio while this Activity is in the background. */
class MainActivity : Activity() {
    private val store by lazy { RadioStore(this) }
    private val backgroundColor = Color.rgb(11, 18, 32)
    private val surface = Color.rgb(20, 31, 48)
    private val insetSurface = Color.rgb(14, 23, 38)
    private val border = Color.rgb(42, 58, 77)
    private val accent = Color.rgb(99, 219, 198)
    private val textColor = Color.rgb(240, 246, 252)
    private val secondary = Color.rgb(158, 178, 199)
    private lateinit var fm: Button
    private lateinit var am: Button
    private lateinit var bandLabel: TextView
    private lateinit var frequency: TextView
    private lateinit var stationName: TextView
    private lateinit var playback: TextView
    private lateinit var frequencyInput: EditText
    private lateinit var searchInput: EditText
    private lateinit var stationList: LinearLayout
    private lateinit var resultCount: TextView
    private lateinit var eventSummary: TextView
    private lateinit var detail: TextView
    private lateinit var detailScroll: ScrollView
    private lateinit var expand: Button
    private val modeButtons = mutableMapOf<CallbackMode, Button>()
    private var expanded = false
    private var renderedFrequency: Double? = null
    private var renderedSearch: String? = null
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refresh() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        expanded = savedInstanceState?.getBoolean("expanded") ?: false
        buildScreen()
        // A configuration change must not execute the same external Action again.
        if (savedInstanceState == null) handleExternal(intent)
        store.writeDiagnostics()
        refresh()
    }

    override fun onStart() {
        super.onStart()
        store.preferences.registerOnSharedPreferenceChangeListener(listener)
        refresh()
    }

    override fun onStop() {
        store.preferences.unregisterOnSharedPreferenceChangeListener(listener)
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("expanded", expanded)
        super.onSaveInstanceState(outState)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleExternal(intent)
        refresh()
    }

    private fun handleExternal(intent: Intent?) {
        if (intent?.action != null && intent.action != Intent.ACTION_MAIN) {
            GleoActions.handle(this, intent)
        }
    }

    private fun buildScreen() {
        val root = column().apply {
            setPadding(dp(24), dp(16), dp(24), dp(16))
            setBackgroundColor(backgroundColor)
        }
        root.addView(header())
        val wide = resources.configuration.screenWidthDp >= 900
        val content = LinearLayout(this).apply {
            orientation = if (wide) LinearLayout.HORIZONTAL else LinearLayout.VERTICAL
            setPadding(0, dp(20), 0, dp(16))
        }
        val tuner = tuner()
        val stations = stations()
        if (wide) {
            content.addView(tuner, LinearLayout.LayoutParams(0, -2, .44f).apply { marginEnd = dp(16) })
            content.addView(stations, LinearLayout.LayoutParams(0, -2, .56f))
        } else {
            content.addView(tuner, LinearLayout.LayoutParams(-1, -2))
            content.addView(stations, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        }
        root.addView(ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }, LinearLayout.LayoutParams(-1, 0, 1f))
        root.addView(eventPanel(), LinearLayout.LayoutParams(-1, -2))
        setContentView(root)
    }

    private fun header(): View = row().apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(ImageView(this@MainActivity).apply {
            setImageResource(R.drawable.ic_sample_radio)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { marginEnd = dp(16) })
        addView(column().apply {
            addView(label("샘플 라디오", 28f))
            addView(label("GLEO INTERFACE SAMPLE", 12f, secondary).apply { letterSpacing = .12f })
        }, LinearLayout.LayoutParams(0, -2, 1f))
        val gleoPresent = runCatching {
            @Suppress("DEPRECATION")
            packageManager.getApplicationInfo(GleoContract.GLEO_PACKAGE, 0)
        }.isSuccess
        addView(label(if (gleoPresent) "Gleo 앱 확인됨" else "로컬 데모 모드", 14f, accent).apply {
            setPadding(dp(12), dp(10), dp(12), dp(10))
            background = rounded(insetSurface)
        })
    }

    private fun tuner(): View = card().apply {
        addView(label("DEMO TUNER", 12f, secondary).apply { letterSpacing = .14f })
        addView(row().apply {
            fm = actionButton("FM", R.id.band_fm) {
                GleoActions.local(this@MainActivity, RadioActions.SWITCH_BAND, mapOf("band" to "FM"))
            }
            am = actionButton("AM", R.id.band_am) {
                GleoActions.local(this@MainActivity, RadioActions.SWITCH_BAND, mapOf("band" to "AM"))
            }
            addWeighted(fm)
            addWeighted(am, marginStart = 8)
        }, full(top = 16))
        bandLabel = label("", 18f, accent).apply { id = R.id.current_band }
        addView(bandLabel, full(top = 28))
        frequency = label("", if (resources.configuration.screenWidthDp < 600) 68f else 88f).apply {
            id = R.id.current_frequency
            typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            includeFontPadding = false
        }
        addView(frequency, full(top = 8))
        stationName = label("", 24f).apply { id = R.id.current_station }
        addView(stationName, full(top = 8))
        playback = label("", 15f, accent).apply { id = R.id.playback_status }
        addView(playback, full(top = 10))
        addView(divider(), full(top = 24, height = 1))
        addView(label("주파수 직접 선택", 16f, secondary), full(top = 20))
        addView(row().apply {
            frequencyInput = input("91.9", R.id.frequency_input).apply {
                inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
                contentDescription = "선택할 주파수"
            }
            addView(frequencyInput, LinearLayout.LayoutParams(0, dp(60), 1f))
            addView(actionButton("선택", R.id.tune_button) {
                GleoActions.local(this@MainActivity, RadioActions.PLAY_FREQUENCY,
                    mapOf("frequency" to frequencyInput.text.toString()))
            }, LinearLayout.LayoutParams(dp(104), dp(60)).apply { marginStart = dp(8) })
        }, full(top = 8))
        addView(actionButton("데모 중지", R.id.stop_button) { GleoActions.stopLocal(this@MainActivity) },
            full(top = 10, height = 56))
        addView(label("선택 상태만 바뀌며 실제 방송 음원은 재생하지 않습니다.", 14f, secondary),
            full(top = 16))
        addView(divider(), full(top = 24, height = 1))
        addView(label("Gleo에게 이렇게 말해 보세요", 17f), full(top = 20))
        addView(label("“샘플 라디오에서 AM으로 바꿔줘”\n“샘플 라디오에서 드라이브 찾아줘”\n“샘플 라디오에서 91.9 선택해줘”", 16f, secondary).apply {
            setLineSpacing(dp(7).toFloat(), 1f)
        }, full(top = 10))
    }

    private fun stations(): View = card().apply {
        addView(label("방송국 찾기", 23f))
        addView(label("샘플 방송국 5개 · 이름, 밴드, 주파수로 검색", 14f, secondary), full(top = 6))
        addView(row().apply {
            searchInput = input("뉴스, FM, 91.9", R.id.search_input).apply {
                inputType = InputType.TYPE_CLASS_TEXT
                contentDescription = "방송국 검색어"
                maxLines = 1
            }
            addView(searchInput, LinearLayout.LayoutParams(0, dp(60), 1f))
            addView(actionButton("검색", R.id.search_button) {
                GleoActions.local(this@MainActivity, RadioActions.SEARCH_STATION,
                    mapOf("searchTerm" to searchInput.text.toString()))
            }, LinearLayout.LayoutParams(dp(104), dp(60)).apply { marginStart = dp(8) })
        }, full(top = 20))
        resultCount = label("", 14f, secondary)
        addView(resultCount, full(top = 16))
        stationList = column().apply { id = R.id.station_list }
        addView(stationList, full(top = 8))
        addView(divider(), full(top = 24, height = 1))
        addView(label("Callback 응답 방식", 18f), full(top = 20))
        addView(label("Gleo가 외부 Action으로 호출할 때 적용됩니다.", 14f, secondary), full(top = 6))
        addView(row().apply {
            val ids = listOf(R.id.mode_voice, R.id.mode_beep, R.id.mode_silent)
            CallbackMode.entries.forEachIndexed { index, mode ->
                val button = actionButton(mode.label, ids[index]) { store.setMode(mode) }
                modeButtons[mode] = button
                addWeighted(button, marginStart = if (index == 0) 0 else 8)
            }
        }, full(top = 12))
    }

    private fun eventPanel(): View = card(padding = 16).apply {
        addView(row().apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label("연동 기록", 18f), LinearLayout.LayoutParams(0, -2, 1f))
            expand = actionButton("", R.id.events_toggle) {
                expanded = !expanded
                refresh()
            }
            addView(expand, LinearLayout.LayoutParams(dp(120), dp(48)))
        })
        eventSummary = label("", 15f, secondary).apply {
            id = R.id.event_summary
            maxLines = 3
            ellipsize = TextUtils.TruncateAt.END
        }
        addView(eventSummary, full(top = 8))
        detail = label("", 13f, secondary).apply {
            id = R.id.events_detail
            typeface = Typeface.MONOSPACE
            setTextIsSelectable(true)
            setPadding(0, dp(12), 0, dp(12))
        }
        detailScroll = ScrollView(this@MainActivity).apply { addView(detail) }
        addView(detailScroll, full(top = 8, height = 212))
    }

    private fun refresh() {
        if (!::frequency.isInitialized) return
        val state = store.state()
        select(fm, state.band == Band.FM)
        select(am, state.band == Band.AM)
        bandLabel.text = state.band.name + " · " + state.band.unit
        frequency.text = frequencyText(state.frequency)
        stationName.text = state.station.name
        playback.text = if (state.playing) "● 데모 재생 중" else "○ 대기 중"
        // Preserve an unsubmitted draft when focus, lifecycle, or callback settings change.
        // Only a new application state should replace the user's editor contents.
        if (renderedFrequency != state.frequency) {
            frequencyInput.setText(frequencyText(state.frequency))
            renderedFrequency = state.frequency
        }
        if (renderedSearch != state.searchTerm) {
            searchInput.setText(state.searchTerm)
            renderedSearch = state.searchTerm
        }
        modeButtons.forEach { (mode, button) -> select(button, mode == store.mode()) }
        val stations = if (state.searchTerm.isBlank()) DemoStations.all.filter { it.band == state.band }
            else DemoStations.search(state.searchTerm)
        resultCount.text = if (state.searchTerm.isBlank()) state.band.name + " 방송국 " + stations.size + "개"
            else "“" + state.searchTerm + "” 검색 결과 " + stations.size + "개"
        stationList.removeAllViews()
        if (stations.isEmpty()) {
            stationList.addView(label("일치하는 방송국이 없습니다.", 17f, secondary), full(top = 16))
        }
        stations.forEach { station ->
            stationList.addView(actionButton(station.name + "\n" + station.band.name + "  " +
                station.frequencyLabel) {
                GleoActions.local(this, RadioActions.PLAY_FREQUENCY, mapOf("frequency" to station.frequency))
            }.apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setPadding(dp(16), dp(12), dp(16), dp(12))
                contentDescription = station.name + " " + station.frequencyLabel + " 선택"
                select(this, station.band == state.band &&
                    kotlin.math.abs(station.frequency - state.frequency) < .0001)
            }, full(top = 8, height = 80))
        }
        val events = store.events()
        val last = events.optJSONObject(0)
        eventSummary.text = if (last == null) {
            "아직 수신한 Action이 없습니다. 화면 버튼으로 먼저 테스트할 수 있습니다."
        } else {
            val external = last.optString("origin") == "EXTERNAL"
            val dispatch = if (!external) "화면 테스트 · Callback 전송 안 함"
                else if (last.optBoolean("callbackDispatched")) "외부 Action · Callback 전송됨 (수락 여부 미확인)"
                else "외부 Action · Callback 전송 실패"
            last.optString("summary") + "\n" + dispatch
        }
        eventSummary.setTextColor(when (last?.optString("status")) {
            "fail" -> Color.rgb(255, 159, 155)
            "asking" -> Color.rgb(244, 203, 123)
            else -> secondary
        })
        expand.text = if (expanded) "접기" else "펼치기"
        detailScroll.visibility = if (expanded) View.VISIBLE else View.GONE
        if (expanded) {
            detail.text = if (events.length() == 0) "최근 20개 Action의 요청과 Callback JSON을 표시합니다."
                else (0 until events.length()).joinToString("\n\n────────\n\n") { index ->
                    val event = events.getJSONObject(index)
                    val time = android.text.format.DateFormat.format("HH:mm:ss", Date(event.optLong("timestampMs")))
                    "#" + event.optLong("id") + " · " + time + "\n" + event.toString(2)
                }
        }
    }

    private fun actionButton(text: String, id: Int = View.NO_ID, action: () -> Unit): Button =
        Button(this).apply {
            this.id = id
            this.text = text
            textSize = 18f
            isAllCaps = false
            minHeight = dp(48)
            minimumHeight = dp(48)
            setTextColor(textColor)
            background = RippleDrawable(ColorStateList.valueOf(0x3363DBC6), rounded(insetSurface), null)
            setOnClickListener { action() }
        }

    private fun select(button: Button, selected: Boolean) {
        button.isSelected = selected
        button.setTextColor(if (selected) backgroundColor else textColor)
        button.background = RippleDrawable(ColorStateList.valueOf(0x3363DBC6),
            rounded(if (selected) accent else insetSurface), null)
    }

    private fun input(hint: String, id: Int): EditText = EditText(this).apply {
        this.id = id
        this.hint = hint
        textSize = 19f
        isSingleLine = true
        setTextColor(textColor)
        setHintTextColor(secondary)
        setPadding(dp(14), 0, dp(14), 0)
        background = rounded(insetSurface)
        setSelectAllOnFocus(true)
    }

    private fun label(value: String, size: Float, color: Int = textColor): TextView =
        TextView(this).apply { text = value; textSize = size; setTextColor(color) }
    private fun column() = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
    private fun row() = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
    private fun card(padding: Int = 24) = column().apply {
        setPadding(dp(padding), dp(padding), dp(padding), dp(padding))
        background = rounded(surface)
    }
    private fun rounded(color: Int) = GradientDrawable().apply {
        cornerRadius = dp(16).toFloat()
        setColor(color)
        setStroke(dp(1), border)
    }
    private fun divider() = View(this).apply { setBackgroundColor(border) }
    private fun full(top: Int = 0, height: Int = ViewGroup.LayoutParams.WRAP_CONTENT) =
        LinearLayout.LayoutParams(-1, if (height >= 0) dp(height) else height).apply { topMargin = dp(top) }
    private fun LinearLayout.addWeighted(view: View, marginStart: Int = 0) {
        addView(view, LinearLayout.LayoutParams(0, dp(56), 1f).apply { this.marginStart = dp(marginStart) })
    }
    private fun dp(value: Int) = (resources.displayMetrics.density * value + .5f).toInt()
}
