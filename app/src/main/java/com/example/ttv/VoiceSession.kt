package com.example.ttv

enum class VoicePhase { IDLE, LISTENING, PROCESSING, SPEAKING }

/** 세션 번호로 취소·화면 이동 이후 늦게 도착하는 콜백을 무시한다. */
data class VoiceSession(
    val id: Long = 0,
    val phase: VoicePhase = VoicePhase.IDLE,
    val partial: String = ""
) {
    fun beginInput() = VoiceSession(id + 1, VoicePhase.LISTENING)
    fun beginOutput() = VoiceSession(id + 1, VoicePhase.SPEAKING)
    fun cancel() = VoiceSession(id + 1)
    fun acceptsInput(token: Long) = token == id &&
        (phase == VoicePhase.LISTENING || phase == VoicePhase.PROCESSING)
    fun acceptsOutput(token: Long) = token == id && phase == VoicePhase.SPEAKING
    fun partial(token: Long, text: String) =
        if (acceptsInput(token) && phase == VoicePhase.LISTENING) copy(partial = text) else this
    fun processing(token: Long) =
        if (acceptsInput(token)) copy(phase = VoicePhase.PROCESSING) else this
    fun finishInput(token: Long) = if (acceptsInput(token)) VoiceSession(id) else this
    fun finishOutput(token: Long) = if (acceptsOutput(token)) VoiceSession(id) else this
}
