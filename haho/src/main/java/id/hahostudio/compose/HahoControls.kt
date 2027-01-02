package id.hahostudio.compose

import android.animation.ValueAnimator
import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

enum class HahoButtonKind { Primary, Quiet, Outline, Danger }

@Composable
internal fun rememberAnimationsEnabled(): Boolean {
    val override = LocalHahoReduceMotion.current
    if (override != null) return !override
    val context = LocalContext.current
    val scale = runCatching {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f)
    }.getOrDefault(1f)
    val systemEnabled = runCatching { ValueAnimator.areAnimatorsEnabled() }.getOrDefault(true)
    return scale > 0f && systemEnabled
}

/** Flat Haho cut-paper button (48dp minimum height from [Haho.sizes.control], grows with large text). */
@Composable
fun HahoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: HahoButtonKind = HahoButtonKind.Primary,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val sizes = Haho.sizes
    val bg = when {
        !enabled -> c.surfaceSunk
        kind == HahoButtonKind.Primary -> c.action
        kind == HahoButtonKind.Quiet -> c.surface
        kind == HahoButtonKind.Outline -> Color.Transparent
        else -> c.coral
    }
    val fg = when {
        !enabled -> c.inkMuted
        kind == HahoButtonKind.Primary -> c.onAction
        kind == HahoButtonKind.Danger -> c.onCoral
        else -> c.ink
    }
    val borderMod = when {
        !enabled -> Modifier
        kind == HahoButtonKind.Quiet -> Modifier.border(1.dp, c.lineControl, shapes.card)
        kind == HahoButtonKind.Outline -> Modifier.border(1.5.dp, c.ink, shapes.card)
        else -> Modifier
    }
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .heightIn(min = sizes.control)
            .defaultMinSize(minWidth = sizes.target)
            .clip(shapes.card)
            .background(bg, shapes.card)
            .then(borderMod)
            .clickable(interaction, ripple(color = fg), enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(sizes.icon))
        }
        Text(
            text = text,
            style = Haho.type.button,
            color = fg,
            textAlign = TextAlign.Center,
        )
        if (trailingIcon != null) {
            Icon(trailingIcon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        }
    }
}

/** 48dp touch-target icon button (plain or bordered 40dp visible circle). */
@Composable
fun HahoIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bordered: Boolean = false,
    enabled: Boolean = true,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val sizes = Haho.sizes
    val circleMod = when {
        !enabled && bordered -> Modifier
            .size(40.dp)
            .background(c.surfaceSunk, shapes.pill)
        bordered -> Modifier
            .size(40.dp)
            .background(c.surface, shapes.pill)
            .border(1.dp, c.lineControl, shapes.pill)
        else -> Modifier.size(40.dp)
    }
    Box(
        modifier
            .defaultMinSize(minWidth = sizes.target, minHeight = sizes.target)
            .clip(shapes.pill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(circleMod, contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) c.ink else c.inkMuted,
                modifier = Modifier.size(sizes.icon),
            )
        }
    }
}

/**
 * Compact pill button / toggle chip with a 48dp minimum touch target.
 * Matches latest Samar API: [selected] is null for a plain action, true/false for a toggle or choice.
 */
@Composable
fun HahoPillButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    selected: Boolean? = null,
    plain: Boolean = false,
    enabled: Boolean = true,
    icon: ImageVector? = null,
    role: Role = Role.Button,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val sizes = Haho.sizes
    val on = selected == true
    val bg = when {
        plain -> Color.Transparent
        !enabled -> c.surfaceSunk
        on && c.isDark -> c.surfaceSunk
        on -> c.ink
        else -> c.surfaceRaised
    }
    val fg = when {
        !enabled -> c.inkMuted
        plain -> c.ink
        on && c.isDark -> c.lime
        on -> c.surface
        else -> c.ink
    }
    val borderColor = when {
        plain || !enabled -> Color.Transparent
        on && c.isDark -> c.lime
        on -> c.ink
        else -> c.lineControl
    }
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier
            .defaultMinSize(minWidth = sizes.target, minHeight = sizes.target)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = role,
                onClick = onClick,
            )
            .semantics(mergeDescendants = true) {
                if (selected != null) this.selected = selected
            },
        contentAlignment = Alignment.Center,
    ) {
        Row(
            Modifier
                .heightIn(min = 36.dp)
                .clip(shapes.pill)
                .background(bg, shapes.pill)
                .then(
                    if (!plain && enabled) {
                        Modifier.border(if (on) 2.dp else 1.dp, borderColor, shapes.pill)
                    } else {
                        Modifier
                    },
                )
                .indication(interaction, ripple(color = fg))
                .padding(horizontal = if (plain) 10.dp else 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
        ) {
            if (icon != null) {
                Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
            }
            Text(
                text = text,
                style = Haho.type.buttonSmall.copy(fontSize = Haho.type.caption.fontSize),
                color = fg,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/**
 * Flat Haho segmented control: surface-sunk track, raised active pill.
 * Never breaks a word: when any label does not fit on one line in its slot, all options stack
 * vertically, full width, inside a panel-cornered track while preserving TalkBack order.
 */
@Composable
fun <T> HahoSegment(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = true,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val sizes = Haho.sizes
    val style = Haho.type.buttonSmall
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val labels = options.map(label)

    BoxWithConstraints(
        modifier.then(if (fillWidth) Modifier.fillMaxWidth() else Modifier),
    ) {
        val labelWidthsDp = labels.map { text ->
            with(density) {
                textMeasurer.measure(
                    text = text,
                    style = style,
                    maxLines = 1,
                    softWrap = false,
                ).size.width.toDp()
            }
        }
        val horizontalChrome = 26.dp // 12dp * 2 padding + 1dp * 2 border
        val fitsRow = if (options.isEmpty()) {
            true
        } else if (fillWidth) {
            val totalGap = 6.dp + 2.dp * (options.size - 1)
            val slotWidth = (maxWidth - totalGap) / options.size
            labelWidthsDp.all { it + horizontalChrome <= slotWidth }
        } else {
            val neededWidth = 6.dp + 2.dp * (options.size - 1) +
                labelWidthsDp.fold(0.dp) { acc, w -> acc + maxOf(sizes.target, w + horizontalChrome) }
            neededWidth <= maxWidth
        }

        if (fitsRow) {
            Row(
                Modifier
                    .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                    .height(IntrinsicSize.Min)
                    .drawBehind {
                        val vInset = 3.dp.toPx()
                        val trackHeight = (size.height - vInset * 2f).coerceAtLeast(0f)
                        drawRoundRect(
                            color = c.surfaceSunk,
                            topLeft = Offset(0f, vInset),
                            size = Size(size.width, trackHeight),
                            cornerRadius = CornerRadius(trackHeight / 2f, trackHeight / 2f),
                        )
                    }
                    .padding(horizontal = 3.dp)
                    .selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEachIndexed { index, option ->
                    val on = option == selected
                    Box(
                        Modifier
                            .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                            .fillMaxHeight()
                            .defaultMinSize(minWidth = sizes.target, minHeight = sizes.target)
                            .selectable(selected = on, role = Role.Tab) { onSelect(option) }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
                                .heightIn(min = 36.dp)
                                .clip(shapes.pill)
                                .background(if (on) c.surfaceRaised else Color.Transparent, shapes.pill)
                                .then(if (on) Modifier.border(1.dp, c.lineControl, shapes.pill) else Modifier)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = labels[index],
                                style = style,
                                color = if (on) c.ink else c.inkMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(shapes.panel)
                    .background(c.surfaceSunk, shapes.panel)
                    .padding(8.dp)
                    .selectableGroup(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                options.forEachIndexed { index, option ->
                    val on = option == selected
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = sizes.target)
                            .clip(shapes.card)
                            .background(if (on) c.surfaceRaised else Color.Transparent, shapes.card)
                            .then(if (on) Modifier.border(1.dp, c.lineControl, shapes.card) else Modifier)
                            .selectable(selected = on, role = Role.Tab) { onSelect(option) }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = labels[index],
                            style = style,
                            color = if (on) c.ink else c.inkMuted,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

/**
 * Haho rolling-circle switch (visible 58×34dp track).
 * Pass [onCheckedChange] for standalone interactive use (48dp touch area + Role.Switch).
 * When animations are disabled on the device, the knob stands at its end position immediately.
 */
@Composable
fun HahoSwitch(
    checked: Boolean,
    modifier: Modifier = Modifier,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    enabled: Boolean = true,
) {
    val c = Haho.colors
    val sizes = Haho.sizes
    val animate = rememberAnimationsEnabled()
    val targetTrack = when {
        !enabled -> c.surfaceSunk
        checked -> c.action
        else -> c.wire
    }
    val targetKnob = when {
        !enabled -> c.inkMuted
        checked -> c.knobOn
        else -> c.offWhite
    }
    val targetX = if (checked) 28.dp else 4.dp

    val track: Color
    val knob: Color
    val x: Dp
    if (animate) {
        val animTrack by animateColorAsState(targetTrack, tween(HahoMotion.timeQuickMs), label = "swTrack")
        val animKnob by animateColorAsState(targetKnob, tween(HahoMotion.timeQuickMs), label = "swKnob")
        val animX by animateDpAsState(
            targetX,
            spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
            label = "swX",
        )
        track = animTrack
        knob = animKnob
        x = animX
    } else {
        track = targetTrack
        knob = targetKnob
        x = targetX
    }

    val containerMod = if (onCheckedChange != null) {
        modifier
            .defaultMinSize(minWidth = 58.dp, minHeight = sizes.target)
            .toggleable(
                value = checked,
                enabled = enabled,
                role = Role.Switch,
                onValueChange = onCheckedChange,
            )
    } else {
        modifier
    }

    Box(containerMod, contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size(width = 58.dp, height = 34.dp)
                .clip(CircleShape)
                .background(track, CircleShape)
                .then(if (!enabled) Modifier.border(1.dp, c.line, CircleShape) else Modifier),
            contentAlignment = Alignment.CenterStart,
        ) {
            Box(
                Modifier
                    .offset(x = x)
                    .size(26.dp)
                    .background(knob, CircleShape)
                    .testTag("haho_switch_knob"),
            )
        }
    }
}

/** Label, description, and rolling Haho switch — whole row is a single accessible target. */
@Composable
fun HahoSettingRow(
    title: String,
    description: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = Haho.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Haho.type.uiStrong, color = if (enabled) c.ink else c.inkMuted)
            Text(description, style = Haho.type.caption, color = c.inkMuted)
        }
        Spacer(Modifier.width(12.dp))
        HahoSwitch(checked = checked, enabled = enabled)
    }
}

/** Quiet "Healthy" status pill (Night/Deep with bright theme accent check). */
@Composable
fun HahoStatusBadge(label: String, modifier: Modifier = Modifier) {
    val c = Haho.colors
    val bg = if (c.isDark) c.deep else c.night
    Row(
        modifier
            .clip(Haho.shapes.pill)
            .background(bg, Haho.shapes.pill)
            .padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(HahoIcons.Check, contentDescription = null, tint = c.lime, modifier = Modifier.size(14.dp))
        Text(label, style = Haho.type.caption, color = c.offWhite)
    }
}

/**
 * Butter "Check" callout banner — always onButter ink on butter, with `Haho.shapes.inner` (16dp) corners.
 * Set [announce] to true to announce changes politely via TalkBack.
 */
@Composable
fun HahoCheckBanner(
    text: String,
    modifier: Modifier = Modifier,
    announce: Boolean = false,
    action: (@Composable () -> Unit)? = null,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    Row(
        modifier
            .fillMaxWidth()
            .then(if (announce) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
            .clip(shapes.inner)
            .background(c.butter, shapes.inner)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(HahoIcons.Alert, contentDescription = null, tint = c.onButter, modifier = Modifier.size(18.dp))
        Text(text, style = Haho.type.caption, color = c.onButter, modifier = Modifier.weight(1f))
        if (action != null) action()
    }
}

/**
 * Surface card used inside [HahoDialog], exposed so catalogues and tests can render it inline.
 * When either button label does not fit on one line, buttons stack vertically with the main action first.
 */
@Composable
fun HahoDialogCard(
    title: String,
    body: String,
    dismissLabel: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    danger: Boolean = false,
    stacked: Boolean = false,
    confirmEnabled: Boolean = true,
    content: (@Composable () -> Unit)? = null,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val buttonStyle = Haho.type.button
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current

    Column(
        modifier
            .fillMaxWidth()
            .clip(shapes.panel)
            .background(c.surface, shapes.panel)
            .border(1.dp, c.line, shapes.panel)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            title,
            style = Haho.type.title2,
            color = c.ink,
            modifier = Modifier.semantics { heading() },
        )
        Text(body, style = Haho.type.ui, color = c.inkMuted)
        if (content != null) {
            content()
        }
        BoxWithConstraints(Modifier.fillMaxWidth().padding(top = 6.dp)) {
            val dismissWidth = with(density) {
                textMeasurer.measure(dismissLabel, buttonStyle, maxLines = 1, softWrap = false).size.width.toDp()
            }
            val confirmWidth = with(density) {
                textMeasurer.measure(confirmLabel, buttonStyle, maxLines = 1, softWrap = false).size.width.toDp()
            }
            val rowGap = 8.dp
            val available = (maxWidth - rowGap).coerceAtLeast(0.dp)
            val buttonPadding = 40.dp // 18dp * 2 + border allowance
            val fitsRow = !stacked &&
                dismissWidth + buttonPadding <= available * (1.1f / 2.1f) &&
                confirmWidth + buttonPadding <= available * (1.0f / 2.1f)

            if (fitsRow) {
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(rowGap),
                ) {
                    HahoButton(
                        text = dismissLabel,
                        onClick = onDismiss,
                        kind = HahoButtonKind.Outline,
                        modifier = Modifier.weight(1.1f),
                    )
                    HahoButton(
                        text = confirmLabel,
                        onClick = onConfirm,
                        kind = if (danger) HahoButtonKind.Danger else HahoButtonKind.Primary,
                        enabled = confirmEnabled,
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
                Column(
                    Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HahoButton(
                        text = confirmLabel,
                        onClick = onConfirm,
                        kind = if (danger) HahoButtonKind.Danger else HahoButtonKind.Primary,
                        enabled = confirmEnabled,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    HahoButton(
                        text = dismissLabel,
                        onClick = onDismiss,
                        kind = HahoButtonKind.Outline,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Haho panel dialog (32dp corners, flat surface). */
@Composable
fun HahoDialog(
    title: String,
    body: String,
    dismissLabel: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
    danger: Boolean = false,
    /** Back and taps outside. Pass it when the dismiss button does more than close. */
    onOutside: () -> Unit = onDismiss,
    /** Full-width buttons under each other, main one first, for long labels. */
    stacked: Boolean = false,
    confirmEnabled: Boolean = true,
    content: (@Composable () -> Unit)? = null,
) {
    Dialog(
        onDismissRequest = onOutside,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxWidth().padding(16.dp)) {
            HahoDialogCard(
                title = title,
                body = body,
                dismissLabel = dismissLabel,
                confirmLabel = confirmLabel,
                onDismiss = onDismiss,
                onConfirm = onConfirm,
                danger = danger,
                stacked = stacked,
                confirmEnabled = confirmEnabled,
                content = content,
            )
        }
    }
}

/** Floating Night toast with theme bright accent check, 2dp solid offWhite border, and polite live region. */
@Composable
fun HahoToast(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val sizes = Haho.sizes
    Row(
        modifier
            .fillMaxWidth()
            .semantics { liveRegion = LiveRegionMode.Polite }
            .clip(shapes.card)
            .background(c.night, shapes.card)
            .border(2.dp, c.offWhite, shapes.card)
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(HahoIcons.Check, contentDescription = null, tint = c.lime, modifier = Modifier.size(18.dp))
        Text(message, style = Haho.type.uiStrong, color = c.offWhite, modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) {
            Box(
                Modifier
                    .defaultMinSize(minWidth = sizes.target, minHeight = sizes.target)
                    .clip(shapes.pill)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(actionLabel, style = Haho.type.buttonSmall, color = c.lime, textAlign = TextAlign.Center)
            }
        }
    }
}
