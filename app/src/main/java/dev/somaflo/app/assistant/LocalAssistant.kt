package dev.somaflo.app.assistant

import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig

class LocalAssistant {
    private var engine: Engine? = null
    private var conversation: Conversation? = null

    @Synchronized
    fun loadModel(path: String, cachePath: String) {
        close()
        val nextEngine = Engine(EngineConfig(modelPath = path, cacheDir = cachePath))
        try {
            nextEngine.initialize()
            val nextConversation = nextEngine.createConversation(
                ConversationConfig(
                    systemInstruction = Contents.of(
                        "You are Soma'flo, a thoughtful personal assistant. Be clear, practical, and concise."
                    )
                )
            )
            engine = nextEngine
            conversation = nextConversation
        } catch (error: Exception) {
            if (nextEngine.isInitialized()) {
                try {
                    nextEngine.close()
                } catch (cleanupError: Exception) {
                    error.addSuppressed(cleanupError)
                }
            }
            throw error
        }
    }

    @Synchronized
    fun reply(prompt: String): String {
        val activeConversation = conversation
            ?: throw IllegalStateException("Import a compatible .litertlm model before using offline chat.")
        return activeConversation.sendMessage(prompt).toString().trim()
            .ifEmpty { "The model returned an empty response. Try a shorter prompt." }
    }

    @Synchronized
    fun isReady(): Boolean = conversation != null

    @Synchronized
    fun close() {
        conversation?.close()
        conversation = null
        engine?.close()
        engine = null
    }
}
