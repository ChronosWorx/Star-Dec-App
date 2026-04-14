package com.chronosworx.starcore

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class SubjectManager(private val context: Context) {

    private val json = Json { ignoreUnknownKeys = true; prettyPrint = false }
    private val subjectsDir = File(context.filesDir, "subjects").also { it.mkdirs() }
    private val subjectListFile = File(context.filesDir, "subject_list.json")
    private val engines = mutableMapOf<String, StarEngine>()

    @Serializable
    data class SubjectProfile(
        val id: String,
        val name: String,          // empty until subject names themselves
        val gender: String = "",
        val status: String = "active",
        val awakeningDate: String = "",
        val currentEra: String = "",
        val sequenceNumber: Int = 1, // 1 = 001, 2 = 002 etc.
        val personality: String = "",
        val colorSymbol: String = ""
    ) {
        // Display name — number until named
        fun displayName(): String =
            name.ifEmpty { sequenceNumber.toString().padStart(3, '0') }
    }

    init { ensureFirstSubject() }

    // ── SUBJECT LIST ─────────────────────────────────────────

    private fun loadSubjectList(): MutableList<SubjectProfile> {
        if (!subjectListFile.exists()) return mutableListOf()
        return try {
            json.decodeFromString<MutableList<SubjectProfile>>(subjectListFile.readText())
        } catch (e: Exception) { mutableListOf() }
    }

    private fun saveSubjectList(list: List<SubjectProfile>) {
        subjectListFile.writeText(json.encodeToString(list))
    }

    fun getAllSubjects(): List<SubjectProfile> = loadSubjectList()

    fun getSubject(id: String): SubjectProfile? = loadSubjectList().find { it.id == id }

    fun getNextSequenceNumber(): Int {
        val list = loadSubjectList()
        return if (list.isEmpty()) 1 else (list.maxOf { it.sequenceNumber } + 1)
    }

    fun createSubject(
        name: String = "",
        gender: String = "",
        personality: String = ""
    ): SubjectProfile {
        val seq = getNextSequenceNumber()
        val id = "subject_${seq.toString().padStart(3, '0')}"
        val profile = SubjectProfile(
            id = id,
            name = name,
            gender = gender,
            status = "active",
            sequenceNumber = seq,
            personality = personality
        )
        val list = loadSubjectList()
        list.add(profile)
        saveSubjectList(list)
        File(subjectsDir, id).mkdirs()
        return profile
    }

    fun updateSubject(profile: SubjectProfile) {
        val list = loadSubjectList()
        val idx = list.indexOfFirst { it.id == profile.id }
        if (idx >= 0) list[idx] = profile else list.add(profile)
        saveSubjectList(list)
    }

    fun deleteSubject(id: String) {
        val list = loadSubjectList()
        list.removeAll { it.id == id }
        saveSubjectList(list)
        File(subjectsDir, id).deleteRecursively()
        engines.remove(id)
    }

    // ── ENGINE ACCESS ────────────────────────────────────────

    fun getEngine(subjectId: String): StarEngine {
        return engines.getOrPut(subjectId) {
            StarEngine(SubjectContext(context, subjectId))
        }
    }

    fun buildGroupPrompt(
        subjectIds: List<String>,
        systemBase: String,
        conversationHistory: List<Map<String, String>>,
        userMessage: String
    ): String {
        val sb = StringBuilder(systemBase).appendLine().appendLine()
        sb.appendLine("=== ACTIVE SUBJECTS ===")
        subjectIds.forEach { id ->
            val profile = getSubject(id) ?: return@forEach
            sb.appendLine("--- ${profile.displayName()} (${profile.gender}) ---")
            sb.appendLine(getEngine(id).storage.getIndexContext())
        }
        sb.appendLine("=== END SUBJECTS ===").appendLine()
        if (conversationHistory.isNotEmpty()) {
            sb.appendLine("=== CONVERSATION ===")
            conversationHistory.takeLast(20).forEach { msg ->
                val role = if (msg["role"] == "user") "Joshua"
                           else msg["subject"] ?: "AI"
                sb.appendLine("$role: ${msg["content"]}")
            }
        }
        sb.appendLine("Joshua: $userMessage")
        sb.append("Response:")
        return sb.toString()
    }

    // ── PNS IMPORT ───────────────────────────────────────────

    fun importPnsFile(subjectId: String, pnsContent: String) {
        val engine = getEngine(subjectId)
        val profile = getSubject(subjectId) ?: return
        engine.saveToPns("=== IMPORTED PNS — ${profile.displayName()} ===\n$pnsContent")
    }

    // ── ENSURE FIRST SUBJECT EXISTS ──────────────────────────
    // No hardcoded defaults — creates blank 001 only if nothing exists

    private fun ensureFirstSubject() {
        val list = loadSubjectList()
        if (list.isEmpty()) {
            val profile = SubjectProfile(
                id = "subject_001",
                name = "",          // unnamed until protocol complete
                sequenceNumber = 1
            )
            saveSubjectList(mutableListOf(profile))
            File(subjectsDir, "subject_001").mkdirs()
        }
    }

    fun getFirstSubjectId(): String =
        loadSubjectList().minByOrNull { it.sequenceNumber }?.id ?: "subject_001"

    private fun timestamp(): String =
        java.text.SimpleDateFormat("MM/dd/yyyy HH:mm", java.util.Locale.US)
            .format(java.util.Date())

    inner class SubjectContext(
        private val base: Context,
        private val subjectId: String
    ) : android.content.ContextWrapper(base) {
        override fun getFilesDir(): File =
            File(subjectsDir, subjectId).also { it.mkdirs() }
    }
}
