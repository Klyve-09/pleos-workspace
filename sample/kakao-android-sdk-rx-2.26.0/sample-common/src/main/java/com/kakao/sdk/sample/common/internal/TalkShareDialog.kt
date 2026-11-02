package com.kakao.sdk.sample.common.internal

import android.app.Dialog
import android.content.Context
import android.content.DialogInterface
import android.view.Gravity
import android.view.View
import android.widget.CheckBox
import android.widget.EditText
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.LinearLayoutCompat
import androidx.core.widget.addTextChangedListener
import com.kakao.sdk.share.model.PickerSettings
import com.kakao.sdk.share.model.ShareType

class TalkShareDialog(private val context: Context) {
    private var shareType: ShareType? = null
    private var limit: Int? = null
    private var showSendToMe: Boolean? = null

    fun show(positiveButtonClick: (dialog: DialogInterface, which: Int, pickerSettings: PickerSettings?) -> Unit) {
        AlertDialog.Builder(context)
            .setTitle("공유하기 옵션 선택")
            .setView(createView())
            .setPositiveButton("확인") { dialog, which ->
                val pickerSettings = if (shareType == null && limit == null && showSendToMe == null) {
                    null
                } else {
                    PickerSettings(
                        type = shareType,
                        limit = limit,
                        showSendToMe = showSendToMe,
                    )
                }
                positiveButtonClick(dialog, which, pickerSettings)
            }
            .create()
            .show()
    }

    private fun createView(): View = LinearLayoutCompat(context).apply {
        layoutParams = LinearLayoutCompat.LayoutParams(
            LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
            LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
        )
        orientation = LinearLayoutCompat.VERTICAL
        gravity = Gravity.CENTER

        setPadding(20, 120, 20, 20)

        addView(createShareTypeView())
        addView(createLimitView())
        addView(createShowSendToMeView())
    }

    private fun createShowSendToMeView(): View = CheckBox(context).apply {
        text = "나에게 보내기 숨기기 (showSendToMe = false)"
        textSize = 12f
        layoutParams = LinearLayoutCompat.LayoutParams(
            LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
            LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
        )
        setOnCheckedChangeListener { _, isChecked ->
            showSendToMe = if (isChecked) false else null
        }
    }

    private fun createShareTypeView(): View = LinearLayoutCompat(context).apply {
        layoutParams = LinearLayoutCompat.LayoutParams(
            LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
            LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
        )
        orientation = LinearLayoutCompat.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL

        val textView = TextView(context).apply {
            text = "ShareType"
            layoutParams = LinearLayoutCompat.LayoutParams(
                LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
                LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
            )
        }
        addView(textView)

        val shareTypeGroup = RadioGroup(context).apply {
            orientation = RadioGroup.HORIZONTAL
            layoutParams = LinearLayoutCompat.LayoutParams(
                LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
                LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
            )

            ShareType.values().forEach { type ->
                val radioButton = RadioButton(context).apply {
                    text = type.name
                    id = View.generateViewId()
                    textSize = 12f
                    setOnClickListener {
                        isChecked = when (type) {
                            ShareType.CHAT -> text == ShareType.CHAT.name

                            ShareType.FRIEND -> text == ShareType.FRIEND.name

                            ShareType.DEFAULT -> text == ShareType.DEFAULT.name
                        }

                        if (isChecked) shareType = type
                    }
                }
                addView(radioButton)
            }
        }
        addView(shareTypeGroup)
    }

    private fun createLimitView(): View = EditText(context).apply {
        gravity = Gravity.CENTER
        hint = "limit 입력"
        layoutParams = LinearLayoutCompat.LayoutParams(
            300,
            LinearLayoutCompat.LayoutParams.WRAP_CONTENT,
        )
        setSingleLine()
        inputType = android.text.InputType.TYPE_CLASS_NUMBER
        addTextChangedListener {
            limit = if (it.isNullOrBlank()) {
                null
            } else {
                try {
                    it.toString().toInt()
                } catch (e: NumberFormatException) {
                    null
                }
            }
        }
    }
}