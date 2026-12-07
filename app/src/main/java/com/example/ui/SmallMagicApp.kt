package com.example.ui

import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.gl.SmallMagicRenderer
import com.example.game.model.DuelPhase
import com.example.game.model.GameMode
import com.example.ui.components.DuelResultOverlay
import com.example.ui.components.FieldGuideModal
import com.example.ui.components.GameplayHud
import com.example.ui.components.PauseModal
import com.example.ui.components.SettingsModal
import com.example.ui.components.TitleOverlay

@Composable
fun SmallMagicApp(
    viewModel: GameViewModel = viewModel()
) {
    val hud by viewModel.hudState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val activeOverlay by viewModel.activeOverlay.collectAsStateWithLifecycle()

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val glSurfaceView = remember {
        GLSurfaceView(context).apply {
            setEGLContextClientVersion(3)
            preserveEGLContextOnPause = true
            setRenderer(
                SmallMagicRenderer(
                    sim = viewModel.simulation,
                    onHudSnapshot = { snap -> viewModel.publishHudSnapshot(snap) }
                )
            )
            renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
        }
    }

    DisposableEffect(lifecycleOwner, glSurfaceView) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> glSurfaceView.onResume()
                Lifecycle.Event.ON_PAUSE -> glSurfaceView.onPause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            glSurfaceView.onPause()
        }
    }

    // Intercept system back button gracefully inside modals and gameplay
    BackHandler(enabled = activeOverlay != ActiveOverlay.NONE || hud.mode != GameMode.TITLE) {
        when {
            activeOverlay != ActiveOverlay.NONE -> viewModel.closeOverlay()
            hud.mode != GameMode.TITLE -> viewModel.openOverlay(ActiveOverlay.PAUSE)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // Full-bleed live 3D OpenGL ES 3.0 Painted Meadow Canvas
        AndroidView(
            factory = { glSurfaceView },
            modifier = Modifier.fillMaxSize()
        )

        // Foreground Compose Layer
        when (hud.mode) {
            GameMode.TITLE -> {
                TitleOverlay(
                    settings = settings,
                    onEnterSandbox = viewModel::startSandbox,
                    onStartDuel = viewModel::startDuel,
                    onOpenGuide = { viewModel.openOverlay(ActiveOverlay.FIELD_GUIDE) },
                    onOpenSettings = { viewModel.openOverlay(ActiveOverlay.SETTINGS) }
                )
            }
            GameMode.SANDBOX, GameMode.DUEL -> {
                GameplayHud(
                    hud = hud,
                    onMove = viewModel::setMoveInput,
                    onLookDrag = viewModel::onLookDrag,
                    onJumpDown = viewModel.simulation::onJumpPressed,
                    onJumpUp = viewModel.simulation::onJumpReleased,
                    onDash = viewModel.simulation::onDashTriggered,
                    onCastDown = viewModel.simulation::onCastDown,
                    onCastUp = viewModel.simulation::onCastUp,
                    onSelectSpell = viewModel::selectSpell,
                    onDuelWard = viewModel.simulation::onDuelWardPressed,
                    onDuelWall = viewModel.simulation::onDuelWallPressed,
                    onDuelBlast = viewModel.simulation::onDuelBlastPressed,
                    onDuelFrostHeld = viewModel.simulation::onDuelFrostHeld,
                    onCleaveLineCommitted = viewModel::onCleaveLineCommitted,
                    onCancelCleaveFreeze = viewModel::cancelCleaveFreeze,
                    onResetMeadow = viewModel::resetMeadow,
                    onOpenGuide = { viewModel.openOverlay(ActiveOverlay.FIELD_GUIDE) },
                    onOpenPause = { viewModel.openOverlay(ActiveOverlay.PAUSE) }
                )

                if (hud.mode == GameMode.DUEL && hud.duelPhase == DuelPhase.MATCH_OVER && activeOverlay == ActiveOverlay.NONE) {
                    DuelResultOverlay(
                        hud = hud,
                        onRematch = viewModel::startDuel,
                        onEnterSandbox = viewModel::startSandbox,
                        onReturnTitle = viewModel::returnToTitle
                    )
                }
            }
        }

        // Modal Sheets
        when (activeOverlay) {
            ActiveOverlay.FIELD_GUIDE -> FieldGuideModal(onDismiss = viewModel::closeOverlay)
            ActiveOverlay.SETTINGS -> SettingsModal(
                settings = settings,
                onSoundToggle = viewModel::setSoundEnabled,
                onHapticsToggle = viewModel::setHapticsEnabled,
                onCinematicToggle = viewModel::setCinematicCastsEnabled,
                onSensitivityChange = viewModel::setLookSensitivity,
                onInvertYToggle = viewModel::setInvertY,
                onDismiss = viewModel::closeOverlay
            )
            ActiveOverlay.PAUSE -> PauseModal(
                mode = hud.mode,
                onResume = viewModel::closeOverlay,
                onReset = {
                    viewModel.closeOverlay()
                    viewModel.resetMeadow()
                },
                onSwitchMode = {
                    if (hud.mode == GameMode.SANDBOX) viewModel.startDuel()
                    else viewModel.startSandbox()
                },
                onOpenSettings = { viewModel.openOverlay(ActiveOverlay.SETTINGS) },
                onReturnTitle = viewModel::returnToTitle
            )
            ActiveOverlay.NONE -> Unit
        }
    }
}
