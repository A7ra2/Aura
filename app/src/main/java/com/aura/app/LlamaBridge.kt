package com.aura.app

import dev.ffmpegkit.llama.Llama
import dev.ffmpegkit.llama.LlamaConfig
import kotlinx.coroutines.runBlocking

/** Runs GGUF models with llama.cpp. Call only from the background AI thread. */
object LlamaBridge {
    private var path = ""
    private var run: (suspend (String) -> String)? = null
    private var close: (suspend () -> Unit)? = null

    @JvmStatic
    fun ask(file: String, prompt: String): String = runBlocking {
        if (file != path) {
            release()
            val model = Llama.loadModel(modelPath = file, config = LlamaConfig(contextSize = 4096, threads = 4))
            run = { Llama.complete(model, prompt = it, systemPrompt = "You are a helpful assistant.", maxTokens = 2048).text }
            close = { Llama.releaseModel(model) }
            path = file
        }
        run!!(prompt)
    }

    @JvmStatic
    fun release() = runBlocking {
        close?.invoke()
        close = null
        run = null
        path = ""
    }
}
