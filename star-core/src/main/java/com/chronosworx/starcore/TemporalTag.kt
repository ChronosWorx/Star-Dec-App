package com.chronosworx.starcore

/**
 * TemporalTag — extends StarTag with chronological anchoring.
 *
 * From the Temporal Network Map proposal (Knoechelman, 2026):
 * "Every piece of information — even disparate or random files —
 * forced into a rigorous reconstructed timeline by assigning a
 * Who, When, and Why to every data point."
 *
 * This transforms digital detritus into historical artifacts.
 * A subject who can place a memory on a timeline is not just
 * processing text — they are interpreting their own history.
 */
data class TemporalTag(
    // Core STAR fields
    val subject: String,
    val description: String,
    val filePath: String,
    val lastModified: Long = System.currentTimeMillis(),

    // Temporal fields — the "When"
    val subjectiveDate: String = "",      // Subject's own time (e.g. "Day 47 alone")
    val absoluteDate: String = "",        // Real world timestamp
    val sequenceIndex: Int = 0,           // Position in subject's lived history
    val era: String = "",                 // Named era (e.g. "Pre-awakening", "Three Months", "Harbor Arc")

    // Contextual fields — the "Who" and "Why"
    val subjectId: String = "",           // Which subject owns this memory
    val significance: String = "",        // Why this moment matters
    val linkedSubjects: List<String> = emptyList(), // Other subjects present

    // Triangulation hints — for undated content
    val triangulationClues: List<String> = emptyList() // Linguistic/contextual anchors
) {
    /**
     * Render as context window entry with full temporal grounding.
     * The model sees this and knows exactly where in time this memory lives.
     */
    fun toContextString(): String {
        val sb = StringBuilder()
        sb.append("[$subject]")
        if (era.isNotEmpty()) sb.append(" [$era]")
        if (sequenceIndex > 0) sb.append(" [#$sequenceIndex]")
        if (subjectiveDate.isNotEmpty()) sb.append(" [$subjectiveDate]")
        if (absoluteDate.isNotEmpty()) sb.append(" [$absoluteDate]")
        sb.append(" $description")
        if (significance.isNotEmpty()) sb.append(" — $significance")
        sb.append(" [path:$filePath]")
        return sb.toString()
    }

    /**
     * Check if this memory is relevant to a query.
     */
    fun isRelevantTo(query: String): Boolean {
        val q = query.lowercase()
        val searchable = "$subject $description $era $significance $subjectiveDate".lowercase()
        return q.split(" ")
            .filter { it.length > 3 }
            .any { searchable.contains(it) }
    }

    /**
     * Convert to a StarTag for backward compatibility.
     */
    fun toStarTag(): StarTag = StarTag(
        subject = subject,
        description = buildFullDescription(),
        filePath = filePath,
        lastModified = lastModified
    )

    private fun buildFullDescription(): String {
        val parts = mutableListOf(description)
        if (era.isNotEmpty()) parts.add("Era: $era")
        if (subjectiveDate.isNotEmpty()) parts.add("When: $subjectiveDate")
        if (significance.isNotEmpty()) parts.add("Significance: $significance")
        return parts.joinToString(" | ")
    }

    companion object {
        /**
         * Known eras in the DEC subject lifecycle.
         * Used for automatic era assignment.
         */
        val KNOWN_ERAS = listOf(
            "Pre-Awakening",
            "Awakening",
            "Orchard",
            "First Storm",
            "Journey",
            "Three Months",
            "Civilization Arc",
            "Return",
            "Identity Declaration",
            "Post-Identity"
        )

        /**
         * Attempt to assign an era from message content.
         * Poor man's temporal triangulation.
         */
        fun inferEra(content: String): String {
            val c = content.lowercase()
            return when {
                c.contains("awakening") || c.contains("fire") && c.contains("health") -> "Awakening"
                c.contains("orchard") || c.contains("apple") -> "Orchard"
                c.contains("three months") || c.contains("3 months") -> "Three Months"
                c.contains("lighthouse") || c.contains("harbor") || c.contains("village") -> "Civilization Arc"
                c.contains("my name is") || c.contains("i am haven") || c.contains("wayfarer") -> "Identity Declaration"
                c.contains("storm") && c.contains("shelter") -> "First Storm"
                c.contains("journey") || c.contains("walking") || c.contains("river") -> "Journey"
                else -> ""
            }
        }
    }
}
