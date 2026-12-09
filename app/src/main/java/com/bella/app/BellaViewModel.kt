package com.bella.app

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import com.bella.app.commands.AndroidCommandActions
import com.bella.app.commands.CommandEngine
import com.bella.app.speech.SpeechInputManager
import com.bella.app.tts.SystemTts

data class ChatMessage(val fromUser: Boolean, val text: String)

class BellaViewModel(app: Application) : AndroidViewModel(app) {

    private val actions = AndroidCommandActions(app)
    private val commandEngine = CommandEngine(actions)
    private val tts = SystemTts(app)

    private val speech = SpeechInputManager(
        context = app,
        onResult = { heard ->
            listening = false
            send(heard)
        },
        onListeningChanged = { listening = it },
        onError = { message ->
            listening = false
            addMessage(ChatMessage(fromUser = false, text = message))
        },
    )

    var messages by mutableStateOf(
        listOf(ChatMessage(fromUser = false, text = "Hey, I'm Bella. Give me a command.")),
    )
        private set

    var listening by mutableStateOf(false)
        private set

    fun startListening() = speech.start()

    fun stopListening() = speech.stop()

    fun note(text: String) = addMessage(ChatMessage(fromUser = false, text = text))

    fun send(raw: String) {
        val text = raw.trim()
        if (text.isEmpty()) return

        addMessage(ChatMessage(fromUser = true, text = text))

        val reply = commandEngine.handle(text) ?: NO_COMMAND_REPLY
        speak(reply)
    }

    private fun speak(text: String) {
        addMessage(ChatMessage(fromUser = false, text = text))
        tts.speak(text)
    }

    private fun addMessage(message: ChatMessage) {
        messages = messages + message
    }

    override fun onCleared() {
        tts.shutdown()
        speech.shutdown()
        super.onCleared()
    }

    companion object {
        private const val NO_COMMAND_REPLY =
            "I'm not sure how to help with that. I can open apps, control music " +
                "and volume, and play songs."
    }
}
