package dev.klyves.pleos.gildongi.output.speech

internal interface GildongiSpeechOutput {
    fun speakRecommendation(text: String, fromGleo: Boolean = false, stillAllowed: () -> Boolean)
    fun stopSpeech()
}
