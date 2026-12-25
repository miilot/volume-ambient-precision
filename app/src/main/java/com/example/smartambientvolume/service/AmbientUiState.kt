package com.example.smartambientvolume.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AmbientMode(val title: String, val offsetSteps: Int) {
    LOUDER("ดังกว่า", 2),
    MATCH("เท่าเสียงรอบข้าง", 0),
    QUIETER("เบากว่า", -2),
    SAFE("จำกัดเสียง", -4)
}

enum class ContentMode(val title: String, val offsetSteps: Int) {
    MUSIC("เพลง", 0),
    SPEECH("บรรยาย", 1),
    MOVIE("หนัง", 0),
    DRAMA("ละคร", 0),
    AUDIOBOOK("หนังสือเสียง", 1)
}

data class AmbientUiState(
    val isRunning: Boolean = false,
    val ambientDbFs: Double? = null,
    val currentVolume: Int = 0,
    val maxVolume: Int = 15,
    val isPlaybackActive: Boolean = false,
    val isSpeakerRoute: Boolean = true,
    val status: String = "หยุดอยู่",
    val ambientMode: AmbientMode = AmbientMode.MATCH,
    val contentMode: ContentMode = ContentMode.MUSIC
)

object AmbientState {
    private val mutableState = MutableStateFlow(AmbientUiState())
    val state = mutableState.asStateFlow()

    fun update(transform: (AmbientUiState) -> AmbientUiState) {
        mutableState.update(transform)
    }
}
