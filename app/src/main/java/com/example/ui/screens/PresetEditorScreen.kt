package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BellTone
import com.example.model.TimelineCueType
import com.example.ui.components.BellTonePickerSheet
import com.example.ui.theme.LocalZenColors
import com.example.ui.viewmodel.EditableInterval
import com.example.ui.viewmodel.PresetEditorState

private sealed interface BellPickerTarget {
    data object StartBell : BellPickerTarget
    data object EndBell : BellPickerTarget
    data class IntervalBell(val localKey: Long, val intervalTitle: String) : BellPickerTarget
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PresetEditorScreen(
    state: PresetEditorState,
    onBack: () -> Unit,
    onUpdateName: (String) -> Unit,
    onUpdateTotalMinutes: (String) -> Unit,
    onSelectTotalPreset: (Int) -> Unit,
    onUpdateSettleSeconds: (Int) -> Unit,
    onUpdateStartBell: (BellTone) -> Unit,
    onUpdateEndBell: (BellTone) -> Unit,
    onSetUseCustomIntervals: (Boolean) -> Unit,
    onAddInterval: () -> Unit,
    onUpdateIntervalTitle: (Long, String) -> Unit,
    onUpdateIntervalDuration: (Long, String) -> Unit,
    onUpdateIntervalBell: (Long, BellTone) -> Unit,
    onMoveInterval: (Int, Int) -> Unit,
    onRemoveInterval: (Long) -> Unit,
    onMatchTotalToIntervals: () -> Unit,
    onFillRemainingWithStillness: () -> Unit,
    onPreviewBell: (BellTone) -> Unit,
    onSave: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler { onBack() }

    val zenColors = LocalZenColors.current
    var bellPickerTarget by remember { mutableStateOf<BellPickerTarget?>(null) }
    val previewCues = remember(state) { state.toPreviewCues() }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (state.editingPresetId == 0L) "New Meditation" else "Edit Meditation",
                        style = MaterialTheme.typography.headlineMedium
                    )
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    Button(
                        onClick = onSave,
                        enabled = !state.isSaving,
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 8.dp),
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("save_preset_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Save")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(zenColors.washiGradientTop, zenColors.washiGradientBottom)
                    )
                )
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                state.validationError?.let { errorMsg ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                    ) {
                        Text(
                            text = errorMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp)
                        )
                    }
                }

                // 1. Name
                OutlinedTextField(
                    value = state.name,
                    onValueChange = onUpdateName,
                    label = { Text("Meditation Name") },
                    placeholder = { Text("e.g., Morning Shamatha") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("preset_name_input")
                )

                // 2. Total Duration
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Total Duration",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            FilledTonalIconButton(
                                onClick = {
                                    val next = (state.parsedTotalMinutes - 1).coerceAtLeast(1)
                                    onSelectTotalPreset(next)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease total minutes")
                            }

                            OutlinedTextField(
                                value = state.totalMinutesInput,
                                onValueChange = onUpdateTotalMinutes,
                                suffix = { Text("min") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier
                                    .width(120.dp)
                                    .testTag("total_minutes_input")
                            )

                            FilledTonalIconButton(
                                onClick = {
                                    val next = (state.parsedTotalMinutes + 1).coerceAtMost(360)
                                    onSelectTotalPreset(next)
                                },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase total minutes")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(10, 15, 20, 24, 30, 45).forEach { mins ->
                                FilterChip(
                                    selected = state.totalMinutesInput.toIntOrNull() == mins,
                                    onClick = { onSelectTotalPreset(mins) },
                                    label = { Text("${mins}m") }
                                )
                            }
                        }
                    }
                }

                // 3. Settle-in Countdown & Opening/Closing Bells
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Settle-In Countdown",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Time to sit comfortably before the opening bell rings.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(0 to "Off", 5 to "5s", 10 to "10s", 15 to "15s").forEach { (sec, label) ->
                                FilterChip(
                                    selected = state.settleInSeconds == sec,
                                    onClick = { onUpdateSettleSeconds(sec) },
                                    label = { Text(label) }
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        BellSelectorRow(
                            label = "Opening Bell (00:00)",
                            tone = state.startBellTone,
                            onPick = { bellPickerTarget = BellPickerTarget.StartBell },
                            onPreview = { onPreviewBell(state.startBellTone) },
                            testTag = "start_bell_selector"
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        BellSelectorRow(
                            label = "Closing Bell (Rings 3x at end)",
                            tone = state.endBellTone,
                            onPick = { bellPickerTarget = BellPickerTarget.EndBell },
                            onPreview = { onPreviewBell(state.endBellTone) },
                            testTag = "end_bell_selector"
                        )
                    }
                }

                // 4. Interval Mode Toggle
                Column {
                    Text(
                        text = "Interval Bells",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = !state.useCustomIntervals,
                            onClick = { onSetUseCustomIntervals(false) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            modifier = Modifier.testTag("mode_bells_only")
                        ) {
                            Text("Start & End Only", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        SegmentedButton(
                            selected = state.useCustomIntervals,
                            onClick = { onSetUseCustomIntervals(true) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            modifier = Modifier.testTag("mode_custom_intervals")
                        ) {
                            Text("Custom Intervals", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // 5. Custom Intervals Editor
                if (state.useCustomIntervals) {
                    var cumulativeMinute = 0
                    state.intervals.forEachIndexed { index, interval ->
                        val dur = (interval.durationInput.toIntOrNull() ?: 1).coerceAtLeast(1)
                        val startMinute = cumulativeMinute
                        cumulativeMinute += dur

                        IntervalItemEditorCard(
                            index = index,
                            totalCount = state.intervals.size,
                            startMinute = startMinute,
                            interval = interval,
                            usesOpeningBell = index == 0,
                            openingBellTone = state.startBellTone,
                            onTitleChange = { onUpdateIntervalTitle(interval.localKey, it) },
                            onDurationChange = { onUpdateIntervalDuration(interval.localKey, it) },
                            onPickBell = {
                                if (index == 0) {
                                    bellPickerTarget = BellPickerTarget.StartBell
                                } else {
                                    bellPickerTarget = BellPickerTarget.IntervalBell(
                                        localKey = interval.localKey,
                                        intervalTitle = interval.title.ifBlank { "Interval ${index + 1}" }
                                    )
                                }
                            },
                            onPreviewBell = {
                                onPreviewBell(if (index == 0) state.startBellTone else interval.bellTone)
                            },
                            onMoveUp = { onMoveInterval(index, -1) },
                            onMoveDown = { onMoveInterval(index, 1) },
                            onRemove = { onRemoveInterval(interval.localKey) }
                        )
                    }

                    OutlinedButton(
                        onClick = onAddInterval,
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("add_interval_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.cd_add_interval))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Add Interval")
                    }

                    if (state.exceedsTotal) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.1f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Intervals total ${state.assignedIntervalMinutes}m (> ${state.parsedTotalMinutes}m)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onMatchTotalToIntervals) {
                                    Text("Set Total ${state.assignedIntervalMinutes}m")
                                }
                            }
                        }
                    } else if (state.remainingMinutes > 0) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${state.remainingMinutes}m remaining before end bell becomes Open Stillness.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(onClick = onFillRemainingWithStillness) {
                                    Text("Add Stage")
                                }
                            }
                        }
                    }
                }

                // 6. Auto-Calculated Timeline Preview
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Auto-Calculated Bell Timeline",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        previewCues.forEach { cue ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.small,
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                                ) {
                                    Text(
                                        text = "%02d:00".format(cue.minuteMark),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = cue.label,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val bellLabel = if (cue.type == TimelineCueType.END_TRIPLE) {
                                        "${cue.bellTone.displayName} · 3 strikes"
                                    } else {
                                        "${cue.bellTone.displayName} · ${cue.durationMinutes} min"
                                    }
                                    Text(
                                        text = bellLabel,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    bellPickerTarget?.let { target ->
        val (title, currentTone) = when (target) {
            BellPickerTarget.StartBell -> "Opening Bell Tone" to state.startBellTone
            BellPickerTarget.EndBell -> "Closing Bell Tone (3x)" to state.endBellTone
            is BellPickerTarget.IntervalBell -> {
                val intervalTone = state.intervals.firstOrNull { it.localKey == target.localKey }?.bellTone
                    ?: BellTone.DEEP_SINGING_BOWL
                "Bell for ${target.intervalTitle}" to intervalTone
            }
        }
        BellTonePickerSheet(
            title = title,
            selectedTone = currentTone,
            onSelectTone = { chosen ->
                when (target) {
                    BellPickerTarget.StartBell -> onUpdateStartBell(chosen)
                    BellPickerTarget.EndBell -> onUpdateEndBell(chosen)
                    is BellPickerTarget.IntervalBell -> onUpdateIntervalBell(target.localKey, chosen)
                }
            },
            onPreviewTone = onPreviewBell,
            onDismiss = { bellPickerTarget = null }
        )
    }
}

@Composable
private fun BellSelectorRow(
    label: String,
    tone: BellTone,
    onPick: () -> Unit,
    onPreview: () -> Unit,
    testTag: String
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag)
            .clickable { onPick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Outlined.NotificationsActive,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = tone.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            IconButton(
                onClick = onPreview,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Outlined.VolumeUp,
                    contentDescription = stringResource(R.string.cd_preview_bell),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun IntervalItemEditorCard(
    index: Int,
    totalCount: Int,
    startMinute: Int,
    interval: EditableInterval,
    usesOpeningBell: Boolean,
    openingBellTone: BellTone,
    onTitleChange: (String) -> Unit,
    onDurationChange: (String) -> Unit,
    onPickBell: () -> Unit,
    onPreviewBell: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onRemove: () -> Unit
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("interval_editor_card_$index")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.75f)
                ) {
                    Text(
                        text = "Starts at %02d:00".format(startMinute),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = index > 0,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowUpward,
                            contentDescription = stringResource(R.string.cd_move_up)
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = index < totalCount - 1,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ArrowDownward,
                            contentDescription = stringResource(R.string.cd_move_down)
                        )
                    }
                    IconButton(
                        onClick = onRemove,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_remove_interval),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = interval.title,
                    onValueChange = onTitleChange,
                    label = { Text("Interval Name") },
                    placeholder = { Text("e.g., Shamatha Belly Focus") },
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("interval_title_input_$index")
                )

                OutlinedTextField(
                    value = interval.durationInput,
                    onValueChange = onDurationChange,
                    label = { Text("Min") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier
                        .width(84.dp)
                        .testTag("interval_duration_input_$index")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            BellSelectorRow(
                label = if (usesOpeningBell) "Bell at 00:00 (Opening Bell)" else "Bell at %02d:00".format(startMinute),
                tone = if (usesOpeningBell) openingBellTone else interval.bellTone,
                onPick = onPickBell,
                onPreview = onPreviewBell,
                testTag = "interval_bell_selector_$index"
            )
        }
    }
}
