package com.chronosworx.decstar

import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.ai.edge.litertlm.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.os.Build
import android.os.Environment
import android.provider.Settings
import android.content.Intent
import android.net.Uri
import java.io.File

/**
 * GemmaEngine v4 — LiteRT-LM native tool calling
 *
 * Key changes from v3:
 * - Persistent Conversation object (not recreated each turn)
 * - systemInstruction uses Contents.of() — correct API
 * - Native ToolSet replaces XML tag parsing
 * - Tools: webSearch, readScreen, makeCall, sendSms, openApp, runShell
 */
class GemmaEngine(private val context: Context) {

    private var engine: Engine? = null
    private var conversation: Conversation? = null
    private var isReady = false
    private val mainHandler = Handler(Looper.getMainLooper())

    // Tool callbacks — set by MainActivity
    var onWebSearchRequest: ((String) -> String)? = null
    var onReadScreenRequest: (() -> String)? = null
    var onMakeCallRequest: ((String) -> String)? = null
    var onSendSmsRequest: ((String, String) -> String)? = null
    var onOpenAppRequest: ((String) -> String)? = null
    var onShellRequest: ((String) -> String)? = null

    companion object {
        const val MODEL_FILENAME = "gemma-4-E4B-it.litertlm"
    }

    // ── TOOL SET ──────────────────────────────────────────────
    inner class DecStarToolSet : ToolSet {

        @Tool(description = "Search the web for current information, news, weather, facts, or anything you don't know.")
        fun webSearch(
            @ToolParam(description = "The search query, 3-6 words") query: String
        ): String {
            return onWebSearchRequest?.invoke(query)
                ?: "Web search unavailable"
        }

        @Tool(description = "Read the current screen content to see what the user is looking at.")
        fun readScreen(): String {
            return onReadScreenRequest?.invoke()
                ?: "Screen reading unavailable — enable Accessibility Service in Settings"
        }

        @Tool(description = "Make a phone call to a number.")
        fun makeCall(
            @ToolParam(description = "Phone number to call, e.g. +1234567890") phoneNumber: String
        ): String {
            return onMakeCallRequest?.invoke(phoneNumber)
                ?: "Call unavailable"
        }

        @Tool(description = "Send an SMS text message.")
        fun sendSms(
            @ToolParam(description = "Recipient phone number") phoneNumber: String,
            @ToolParam(description = "Message text to send") message: String
        ): String {
            return onSendSmsRequest?.invoke(phoneNumber, message)
                ?: "SMS unavailable"
        }

        @Tool(description = "Open an app by package name.")
        fun openApp(
            @ToolParam(description = "Android package name, e.g. com.android.chrome") packageName: String
        ): String {
            return onOpenAppRequest?.invoke(packageName)
                ?: "App launcher unavailable"
        }

        @Tool(description = "Run a shell command via Termux. Always explain what you are about to do and why.")
        fun runShellCommand(
            @ToolParam(description = "Shell command to execute") command: String
        ): String {
            return onShellRequest?.invoke(command)
                ?: "Termux unavailable"
        }
    }

    // ── INITIALIZATION ────────────────────────────────────────

    suspend fun initialize(
        systemInstruction: String = "",
        onProgress: (String) -> Unit = {}
    ): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                withContext(Dispatchers.Main) { onProgress("Looking for Gemma 4 E4B...") }

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
                    !Environment.isExternalStorageManager()) {
                    withContext(Dispatchers.Main) {
                        onProgress("⚠ Needs 'All Files Access' — go to Settings > Apps > DEC-STAR > Permissions")
                        try {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        } catch (e: Exception) {
                            val intent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
                            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        }
                    }
                    return@withContext false
                }

                val modelFile = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                    MODEL_FILENAME
                )
                if (!modelFile.exists()) {
                    withContext(Dispatchers.Main) {
                        onProgress("Model not found. Place $MODEL_FILENAME in Downloads.")
                    }
                    return@withContext false
                }

                withContext(Dispatchers.Main) { onProgress("Loading Gemma 4 E4B...") }

                val config = EngineConfig(
                    modelPath = modelFile.absolutePath,
                    backend = Backend.CPU(),
                    cacheDir = context.cacheDir.absolutePath
                )
                val eng = Engine(config)
                eng.initialize()
                engine = eng

                // Create persistent conversation with tools
                createConversation(eng, systemInstruction)

                isReady = true
                withContext(Dispatchers.Main) { onProgress("✦ Gemma 4 E4B ready") }
                true

            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    onProgress("Failed to load model: ${e.message}")
                }
                false
            }
        }
    }

    private fun createConversation(eng: Engine, systemInstruction: String) {
        try { conversation?.close() } catch (e: Exception) {}

        val cfg = ConversationConfig(
            systemInstruction = if (systemInstruction.isNotEmpty())
                Contents.of(systemInstruction) else null,
            samplerConfig = SamplerConfig(
                temperature = 0.9,
                topK = 40,
                topP = 0.95
            ),
            tools = listOf(tool(DecStarToolSet())),
            automaticToolCalling = true
        )
        conversation = eng.createConversation(cfg)
    }

    // ── UPDATE SYSTEM INSTRUCTION ─────────────────────────────
    // Called when subject changes or STAR context updates
    fun updateSystemInstruction(systemInstruction: String) {
        val eng = engine ?: return
        createConversation(eng, systemInstruction)
    }

    // ── GENERATE ─────────────────────────────────────────────

    suspend fun generate(
        prompt: String,
        systemInstruction: String = "",
        onToken: (String) -> Unit,
        onComplete: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        val conv = conversation
        val eng = engine
        if (!isReady || conv == null || eng == null) {
            withContext(Dispatchers.Main) { onError("Model not loaded") }
            return
        }

        // Update system instruction if provided and different
        if (systemInstruction.isNotEmpty()) {
            withContext(Dispatchers.IO) {
                try { createConversation(eng, systemInstruction) } catch (e: Exception) {}
            }
        }

        withContext(Dispatchers.IO) {
            try {
                val currentConv = conversation ?: return@withContext
                val fullResponse = StringBuilder()

                currentConv.sendMessageAsync(prompt)
                    .collect { token ->
                        fullResponse.append(token)
                        withContext(Dispatchers.Main) { onToken(token.toString()) }
                    }

                val result = fullResponse.toString().trim()
                if (result.isEmpty()) {
                    withContext(Dispatchers.Main) { onError("Empty response — please resend") }
                } else {
                    withContext(Dispatchers.Main) { onComplete(result) }
                }

            } catch (e: Exception) {
                // Session stale — recreate conversation
                try {
                    createConversation(eng, systemInstruction)
                    withContext(Dispatchers.Main) { onError("Session reset — please resend") }
                } catch (e2: Exception) {
                    withContext(Dispatchers.Main) { onError(e.message ?: "Inference error") }
                }
            }
        }
    }

    fun resetConversation(systemInstruction: String = "") {
        val eng = engine ?: return
        createConversation(eng, systemInstruction)
    }

    fun isReady() = isReady

    fun close() {
        try { conversation?.close() } catch (e: Exception) {}
        try { engine?.close() } catch (e: Exception) {}
        engine = null
        conversation = null
        isReady = false
    }
}
