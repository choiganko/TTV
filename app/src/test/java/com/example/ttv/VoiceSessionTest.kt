package com.example.ttv

import org.junit.Assert.*
import org.junit.Test

class VoiceSessionTest {
    @Test fun partialDoesNotCompleteInput() {
        val input = VoiceSession().beginInput()
        val partial = input.partial(input.id, "금요일")
        assertEquals(VoicePhase.LISTENING, partial.phase)
        assertEquals("금요일", partial.partial)
        assertTrue(partial.acceptsInput(input.id))
    }

    @Test fun finalIsAcceptedOnlyOnce() {
        val input = VoiceSession().beginInput()
        val processing = input.processing(input.id)
        assertEquals(VoicePhase.PROCESSING, processing.phase)
        assertTrue(processing.acceptsInput(input.id))
        val finished = processing.finishInput(input.id)
        assertEquals(VoicePhase.IDLE, finished.phase)
        assertFalse(finished.acceptsInput(input.id))
        assertEquals(finished, finished.partial(input.id, "늦은 중간 결과"))
    }

    @Test fun cancellingRejectsLateInputAndClearsPartial() {
        val input = VoiceSession().beginInput()
        val cancelled = input.partial(input.id, "임시 결과").cancel()
        assertFalse(cancelled.acceptsInput(input.id))
        assertEquals("", cancelled.partial)
        assertEquals(cancelled, cancelled.finishInput(input.id))
    }

    @Test fun speakingInvalidatesMicrophoneSession() {
        val input = VoiceSession().beginInput()
        val output = input.beginOutput()
        assertEquals(VoicePhase.SPEAKING, output.phase)
        assertFalse(output.acceptsInput(input.id))
        assertFalse(output.acceptsInput(output.id))
        assertTrue(output.acceptsOutput(output.id))
        assertEquals(output, output.finishInput(input.id))
    }

    @Test fun latePlaybackCallbackCannotStopNewSession() {
        val output = VoiceSession().beginOutput()
        val input = output.cancel().beginInput()
        assertFalse(input.acceptsOutput(output.id))
        assertEquals(input, input.finishOutput(output.id))
        assertTrue(input.acceptsInput(input.id))
    }

    @Test fun oldInputCallbackCannotOverwriteNewInput() {
        val old = VoiceSession().beginInput()
        val fresh = old.cancel().beginInput()
        assertEquals(fresh, fresh.partial(old.id, "이전 문장"))
        assertEquals(fresh, fresh.processing(old.id))
        assertTrue(fresh.acceptsInput(fresh.id))
    }
}
