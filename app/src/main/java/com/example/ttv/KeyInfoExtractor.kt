package com.example.ttv

enum class TagStatus { NORMAL, NOT_REQUIRED }

data class InfoTag(val text: String, val status: TagStatus = TagStatus.NORMAL) {
    val label: String get() = if (status == TagStatus.NOT_REQUIRED) "$text 불필요" else text
}

data class KeyInfoResult(
    val tags: List<InfoTag>,
    val needsConfirmation: Boolean = false,
    val source: String
)

/** 병원 안내용 규칙 기반 추출. 의료적 의미나 누락된 정보는 추론하지 않는다. */
object KeyInfoExtractor {
    private val terms = listOf(
        "다음 진료", "다음 검사", "검사 결과지", "진료의뢰서", "건강보험증",
        "예약 확인서", "신분증", "접수증", "처방전", "재진", "진료", "검사", "수납", "접수"
    )
    private val patterns = listOf(
        Regex("(?:\\d{4}년\\s*)?\\d{1,2}월\\s*\\d{1,2}일"),
        Regex("[월화수목금토일]요일"),
        Regex("모레|내일|오늘"),
        Regex("(?:(?:오전|오후)\\s*)?\\d{1,2}시(?:\\s*(?:\\d{1,2}분|반))?")
    )
    private val supplies = setOf("검사 결과지", "진료의뢰서", "건강보험증", "예약 확인서", "신분증", "접수증", "처방전")
    private val correction = Regex("(?:이|가)?\\s*(?:아니라|말고)\\s*")
    private val unnecessary = Regex("(?:은|는|이|가)?\\s*필요\\s*없(?:어요|습니다|고|음|다)(?=$|[\\s.,!])")
    // 지원 패턴을 처리한 뒤 남은 부정·조건·질문은 원문 확인으로 넘긴다.
    private val caution = Regex(
        "아니|말고|대신|변경|취소|정정|없|안\\s|않|마세요|말아|못|불필요|지\\s*말|면|경우|[?？]"
    )
    private data class Candidate(val start: Int, val end: Int, val text: String)

    fun extract(text: String): KeyInfoResult {
        val source = text.trim()
        if (source.isEmpty()) return KeyInfoResult(emptyList(), source = source)
        val selected = findCandidates(source)
        val excluded = mutableSetOf<Candidate>()
        val statuses = mutableMapOf<Candidate, TagStatus>()
        val masked = source.toCharArray()
        fun confirm() = KeyInfoResult(emptyList(), needsConfirmation = true, source = source)
        fun mask(start: Int, end: Int) { for (i in start until end) masked[i] = ' ' }

        correction.findAll(source).forEach { marker ->
            val old = selected.lastOrNull { it.end == marker.range.first } ?: return confirm()
            val replacement = selected.firstOrNull { it.start == marker.range.last + 1 } ?: return confirm()
            if (kind(old.text) != kind(replacement.text) || old in excluded) return confirm()
            // 여러 날짜·시간을 한꺼번에 바꾸는 구문은 지원 범위 밖이다.
            val prior = selected.lastOrNull { it.end <= old.start && it != old }
            if (prior != null && kind(prior.text) in setOf("date", "time") &&
                source.substring(prior.end, old.start).isBlank()) return confirm()
            excluded += old
            mask(old.start, marker.range.last + 1)
        }
        selected.forEach { candidate ->
            val match = unnecessary.find(source, candidate.end)
            if (match != null && match.range.first == candidate.end) {
                if (candidate.text !in supplies || candidate in excluded) return confirm()
                // '신분증과 진료의뢰서는 필요 없다'처럼 복수 대상의 범위는 추측하지 않는다.
                val prior = selected.lastOrNull { it.end <= candidate.start && it != candidate }
                if (prior != null && Regex("\\s*(?:과|와|및|,|하고)?\\s*")
                        .matches(source.substring(prior.end, candidate.start))) return confirm()
                statuses[candidate] = TagStatus.NOT_REQUIRED
                mask(candidate.end, match.range.last + 1)
            }
        }
        if (caution.containsMatchIn(String(masked))) return confirm()
        val tags = selected.filter { it !in excluded }
            .map { InfoTag(it.text, statuses[it] ?: TagStatus.NORMAL) }.distinct()
        if (tags.groupBy { it.text }.any { (_, group) -> group.map { it.status }.distinct().size > 1 }) {
            return confirm()
        }
        return KeyInfoResult(tags, source = source)
    }

    private fun kind(text: String): String = when {
        text in supplies -> "supply"
        text in terms -> "action"
        text.contains("시") -> "time"
        else -> "date"
    }

    private fun findCandidates(source: String): List<Candidate> {
        val candidates = mutableListOf<Candidate>()
        terms.forEach { term ->
            val expression = Regex(term.split(" ").joinToString("\\s*") { Regex.escape(it) })
            expression.findAll(source).forEach {
                candidates += Candidate(it.range.first, it.range.last + 1, term)
            }
        }
        patterns.forEach { pattern ->
            pattern.findAll(source).forEach {
                candidates += Candidate(it.range.first, it.range.last + 1, normalize(it.value))
            }
        }
        // 긴 표현을 먼저 선택해 '다음 진료'와 '진료'의 중복 추출을 막는다.
        val selected = mutableListOf<Candidate>()
        candidates.sortedWith(compareByDescending<Candidate> { it.end - it.start }.thenBy { it.start })
            .forEach { candidate ->
                if (selected.none { candidate.start < it.end && it.start < candidate.end }) {
                    selected += candidate
                }
            }
        return selected.sortedBy { it.start }
    }

    private fun normalize(value: String): String = value
        .replace(Regex("\\s+"), " ")
        .replace(Regex("(오전|오후)\\s*(?=\\d)"), "$1 ")
        .replace(Regex("시\\s*(?=\\d|반)"), "시 ")
        .replace(Regex("월\\s*(?=\\d)"), "월 ")
        .replace(Regex("년\\s*(?=\\d)"), "년 ")
}
