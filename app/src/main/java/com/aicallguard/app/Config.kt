package com.aicallguard.app

object Config {
    // Kuch networks par call jodne ke liye TURN server chahiye hota hai (optional).
    // Khali chhodo to sirf Google STUN chalega.
    const val TURN_URL = ""      // jaise "turn:global.relay.metered.ca:80"
    const val TURN_USER = ""
    const val TURN_PASS = ""

    // 10 ring x 4 second = 40 second
    const val RING_TIMEOUT_MS = 40_000L
    // Block / busy hone par bhi caller ko itni der ring sunayi deti hai
    const val BUSY_DELAY_MS = 5_000L
    const val CONNECT_TIMEOUT_MS = 25_000L
    const val MAX_AI_ROUNDS = 12

    const val MODEL_URL = "https://alphacephei.com/vosk/models/vosk-model-small-hi-0.22.zip"
    const val MODEL_DIR = "vosk-model-small-hi-0.22"
}
