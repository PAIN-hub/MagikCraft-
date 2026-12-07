package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.PreferencesRepository
import com.example.game.engine.WorldSimulation
import com.example.game.feedback.HapticEngine
import com.example.game.feedback.ProceduralAudioEngine
import com.example.game.model.GameMode
import com.example.game.model.HudSnapshot
import com.example.game.model.SandboxSpell
import com.example.game.model.UserSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class ActiveOverlay {
    NONE,
    FIELD_GUIDE,
    SETTINGS,
    PAUSE
}

class GameViewModel(application: Application) : AndroidViewModel(application) {

    private val prefsRepo = PreferencesRepository(application)
    private val audioEngine = ProceduralAudioEngine()
    private val hapticEngine = HapticEngine(application)

    val settings: StateFlow<UserSettings> = prefsRepo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    private val _hudState = MutableStateFlow(HudSnapshot())
    val hudState: StateFlow<HudSnapshot> = _hudState.asStateFlow()

    private val _activeOverlay = MutableStateFlow(ActiveOverlay.NONE)
    val activeOverlay: StateFlow<ActiveOverlay> = _activeOverlay.asStateFlow()

    val simulation: WorldSimulation = WorldSimulation(
        onSound = { cue -> audioEngine.play(cue) },
        onHaptic = { cue -> hapticEngine.trigger(cue) },
        onDuelComplete = { won ->
            viewModelScope.launch {
                prefsRepo.recordDuelResult(won)
            }
        }
    )

    init {
        viewModelScope.launch {
            settings.collect { s ->
                audioEngine.enabled = s.soundEnabled
                hapticEngine.enabled = s.hapticsEnabled
                simulation.cinematicCastsEnabled = s.cinematicCastsEnabled
            }
        }
    }

    fun publishHudSnapshot(snapshot: HudSnapshot) {
        _hudState.value = snapshot
    }

    fun startSandbox() {
        _activeOverlay.value = ActiveOverlay.NONE
        simulation.startMode(GameMode.SANDBOX)
        _hudState.value = simulation.snapshotHud()
    }

    fun startDuel() {
        _activeOverlay.value = ActiveOverlay.NONE
        simulation.startMode(GameMode.DUEL)
        _hudState.value = simulation.snapshotHud()
    }

    fun returnToTitle() {
        _activeOverlay.value = ActiveOverlay.NONE
        simulation.startMode(GameMode.TITLE)
        _hudState.value = simulation.snapshotHud()
    }

    fun resetMeadow() {
        simulation.resetCurrentWorld()
        _hudState.value = simulation.snapshotHud()
    }

    fun openOverlay(overlay: ActiveOverlay) {
        _activeOverlay.value = overlay
        simulation.paused = (overlay != ActiveOverlay.NONE && simulation.mode != GameMode.TITLE)
    }

    fun closeOverlay() {
        _activeOverlay.value = ActiveOverlay.NONE
        simulation.paused = false
    }

    fun selectSpell(spell: SandboxSpell) {
        simulation.selectSandboxSpell(spell)
        _hudState.value = simulation.snapshotHud()
    }

    fun setMoveInput(x: Float, y: Float) {
        simulation.moveInputX = x
        simulation.moveInputY = y
    }

    fun onLookDrag(dx: Float, dy: Float) {
        val s = settings.value
        simulation.applyLookDelta(dx, dy, s.lookSensitivity, s.invertY)
    }

    fun setSoundEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setSoundEnabled(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setHapticsEnabled(enabled) }
    }

    fun setCinematicCastsEnabled(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setCinematicCastsEnabled(enabled) }
    }

    fun onCleaveLineCommitted(nx1: Float, ny1: Float, nx2: Float, ny2: Float) {
        simulation.onCleaveLineCommitted(nx1, ny1, nx2, ny2)
        _hudState.value = simulation.snapshotHud()
    }

    fun cancelCleaveFreeze() {
        simulation.cancelCleaveFreeze()
        _hudState.value = simulation.snapshotHud()
    }

    fun setLookSensitivity(value: Float) {
        viewModelScope.launch { prefsRepo.setLookSensitivity(value) }
    }

    fun setInvertY(invert: Boolean) {
        viewModelScope.launch { prefsRepo.setInvertY(invert) }
    }

    override fun onCleared() {
        super.onCleared()
        audioEngine.release()
    }
}
