package com.example.ttv

import org.junit.Assert.*
import org.junit.Test

class KeyInfoExtractorTest {
    private fun assertTags(source: String, vararg expected: String) {
        val result = KeyInfoExtractor.extract(source)
        assertFalse(source, result.needsConfirmation)
        assertEquals(expected.toList(), result.tags.map { it.label })
    }

    @Test fun replacesCorrectedDayAndKeepsTime() {
        assertTags("금요일이 아니라 월요일 오후3시에 오세요.", "월요일", "오후 3시")
        assertTags("금요일 말고 월요일에 오세요.", "월요일")
        assertTags("오후2시가 아니라 오후3시예요.", "오후 3시")
        assertTags("신분증 말고 진료의뢰서를 가져오세요.", "진료의뢰서")
    }

    @Test fun marksUnnecessarySuppliesWithoutLosingMeaning() {
        assertTags("신분증은 필요 없어요.", "신분증 불필요")
        assertTags("신분증은 필요 없고 진료의뢰서를 가져오세요.", "신분증 불필요", "진료의뢰서")
        assertTags("검사 결과지는 필요 없습니다.", "검사 결과지 불필요")
        assertEquals(TagStatus.NOT_REQUIRED,
            KeyInfoExtractor.extract("신분증은 필요 없어요.").tags.single().status)
    }

    @Test fun fallsBackForAmbiguousOrUnsupportedNegation() {
        listOf(
            "신분증은 필요 없지 않아요.", "신분증이 필요 없다는 건 아니에요.",
            "신분증과 진료의뢰서는 필요 없어요.", "검사 전 음식 드시지 마세요.",
            "금요일 말고 나중에 오세요.", "금요일 말고 신분증을 가져오세요.",
            "신분증은 필요 없어요?", "신분증은 필요 없어요. 신분증을 가져오세요.",
            "금요일 오후2시 말고 오후3시에 오세요."
        ).forEach { source ->
            val result = KeyInfoExtractor.extract(source)
            assertTrue(source, result.needsConfirmation)
            assertTrue(result.tags.isEmpty())
            assertEquals(source, result.source)
        }
    }

    @Test fun extractsRequestedExampleInSourceOrder() {
        val result = KeyInfoExtractor.extract("다음 진료 방문은 금요일 오후2시 신분증 지참해서 오세요")
        assertEquals(listOf("다음 진료", "금요일", "오후 2시", "신분증"), result.tags.map { it.label })
        assertFalse(result.needsConfirmation)
    }

    @Test fun keepsLongExpressionsAndNormalizesDateAndTime() {
        val result = KeyInfoExtractor.extract("11월6일 오전9시30분 다음 검사에 검사 결과지를 가져오세요.")
        assertEquals(listOf("11월 6일", "오전 9시 30분", "다음 검사", "검사 결과지"), result.tags.map { it.label })
    }

    @Test fun removesDuplicates() {
        assertEquals(listOf("신분증"), KeyInfoExtractor.extract("신분증, 신분증을 가져오세요").tags.map { it.label })
    }

    @Test fun preservesSourceInsteadOfMisleadingTagsForCaution() {
        listOf("신분증이 필요 없다는 건 아니에요.", "금요일이 아니라면 월요일에 오세요.",
            "금요일 오후 2시가 아니라 월요일 오후 3시예요.", "검사가 취소됐어요.",
            "검사가 있으면 신분증을 가져오세요.").forEach { source ->
            val result = KeyInfoExtractor.extract(source)
            assertTrue(source, result.needsConfirmation)
            assertTrue(result.tags.isEmpty())
            assertEquals(source, result.source)
        }
    }

    @Test fun doesNotInventInformation() {
        assertTrue(KeyInfoExtractor.extract("안녕하세요.").tags.isEmpty())
        assertTrue(KeyInfoExtractor.extract("  ").tags.isEmpty())
    }
}

