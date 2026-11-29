package com.example.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.os.Build
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.BellTone
import com.example.model.MeditationPreset
import com.example.model.TimelineCue
import com.example.model.TimelineCueType
import com.example.model.TimerPhase
import com.example.model.computeTimelineCues
import com.example.ui.components.BellTonePickerSheet
import com.example.ui.components.BuddhaTimerCanvas
import com.example.ui.theme.LocalZenColors
import com.example.ui.theme.TabularClockTextStyle
import com.example.ui.viewmodel.SanctuaryUiState

@Composable
fun SanctuaryScreen(
    uiState: SanctuaryUiState,
    onSelectPreset: (Long) -> Unit,
    onStartSelectedPreset: () -> Unit,
    onStartQuickSit: (minutes: Int, startBell: BellTone, endBell: BellTone) -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onStopEarly: () -> Unit,
    onDismissCompleted: () -> Unit,
    onPreviewBell: (BellTone) -> Unit,
    onNavigateToCreatePreset: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val zenColors = LocalZenColors.current
    val timer = uiState.timerState
    val isActiveSession = timer.phase == TimerPhase.SETTLING_IN || timer.phase == TimerPhase.MEDITATING

    val displayedPreset = timer.preset ?: uiState.selectedPreset
    val cues = remember(displayedPreset) {
        displayedPreset?.computeTimelineCues().orEmpty()
    }

    var showPresetPicker by remember { mutableStateOf(false) }
    var showStopConfirm by remember { mutableStateOf(false) }
    var zenFocusDimmed by remember { mutableStateOf(false) }
    var pendingStartAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        pendingStartAction?.invoke()
        pendingStartAction = null
    }

    fun launchWithNotificationPermission(action: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                action()
            } else {
                pendingStartAction = action
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            action()
        }
    }

    // Keep screen awake if user enabled that preference while sitting
    DisposableEffect(uiState.preferences.keepScreenAwake, isActiveSession) {
        val window = context.findActivity()?.window
        val shouldKeepAwake = uiState.preferences.keepScreenAwake && isActiveSession
        if (shouldKeepAwake) {
            window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (shouldKeepAwake) {
                window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        zenColors.washiGradientTop,
                        zenColors.washiGradientBottom
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 560.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Header Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .testTag("preset_selector_pill")
                            .clickable(enabled = timer.phase == TimerPhase.IDLE) {
                                showPresetPicker = true
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Spa,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = displayedPreset?.let { "${it.name} · ${it.totalMinutes}m" }
                                    ?: "Choose Meditation",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (timer.phase == TimerPhase.IDLE) {
                                Spacer(modifier = Modifier.width(4.dp))
                                Icon(
                                    imageVector = Icons.Outlined.ExpandMore,
                                    contentDescription = "Select preset",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(8.dp))

                    if (isActiveSession) {
                        IconButton(
                            onClick = { zenFocusDimmed = !zenFocusDimmed },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("zen_dim_toggle")
                        ) {
                            Icon(
                                imageVector = if (zenFocusDimmed) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                contentDescription = if (zenFocusDimmed) "Show timeline" else "Minimal focus view",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                // Meditating Buddha inside circular breathing clock
                val totalMs = (timer.totalMillis.takeIf { it > 0L }
                    ?: (displayedPreset?.totalMinutes?.times(60_000L) ?: 900_000L))
                val progress = when (timer.phase) {
                    TimerPhase.IDLE, TimerPhase.SETTLING_IN -> 0f
                    TimerPhase.MEDITATING -> (timer.elapsedMillis.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f)
                    TimerPhase.COMPLETED -> 1f
                }

                BuddhaTimerCanvas(
                    phase = timer.phase,
                    isPaused = timer.isPaused,
                    progress = progress,
                    totalMinutes = displayedPreset?.totalMinutes ?: 15,
                    cues = cues,
                    modifier = Modifier
                        .fillMaxWidth(0.84f)
                        .testTag("buddha_timer_canvas")
                )

                Spacer(modifier = Modifier.height(20.dp))

                // Clock readout & current interval label
                when (timer.phase) {
                    TimerPhase.IDLE -> {
                        val idleMinutes = displayedPreset?.totalMinutes ?: 15
                        Text(
                            text = "%02d:00".format(idleMinutes),
                            style = TabularClockTextStyle,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.testTag("timer_clock_readout")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val intervalDesc = if (displayedPreset == null || displayedPreset.intervals.isEmpty()) {
                            stringResource(R.string.label_default_bells_only)
                        } else {
                            "${displayedPreset.intervals.size} intervals · 3x closing bell"
                        }
                        val prepText = displayedPreset?.takeIf { it.settleInSeconds > 0 }
                            ?.let { " · ${it.settleInSeconds}s settle-in" } ?: ""
                        Text(
                            text = intervalDesc + prepText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    TimerPhase.SETTLING_IN -> {
                        Text(
                            text = "0:%02d".format(timer.remainingPrepSeconds),
                            style = TabularClockTextStyle,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("timer_clock_readout")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.label_settling_in),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = if (timer.isPaused) "Paused" else "Opening bell will sound gently",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    TimerPhase.MEDITATING -> {
                        val remainingMs = (timer.totalMillis - timer.elapsedMillis).coerceAtLeast(0L)
                        val remainingSec = (remainingMs + 999L) / 1000L
                        val mm = remainingSec / 60
                        val ss = remainingSec % 60
                        Text(
                            text = "%02d:%02d".format(mm, ss),
                            style = TabularClockTextStyle,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.testTag("timer_clock_readout")
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = timer.currentIntervalTitle.ifBlank { displayedPreset?.name.orEmpty() },
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("current_interval_label")
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        val statusCue = when {
                            timer.isPaused -> "Paused"
                            timer.nextBellMinuteMark != null && timer.nextBellLabel != null ->
                                "Next: ${timer.nextBellLabel} at %02d:00".format(timer.nextBellMinuteMark)
                            else -> "Closing 3x bell at finish"
                        }
                        Text(
                            text = statusCue,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }

                    TimerPhase.COMPLETED -> {
                        Text(
                            text = stringResource(R.string.label_completed_title),
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.label_completed_subtitle),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        if (timer.endBellStrikeIndex in 1..3) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.NotificationsActive,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "Closing Bell ${timer.endBellStrikeIndex} of 3",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))

                // Primary Controls
                when (timer.phase) {
                    TimerPhase.IDLE -> {
                        Button(
                            onClick = {
                                launchWithNotificationPermission { onStartSelectedPreset() }
                            },
                            enabled = displayedPreset != null,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 32.dp, vertical = 16.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("begin_meditation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = null,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Begin Meditation",
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }

                    TimerPhase.SETTLING_IN, TimerPhase.MEDITATING -> {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Button(
                                onClick = { if (timer.isPaused) onResume() else onPause() },
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("pause_resume_button")
                            ) {
                                Icon(
                                    imageVector = if (timer.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                    contentDescription = stringResource(R.string.cd_play_pause),
                                    modifier = Modifier.size(22.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = if (timer.isPaused) "Resume" else "Pause",
                                    style = MaterialTheme.typography.titleMedium
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    if (timer.elapsedMillis > 10_000L) {
                                        showStopConfirm = true
                                    } else {
                                        onStopEarly()
                                    }
                                },
                                shape = CircleShape,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("stop_meditation_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Stop,
                                    contentDescription = stringResource(R.string.cd_stop_session),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("End", style = MaterialTheme.typography.titleMedium)
                            }
                        }
                    }

                    TimerPhase.COMPLETED -> {
                        Button(
                            onClick = onDismissCompleted,
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 28.dp, vertical = 16.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("done_meditation_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SelfImprovement,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Return to Sanctuary", style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }

                // Upcoming Bell Timeline Strip
                AnimatedVisibility(
                    visible = cues.isNotEmpty() && !zenFocusDimmed && timer.phase != TimerPhase.COMPLETED,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 28.dp)
                    ) {
                        Text(
                            text = "Bell Schedule",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 10.dp)
                        )
                        val activeCueMinuteMark = computeActiveCueMinuteMark(
                            phase = timer.phase,
                            cues = cues,
                            elapsedMillis = timer.elapsedMillis
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(cues) { cue ->
                                TimelineCueChip(
                                    cue = cue,
                                    isActive = isTimelineCueActive(cue, activeCueMinuteMark),
                                    isPassed = isTimelineCuePassed(cue, activeCueMinuteMark)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showPresetPicker) {
        SanctuaryPresetPickerSheet(
            presets = uiState.presets,
            selectedPresetId = displayedPreset?.id ?: 0L,
            onSelectPreset = { id ->
                onSelectPreset(id)
                showPresetPicker = false
            },
            onStartQuickSit = { mins, startTone, endTone ->
                showPresetPicker = false
                launchWithNotificationPermission {
                    onStartQuickSit(mins, startTone, endTone)
                }
            },
            onPreviewBell = onPreviewBell,
            onCreateCustom = {
                showPresetPicker = false
                onNavigateToCreatePreset()
            },
            onDismiss = { showPresetPicker = false }
        )
    }

    if (showStopConfirm) {
        AlertDialog(
            onDismissRequest = { showStopConfirm = false },
            title = { Text("End meditation early?", style = MaterialTheme.typography.headlineMedium) },
            text = {
                Text(
                    "Any full minutes already meditated will still be saved to your local journal.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showStopConfirm = false
                        onStopEarly()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("End Session")
                }
            },
            dismissButton = {
                TextButton(onClick = { showStopConfirm = false }) {
                    Text("Continue Sitting")
                }
            }
        )
    }
}

internal fun computeActiveCueMinuteMark(
    phase: TimerPhase,
    cues: List<TimelineCue>,
    elapsedMillis: Long
): Int? {
    if (phase != TimerPhase.MEDITATING) return null
    val elapsedMins = (elapsedMillis / 60_000L).toInt()
    return cues
        .filter { it.type != TimelineCueType.END_TRIPLE && it.minuteMark <= elapsedMins }
        .maxByOrNull { it.minuteMark }
        ?.minuteMark
}

internal fun isTimelineCueActive(
    cue: TimelineCue,
    activeCueMinuteMark: Int?
): Boolean = activeCueMinuteMark != null &&
    cue.type != TimelineCueType.END_TRIPLE &&
    cue.minuteMark == activeCueMinuteMark

internal fun isTimelineCuePassed(
    cue: TimelineCue,
    activeCueMinuteMark: Int?
): Boolean = activeCueMinuteMark != null &&
    cue.minuteMark < activeCueMinuteMark

@Composable
private fun TimelineCueChip(
    cue: TimelineCue,
    isActive: Boolean,
    isPassed: Boolean
) {
    val containerColor = when {
        isActive -> MaterialTheme.colorScheme.primaryContainer
        isPassed -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        else -> MaterialTheme.colorScheme.surface
    }
    val borderColor = if (isActive) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
    }
    val chipState = when {
        isActive -> "Active"
        isPassed -> "Passed"
        else -> "Upcoming"
    }

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier
            .widthIn(min = 112.dp, max = 180.dp)
            .testTag("timeline_cue_chip_${cue.minuteMark}")
            .semantics { stateDescription = chipState }
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = "%02d:00".format(cue.minuteMark),
                style = MaterialTheme.typography.labelSmall,
                color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = cue.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (cue.type == TimelineCueType.END_TRIPLE) {
                    "${cue.bellTone.displayName} (3x)"
                } else {
                    cue.bellTone.displayName
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SanctuaryPresetPickerSheet(
    presets: List<MeditationPreset>,
    selectedPresetId: Long,
    onSelectPreset: (Long) -> Unit,
    onStartQuickSit: (Int, BellTone, BellTone) -> Unit,
    onPreviewBell: (BellTone) -> Unit,
    onCreateCustom: () -> Unit,
    onDismiss: () -> Unit
) {
    var quickMinutes by remember { mutableIntStateOf(10) }
    var quickBell by remember { mutableStateOf(BellTone.DEEP_SINGING_BOWL) }
    var pickingQuickBell by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Select Meditation",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                TextButton(
                    onClick = onCreateCustom,
                    modifier = Modifier.testTag("sheet_create_preset_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Custom")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            presets.forEach { preset ->
                val isSelected = preset.id == selectedPresetId
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    },
                    border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp)
                        .testTag("picker_preset_${preset.id}")
                        .clickable { onSelectPreset(preset.id) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (preset.intervals.isEmpty()) {
                                    "${preset.totalMinutes} min · Start & End bells only"
                                } else {
                                    "${preset.totalMinutes} min · ${preset.intervals.size} intervals"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Filled.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Quick Simple Sit (Start & End Bells Only)
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Quick Sit (Start & End Bells Only)",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            FilledTonalIconButton(
                                onClick = { quickMinutes = (quickMinutes - 1).coerceAtLeast(1) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease minutes")
                            }
                            Text(
                                text = "$quickMinutes min",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.padding(horizontal = 12.dp)
                            )
                            FilledTonalIconButton(
                                onClick = { quickMinutes = (quickMinutes + 1).coerceAtMost(180) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase minutes")
                            }
                        }

                        TextButton(onClick = { pickingQuickBell = true }) {
                            Text(quickBell.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = { onStartQuickSit(quickMinutes, quickBell, quickBell) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("start_quick_sit_button")
                    ) {
                        Text("Start $quickMinutes-Min Silent Sit")
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }

    if (pickingQuickBell) {
        BellTonePickerSheet(
            title = "Quick Sit Bell Tone",
            selectedTone = quickBell,
            onSelectTone = { quickBell = it },
            onPreviewTone = onPreviewBell,
            onDismiss = { pickingQuickBell = false }
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
