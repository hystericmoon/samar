package id.hahostudio.compose

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

// ------------------------------------------------------------------ 1. HahoTopBar

/**
 * Quiet top bar on `ground`, minimum 56dp high, no bottom divider.
 * When the title does not fit on one line next to [actions], the actions go under it.
 * [backLabel] is needed with [onBack]. [titleContent] stands in for the title, for a logo; it must
 * support intrinsic measurement (so no `BoxWithConstraints` or lazy list inside).
 */
@Composable
fun HahoTopBar(
    title: String? = null,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    backLabel: String = "",
    windowInsets: WindowInsets = WindowInsets.statusBars,
    titleContent: (@Composable () -> Unit)? = null,
    actions: (@Composable RowScope.() -> Unit)? = null,
) {
    require(onBack == null || backLabel.isNotBlank()) { "HahoTopBar needs a backLabel when it has onBack" }
    val c = Haho.colors
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val titleStyle = Haho.type.screenTitle
    val subtitleStyle = Haho.type.caption

    Box(
        modifier
            .fillMaxWidth()
            .background(c.ground)
            .windowInsetsPadding(windowInsets)
            .heightIn(min = 56.dp)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        val backSlot: @Composable () -> Unit = {
            if (onBack != null) {
                HahoIconButton(
                    icon = HahoIcons.Back,
                    label = backLabel,
                    onClick = onBack,
                    modifier = Modifier.graphicsLayer { scaleX = if (isRtl) -1f else 1f },
                )
            }
        }
        val titleSlot: @Composable () -> Unit = {
            Box {
                when {
                    titleContent != null -> titleContent()
                    title != null -> Text(
                        text = title,
                        style = titleStyle,
                        color = c.ink,
                        modifier = Modifier.semantics { heading() },
                    )
                }
            }
            if (!subtitle.isNullOrEmpty()) {
                Text(text = subtitle, style = subtitleStyle, color = c.inkMuted)
            }
        }
        val actionSlot: @Composable () -> Unit = {
            if (actions != null) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
        Layout(contents = listOf(backSlot, titleSlot, actionSlot)) { (backs, titles, acts), constraints ->
            val width = constraints.maxWidth
            val loose = Constraints(maxWidth = width)
            val back = backs.firstOrNull()?.measure(loose)
            val start = back?.width ?: 8.dp.roundToPx()
            val action = acts.firstOrNull()?.measure(loose)
            val needed = titles.first().maxIntrinsicWidth(Constraints.Infinity)
            val stack = action != null && start + needed + action.width > width
            val beside = if (action != null && !stack) action.width else 0
            val words = titles.map {
                it.measure(Constraints(maxWidth = (width - start - beside).coerceAtLeast(0)))
            }
            val gap = 2.dp.roundToPx()
            val wordsHeight = words.sumOf { it.height } + gap * (words.size - 1)
            val rowHeight = maxOf(48.dp.roundToPx(), wordsHeight + 8.dp.roundToPx(), back?.height ?: 0, if (stack) 0 else action?.height ?: 0)
            val height = rowHeight + if (stack) action.height + 4.dp.roundToPx() else 0

            layout(width, height) {
                back?.placeRelative(0, (rowHeight - back.height) / 2)
                var y = (rowHeight - wordsHeight) / 2
                words.forEach {
                    it.placeRelative(start, y)
                    y += it.height + gap
                }
                if (stack) {
                    action.placeRelative(width - action.width - 8.dp.roundToPx(), rowHeight)
                } else {
                    action?.placeRelative(width - action.width, (rowHeight - action.height) / 2)
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 2. HahoDock

/**
 * Bottom action dock container: `surface`, 1dp top border in `line`, safe above keyboard and nav bar.
 */
@Composable
fun HahoDockFrame(
    modifier: Modifier = Modifier,
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Haho.colors
    Column(
        modifier
            .fillMaxWidth()
            .background(c.surface)
            .drawBehind {
                drawLine(
                    color = c.line,
                    start = Offset(0f, 0.5.dp.toPx()),
                    end = Offset(size.width, 0.5.dp.toPx()),
                    strokeWidth = 1.dp.toPx(),
                )
            }
            .navigationBarsPadding()
            .imePadding()
            .padding(top = 12.dp, start = 16.dp, end = 16.dp, bottom = 20.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (header != null) header()
        content()
    }
}

/**
 * Standard bottom action dock: secondary button left, primary button right taking remaining width.
 * When labels do not fit on one line, buttons stack full-width with **primary last** (near the thumb).
 */
@Composable
fun HahoDock(
    primaryLabel: String,
    onPrimary: () -> Unit,
    modifier: Modifier = Modifier,
    secondaryLabel: String? = null,
    onSecondary: (() -> Unit)? = null,
    primaryIcon: ImageVector? = null,
    secondaryIcon: ImageVector? = null,
    primaryEnabled: Boolean = true,
    secondaryEnabled: Boolean = true,
    primaryKind: HahoButtonKind = HahoButtonKind.Primary,
    header: (@Composable () -> Unit)? = null,
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val buttonStyle = Haho.type.button

    HahoDockFrame(modifier = modifier, header = header) {
        if (secondaryLabel == null || onSecondary == null) {
            HahoButton(
                text = primaryLabel,
                onClick = onPrimary,
                kind = primaryKind,
                icon = primaryIcon,
                enabled = primaryEnabled,
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val pWidth = with(density) {
                    textMeasurer.measure(primaryLabel, buttonStyle, maxLines = 1, softWrap = false).size.width.toDp()
                } + 36.dp + if (primaryIcon != null) 28.dp else 0.dp
                val sWidth = with(density) {
                    textMeasurer.measure(secondaryLabel, buttonStyle, maxLines = 1, softWrap = false).size.width.toDp()
                } + 36.dp + if (secondaryIcon != null) 28.dp else 0.dp
                val gap = 8.dp
                val fitsRow = pWidth + sWidth + gap <= maxWidth && density.fontScale < 1.8f

                if (fitsRow) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        HahoButton(
                            text = secondaryLabel,
                            onClick = onSecondary,
                            kind = HahoButtonKind.Outline,
                            icon = secondaryIcon,
                            enabled = secondaryEnabled,
                        )
                        HahoButton(
                            text = primaryLabel,
                            onClick = onPrimary,
                            kind = primaryKind,
                            icon = primaryIcon,
                            enabled = primaryEnabled,
                            modifier = Modifier.weight(1f),
                        )
                    }
                } else {
                    Column(
                        Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        HahoButton(
                            text = secondaryLabel,
                            onClick = onSecondary,
                            kind = HahoButtonKind.Outline,
                            icon = secondaryIcon,
                            enabled = secondaryEnabled,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        HahoButton(
                            text = primaryLabel,
                            onClick = onPrimary,
                            kind = primaryKind,
                            icon = primaryIcon,
                            enabled = primaryEnabled,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------ 3. HahoCard & HahoRow

/** Flat paper card: `surface`, 1dp `line` border, `shapes.card`, 16dp inside (8dp for a list), 12dp between. */
@Composable
fun HahoCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    contentPadding: PaddingValues = PaddingValues(16.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val clickMod = if (onClick != null) {
        Modifier.clickable(
            role = Role.Button,
            onClickLabel = onClickLabel,
            onClick = onClick,
        )
    } else Modifier
    Column(
        modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .background(c.surface, shapes.card)
            .border(1.dp, c.line, shapes.card)
            .then(clickMod)
            .padding(contentPadding),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

/** 56dp thumbnail container with 12dp corners for use inside [HahoRow]. */
@Composable
fun HahoRowThumb(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val c = Haho.colors
    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier
            .size(56.dp)
            .clip(shape)
            .background(c.surfaceSunk, shape),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * List row: min 64dp high, 8dp padding, 20dp corners, one merged press target.
 * At large text (`fontScale >= 1.5f`), [trailing] wraps underneath the words.
 */
@Composable
fun HahoRow(
    title: String,
    modifier: Modifier = Modifier,
    detail: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
    enabled: Boolean = true,
) {
    val c = Haho.colors
    val shape = RoundedCornerShape(20.dp)
    val wrapTrailing = trailing != null && LocalDensity.current.fontScale >= 1.5f
    val interaction = remember { MutableInteractionSource() }
    val clickMod = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interaction,
            indication = ripple(color = c.ink),
            enabled = enabled,
            role = Role.Button,
            onClickLabel = onClickLabel,
            onClick = onClick,
        )
    } else Modifier

    Column(
        modifier
            .fillMaxWidth()
            .heightIn(min = 64.dp)
            .clip(shape)
            .then(clickMod)
            .semantics(mergeDescendants = true) {
                if (!enabled) disabled()
            }
            .padding(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (leading != null) leading()
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = title,
                    style = Haho.type.body.copy(fontWeight = FontWeight.SemiBold),
                    color = if (enabled) c.ink else c.inkMuted,
                )
                if (!detail.isNullOrEmpty()) {
                    Text(
                        text = detail,
                        style = Haho.type.ui,
                        color = c.inkMuted,
                    )
                }
            }
            if (trailing != null && !wrapTrailing) trailing()
        }
        if (trailing != null && wrapTrailing) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .padding(start = if (leading != null) 68.dp else 0.dp),
            ) {
                trailing()
            }
        }
    }
}

// ------------------------------------------------------------------ 4. HahoTextField

/**
 * Flat cut-paper text field with label above, `surfaceRaised` box, polite live-region error,
 * and optional [trailingAction] slot.
 */
@Composable
fun HahoTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    help: String? = null,
    error: String? = null,
    enabled: Boolean = true,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    trailingAction: (@Composable () -> Unit)? = null,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    var focused by remember { mutableStateOf(false) }
    val hasError = !error.isNullOrEmpty()
    val bg = if (enabled) c.surfaceRaised else c.surfaceSunk
    val textColor = if (enabled) c.ink else c.inkMuted
    val borderMod = when {
        !enabled -> Modifier
        hasError -> Modifier.border(2.dp, c.coralMark, shapes.inner)
        focused -> Modifier.border(2.dp, c.ink, shapes.inner)
        else -> Modifier.border(1.dp, c.lineControl, shapes.inner)
    }

    Column(
        modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Label and help are drawn inside the field's decoration, so a screen reader reads them
        // once, together with the typed value.
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            singleLine = singleLine,
            minLines = minLines,
            maxLines = maxLines,
            textStyle = Haho.type.body.copy(color = textColor),
            cursorBrush = SolidColor(c.ink),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            visualTransformation = visualTransformation,
            modifier = Modifier
                .fillMaxWidth()
                .onFocusChanged { focused = it.isFocused }
                .semantics { if (hasError) this.error(error.orEmpty()) },
            decorationBox = { innerTextField ->
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = label,
                        style = Haho.type.ui.copy(fontWeight = FontWeight.SemiBold),
                        color = textColor,
                    )
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(shapes.inner)
                            .background(bg, shapes.inner)
                            .then(borderMod)
                            .padding(start = 14.dp, end = if (trailingAction != null) 4.dp else 14.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (value.isEmpty() && !placeholder.isNullOrEmpty()) {
                                Text(
                                    text = placeholder,
                                    style = Haho.type.body,
                                    color = c.inkMuted,
                                )
                            }
                            innerTextField()
                        }
                        if (trailingAction != null) trailingAction()
                    }
                    if (!hasError && !help.isNullOrEmpty()) {
                        Text(
                            text = help,
                            style = Haho.type.caption,
                            color = c.inkMuted,
                        )
                    }
                }
            },
        )
        if (hasError) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = HahoIcons.Alert,
                    contentDescription = null,
                    tint = c.coralText,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = error.orEmpty(),
                    style = Haho.type.caption,
                    color = c.coralText,
                    modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 5. HahoChoice & HahoChoiceGroup

/** Wrapping radio group with an accessible group name. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HahoChoiceGroup(
    name: String,
    modifier: Modifier = Modifier,
    horizontalGap: Dp = 8.dp,
    verticalGap: Dp = 8.dp,
    content: @Composable FlowRowScope.() -> Unit,
) {
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .selectableGroup()
            .semantics { contentDescription = name },
        horizontalArrangement = Arrangement.spacedBy(horizontalGap),
        verticalArrangement = Arrangement.spacedBy(verticalGap),
        content = content,
    )
}

/**
 * Pill radio choice (48dp high). Always reserves a 16dp check slot so toggling never shifts words.
 * Supports optional long press for saved presets.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HahoChoice(
    text: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val bg = when {
        !enabled -> c.surfaceSunk
        selected && c.isDark -> c.offWhite
        selected -> c.night
        else -> c.surfaceRaised
    }
    val fg = when {
        !enabled -> c.inkMuted
        selected && c.isDark -> c.night
        selected -> c.offWhite
        else -> c.ink
    }
    val borderMod = when {
        !enabled || selected -> Modifier
        else -> Modifier.border(1.dp, c.lineControl, shapes.pill)
    }

    Row(
        modifier
            .heightIn(min = 48.dp)
            .clip(shapes.pill)
            .background(bg, shapes.pill)
            .then(borderMod)
            .combinedClickable(
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onSelect,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClickLabel,
            )
            .semantics(mergeDescendants = true) {
                this.selected = selected
                role = Role.RadioButton
            }
            // The room for the check (16 and 6 of space) is kept in both states, so the width does not
            // change. Without a check, half of it goes to each side and the word stays in the middle.
            .padding(horizontal = if (selected) 14.dp else 25.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (selected) {
            Icon(
                imageVector = HahoIcons.Check,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(16.dp),
            )
        }
        Text(
            text = text,
            style = Haho.type.buttonSmall,
            color = fg,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Card radio choice (16dp corners) with title, one-line subtitle (or [disabledReason]),
 * and check icon pinned at the top-right.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HahoChoiceCard(
    title: String,
    subtitle: String,
    selected: Boolean,
    onSelect: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    disabledReason: String? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val bg = when {
        !enabled -> c.surfaceSunk
        selected && c.isDark -> c.offWhite
        selected -> c.night
        else -> c.surfaceRaised
    }
    val fg = when {
        !enabled -> c.inkMuted
        selected && c.isDark -> c.night
        selected -> c.offWhite
        else -> c.ink
    }
    val subFg = when {
        !enabled -> c.inkMuted
        selected && c.isDark -> c.night
        selected -> c.offWhite
        else -> c.inkMuted
    }
    val borderMod = when {
        !enabled || selected -> Modifier
        else -> Modifier.border(1.dp, c.lineControl, shapes.inner)
    }

    Box(
        modifier
            .heightIn(min = 64.dp)
            .clip(shapes.inner)
            .background(bg, shapes.inner)
            .then(borderMod)
            .combinedClickable(
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onSelect,
                onLongClick = onLongClick,
                onLongClickLabel = onLongClickLabel,
            )
            .semantics(mergeDescendants = true) {
                this.selected = selected
                role = Role.RadioButton
            }
            .padding(14.dp),
    ) {
        Column(
            Modifier.fillMaxWidth().padding(end = 24.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(title, style = Haho.type.uiStrong, color = fg)
            val showReason = !enabled && !disabledReason.isNullOrEmpty()
            Text(
                text = if (showReason) disabledReason.orEmpty() else subtitle,
                style = Haho.type.caption,
                color = subFg,
                // The reason is never cut.
                maxLines = if (showReason) Int.MAX_VALUE else 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Box(
            Modifier.size(16.dp).align(Alignment.TopEnd),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) {
                Icon(
                    imageVector = HahoIcons.Check,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

// ------------------------------------------------------------------ 6. HahoSlider

/**
 * Paper slider: 6dp `wire` track, `action` fill (from left or from [center]), 28dp `action` knob
 * with 4dp `ground` ring. Horizontal drag only so vertical scrolls never jump the value.
 *
 * Touch and keys move in steps of [step]. Left/Right and the volume keys step; with [onStep] they
 * call that instead. Up/Down are left alone, so a D-pad can leave. [onValueChangeFinished] comes
 * after a drag, a press, a step or a reset. There is a reset action when [resetLabel] is given; it
 * goes to [resetValue], or else [center], or else the start. A [resetValue] needs a [resetLabel].
 */
@Composable
fun HahoSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    label: String,
    valueText: String,
    modifier: Modifier = Modifier,
    center: Float? = null,
    step: Float = (valueRange.endInclusive - valueRange.start) / 20f,
    resetValue: Float? = null,
    resetLabel: String? = null,
    enabled: Boolean = true,
    onValueChangeFinished: (() -> Unit)? = null,
    onStep: ((forward: Boolean) -> Unit)? = null,
) {
    require(resetValue == null || !resetLabel.isNullOrBlank()) { "HahoSlider needs a resetLabel when it has a resetValue" }
    val c = Haho.colors
    val isRtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnFinished by rememberUpdatedState(onValueChangeFinished)
    val currentOnStep by rememberUpdatedState(onStep)
    var focused by remember { mutableStateOf(false) }

    val start = valueRange.start
    val end = valueRange.endInclusive
    val span = (end - start).coerceAtLeast(0.0001f)
    fun norm(v: Float) = ((v - start) / span).coerceIn(0f, 1f)
    // Steps are counted from the centre, so the centre can always be reached. So can both ends.
    fun snap(v: Float): Float {
        if (step <= 0f) return v.coerceIn(start, end)
        val from = center ?: start
        val snapped = (from + ((v - from) / step).roundToInt() * step).coerceIn(start, end)
        return listOf(snapped, start, end).minBy { abs(it - v) }
    }
    fun setFromX(x: Float, width: Int, pad: Float) {
        val usable = (width - pad * 2f).coerceAtLeast(1f)
        val raw = (x - pad) / usable
        val f = (if (isRtl) 1f - raw else raw).coerceIn(0f, 1f)
        currentOnChange(snap(start + f * span))
    }
    fun finish(v: Float) {
        currentOnChange(v.coerceIn(start, end))
        currentOnFinished?.invoke()
    }

    Box(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .semantics {
                contentDescription = label
                stateDescription = valueText
                progressBarRangeInfo = ProgressBarRangeInfo(value, valueRange)
                if (!enabled) {
                    disabled()
                } else {
                    setProgress { target ->
                        finish(target)
                        true
                    }
                    if (!resetLabel.isNullOrBlank()) {
                        customActions = listOf(
                            CustomAccessibilityAction(resetLabel) {
                                finish(resetValue ?: center ?: start)
                                true
                            },
                        )
                    }
                }
            }
            .onPreviewKeyEvent { event ->
                if (!enabled) return@onPreviewKeyEvent false
                val forward = when (event.key) {
                    Key.DirectionRight -> !isRtl
                    Key.DirectionLeft -> isRtl
                    Key.VolumeUp -> true
                    Key.VolumeDown -> false
                    else -> return@onPreviewKeyEvent false
                }
                // The release is taken too, so the volume keys do not also change the volume.
                if (event.type == KeyEventType.KeyDown) {
                    val stepper = currentOnStep
                    if (stepper != null) {
                        stepper(forward)
                        currentOnFinished?.invoke()
                    } else {
                        finish(currentValue + if (forward) step else -step)
                    }
                }
                true
            }
            .onFocusChanged { focused = it.isFocused }
            .focusable(enabled = enabled)
            .drawBehind {
                if (focused) {
                    val stroke = 3.dp.toPx()
                    val inset = stroke / 2f
                    drawRoundRect(
                        color = c.focus,
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - stroke, size.height - stroke),
                        cornerRadius = CornerRadius(20.dp.toPx() - inset),
                        style = Stroke(stroke),
                    )
                }
            }
            .pointerInput(enabled, isRtl, valueRange, step, center) {
                if (!enabled) return@pointerInput
                detectTapGestures { offset ->
                    setFromX(offset.x, size.width, 16.dp.toPx())
                    currentOnFinished?.invoke()
                }
            }
            .pointerInput(enabled, isRtl, valueRange, step, center) {
                if (!enabled) return@pointerInput
                detectHorizontalDragGestures(
                    onDragStart = { offset -> setFromX(offset.x, size.width, 16.dp.toPx()) },
                    onDragEnd = { currentOnFinished?.invoke() },
                    onDragCancel = { currentOnFinished?.invoke() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        setFromX(change.position.x, size.width, 16.dp.toPx())
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        val trackColor = if (enabled) c.wire else c.surfaceSunk
        val fillColor = if (enabled) c.action else c.inkMuted
        val knobColor = if (enabled) c.action else c.inkMuted
        val ringColor = c.ground

        Canvas(Modifier.fillMaxSize()) {
            val pad = 16.dp.toPx()
            val trackH = 6.dp.toPx()
            val centerY = size.height / 2f
            val usable = (size.width - pad * 2f).coerceAtLeast(1f)
            val fraction = norm(value)
            val visualFrac = if (isRtl) 1f - fraction else fraction
            val knobX = pad + visualFrac * usable

            // Track
            drawRoundRect(
                color = trackColor,
                topLeft = Offset(pad, centerY - trackH / 2f),
                size = Size(usable, trackH),
                cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
            )

            // Active fill
            val startFrac = center?.let { norm(it) } ?: 0f
            val visualStart = if (isRtl) 1f - startFrac else startFrac
            val fillLeft = pad + minOf(visualStart, visualFrac) * usable
            val fillRight = pad + maxOf(visualStart, visualFrac) * usable
            if (fillRight - fillLeft > 0.5f) {
                drawRoundRect(
                    color = fillColor,
                    topLeft = Offset(fillLeft, centerY - trackH / 2f),
                    size = Size(fillRight - fillLeft, trackH),
                    cornerRadius = CornerRadius(trackH / 2f, trackH / 2f),
                )
            }

            // Center tick mark
            if (center != null) {
                val tickX = pad + visualStart * usable
                drawLine(
                    color = if (enabled) c.ink else c.inkMuted,
                    start = Offset(tickX, centerY - 9.dp.toPx()),
                    end = Offset(tickX, centerY + 9.dp.toPx()),
                    strokeWidth = 2.dp.toPx(),
                    cap = StrokeCap.Round,
                )
            }

            // Knob with 4dp ground ring
            val outerR = 14.dp.toPx() + 4.dp.toPx()
            val innerR = 14.dp.toPx()
            drawCircle(color = ringColor, radius = outerR, center = Offset(knobX, centerY))
            drawCircle(color = knobColor, radius = innerR, center = Offset(knobX, centerY))
        }
    }
}

// ------------------------------------------------------------------ 7. HahoMeter & HahoLoader

enum class HahoMeterTone { Normal, Bad }

/** Flat meter: 8dp high, 4dp corners, `surfaceSunk` track, `ink` (or `coralMark`) fill. */
@Composable
fun HahoMeter(
    progress: Float,
    description: String,
    modifier: Modifier = Modifier,
    tone: HahoMeterTone = HahoMeterTone.Normal,
) {
    val c = Haho.colors
    val clamped = progress.coerceIn(0f, 1f)
    val fill = if (tone == HahoMeterTone.Bad) c.coralMark else c.ink
    val shape = RoundedCornerShape(4.dp)

    Box(
        modifier
            .fillMaxWidth()
            .height(8.dp)
            .clip(shape)
            .background(c.surfaceSunk, shape)
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo(clamped, 0f..1f)
            },
    ) {
        Box(
            Modifier
                .fillMaxWidth(clamped)
                .height(8.dp)
                .background(fill, shape),
        )
    }
}

/**
 * Haho three-piece paper loader, after `.haho-loader` in `bundle.css`. One piece moves at a time.
 * Appears after [delayMs] (default 400ms). Stands still when reduced motion is enabled.
 *
 * The arch stays upright in the top row and the circle in the bottom row, so the two round shapes
 * never stand side by side. The block goes up and down between them.
 */
@Composable
fun HahoLoader(
    modifier: Modifier = Modifier,
    small: Boolean = false,
    label: String? = null,
    delayMs: Long = 400L,
) {
    val c = Haho.colors
    val animate = rememberAnimationsEnabled()
    var visible by remember { mutableStateOf(delayMs <= 0L) }
    LaunchedEffect(delayMs) {
        if (delayMs > 0L) {
            delay(delayMs)
            visible = true
        }
    }
    if (!visible) {
        if (label != null) {
            Spacer(modifier.size(if (small) 26.dp else 52.dp))
        }
        return
    }

    val b = if (small) 12.dp else 24.dp
    val step = b * 7f / 6f
    val totalSize = b + step

    // A State, read only while drawing, so that the animation does not recompose.
    val phase: State<Float>? = if (animate) {
        rememberInfiniteTransition(label = "hahoLoader").animateFloat(
            initialValue = 0f,
            targetValue = LoaderMoves.size.toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 300 * LoaderMoves.size, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "loaderPhase",
        )
    } else null

    val inkColor = c.ink
    Canvas(
        modifier
            .size(totalSize)
            .semantics {
                if (!label.isNullOrEmpty()) contentDescription = label
            },
    ) {
        val bPx = b.toPx()
        val sPx = step.toPx()
        val now = phase?.value ?: 0f
        val done = now.toInt().coerceIn(0, LoaderMoves.size - 1)
        val part = HahoMotion.easeOut.transform((now - done).coerceIn(0f, 1f))

        // Where each piece is, in places of the 2 × 2 grid.
        val places = LoaderStart.toMutableList()
        repeat(done) { places[LoaderMoves[it].first] = LoaderMoves[it].second }
        val moving = LoaderMoves[done].first
        val from = places[moving]
        val to = LoaderMoves[done].second
        fun topLeft(piece: Int): Offset {
            val a = places[piece]
            val z = if (piece == moving) to else a
            val f = if (piece == moving) part else 0f
            return Offset((a.first + (z.first - a.first) * f) * sPx, (a.second + (z.second - a.second) * f) * sPx)
        }

        // Piece 1: block (square). It turns as it goes.
        val block = topLeft(0)
        val turn = if (moving == 0) part * 90f * (to.second - from.second) else 0f
        rotate(turn, pivot = block + Offset(bPx / 2f, bPx / 2f)) {
            drawRect(inkColor, topLeft = block, size = Size(bPx, bPx))
        }

        // Piece 2: arch (top rounded), always upright.
        val arch = topLeft(1)
        drawRoundRect(inkColor, topLeft = arch, size = Size(bPx, bPx), cornerRadius = CornerRadius(bPx / 2f, bPx / 2f))
        drawRect(inkColor, topLeft = Offset(arch.x, arch.y + bPx / 2f), size = Size(bPx, bPx / 2f))

        // Piece 3: circle
        drawCircle(inkColor, radius = bPx / 2f, center = topLeft(2) + Offset(bPx / 2f, bPx / 2f))
    }
}

/** Column and row of block, arch and circle at rest. The empty place is bottom left. */
private val LoaderStart = listOf(1 to 0, 0 to 0, 1 to 1)

/** Which piece moves, and where to. Each one goes into the empty place. */
private val LoaderMoves = listOf(
    2 to (0 to 1), // circle left
    0 to (1 to 1), // block down
    1 to (1 to 0), // arch right
    1 to (0 to 0), // arch back
    0 to (1 to 0), // block up
    2 to (1 to 1), // circle back
)

// ------------------------------------------------------------------ 10. HahoPhotoLabel & HahoPhotoIconButton

/** High-contrast pill label over photos: always `night` bg, `offWhite` text and 1dp border. */
@Composable
fun HahoPhotoLabel(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    Row(
        modifier
            .clip(shapes.pill)
            .background(c.night, shapes.pill)
            .border(1.dp, c.offWhite, shapes.pill)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = c.offWhite, modifier = Modifier.size(14.dp))
        }
        Text(text, style = Haho.type.caption, color = c.offWhite)
    }
}

/** Icon button over photos: 28dp visible circle inside a 48dp minimum touch target. */
@Composable
fun HahoPhotoIconButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    Box(
        modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .clip(shapes.pill)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier
                .size(28.dp)
                .clip(shapes.pill)
                .background(c.night, shapes.pill)
                .border(1.dp, c.offWhite, shapes.pill),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.offWhite,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}
