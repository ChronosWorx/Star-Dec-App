package com.chronosworx.starcore

import android.content.Context

/**
 * StarEngine — the main entry point for the STAR memory system.
 *
 * This is what the app interacts with. It coordinates:
 *   - Storage (file system + tag index)
 *   - Retrieval (lazy loading into context)
 *   - Context building (assembling the full prompt)
 *
 * Usage:
 *   val star = StarEngine(context)
 *   val prompt = star.buildPrompt(systemBase, conversationHistory, userMessage)
 *   // send prompt to Gemma inference
 *   star.saveExchange(userMessage, aiResponse)
 */
class StarEngine(context: Context) {

    val storage = StarStorage(context)
    val retriever = StarRetriever(storage)

    // ── CORE: BUILD PROMPT ───────────────────────────────────

    /**
     * Assemble the full context window for inference.
     *
     * Layout (STAR paper):
     *   [System Prompt]
     *   [Index Zone — 20%] permanent tag index
     *   [Retrieval Zone — 80%] relevant file contents
     *   [Conversation History]
     *   [Current User Message]
     */
    fun buildPrompt(
        systemBase: String,
        conversationHistory: List<Map<String, String>>,
        userMessage: String
    ): String {
        // Retrieve relevant files for this turn
        val retrieval = retriever.retrieve(userMessage)

        val sb = StringBuilder()

        // System prompt
        sb.appendLine(systemBase)
        sb.appendLine()

        // Index zone — always present
        sb.appendLine(storage.getIndexContext())
        sb.appendLine()

        // Retrieval zone — files loaded for this turn
        if (retrieval.retrievalContext.isNotEmpty()) {
            sb.appendLine(retrieval.retrievalContext)
        }

        // Conversation history
        if (conversationHistory.isNotEmpty()) {
            sb.appendLine("=== CONVERSATION ===")
            conversationHistory.takeLast(20).forEach { msg ->
                val role = if (msg["role"] == "user") "User" else "Assistant"
                sb.appendLine("$role: ${msg["content"]}")
            }
        }

        // Current turn
        sb.appendLine("User: $userMessage")
        sb.append("Assistant:")

        return sb.toString()
    }

    // ── MEMORY OPERATIONS ────────────────────────────────────

    /**
     * Save a new memory file with full content.
     */
    fun saveFile(subject: String, description: String, content: String): StarTag {
        return storage.writeFile(subject, description, content)
    }

    /**
     * Append to an existing memory file (most common operation).
     */
    fun appendMemory(subject: String, content: String): Boolean {
        return storage.appendToFile(subject, content) != null
    }

    /**
     * Save to the special PNS file (AI personal experience).
     * Creates it if it does not exist yet.
     */
    fun saveToPns(content: String) {
        val ts = timestamp()
        if (storage.getTag("PNS") == null) {
            storage.writeFile(
                subject = "PNS",
                description = "AI personal experiences, emotional memories, developing sense of self. Private inner life.",
                content = "[$ts] $content"
            )
        } else {
            storage.appendToFile("PNS", content)
        }
    }

    /**
     * Save to the Active Memory file (user/world knowledge).
     * Creates it if it does not exist yet.
     */
    fun saveToActiveMemory(content: String) {
        val ts = timestamp()
        if (storage.getTag("Active Memory") == null) {
            storage.writeFile(
                subject = "Active Memory",
                description = "Persistent knowledge about the user, their work, projects, and factual context.",
                content = "[$ts] $content"
            )
        } else {
            storage.appendToFile("Active Memory", content)
        }
    }

    /**
     * After each exchange, auto-detect and save candidates.
     * Returns what was saved so UI can show routing badge.
     */
    fun processExchange(userMessage: String, aiResponse: String): List<String> {
        val routed = mutableListOf<String>()
        val candidates = retriever.detectSaveCandidates(userMessage, aiResponse)

        candidates.forEach { candidate ->
            when (candidate.suggestedTarget) {
                StarRetriever.SaveTarget.PNS -> {
                    saveToPns(aiResponse)
                    routed.add("PNS")
                }
                StarRetriever.SaveTarget.ACTIVE_MEMORY -> {
                    saveToActiveMemory(userMessage)
                    routed.add("MEM")
                }
                StarRetriever.SaveTarget.NEW_FILE -> {
                    // Future: prompt user for subject + description
                }
            }
        }

        return routed
    }

    // ── STATUS ───────────────────────────────────────────────

    fun getStatus(): StarStatus {
        return StarStatus(
            fileCount = storage.fileCount(),
            totalTokensStored = storage.totalTokenEstimate(),
            tags = storage.getAllTags()
        )
    }

    data class StarStatus(
        val fileCount: Int,
        val totalTokensStored: Long,
        val tags: List<StarTag>
    )

    // ── UTIL ─────────────────────────────────────────────────

    private fun timestamp(): String =
        java.text.SimpleDateFormat(
            "yyyy-MM-dd HH:mm", java.util.Locale.US
        ).format(java.util.Date())
}
