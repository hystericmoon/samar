package id.hahostudio.compose

import android.view.ViewGroup
import android.view.WindowManager
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitVerticalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.InputModeManager
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.dismiss
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.core.view.WindowCompat
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt

// ------------------------------------------------------------------ 8. HahoSheet

/**
 * Solid paper bottom-sheet surface with a 40×4dp drag handle, scrollable body, and pinned [dock].
 * Can be rendered inline (Navigation 3 scene / transparent `SendActivity`) or inside [HahoSheet].
 * A press inside never reaches what lies behind it. A pull down from the top 48dp, or from
 * content that is at its top, calls [onDismiss].
 */
@Composable
fun HahoSheetSurface(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    dock: (@Composable () -> Unit)? = null,
    paneTitle: String? = title,
    content: @Composable ColumnScope.() -> Unit,
) {
    SheetSurface(onDismiss, modifier, title, dock, paneTitle, staysOpen = { true }, content = content)
}

@Composable
private fun SheetSurface(
    onDismiss: () -> Unit,
    modifier: Modifier,
    title: String?,
    dock: (@Composable () -> Unit)?,
    paneTitle: String?,
    // Asked after a pull: when the sheet stays open, it goes back up.
    staysOpen: () -> Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val animations = rememberAnimationsEnabled()
    val scope = rememberCoroutineScope()
    var pull by remember { mutableFloatStateOf(0f) }
    val closeAt = with(LocalDensity.current) { 96.dp.toPx() }
    val currentOnDismiss by rememberUpdatedState(onDismiss)
    val currentStaysOpen by rememberUpdatedState(staysOpen)
    val currentAnimations by rememberUpdatedState(animations)

    val release = remember(closeAt) {
        {
            val close = pull > closeAt
            if (close) currentOnDismiss()
            scope.launch {
                if (close) {
                    // Give the caller time to close the sheet.
                    withFrameNanos {}
                    withFrameNanos {}
                    if (!currentStaysOpen()) return@launch
                }
                if (currentAnimations) {
                    animate(pull, 0f, animationSpec = tween(HahoMotion.timeQuickMs)) { v, _ -> pull = v }
                } else {
                    pull = 0f
                }
            }
            Unit
        }
    }

    // A pull on content that is already at its top moves the whole sheet.
    val scrollPull = remember(release) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y >= 0f || pull <= 0f) return Offset.Zero
                val next = (pull + available.y).coerceAtLeast(0f)
                val used = next - pull
                pull = next
                return Offset(0f, used)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.y <= 0f) return Offset.Zero
                pull += available.y
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pull <= 0f) return Velocity.Zero
                release()
                return available
            }
        }
    }

    Column(
        modifier
            .fillMaxWidth()
            .layout { measurable, constraints ->
                val placeable = measurable.measure(constraints)
                layout(placeable.width, placeable.height) { placeable.place(0, pull.roundToInt()) }
            }
            .clip(shapes.sheet)
            .background(c.surface, shapes.sheet)
            .border(1.dp, c.line, shapes.sheet)
            // This also stops presses, so that they do not reach the scrim behind.
            .pointerInput(release) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    if (down.position.y > 48.dp.toPx()) return@awaitEachGesture
                    var over = 0f
                    val start = awaitVerticalTouchSlopOrCancellation(down.id) { change, overSlop ->
                        change.consume()
                        over = overSlop
                    } ?: return@awaitEachGesture
                    pull = (pull + over).coerceAtLeast(0f)
                    verticalDrag(start.id) { change ->
                        pull = (pull + change.positionChange().y).coerceAtLeast(0f)
                        change.consume()
                    }
                    release()
                }
            }
            .semantics {
                if (!paneTitle.isNullOrEmpty()) this.paneTitle = paneTitle
                dismiss {
                    currentOnDismiss()
                    true
                }
            }
            .nestedScroll(scrollPull)
            .imePadding(),
    ) {
        // Handle bar
        Box(
            Modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = 6.dp),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                Modifier
                    .size(width = 40.dp, height = 4.dp)
                    .background(c.lineControl, RoundedCornerShape(2.dp)),
            )
        }
        if (!title.isNullOrEmpty()) {
            Text(
                text = title,
                style = Haho.type.title3,
                color = c.ink,
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .semantics {
                        heading()
                        // A screen reader can also close the sheet from the title.
                        dismiss {
                            currentOnDismiss()
                            true
                        }
                    },
            )
        }
        Column(
            Modifier
                .fillMaxWidth()
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
        )
        if (dock != null) {
            dock()
        } else {
            Spacer(Modifier.navigationBarsPadding().height(12.dp))
        }
    }
}

/**
 * Bottom sheet in its own full-screen window, so it can be called from anywhere. It slides up from
 * its own height and down again (at once with reduced motion). Back, predictive back, a press on
 * the scrim and a pull down call [onDismiss]. Focus stays inside, and goes back when it closes.
 * [paneTitle] is what a screen reader says when it opens.
 */
@Composable
fun HahoSheet(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    dock: (@Composable () -> Unit)? = null,
    paneTitle: String? = title,
    content: @Composable ColumnScope.() -> Unit,
) {
    // Stays true while the sheet slides out.
    var shown by remember { mutableStateOf(false) }
    if (!visible && !shown) return

    val animations = rememberAnimationsEnabled()
    val progress = remember { Animatable(if (animations) 0f else 1f) }
    val back = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val currentVisible by rememberUpdatedState(visible)
    val spec = tween<Float>(HahoMotion.timeMoveMs, easing = HahoMotion.easeOut)

    LaunchedEffect(visible) {
        if (visible) {
            shown = true
            back.snapTo(0f)
            if (animations) progress.animateTo(1f, spec) else progress.snapTo(1f)
        } else {
            if (animations) progress.animateTo(0f, spec) else progress.snapTo(0f)
            shown = false
        }
    }

    // The window has its own density. Keep the one of the caller.
    val density = LocalDensity.current
    val opener = LocalInputModeManager.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
            dismissOnClickOutside = false,
        ),
    ) {
        SheetWindowSetup()
        CompositionLocalProvider(LocalDensity provides density) {
            val c = Haho.colors
            val focus = remember { FocusRequester() }
            FocusForKeyboard(opener, focus)

            PredictiveBackHandler(enabled = visible) { events ->
                try {
                    events.collect { if (animations) back.snapTo(it.progress) }
                    onDismiss()
                    scope.launch {
                        withFrameNanos {}
                        withFrameNanos {}
                        if (currentVisible) back.animateTo(0f)
                    }
                } catch (e: CancellationException) {
                    scope.launch { back.animateTo(0f) }
                    throw e
                }
            }
            Box(modifier.fillMaxSize()) {
                // No semantics: a screen reader closes the sheet with its dismiss action.
                Box(
                    Modifier
                        .fillMaxSize()
                        .background(c.scrim)
                        .pointerInput(onDismiss) { detectTapGestures { onDismiss() } },
                )
                Box(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars)
                        .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal))
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, placeable.height) {
                                val hidden = 1f - progress.value + back.value * 0.2f
                                placeable.place(0, (hidden * placeable.height).roundToInt())
                            }
                        }
                        .focusRequester(focus)
                        .focusGroup(),
                ) {
                    SheetSurface(
                        onDismiss = onDismiss,
                        modifier = Modifier,
                        title = title,
                        dock = dock,
                        paneTitle = paneTitle,
                        staysOpen = { currentVisible },
                        content = content,
                    )
                }
            }
        }
    }
}

/** Full screen, behind the system bars, with no dim and no animation of its own. */
@Suppress("DEPRECATION")
@Composable
private fun SheetWindowSetup() {
    val view = LocalView.current
    val dark = Haho.colors.isDark
    val window = (view.parent as? DialogWindowProvider)?.window ?: return
    SideEffect {
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        window.setDimAmount(0f)
        window.setWindowAnimations(0)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, view).apply {
            // The status bar lies on the scrim, the navigation bar on the sheet.
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = !dark
        }
    }
}

/**
 * Moves focus into a new window, but only when the window that opens it is used with a keyboard:
 * with touch this could open the keyboard of a text field.
 */
@Composable
private fun FocusForKeyboard(opener: InputModeManager, target: FocusRequester) {
    val window = LocalInputModeManager.current
    LaunchedEffect(Unit) {
        if (opener.inputMode == InputMode.Keyboard) {
            withFrameNanos {}
            window.requestInputMode(InputMode.Keyboard)
            runCatching { target.requestFocus() }
        }
    }
}

// ------------------------------------------------------------------ 9. HahoMenu

data class HahoMenuItem(
    val label: String,
    val onClick: () -> Unit,
    val icon: ImageVector? = null,
    val danger: Boolean = false,
    val enabled: Boolean = true,
)

/** Inline menu surface (`surfaceRaised`, 1dp `line`, 16dp corners, 48dp rows, danger items last). */
@Composable
fun HahoMenuPanel(
    items: List<HahoMenuItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val focusManager = LocalFocusManager.current
    val normal = items.filter { !it.danger }
    val dangerous = items.filter { it.danger }

    Column(
        modifier
            // As wide as the widest row, from 200 to 280.
            .widthIn(min = 200.dp, max = 280.dp)
            .width(IntrinsicSize.Max)
            .clip(shapes.inner)
            .background(c.surfaceRaised, shapes.inner)
            .border(1.dp, c.line, shapes.inner)
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Escape -> { onDismiss(); true }
                    Key.DirectionDown -> { focusManager.moveFocus(FocusDirection.Down); true }
                    Key.DirectionUp -> { focusManager.moveFocus(FocusDirection.Up); true }
                    else -> false
                }
            }
            .verticalScroll(rememberScrollState())
            .padding(vertical = 4.dp),
    ) {
        normal.forEach { item ->
            HahoMenuRow(item, onDismiss)
        }
        if (normal.isNotEmpty() && dangerous.isNotEmpty()) {
            HorizontalDivider(color = c.line, thickness = 1.dp, modifier = Modifier.padding(vertical = 4.dp))
        }
        dangerous.forEach { item ->
            HahoMenuRow(item, onDismiss)
        }
    }
}

@Composable
private fun HahoMenuRow(
    item: HahoMenuItem,
    onDismiss: () -> Unit,
) {
    val c = Haho.colors
    val fg = when {
        !item.enabled -> c.inkMuted
        item.danger -> c.coralText
        else -> c.ink
    }
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(enabled = item.enabled, role = Role.Button) {
                item.onClick()
                onDismiss()
            }
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (item.icon != null) {
            Icon(item.icon, contentDescription = null, tint = fg, modifier = Modifier.size(20.dp))
        }
        Text(item.label, style = Haho.type.uiStrong, color = fg)
    }
}

/**
 * Under the anchor and start-aligned; end-aligned when there is no room, above when there is no room
 * below, and always [margin] from the edges.
 */
internal class HahoMenuPosition(private val margin: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val (width, height) = popupContentSize
        val maxX = (windowSize.width - margin - width).coerceAtLeast(margin)
        val startAligned = anchorBounds.left
        val endAligned = anchorBounds.right - width
        val ltr = layoutDirection == LayoutDirection.Ltr
        val first = if (ltr) startAligned else endAligned
        val x = if (first in margin..maxX) first else (if (ltr) endAligned else startAligned)

        val below = anchorBounds.bottom
        val above = anchorBounds.top - height
        val y = when {
            below + height <= windowSize.height - margin -> below
            above >= margin -> above
            else -> windowSize.height - margin - height
        }
        return IntOffset(x.coerceIn(margin, maxX), y.coerceAtLeast(margin))
    }
}

/**
 * Popup menu that stays on the screen and closes on Back and Escape. Put it in a `Box` together
 * with its button: the menu opens under that box.
 */
@Composable
fun HahoMenu(
    expanded: Boolean,
    items: List<HahoMenuItem>,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!expanded) return
    val density = LocalDensity.current
    val position = remember(density) { HahoMenuPosition(with(density) { 8.dp.roundToPx() }) }
    val opener = LocalInputModeManager.current
    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = true),
    ) {
        CompositionLocalProvider(LocalDensity provides density) {
            val focus = remember { FocusRequester() }
            FocusForKeyboard(opener, focus)
            HahoMenuPanel(
                items = items,
                onDismiss = onDismiss,
                modifier = modifier.focusRequester(focus).focusGroup(),
            )
        }
    }
}
