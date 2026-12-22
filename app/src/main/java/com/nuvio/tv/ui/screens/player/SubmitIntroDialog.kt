@file:OptIn(ExperimentalTvMaterial3Api::class)

package com.nuvio.tv.ui.screens.player

import com.nuvio.tv.ui.theme.NuvioTheme

import android.view.KeyEvent
import android.view.WindowManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.outlined.PlayCircleOutline
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogWindowProvider
import androidx.tv.material3.Border
import androidx.tv.material3.Card
import androidx.tv.material3.CardDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.Text
import com.nuvio.tv.R
import com.nuvio.tv.ui.components.LoadingIndicator

private val SUBMIT_INTRO_SEGMENT_TYPES = listOf("intro", "recap", "outro")

/**
 * IntroDB timestamp submission dialog (ported from NuvioMobile's SubmitIntroDialog).
 * Segment-type selector + editable MM:SS start/end fields with Capture buttons, and
 * a visible Sending/Failed status (improvement over mobile). Hosted as a window Dialog
 * like SpeedSelectionDialog — the trigger lives in the player's expanding "more" row.
 */
@Composable
internal fun SubmitIntroDialog(
    status: SubmitIntroStatus,
    draft: SubmitIntroDraft,
    onDraftChange: (SubmitIntroDraft) -> Unit,
    currentPositionSec: () -> Double,
    onSubmit: (segmentType: String, startSec: Double, endSec: Double) -> Unit,
    onDismiss: () -> Unit,
    brightness: Float = 1f
) {
    // The draft lives in the player's UI state (mobile parity): close/cancel keeps it and
    // only a successful submit resets it. The host drops the dialog from composition on
    // dismiss, so every reopen restores these values. Mobile defaults: intro, "00:00"/"00:00".
    val segmentType = draft.segmentType
    val startStr = draft.startStr
    val endStr = draft.endStr

    val startSec = parseTimeToSeconds(startStr)
    val endSec = parseTimeToSeconds(endStr)
    // Submit only valid when both fields parse and end is after start (mobile parity,
    // no client-side length validation beyond that).
    val timesValid = startSec != null && endSec != null && endSec > startSec
    val sending = status == SubmitIntroStatus.Sending

    val segmentFocusRequesters = remember { SUBMIT_INTRO_SEGMENT_TYPES.map { FocusRequester() } }
    // Initial focus on the selected segment-type card (speed-dialog technique).
    LaunchedEffect(Unit) {
        val focusIndex = SUBMIT_INTRO_SEGMENT_TYPES.indexOf(draft.segmentType).coerceAtLeast(0)
        runCatching { segmentFocusRequesters[focusIndex].requestFocus() }
    }

    Dialog(onDismissRequest = onDismiss) {
        // Dialog windows do not inherit the activity's soft-input mode; the unspecified default
        // lets the system clip the window around the leanback keyboard. Pan scrolls the whole
        // dialog so the focused field sits above it, and restores it when the keyboard closes.
        val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            dialogWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
        }
        // The dialog is its own window, so the player's controls dim does not reach it;
        // re-apply the brightness modifier here (see SpeedSelectionDialog). The leanback
        // keyboard covers too much of a TV screen for the dialog to lift above it, so
        // keep the system pan and rely on the 44dp field min-height for glyph room.
        Box(
            modifier = Modifier
                .playerControlsBrightness(brightness)
                .width(520.dp)
                .heightIn(max = 560.dp)
                .clip(RoundedCornerShape(NuvioTheme.radii.xl))
                .background(NuvioTheme.colors.BackgroundElevated)
        ) {
            Column(
                modifier = Modifier.padding(NuvioTheme.spacing.xl)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.submit_intro_title),
                        style = MaterialTheme.typography.headlineSmall,
                        color = NuvioTheme.colors.TextPrimary
                    )
                    DialogButton(
                        text = stringResource(R.string.action_close),
                        onClick = onDismiss,
                        isPrimary = false
                    )
                }

                Text(
                    text = stringResource(R.string.submit_intro_segment_type_label),
                    style = MaterialTheme.typography.labelMedium,
                    color = NuvioTheme.colors.TextSecondary,
                    modifier = Modifier.padding(top = NuvioTheme.spacing.md, bottom = NuvioTheme.spacing.sm)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm)) {
                    SUBMIT_INTRO_SEGMENT_TYPES.forEachIndexed { index, type ->
                        SegmentTypeCard(
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(segmentFocusRequesters[index]),
                            type = type,
                            selected = type == segmentType,
                            onClick = { onDraftChange(draft.copy(segmentType = type)) }
                        )
                    }
                }

                SubmitIntroTimeField(
                    label = stringResource(R.string.submit_intro_start_time_label),
                    value = startStr,
                    onValueChange = { onDraftChange(draft.copy(startStr = it)) },
                    onCapture = { onDraftChange(draft.copy(startStr = formatSecondsToMMSS(currentPositionSec()))) }
                )
                SubmitIntroTimeField(
                    label = stringResource(R.string.submit_intro_end_time_label),
                    value = endStr,
                    onValueChange = { onDraftChange(draft.copy(endStr = it)) },
                    onCapture = { onDraftChange(draft.copy(endStr = formatSecondsToMMSS(currentPositionSec()))) }
                )

                if (status == SubmitIntroStatus.Failed) {
                    Text(
                        text = stringResource(R.string.submit_intro_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFF8A80),
                        modifier = Modifier
                            .padding(top = NuvioTheme.spacing.sm)
                            .semantics { liveRegion = LiveRegionMode.Polite }
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = NuvioTheme.spacing.lg),
                    horizontalArrangement = Arrangement.spacedBy(
                        NuvioTheme.spacing.md,
                        Alignment.End
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (sending) {
                        // The player's existing loading indicator convention
                        // (see PlayerBufferingIndicator).
                        LoadingIndicator(modifier = Modifier.size(NuvioTheme.spacing.xxxl))
                    }
                    DialogButton(
                        text = stringResource(R.string.action_cancel),
                        onClick = onDismiss,
                        isPrimary = false,
                        enabled = !sending
                    )
                    DialogButton(
                        text = stringResource(R.string.submit_intro_button_submit),
                        onClick = {
                            val start = startSec
                            val end = endSec
                            if (start != null && end != null && end > start) {
                                onSubmit(segmentType, start, end)
                            }
                        },
                        isPrimary = true,
                        enabled = !sending && timesValid,
                        leadingIcon = Icons.AutoMirrored.Rounded.Send
                    )
                }
            }
        }
    }
}

/** One Intro/Recap/Outro selector card; tokens match DialogButton (primary when selected). */
@Composable
private fun SegmentTypeCard(
    modifier: Modifier = Modifier,
    type: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Card(
        onClick = onClick,
        modifier = modifier,
        colors = CardDefaults.colors(
            containerColor = if (selected) {
                NuvioTheme.colors.Secondary
            } else {
                NuvioTheme.colors.BackgroundCard
            },
            focusedContainerColor = if (selected) {
                NuvioTheme.colors.SecondaryVariant
            } else {
                NuvioTheme.colors.FocusBackground
            },
            contentColor = if (selected) NuvioTheme.colors.OnSecondary else NuvioTheme.colors.TextSecondary,
            focusedContentColor = if (selected) NuvioTheme.colors.OnSecondaryVariant else NuvioTheme.colors.Primary
        ),
        border = CardDefaults.border(
            border = Border(
                border = BorderStroke(NuvioTheme.spacing.hairline, Color.Transparent),
                shape = RoundedCornerShape(NuvioTheme.radii.sm)
            ),
            focusedBorder = Border(
                border = if (selected) {
                    BorderStroke(NuvioTheme.spacing.xxs, NuvioTheme.colors.SecondaryVariant)
                } else {
                    NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs)
                },
                shape = RoundedCornerShape(NuvioTheme.radii.sm)
            )
        ),
        shape = CardDefaults.shape(shape = RoundedCornerShape(NuvioTheme.radii.sm))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = NuvioTheme.spacing.md),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = when (type) {
                    "intro" -> Icons.Outlined.PlayCircleOutline
                    "recap" -> Icons.Filled.Replay
                    else -> Icons.Outlined.StopCircle
                },
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = stringResource(
                    when (type) {
                        "intro" -> R.string.submit_intro_segment_intro
                        "recap" -> R.string.submit_intro_segment_recap
                        else -> R.string.submit_intro_segment_outro
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(start = NuvioTheme.spacing.xs)
            )
        }
    }
}

/**
 * Label + MM:SS editable field, with the Capture and +30s/-30s nudge buttons on the
 * same row. The field reuses the settings key fields' D-pad-center typing
 * technique (see IntroDbSettingsScreen / MDBListSettingsScreen).
 */
@Composable
private fun SubmitIntroTimeField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    onCapture: () -> Unit
) {
    val inputFocusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    var isInputFocused by remember { mutableStateOf(false) }
    // Compose's Dialog wrapper resets the window's soft input mode to ADJUST_UNSPECIFIED
    // whenever the wrapper recomposes; re-assert pan when the field gains focus — right
    // before the keyboard opens — so the mode is always in force at the moment it matters.
    val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window

    Column(modifier = Modifier.fillMaxWidth().padding(top = NuvioTheme.spacing.md)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = NuvioTheme.colors.TextSecondary,
            modifier = Modifier.padding(bottom = NuvioTheme.spacing.sm)
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(NuvioTheme.spacing.sm),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Card(
                onClick = { inputFocusRequester.requestFocus() },
                modifier = Modifier
                    .weight(1f, fill = false)
                    .onFocusChanged {
                        isInputFocused = it.isFocused || it.hasFocus
                        if (it.hasFocus) {
                            dialogWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_PAN)
                        }
                    },
                colors = CardDefaults.colors(
                    containerColor = NuvioTheme.colors.BackgroundElevated,
                    focusedContainerColor = NuvioTheme.colors.BackgroundElevated
                ),
                border = CardDefaults.border(
                    border = Border(
                        border = BorderStroke(NuvioTheme.spacing.hairline, NuvioTheme.colors.Border),
                        shape = RoundedCornerShape(10.dp)
                    ),
                    focusedBorder = Border(
                        border = NuvioTheme.focusRing.border(NuvioTheme.spacing.xxs),
                        shape = RoundedCornerShape(10.dp)
                    )
                ),
                shape = CardDefaults.shape(shape = RoundedCornerShape(10.dp)),
                scale = CardDefaults.scale(focusedScale = 1f)
            ) {
                Box(modifier = Modifier.widthIn(min = 88.dp, max = 120.dp).heightIn(min = 44.dp).padding(horizontal = 14.dp, vertical = NuvioTheme.spacing.md)) {
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(inputFocusRequester)
                            .onKeyEvent { event ->
                                event.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_DPAD_CENTER &&
                                    event.nativeKeyEvent.action == KeyEvent.ACTION_DOWN
                            },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { keyboardController?.hide() }),
                        textStyle = MaterialTheme.typography.bodyLarge.copy(
                            color = NuvioTheme.colors.TextPrimary,
                            textDirection = TextDirection.Content
                        ),
                        cursorBrush = SolidColor(
                            if (isInputFocused) NuvioTheme.colors.Primary else Color.Transparent
                        )
                    )
                }
            }
            DialogButton(
                text = stringResource(R.string.submit_intro_capture_button),
                onClick = onCapture,
                isPrimary = false,
                leadingIcon = Icons.Rounded.GpsFixed
            )
            DialogButton(text = "+30s", onClick = { nudgeTimeValue(value, 30)?.let { onValueChange(it) } }, isPrimary = false)
            DialogButton(text = "-30s", onClick = { nudgeTimeValue(value, -30)?.let { onValueChange(it) } }, isPrimary = false)
        }
    }
}
