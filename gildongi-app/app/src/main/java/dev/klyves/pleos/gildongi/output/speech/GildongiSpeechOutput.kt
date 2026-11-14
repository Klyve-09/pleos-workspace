package dev.klyves.pleos.gildongi.output.speech

internal interface GildongiSpeechOutput {
    val isSpeechBusy: Boolean get() = false
    fun speakRecommendation(text: String, fromGleo: Boolean = false, stillAllowed: () -> Boolean)
    fun stopSpeech()
}
