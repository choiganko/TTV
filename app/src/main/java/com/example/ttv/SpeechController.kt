package com.example.ttv

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import java.util.Locale

/** 메인 스레드에서 사용. 앱이 멈추거나 화면을 떠나면 stopAll, 폐기 시 close 호출. */
class SpeechController(private val context: Context, private val onRecognized: (String) -> Unit) {
    var session by mutableStateOf(VoiceSession())
        private set
    var message by mutableStateOf("직원 말 듣기를 눌러 짧은 안내를 인식하세요.")
        private set
    var ttsReady by mutableStateOf(false)
        private set
    var ttsStatus by mutableStateOf("한국어 음성 엔진 준비 중")
        private set
    var lastSpoken by mutableStateOf("")
        private set

    private val main = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var closed = false
    private var watchdog: Runnable? = null

    init {
        try {
            tts = TextToSpeech(context) { status ->
                // 초기화 콜백이 생성자보다 먼저 끝나도 필드 할당 이후 실행한다.
                main.post {
                    if (!closed) {
                        val engine = tts
                        if (status == TextToSpeech.SUCCESS && engine != null) {
                            try {
                                val language = engine.setLanguage(Locale.KOREAN)
                                engine.setAudioAttributes(AudioAttributes.Builder()
                                    .setUsage(AudioAttributes.USAGE_MEDIA)
                                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build())
                                ttsReady = language >= TextToSpeech.LANG_AVAILABLE
                                ttsStatus = if (ttsReady) "한국어 읽어주기 준비 완료"
                                    else "한국어 음성 데이터가 없거나 지원되지 않습니다. 기기의 TTS 설정을 확인해주세요."
                            } catch (_: RuntimeException) {
                                ttsReady = false
                                ttsStatus = "한국어 음성을 준비하지 못했어요. 기기의 TTS 설정을 확인해주세요."
                            }
                        } else {
                            ttsStatus = "음성 엔진 초기화 실패 · 기기의 TTS 설정을 확인해주세요."
                        }
                    }
                }
            }
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) = Unit
                override fun onDone(utteranceId: String?) = finishPlayback(utteranceId, false)
                @Deprecated("Required by platform")
                override fun onError(utteranceId: String?) = finishPlayback(utteranceId, true)
                override fun onError(utteranceId: String?, errorCode: Int) = finishPlayback(utteranceId, true)
                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    main.post {
                        val token = utteranceId?.toLongOrNull()
                        if (!closed && token != null && session.acceptsOutput(token)) {
                            session = session.finishOutput(token)
                            message = "답변 읽어주기가 중지됐어요. 필요하면 다시 읽기를 눌러주세요."
                        }
                    }
                }
            })
        } catch (_: RuntimeException) {
            ttsStatus = "음성 엔진을 열 수 없어요. 글로 답변을 보여줄 수 있습니다."
        }
    }

    fun startListening() {
        if (closed || session.phase != VoicePhase.IDLE) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            message = "마이크 권한이 필요합니다. 권한을 허용하거나 문장을 직접 입력해주세요."
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            message = "음성 인식 서비스를 찾을 수 없어요. 기기의 음성 인식 설정을 확인하거나 직접 입력해주세요."
            return
        }
        session = session.beginInput()
        val token = session.id
        message = "마이크 준비 중 · 준비되면 말씀해주세요."
        try {
            val input = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer = input
            input.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    if (session.acceptsInput(token)) message = "듣는 중 · 짧게 말씀해주세요."
                }
                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
                override fun onEndOfSpeech() {
                    if (session.acceptsInput(token)) {
                        session = session.processing(token)
                        message = "음성을 문장으로 변환 중입니다."
                    }
                }
                override fun onPartialResults(partialResults: Bundle?) {
                    val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                    session = session.partial(token, text)
                }
                override fun onResults(results: Bundle?) {
                    if (!session.acceptsInput(token)) return
                    val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim().orEmpty()
                    finishInput(token)
                    if (text.isBlank()) message = "인식된 문장이 없어요. 다시 시도하거나 직접 입력해주세요."
                    else {
                        onRecognized(text)
                        message = "인식 완료 · 아래 문장을 확인·수정한 뒤 핵심정보를 추출하세요."
                    }
                }
                override fun onError(error: Int) {
                    if (!session.acceptsInput(token)) return
                    finishInput(token)
                    message = when (error) {
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "마이크 권한이 없어요. 앱 설정에서 권한을 확인해주세요."
                        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "말소리를 인식하지 못했어요. 다시 시도하거나 직접 입력해주세요."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "네트워크 연결을 확인한 뒤 다시 시도해주세요."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "음성 인식 서비스가 사용 중이에요. 잠시 후 다시 시도해주세요."
                        SpeechRecognizer.ERROR_AUDIO -> "마이크를 사용할 수 없어요. 다른 녹음 앱이 실행 중인지 확인해주세요."
                        else -> "음성 인식 실패($error) · 다시 시도하거나 직접 입력해주세요."
                    }
                }
            })
            input.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ko-KR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            })
            watchdog = Runnable {
                if (session.acceptsInput(token)) {
                    stopAll()
                    message = "인식 대기 시간이 길어 종료했어요. 다시 시도해주세요."
                }
            }.also { main.postDelayed(it, 45_000) }
        } catch (_: RuntimeException) {
            finishInput(token)
            message = "음성 인식을 시작하지 못했어요. 권한·인식 서비스를 확인하거나 직접 입력해주세요."
        }
    }

    fun finishListening() {
        if (session.phase != VoicePhase.LISTENING) return
        val token = session.id
        session = session.processing(token)
        message = "듣기 종료 · 인식 결과를 기다리는 중입니다."
        try { recognizer?.stopListening() } catch (_: RuntimeException) {
            finishInput(token)
            message = "인식 종료에 실패했어요. 다시 시도해주세요."
        }
    }

    fun speak(text: String, rate: Float): Boolean {
        if (closed || !ttsReady || text.isBlank()) return false
        val engine = tts ?: return false
        if (text.length > TextToSpeech.getMaxSpeechInputLength()) {
            message = "답변이 너무 길어요. 짧게 나누어 읽어주세요."
            return false
        }
        stopAll() // 재생 전에 인식 세션을 무효화하고 마이크를 해제한다.
        session = session.beginOutput()
        val token = session.id
        return try {
            engine.setSpeechRate(rate)
            if (engine.speak(text.trim(), TextToSpeech.QUEUE_FLUSH, null, token.toString()) == TextToSpeech.ERROR) {
                session = session.finishOutput(token)
                message = "읽어주기를 시작하지 못했어요. 답변을 글로 보여주거나 다시 시도해주세요."
                false
            } else {
                lastSpoken = text.trim()
                message = "답변 읽는 중 · 미디어 음량을 조절할 수 있습니다."
                true
            }
        } catch (_: RuntimeException) {
            session = session.finishOutput(token)
            message = "읽어주기에 실패했어요. 다시 시도해주세요."
            false
        }
    }

    fun stopAll() {
        val wasBusy = session.phase != VoicePhase.IDLE
        session = session.cancel()
        clearWatchdog()
        val old = recognizer
        recognizer = null
        runCatching { old?.cancel() }
        runCatching { old?.destroy() }
        runCatching { tts?.stop() }
        if (wasBusy) message = "음성 처리를 중지했어요. 다시 시작하려면 버튼을 눌러주세요."
    }

    fun close() {
        closed = true
        stopAll()
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
        main.removeCallbacksAndMessages(null)
    }

    fun clearConversation() {
        stopAll()
        lastSpoken = ""
    }

    private fun finishInput(token: Long) {
        if (!session.acceptsInput(token)) return
        session = session.finishInput(token)
        clearWatchdog()
        val old = recognizer
        recognizer = null
        runCatching { old?.destroy() }
    }

    private fun clearWatchdog() {
        watchdog?.let { main.removeCallbacks(it) }
        watchdog = null
    }

    private fun finishPlayback(utteranceId: String?, failed: Boolean) {
        main.post {
            val token = utteranceId?.toLongOrNull()
            if (!closed && token != null && session.acceptsOutput(token)) {
                session = session.finishOutput(token)
                message = if (failed) "읽어주기에 실패했어요. 다시 시도해주세요." else "답변 읽어주기가 끝났어요."
            }
        }
    }
}
