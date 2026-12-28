package com.stormmega.emulator.ui.emulator.overlay

import android.annotation.SuppressLint

import android.content.pm.ActivityInfo
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import com.stormmega.emulator.ui.common.isSoftwareKeyboardVisible
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.unit.dp
import com.stormmega.emulator.data.MegaPrefs
import com.stormmega.emulator.model.ConsoleSystem
import com.stormmega.emulator.model.OrientationControlsLayout
import com.stormmega.emulator.model.OverlayLayoutPreset
import com.stormmega.emulator.model.SystemOverlayProfile
import com.stormmega.emulator.ui.common.ProvideStormTvMode
import com.stormmega.emulator.ui.common.StormTvInputDispatcher
import com.stormmega.emulator.ui.common.UnifiedBackButton
import com.stormmega.emulator.ui.common.stormBackButtonBottomPadding
import com.stormmega.emulator.ui.common.stormHorizontalSafePadding
import com.stormmega.emulator.ui.emulator.skin.MegaSkinId
import com.stormmega.emulator.ui.theme.AppThemeManager
import com.stormmega.emulator.ui.theme.StormWatermelonTheme

/**
 * Pro Studio Interactive Layout Editor across all 20 Sega platforms.
 * Features Rulers ON, Snap Grid (Off/2%/4%/5%/8%), Smart Magnetic Guides, Mirror L<->R,
 * 40-step Undo/Redo, Inspector bar, Screen Size/Position editor, and full Sega MegaControllerSpec parity.
 */
class LayoutEditorActivity : ComponentActivity() {

    private var focusManagerRef: FocusManager? = null
    private var backHandler: (() -> Boolean)? = null

    private val tvDispatcher = StormTvInputDispatcher(
        focusManagerProvider = { focusManagerRef },
        onBack = { backHandler?.invoke() ?: false },
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MegaPrefs.init(this)
        AppThemeManager.applyEdgeToEdgeTheme(this)
        AppThemeManager.applyImmersiveFullscreen(this)

        val initialSysName = intent.getStringExtra("system").orEmpty()
        val initialSystem = ConsoleSystem.entries.firstOrNull {
            it.name.equals(initialSysName, ignoreCase = true)
        } ?: ConsoleSystem.MEGA_DRIVE

        setContent {
            StormWatermelonTheme {
                ProvideStormTvMode {
                    focusManagerRef = LocalFocusManager.current
                    LayoutEditorRoot(
                        initialSystem = initialSystem,
                        onToggleOrientation = {
                            requestedOrientation = if (resources.configuration.screenWidthDp > resources.configuration.screenHeightDp) {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                            } else {
                                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                            }
                        },
                        onRegisterBack = { handler -> backHandler = handler },
                        onExit = { finish() },
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AppThemeManager.applyImmersiveFullscreen(this)
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) if (!isSoftwareKeyboardVisible(window?.decorView)) AppThemeManager.applyImmersiveFullscreen(this)
    }

    @SuppressLint("RestrictedApi")
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView) && event.keyCode != KeyEvent.KEYCODE_BUTTON_B) {
            return super.dispatchKeyEvent(event)
        }
        return tvDispatcher.dispatchKeyEvent(event) { super.dispatchKeyEvent(it) }
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (isSoftwareKeyboardVisible(window?.decorView)) {
            return super.dispatchGenericMotionEvent(ev)
        }
        return tvDispatcher.dispatchGenericMotionEvent(ev) { super.dispatchGenericMotionEvent(it) }
    }
}

@Composable
private fun LayoutEditorRoot(
    initialSystem: ConsoleSystem,
    onToggleOrientation: () -> Unit,
    onRegisterBack: ((() -> Boolean) -> Unit),
    onExit: () -> Unit,
) {
    val density = LocalDensity.current
    val sixBtnGlobal = MegaPrefs.coreConfigState.value.sixButtonPad

    var activeSystem by remember { mutableStateOf(initialSystem) }
    var draftProfile by remember(activeSystem) { mutableStateOf(MegaPrefs.getOverlayProfile(activeSystem)) }
    var selectedElement by remember { mutableStateOf<EditorElement?>(null) }
    var showRulers by remember { mutableStateOf(true) }
    var gridMode by remember { mutableStateOf(GridSnapMode.PCT_2) }
    var mirrorEnabled by remember { mutableStateOf(false) }
    var hasUnsavedChanges by remember { mutableStateOf(false) }
    var showScreenDialog by remember { mutableStateOf(false) }
    var showUnsavedDialog by remember { mutableStateOf(false) }
    var activeGuides by remember { mutableStateOf<List<ActiveSnapGuide>>(emptyList()) }

    val undoStack = remember { mutableStateListOf<Pair<ConsoleSystem, SystemOverlayProfile>>() }
    val redoStack = remember { mutableStateListOf<Pair<ConsoleSystem, SystemOverlayProfile>>() }

    fun pushUndoSnapshot() {
        if (undoStack.size >= 40) undoStack.removeAt(0)
        undoStack.add(activeSystem to draftProfile)
        redoStack.clear()
    }

    fun applyProfileChange(next: SystemOverlayProfile) {
        draftProfile = next
        hasUnsavedChanges = true
    }

    fun saveCurrent() {
        MegaPrefs.saveOverlayProfile(activeSystem, draftProfile.copy(layoutPreset = OverlayLayoutPreset.CUSTOM.key))
        hasUnsavedChanges = false
    }

    onRegisterBack {
        when {
            showScreenDialog -> { showScreenDialog = false; true }
            showUnsavedDialog -> { showUnsavedDialog = false; true }
            selectedElement != null -> { selectedElement = null; true }
            hasUnsavedChanges -> { showUnsavedDialog = true; true }
            else -> { onExit(); true }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF070A12)),
    ) {
        val fullW = constraints.maxWidth.coerceAtLeast(64).toFloat()
        val fullH = constraints.maxHeight.coerceAtLeast(64).toFloat()
        val isLandscape = fullW > fullH
        val spec = remember(activeSystem, sixBtnGlobal) {
            MegaControllerSpec.forSystem(activeSystem, sixButtonPad = sixBtnGlobal)
        }
        val activeElems = remember(spec, draftProfile) { LayoutEditorSnapEngine.activeElementsFor(spec, draftProfile) }
        val screenCfg = if (isLandscape) draftProfile.landscapeScreen else draftProfile.portraitScreen
        val playfield = remember(fullW, fullH, activeSystem, screenCfg, density.density) {
            PlayfieldLayoutSolver.solve(
                containerW = fullW.toInt(),
                containerH = fullH.toInt(),
                system = activeSystem,
                skinId = MegaSkinId.NONE,
                aspectMode = screenCfg.aspectMode,
                customScreen = screenCfg,
                densityPx = density.density,
            )
        }
        val safeRect = playfield.safeRect
        val gameRectFrac = Rect(
            left = ((playfield.gameRect.left - safeRect.left) / safeRect.width.coerceAtLeast(1f)).coerceIn(0f, 1f),
            top = ((playfield.gameRect.top - safeRect.top) / safeRect.height.coerceAtLeast(1f)).coerceIn(0f, 1f),
            right = ((playfield.gameRect.right - safeRect.left) / safeRect.width.coerceAtLeast(1f)).coerceIn(0f, 1f),
            bottom = ((playfield.gameRect.bottom - safeRect.top) / safeRect.height.coerceAtLeast(1f)).coerceIn(0f, 1f),
        )
        val curControls = if (isLandscape) draftProfile.landscapeControls else draftProfile.portraitControls

        fun updateControls(transform: (OrientationControlsLayout) -> OrientationControlsLayout) {
            val updated = transform(curControls)
            applyProfileChange(
                if (isLandscape) draftProfile.copy(landscapeControls = updated, layoutPreset = OverlayLayoutPreset.CUSTOM.key)
                else draftProfile.copy(portraitControls = updated, layoutPreset = OverlayLayoutPreset.CUSTOM.key),
            )
        }

        // 1. Pro Rulers, Snap Grid & Smart Magnetic Guides
        LayoutEditorRulersAndGridCanvas(
            showRulers = showRulers,
            gridMode = gridMode,
            gameRect = playfield.gameRect,
            safeRect = safeRect,
            activeGuides = activeGuides,
        )

        // 2. Interactive draggable Sega controls
        LayoutEditorDraggableControlsCanvas(
            spec = spec,
            profile = draftProfile,
            controlsLayout = curControls,
            safeRect = safeRect,
            selectedElement = selectedElement,
            onSelect = { selectedElement = it },
            onDragStart = { pushUndoSnapshot() },
            onDragDelta = { elem, delta ->
                val curPos = LayoutEditorSnapEngine.getPosition(curControls, elem)
                val rawX = curPos.xFraction + (delta.x / safeRect.width.coerceAtLeast(1f))
                val rawY = curPos.yFraction + (delta.y / safeRect.height.coerceAtLeast(1f))
                val snap = LayoutEditorSnapEngine.computeMagneticSnap(
                    elem = elem,
                    rawX = rawX,
                    rawY = rawY,
                    lay = curControls,
                    activeElements = activeElems,
                    gameRectFrac = gameRectFrac,
                    gridMode = gridMode,
                    densityPx = density.density,
                    safeW = safeRect.width,
                    safeH = safeRect.height,
                )
                activeGuides = snap.guides
                val nextPos = curPos.copy(xFraction = snap.xFraction, yFraction = snap.yFraction)
                updateControls { lay ->
                    val moved = LayoutEditorSnapEngine.withPosition(lay, elem, nextPos)
                    if (mirrorEnabled) LayoutEditorSnapEngine.applyMirrorSymmetry(moved, elem, nextPos) else moved
                }
            },
            onDragEnd = { activeGuides = emptyList() },
        )

        // 3. Top Studio Toolbar
        LayoutEditorTopToolbar(
            activeSystem = activeSystem,
            showRulers = showRulers,
            gridMode = gridMode,
            mirrorEnabled = mirrorEnabled,
            canUndo = undoStack.isNotEmpty(),
            canRedo = redoStack.isNotEmpty(),
            hasUnsavedChanges = hasUnsavedChanges,
            onSelectSystem = { nextSys ->
                if (hasUnsavedChanges) saveCurrent()
                activeSystem = nextSys
                draftProfile = MegaPrefs.getOverlayProfile(nextSys)
                selectedElement = null
                activeGuides = emptyList()
            },
            onToggleRulers = { showRulers = !showRulers },
            onCycleGrid = { gridMode = gridMode.next() },
            onToggleMirror = { mirrorEnabled = !mirrorEnabled },
            onUndo = {
                if (undoStack.isNotEmpty()) {
                    redoStack.add(activeSystem to draftProfile)
                    val prev = undoStack.removeAt(undoStack.lastIndex)
                    activeSystem = prev.first
                    draftProfile = prev.second
                    hasUnsavedChanges = true
                }
            },
            onRedo = {
                if (redoStack.isNotEmpty()) {
                    undoStack.add(activeSystem to draftProfile)
                    val next = redoStack.removeAt(redoStack.lastIndex)
                    activeSystem = next.first
                    draftProfile = next.second
                    hasUnsavedChanges = true
                }
            },
            onOpenScreenDialog = { showScreenDialog = true },
            onToggleOrientation = onToggleOrientation,
            onResetLayout = {
                pushUndoSnapshot()
                applyProfileChange(MegaPrefs.defaultOverlayFor(activeSystem))
                selectedElement = null
            },
            onSave = {
                saveCurrent()
                onExit()
            },
            modifier = Modifier.align(Alignment.TopCenter),
        )

        // 4. Live HUD Coordinates Pill & Bottom Inspector Bar when element selected
        val sel = selectedElement
        if (sel != null) {
            val selPos = LayoutEditorSnapEngine.getPosition(curControls, sel)
            val selLabel = LayoutEditorSnapEngine.labelForElement(sel, spec)
            LayoutEditorHudPill(
                label = selLabel,
                pos = selPos,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 92.dp),
            )
            LayoutEditorInspectorBar(
                elementLabel = selLabel,
                pos = selPos,
                opacityPercent = draftProfile.opacityPercent,
                onNudge = { dx, dy ->
                    pushUndoSnapshot()
                    val nextPos = selPos.copy(xFraction = selPos.xFraction + dx, yFraction = selPos.yFraction + dy)
                    updateControls { lay ->
                        val moved = LayoutEditorSnapEngine.withPosition(lay, sel, nextPos)
                        if (mirrorEnabled) LayoutEditorSnapEngine.applyMirrorSymmetry(moved, sel, nextPos) else moved
                    }
                },
                onScaleChange = { s ->
                    val nextPos = selPos.copy(scale = s)
                    updateControls { lay ->
                        val resized = LayoutEditorSnapEngine.withPosition(lay, sel, nextPos)
                        if (mirrorEnabled) LayoutEditorSnapEngine.applyMirrorSymmetry(resized, sel, nextPos) else resized
                    }
                },
                onOpacityChange = { op -> applyProfileChange(draftProfile.copy(opacityPercent = op)) },
                onResetElement = {
                    pushUndoSnapshot()
                    val defLay = if (isLandscape) {
                        OrientationControlsLayout.defaultLandscape(activeSystem)
                    } else {
                        OrientationControlsLayout.defaultPortrait(activeSystem)
                    }
                    val defPos = LayoutEditorSnapEngine.getPosition(defLay, sel)
                    updateControls { lay -> LayoutEditorSnapEngine.withPosition(lay, sel, defPos) }
                },
                onHideElement = {
                    pushUndoSnapshot()
                    applyProfileChange(LayoutEditorSnapEngine.hideElement(draftProfile, sel))
                    selectedElement = null
                },
                onDone = { selectedElement = null },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        } else {
            androidx.compose.foundation.layout.Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .stormHorizontalSafePadding()
                    .padding(bottom = stormBackButtonBottomPadding(isLandscape)),
            ) {
                UnifiedBackButton(
                    onClick = {
                        if (hasUnsavedChanges) showUnsavedDialog = true else onExit()
                    },
                )
            }
        }

        // 5. Screen Config & Unsaved Confirm Dialogs
        if (showScreenDialog) {
            LayoutEditorScreenConfigDialog(
                system = activeSystem,
                isLandscape = isLandscape,
                screenCfg = screenCfg,
                onChange = { nextScreen ->
                    applyProfileChange(
                        if (isLandscape) draftProfile.copy(landscapeScreen = nextScreen)
                        else draftProfile.copy(portraitScreen = nextScreen),
                    )
                },
                onDismiss = { showScreenDialog = false },
            )
        }
        if (showUnsavedDialog) {
            LayoutEditorUnsavedConfirmDialog(
                onSaveAndExit = {
                    saveCurrent()
                    showUnsavedDialog = false
                    onExit()
                },
                onDiscardAndExit = {
                    showUnsavedDialog = false
                    onExit()
                },
                onCancel = { showUnsavedDialog = false },
            )
        }
    }
}
