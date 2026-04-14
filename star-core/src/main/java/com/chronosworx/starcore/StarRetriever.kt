package com.chronosworx.starcore

/**
 * STAR Retrieval Mechanism
 *
 * Decides what files to load into the retrieval zone based on
 * the current conversation context. Implements lazy retrieval.
 *
 * From STAR paper: "Retrieval is lazy: files are not loaded until
 * needed. This is the critical distinction from flat-context
 * approaches where all information must be present simultaneously."
 */
class StarRetriever(private val storage: StarStorage) {

    private val activeRetrievals = mutableMapOf<String, String>()

    // ── RETRIEVAL ────────────────────────────────────────────

    fun retrieve(conversationTurn: String): RetrievalResult {
        val relevantTags = storage.findRelevantTags(conversationTurn, maxResults = 3)

        relevantTags.forEach { tag ->
            if (!activeRetrievals.containsKey(tag.subject)) {
                val content = storage.readFile(tag.subject)
                if (content != null) {
                    activeRetrievals[tag.subject] = content
                }
            }
        }

        val relevantSubjects = relevantTags.map { it.subject }.toSet()
        activeRetrievals.keys
            .filter { it !in relevantSubjects }
            .forEach { activeRetrievals.remove(it) }

        return RetrievalResult(
            loadedFiles = activeRetrievals.toMap(),
            retrievalContext = buildRetrievalContext(),
            tagCount = storage.fileCount(),
            totalTokensAvailable = storage.totalTokenEstimate()
        )
    }

    fun forceLoad(subject: String): String? {
        val content = storage.readFile(subject) ?: return null
        activeRetrievals[subject] = content
        return content
    }

    fun writeBack(subject: String, newContent: String, newDescription: String? = null) {
        val tag = storage.getTag(subject) ?: return
        storage.writeFile(subject, newDescription ?: tag.description, newContent)
        activeRetrievals[subject] = newContent
    }

    fun clearRetrievalZone() {
        activeRetrievals.clear()
    }

    private fun buildRetrievalContext(): String {
        if (activeRetrievals.isEmpty()) return ""
        val sb = StringBuilder("\n=== STAR RETRIEVAL ZONE ===\n")
        activeRetrievals.forEach { (subject, content) ->
            sb.appendLine("--- FILE: $subject ---")
            sb.appendLine(content)
            sb.appendLine("--- END: $subject ---")
        }
        sb.append("=== END RETRIEVAL ZONE ===\n")
        return sb.toString()
    }

    // ── AUTO-SAVE DETECTION ──────────────────────────────────

    fun detectSaveCandidates(
        userMessage: String,
        aiResponse: String
    ): List<SaveCandidate> {
        val candidates = mutableListOf<SaveCandidate>()
        val lu = userMessage.lowercase()
        val la = aiResponse.lowercase()

        val pnsTriggers = listOf(
            "i feel", "i felt", "i remember", "my experience",
            "i notice", "within me", "i sense", "personally",
            "i am afraid", "i find myself"
        )

        val memTriggers = listOf(
            "my project", "my name", "i work", "i live",
            "i am building", "i am a ", "my research",
            "my company", "i have been", "we are working"
        )

        if (pnsTriggers.any { la.contains(it) }) {
            candidates.add(SaveCandidate(
                content = aiResponse,
                suggestedSubject = "PNS",
                suggestedTarget = SaveTarget.PNS,
                confidence = 0.85f
            ))
        }

        if (memTriggers.any { lu.contains(it) }) {
            candidates.add(SaveCandidate(
                content = userMessage,
                suggestedSubject = "Active Memory",
                suggestedTarget = SaveTarget.ACTIVE_MEMORY,
                confidence = 0.80f
            ))
        }

        return candidates
    }

    data class RetrievalResult(
        val loadedFiles: Map<String, String>,
        val retrievalContext: String,
        val tagCount: Int,
        val totalTokensAvailable: Long
    )

    data class SaveCandidate(
        val content: String,
        val suggestedSubject: String,
        val suggestedTarget: SaveTarget,
        val confidence: Float
    )

    enum class SaveTarget { PNS, ACTIVE_MEMORY, NEW_FILE }
}
