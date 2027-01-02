package app.samar.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.samar.ui.icons.SamarIcons
import app.samar.ui.theme.HahoBrand
import app.samar.ui.theme.Samar
import app.samar.ui.theme.SamarShapes

enum class HahoButtonKind { Primary, Quiet, Outline, Danger }

/** Flat 52dp Haho cut-paper button. */
@Composable
fun HahoButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    kind: HahoButtonKind = HahoButtonKind.Primary,
    icon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 52.dp,
) {
    val c = Samar.colors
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
        kind == HahoButtonKind.Quiet -> Modifier.border(1.dp, c.lineControl, SamarShapes.card)
        kind == HahoButtonKind.Outline -> Modifier.border(1.5.dp, c.ink, SamarShapes.card)
        else -> Modifier
    }
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier
            .height(height)
            .clip(SamarShapes.card)
            .background(bg, SamarShapes.card)
            .then(borderMod)
            .clickable(interaction, ripple(color = fg), enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        }
        Text(
            text = text,
            style = Samar.type.button,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) {
            Icon(trailingIcon, contentDescription = null, tint = fg, modifier = Modifier.size(18.dp))
        }
    }
}

/** 44dp touch target icon button (plain or bordered circle). */
@Composable
fun HahoIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bordered: Boolean = false,
    enabled: Boolean = true,
) {
    val c = Samar.colors
    Box(
        modifier
            .size(44.dp)
            .clip(SamarShapes.pill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            if (bordered) {
                Modifier
                    .size(40.dp)
                    .background(c.surface, SamarShapes.pill)
                    .border(1.dp, c.lineControl, SamarShapes.pill)
            } else {
                Modifier.size(40.dp)
            },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) c.ink else c.inkMuted.copy(alpha = 0.45f),
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

/**
 * Compact pill button / toggle chip for Editor tool strips and Recent filters.
 * @param selected null for a plain action; true or false for a toggle or one of several choices.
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
    val c = Samar.colors
    val on = selected == true
    val bg = when {
        plain -> Color.Transparent
        on && c.isDark -> c.surfaceSunk
        on -> c.ink
        else -> c.surfaceRaised
    }
    val fg = when {
        !enabled -> c.inkMuted.copy(alpha = 0.45f)
        plain -> c.ink
        on && c.isDark -> HahoBrand.Lime
        on -> c.surface
        else -> c.ink
    }
    val borderColor = when {
        plain -> Color.Transparent
        on && c.isDark -> HahoBrand.Lime
        on -> c.ink
        else -> c.lineControl
    }
    Row(
        modifier
            .heightIn(min = 36.dp)
            .clip(SamarShapes.pill)
            .background(bg, SamarShapes.pill)
            .then(if (!plain) Modifier.border(if (on) 2.dp else 1.dp, borderColor, SamarShapes.pill) else Modifier)
            .clickable(enabled = enabled, role = role, onClick = onClick)
            .semantics { if (selected != null) this.selected = selected }
            .padding(horizontal = if (plain) 10.dp else 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = fg, modifier = Modifier.size(16.dp))
        }
        Text(text, style = Samar.type.buttonSmall.copy(fontSize = Samar.type.caption.fontSize), color = fg, maxLines = 1)
    }
}

/** Flat Haho segmented control: surface-sunk track, raised crisp active pill. */
@Composable
fun <T> HahoSegment(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    fillWidth: Boolean = true,
) {
    val c = Samar.colors
    Row(
        modifier
            .then(if (fillWidth) Modifier.fillMaxWidth() else Modifier)
            .clip(SamarShapes.pill)
            .background(c.surfaceSunk, SamarShapes.pill)
            .padding(3.dp)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        options.forEach { option ->
            val on = option == selected
            Box(
                Modifier
                    .then(if (fillWidth) Modifier.weight(1f) else Modifier)
                    .heightIn(min = 36.dp)
                    .clip(SamarShapes.pill)
                    .background(if (on) c.surfaceRaised else Color.Transparent, SamarShapes.pill)
                    .then(if (on) Modifier.border(1.dp, c.lineControl, SamarShapes.pill) else Modifier)
                    .selectable(selected = on, role = Role.Tab) { onSelect(option) }
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(option),
                    style = Samar.type.buttonSmall,
                    color = if (on) c.ink else c.inkMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

/** Haho rolling-circle switch (58×34dp). */
@Composable
fun HahoSwitch(checked: Boolean, modifier: Modifier = Modifier) {
    val c = Samar.colors
    val track by animateColorAsState(if (checked) c.action else HahoBrand.Wire, tween(180), label = "swTrack")
    val knob by animateColorAsState(if (checked) c.knobOn else HahoBrand.OffWhite, tween(180), label = "swKnob")
    val x by animateDpAsState(
        if (checked) 28.dp else 4.dp,
        spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "swX",
    )
    Box(
        modifier
            .size(width = 58.dp, height = 34.dp)
            .clip(CircleShape)
            .background(track, CircleShape),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = x)
                .size(26.dp)
                .background(knob, CircleShape),
        )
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
) {
    val c = Samar.colors
    Row(
        modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(title, style = Samar.type.uiStrong, color = c.ink)
            Text(description, style = Samar.type.caption, color = c.inkMuted)
        }
        Spacer(Modifier.width(12.dp))
        HahoSwitch(checked)
    }
}

/** Quiet "Healthy" status pill (Night/Deep with Lime check). */
@Composable
fun HahoStatusBadge(label: String, modifier: Modifier = Modifier) {
    val c = Samar.colors
    val bg = if (c.isDark) HahoBrand.Deep else HahoBrand.Night
    Row(
        modifier
            .clip(SamarShapes.pill)
            .background(bg, SamarShapes.pill)
            .padding(start = 8.dp, end = 12.dp, top = 5.dp, bottom = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(SamarIcons.Check, contentDescription = null, tint = HahoBrand.Lime, modifier = Modifier.size(14.dp))
        Text(label, style = Samar.type.caption, color = HahoBrand.OffWhite)
    }
}

/** Butter "Check" callout banner — always Night ink on Butter. */
@Composable
fun HahoCheckBanner(
    text: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null,
) {
    val c = Samar.colors
    Row(
        modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(c.butter, RoundedCornerShape(14.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(SamarIcons.Alert, contentDescription = null, tint = c.onButter, modifier = Modifier.size(18.dp))
        Text(text, style = Samar.type.caption, color = c.onButter, modifier = Modifier.weight(1f))
        if (action != null) action()
    }
}

/** Bottom-aligned Haho panel dialog (32dp corners, flat surface). */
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
    titleIsHeading: Boolean = false,
) {
    val c = Samar.colors
    Dialog(
        onDismissRequest = onOutside,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(Modifier.fillMaxWidth().padding(16.dp)) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(SamarShapes.panel)
                    .background(c.surface, SamarShapes.panel)
                    .border(1.dp, c.line, SamarShapes.panel)
                    .then(if (stacked) Modifier.verticalScroll(rememberScrollState()) else Modifier)
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    title,
                    style = Samar.type.title2,
                    color = c.ink,
                    modifier = if (titleIsHeading) Modifier.semantics { heading() } else Modifier,
                )
                Text(body, style = Samar.type.ui, color = c.inkMuted)
                val confirmKind = if (danger) HahoButtonKind.Danger else HahoButtonKind.Primary
                if (stacked) {
                    Column(
                        Modifier.fillMaxWidth().padding(top = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        HahoButton(confirmLabel, onConfirm, Modifier.fillMaxWidth(), kind = confirmKind)
                        HahoButton(dismissLabel, onDismiss, Modifier.fillMaxWidth(), kind = HahoButtonKind.Outline)
                    }
                } else Row(
                    Modifier.fillMaxWidth().padding(top = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        kind = confirmKind,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

/** Floating Night toast with Lime check and optional action button. */
@Composable
fun HahoToast(
    message: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(SamarShapes.card)
            .background(HahoBrand.Night, SamarShapes.card)
            .border(1.5.dp, HahoBrand.OffWhite.copy(alpha = 0.25f), SamarShapes.card)
            .padding(start = 16.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(SamarIcons.Check, contentDescription = null, tint = HahoBrand.Lime, modifier = Modifier.size(18.dp))
        Text(message, style = Samar.type.uiStrong, color = HahoBrand.OffWhite, modifier = Modifier.weight(1f))
        if (actionLabel != null && onAction != null) {
            Box(
                Modifier
                    .heightIn(min = 40.dp)
                    .clip(SamarShapes.pill)
                    .clickable(role = Role.Button, onClick = onAction)
                    .padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(actionLabel, style = Samar.type.buttonSmall, color = HahoBrand.Lime)
            }
        }
    }
}
