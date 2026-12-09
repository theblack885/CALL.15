package com.aicallguard.app

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class Screen { HOME, DIAL, CHATS, GROUPS, CONTACTS, AI, HISTORY, NOTES, BLUETOOTH, SETTINGS }

object Nav {
    var current by mutableStateOf(Screen.HOME)

    fun go(s: Screen) {
        current = s
    }

    fun back() {
        current = Screen.HOME
    }
}
