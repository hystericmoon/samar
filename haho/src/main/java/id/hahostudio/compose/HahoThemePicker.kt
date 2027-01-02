package id.hahostudio.compose

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.CollectionInfo
import androidx.compose.ui.semantics.CollectionItemInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.collectionInfo
import androidx.compose.ui.semantics.collectionItemInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.hypot
import kotlin.math.max

/** Reports the screen coordinate of the pressed mode or theme control for circular reveals. */
internal fun interface HahoRevealTrigger {
    fun setOrigin(centerInRoot: Offset)
}

internal val LocalHahoRevealTrigger = staticCompositionLocalOf<HahoRevealTrigger?> { null }

/**
 * Wraps the app in [HahoTheme] and animates theme/mode changes as an expanding circle
 * originating from the pressed [HahoModePicker] part or [HahoThemePicker] block.
 *
 * Uses a single mounted content tree so scroll position and keyboard focus stay intact.
 * When animations are off, changes apply immediately. Rapid presses cancel the previous
 * reveal at once so the latest selection always wins and nothing lingers behind.
 */
@Composable
fun HahoThemeTransition(
    theme: HahoThemeId = HahoThemeId.Studio,
    mode: HahoMode = HahoMode.System,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val effectiveDark = when (mode) {
        HahoMode.System -> isSystemInDarkTheme()
        HahoMode.Light -> false
        HahoMode.Dark -> true
    }
    val animationsEnabled = rememberAnimationsEnabled()
    val currentKey = theme to effectiveDark

    val layerA = rememberGraphicsLayer()
    val layerB = rememberGraphicsLayer()
    var activeIsA by remember { mutableStateOf(true) }
    var lastKey by remember { mutableStateOf(currentKey) }
    var isRevealing by remember { mutableStateOf(false) }
    var hostOffsetInRoot by remember { mutableStateOf(Offset.Zero) }
    var hostSize by remember { mutableStateOf(Size.Zero) }
    var pendingOriginInRoot by remember { mutableStateOf<Offset?>(null) }
    var revealOrigin by remember { mutableStateOf<Offset?>(null) }
    var revealGeneration by remember { mutableIntStateOf(0) }
    var revealJob by remember { mutableStateOf<Job?>(null) }
    val progress = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    val trigger = remember {
        HahoRevealTrigger { center -> pendingOriginInRoot = center }
    }

    LaunchedEffect(currentKey, animationsEnabled) {
        if (currentKey == lastKey) return@LaunchedEffect
        lastKey = currentKey
        revealJob?.cancel()
        revealJob = null
        val originInRoot = pendingOriginInRoot
        pendingOriginInRoot = null

        if (!animationsEnabled || hostSize.width <= 0f || hostSize.height <= 0f) {
            isRevealing = false
            progress.snapTo(1f)
            return@LaunchedEffect
        }

        // Flip active layer so the previous rendered frame stays frozen behind.
        activeIsA = !activeIsA
        revealOrigin = originInRoot?.let { it - hostOffsetInRoot }
            ?: Offset(hostSize.width / 2f, hostSize.height / 2f)
        val gen = ++revealGeneration
        isRevealing = true
        progress.snapTo(0f)

        val job = scope.launch {
            try {
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(
                        durationMillis = HahoMotion.timeMoveMs,
                        easing = HahoMotion.easeOut,
                    ),
                )
            } finally {
                if (revealGeneration == gen) {
                    isRevealing = false
                    revealJob = null
                }
            }
        }
        revealJob = job
    }

    CompositionLocalProvider(LocalHahoRevealTrigger provides trigger) {
        HahoTheme(theme = theme, mode = mode) {
            Box(
                modifier
                    .onGloballyPositioned { coords ->
                        hostOffsetInRoot = coords.positionInRoot()
                        hostSize = Size(coords.size.width.toFloat(), coords.size.height.toFloat())
                    }
                    .testTag(if (isRevealing) "haho_theme_revealing" else "haho_theme_settled")
                    .drawWithContent {
                        if (size.width < 1f || size.height < 1f) {
                            drawContent()
                            return@drawWithContent
                        }
                        val activeLayer = if (activeIsA) layerA else layerB
                        val frozenLayer = if (activeIsA) layerB else layerA
                        if (!isRevealing) {
                            activeLayer.record { this@drawWithContent.drawContent() }
                            drawLayer(activeLayer)
                        } else {
                            drawLayer(frozenLayer)
                            activeLayer.record { this@drawWithContent.drawContent() }
                            val center = revealOrigin ?: Offset(size.width / 2f, size.height / 2f)
                            val maxRadius = hypot(
                                max(center.x, size.width - center.x),
                                max(center.y, size.height - center.y),
                            )
                            val radius = (maxRadius * progress.value).coerceAtLeast(0f)
                            val path = Path().apply {
                                addOval(Rect(center = center, radius = radius))
                            }
                            clipPath(path) {
                                drawLayer(activeLayer)
                            }
                        }
                    },
            ) {
                content()
            }
        }
    }
}

/**
 * Mode selector with three parts in order: Light, Dark, Same as device.
 *
 * Each part takes the width its label needs so "Same as device" is the widest.
 * When the labels do not fit in one row, they stack vertically inside a card-cornered box.
 */
@Composable
fun HahoModePicker(
    selected: HahoMode,
    onSelect: (HahoMode) -> Unit,
    modifier: Modifier = Modifier,
    lightLabel: String = "Light",
    darkLabel: String = "Dark",
    deviceLabel: String = "Same as device",
    groupLabel: String = "Light or dark",
) {
    val c = Haho.colors
    val shapes = Haho.shapes
    val sizes = Haho.sizes
    val style = Haho.type.buttonSmall
    val textMeasurer = rememberTextMeasurer()
    val density = LocalDensity.current
    val revealTrigger = LocalHahoRevealTrigger.current

    val options = remember(lightLabel, darkLabel, deviceLabel) {
        listOf(
            HahoMode.Light to lightLabel,
            HahoMode.Dark to darkLabel,
            HahoMode.System to deviceLabel,
        )
    }
    val focusRequesters = remember { List(3) { FocusRequester() } }
    val itemCenters = remember { mutableStateMapOf<Int, Offset>() }

    fun choose(index: Int, moveFocus: Boolean = false) {
        itemCenters[index]?.let { revealTrigger?.setOrigin(it) }
        if (moveFocus) focusRequesters[index].requestFocus()
        onSelect(options[index].first)
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val neededWidths = options.map { (_, text) ->
            val measured = with(density) {
                textMeasurer.measure(
                    text = text,
                    style = style,
                    maxLines = 1,
                    softWrap = false,
                ).size.width.toDp()
            }
            maxOf(sizes.target, measured + 22.dp) // 10dp padding each side + 1dp border each side
        }
        val fitsRow = 6.dp + 4.dp + neededWidths.fold(0.dp) { acc, w -> acc + w } <= maxWidth

        if (fitsRow) {
            Row(
                Modifier
                    .fillMaxWidth()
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
                    .selectableGroup()
                    .semantics {
                        contentDescription = groupLabel
                        collectionInfo = CollectionInfo(rowCount = options.size, columnCount = 1)
                    },
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                options.forEachIndexed { index, (modeValue, label) ->
                    val on = modeValue == selected
                    var focused by remember { mutableStateOf(false) }
                    Box(
                        Modifier
                            .weight(neededWidths[index].value)
                            .fillMaxHeight()
                            .defaultMinSize(minWidth = sizes.target, minHeight = sizes.target)
                            .onGloballyPositioned { coords ->
                                itemCenters[index] = coords.boundsInRoot().center
                            }
                            .focusRequester(focusRequesters[index])
                            .onFocusChanged { focused = it.isFocused }
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (event.key) {
                                    Key.DirectionRight, Key.DirectionDown -> {
                                        choose((index + 1) % options.size, moveFocus = true)
                                        true
                                    }
                                    Key.DirectionLeft, Key.DirectionUp -> {
                                        choose((index + options.size - 1) % options.size, moveFocus = true)
                                        true
                                    }
                                    else -> false
                                }
                            }
                            .selectable(
                                selected = on,
                                role = Role.RadioButton,
                                onClick = { choose(index) },
                            )
                            .semantics {
                                contentDescription = label
                                collectionItemInfo = CollectionItemInfo(
                                    rowIndex = index,
                                    rowSpan = 1,
                                    columnIndex = 0,
                                    columnSpan = 1,
                                )
                            }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .heightIn(min = 36.dp)
                                .drawBehind {
                                    if (focused) {
                                        val stroke = 3.dp.toPx()
                                        val outset = 2.5.dp.toPx()
                                        val r = size.height / 2f + outset
                                        drawRoundRect(
                                            color = c.focus,
                                            topLeft = Offset(-outset, -outset),
                                            size = Size(size.width + outset * 2f, size.height + outset * 2f),
                                            cornerRadius = CornerRadius(r, r),
                                            style = Stroke(stroke),
                                        )
                                    }
                                }
                                .clip(shapes.pill)
                                .background(if (on) c.surfaceRaised else Color.Transparent, shapes.pill)
                                .then(if (on) Modifier.border(1.dp, c.lineControl, shapes.pill) else Modifier)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = label,
                                style = style,
                                color = if (on) c.ink else c.inkMuted,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.clearAndSetSemantics {},
                            )
                        }
                    }
                }
            }
        } else {
            val innerShape = RoundedCornerShape(20.dp)
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(shapes.card)
                    .background(c.surfaceSunk, shapes.card)
                    .padding(4.dp)
                    .selectableGroup()
                    .semantics {
                        contentDescription = groupLabel
                        collectionInfo = CollectionInfo(rowCount = options.size, columnCount = 1)
                    },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                options.forEachIndexed { index, (modeValue, label) ->
                    val on = modeValue == selected
                    var focused by remember { mutableStateOf(false) }
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = sizes.target)
                            .onGloballyPositioned { coords ->
                                itemCenters[index] = coords.boundsInRoot().center
                            }
                            .focusRequester(focusRequesters[index])
                            .onFocusChanged { focused = it.isFocused }
                            .onPreviewKeyEvent { event ->
                                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                                when (event.key) {
                                    Key.DirectionRight, Key.DirectionDown -> {
                                        choose((index + 1) % options.size, moveFocus = true)
                                        true
                                    }
                                    Key.DirectionLeft, Key.DirectionUp -> {
                                        choose((index + options.size - 1) % options.size, moveFocus = true)
                                        true
                                    }
                                    else -> false
                                }
                            }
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
                            .clip(innerShape)
                            .background(if (on) c.surfaceRaised else Color.Transparent, innerShape)
                            .then(if (on) Modifier.border(1.dp, c.lineControl, innerShape) else Modifier)
                            .selectable(
                                selected = on,
                                role = Role.RadioButton,
                                onClick = { choose(index) },
                            )
                            .semantics {
                                contentDescription = label
                                collectionItemInfo = CollectionItemInfo(
                                    rowIndex = index,
                                    rowSpan = 1,
                                    columnIndex = 0,
                                    columnSpan = 1,
                                )
                            }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = label,
                            style = style,
                            color = if (on) c.ink else c.inkMuted,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.clearAndSetSemantics {},
                        )
                    }
                }
            }
        }
    }
}

/**
 * Ten-theme picker with the app's [own] theme full width on top, followed by the remaining
 * nine themes in 3 columns (falling back to 2 or 1 columns by measuring the longest name).
 *
 * Each preview block always draws in its own theme's dark colours using straight bars only.
 */
@Composable
fun HahoThemePicker(
    own: HahoThemeId,
    ownLabel: String,
    selected: HahoThemeId,
    onSelect: (HahoThemeId) -> Unit,
    modifier: Modifier = Modifier,
    groupLabel: String = "Colours",
) {
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val revealTrigger = LocalHahoRevealTrigger.current

    val others = remember(own) { HahoThemeId.entries.filter { it != own } }
    val ordered = remember(own) { listOf(own) + others }
    val focusRequesters = remember { List(ordered.size) { FocusRequester() } }
    val blockCenters = remember { mutableStateMapOf<Int, Offset>() }

    val nameMeasureStyle = Haho.type.ui.copy(fontWeight = FontWeight.SemiBold)

    fun choose(index: Int, moveFocus: Boolean = false) {
        blockCenters[index]?.let { revealTrigger?.setOrigin(it) }
        if (moveFocus) focusRequesters[index].requestFocus()
        onSelect(ordered[index])
    }

    BoxWithConstraints(modifier.fillMaxWidth()) {
        val totalWidth = maxWidth
        val gap = 12.dp
        val longestNameW = others.maxOf { id ->
            with(density) {
                textMeasurer.measure(
                    text = id.displayName,
                    style = nameMeasureStyle,
                    maxLines = 1,
                    softWrap = false,
                ).size.width.toDp()
            }
        }
        val checkSlotW = 4.dp + 16.dp
        val col3W = (totalWidth - gap * 2f) / 3f
        val col2W = (totalWidth - gap) / 2f
        val columns = when {
            longestNameW + checkSlotW <= col3W -> 3
            longestNameW <= col2W -> 2
            else -> 1
        }
        val gridColumnW = when (columns) {
            3 -> col3W
            2 -> col2W
            else -> totalWidth
        }

        fun nextIndexForKey(index: Int, key: Key): Int? = when (key) {
            Key.DirectionRight -> (index + 1) % ordered.size
            Key.DirectionLeft -> (index + ordered.size - 1) % ordered.size
            Key.DirectionDown -> when {
                index == 0 -> 1
                index + columns < ordered.size -> index + columns
                else -> 0
            }
            Key.DirectionUp -> when {
                index == 0 -> ordered.size - 1
                index - columns >= 1 -> index - columns
                else -> 0
            }
            else -> null
        }

        Column(
            Modifier
                .fillMaxWidth()
                .selectableGroup()
                .semantics {
                    contentDescription = groupLabel
                    collectionInfo = CollectionInfo(rowCount = ordered.size, columnCount = 1)
                },
        ) {
            // Own theme first, full width of the card.
            ThemePickerItem(
                id = own,
                ownLabel = ownLabel,
                isSelected = selected == own,
                index = 0,
                availableWidth = totalWidth,
                focusRequester = focusRequesters[0],
                onBlockPositioned = { blockCenters[0] = it },
                onClick = { choose(0) },
                onArrowKey = { key ->
                    nextIndexForKey(0, key)?.let { target ->
                        choose(target, moveFocus = true)
                        true
                    } ?: false
                },
                modifier = Modifier.fillMaxWidth(),
            )

            Spacer(Modifier.height(16.dp))

            // Remaining nine themes in measured columns.
            Column(
                Modifier.fillMaxWidth().testTag("haho_theme_grid_cols_$columns"),
                verticalArrangement = Arrangement.spacedBy(gap),
            ) {
                others.chunked(columns).forEachIndexed { rowIdx, rowItems ->
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(gap),
                    ) {
                        rowItems.forEachIndexed { colIdx, id ->
                            val itemIndex = 1 + rowIdx * columns + colIdx
                            ThemePickerItem(
                                id = id,
                                ownLabel = null,
                                isSelected = selected == id,
                                index = itemIndex,
                                availableWidth = gridColumnW,
                                focusRequester = focusRequesters[itemIndex],
                                onBlockPositioned = { blockCenters[itemIndex] = it },
                                onClick = { choose(itemIndex) },
                                onArrowKey = { key ->
                                    nextIndexForKey(itemIndex, key)?.let { target ->
                                        choose(target, moveFocus = true)
                                        true
                                    } ?: false
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                        repeat(columns - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalFoundationApi::class)
@Composable
private fun ThemePickerItem(
    id: HahoThemeId,
    ownLabel: String?,
    isSelected: Boolean,
    index: Int,
    availableWidth: androidx.compose.ui.unit.Dp,
    focusRequester: FocusRequester,
    onBlockPositioned: (Offset) -> Unit,
    onClick: () -> Unit,
    onArrowKey: (Key) -> Boolean,
    modifier: Modifier = Modifier,
) {
    val c = Haho.colors
    val preview = remember(id) { hahoColors(id, dark = true) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    var focused by remember { mutableStateOf(false) }

    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val nameStyleSemiBold = Haho.type.ui.copy(fontWeight = FontWeight.SemiBold)
    val nameStyleMedium = Haho.type.ui.copy(fontWeight = FontWeight.Medium)
    val ownStyle = Haho.type.ui.copy(fontWeight = FontWeight.Normal)

    val spokenName = if (!ownLabel.isNullOrBlank()) "${id.displayName}, $ownLabel" else id.displayName

    val nameW = with(density) {
        textMeasurer.measure(id.displayName, nameStyleSemiBold, maxLines = 1, softWrap = false).size.width.toDp()
    }
    val ownW = if (!ownLabel.isNullOrBlank()) {
        6.dp + with(density) {
            textMeasurer.measure(ownLabel, ownStyle, maxLines = 1, softWrap = false).size.width.toDp()
        }
    } else {
        0.dp
    }
    val checkSpace = 4.dp + 16.dp
    val checkFitsBeside = nameW + ownW + checkSpace <= availableWidth

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = Haho.sizes.target, minHeight = Haho.sizes.target)
            .focusRequester(focusRequester)
            .onFocusChanged { focused = it.isFocused }
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) onArrowKey(event.key) else false
            }
            .selectable(
                selected = isSelected,
                interactionSource = interactionSource,
                indication = null,
                role = Role.RadioButton,
                onClick = onClick,
            )
            .semantics {
                contentDescription = spokenName
                collectionItemInfo = CollectionItemInfo(
                    rowIndex = index,
                    rowSpan = 1,
                    columnIndex = 0,
                    columnSpan = 1,
                )
            }
            .testTag("haho_theme_option_${id.id}"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // 72dp small dark screen block with straight bars only; invisible to TalkBack.
        Box(
            Modifier
                .fillMaxWidth()
                .height(72.dp)
                .onGloballyPositioned { coords ->
                    onBlockPositioned(coords.boundsInRoot().center)
                }
                .graphicsLayer {
                    translationY = if (pressed) 1.dp.toPx() else 0f
                }
                .drawBehind {
                    val baseRadius = HahoRadii.small.toPx()
                    if (isSelected) {
                        val stroke = 2.dp.toPx()
                        val gap = 2.dp.toPx()
                        val outset = gap + stroke / 2f
                        drawRoundRect(
                            color = c.ink,
                            topLeft = Offset(-outset, -outset),
                            size = Size(size.width + outset * 2f, size.height + outset * 2f),
                            cornerRadius = CornerRadius(baseRadius + outset),
                            style = Stroke(stroke),
                        )
                    }
                    if (focused) {
                        val stroke = 3.dp.toPx()
                        val gap = if (isSelected) 6.dp.toPx() else 3.dp.toPx()
                        val outset = gap + stroke / 2f
                        drawRoundRect(
                            color = c.focus,
                            topLeft = Offset(-outset, -outset),
                            size = Size(size.width + outset * 2f, size.height + outset * 2f),
                            cornerRadius = CornerRadius(baseRadius + outset),
                            style = Stroke(stroke),
                        )
                    }
                }
                .clip(Haho.shapes.small)
                .background(preview.night, Haho.shapes.small)
                .border(1.dp, c.lineControl, Haho.shapes.small)
                .padding(8.dp)
                .clearAndSetSemantics {},
        ) {
            Column(
                Modifier.fillMaxWidth().fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Title bar: 40% wide, 6dp high, corners 2dp, off-white of that theme.
                Box(
                    Modifier
                        .fillMaxWidth(0.40f)
                        .height(6.dp)
                        .background(preview.offWhite, RoundedCornerShape(2.dp)),
                )
                // Card bar: full width, remaining height, corners 4dp, panel of that theme.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(preview.panel, RoundedCornerShape(4.dp)),
                )
                // Button bar: full width, 12dp high, corners 4dp, bright colour (lime) of that theme.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .background(preview.lime, RoundedCornerShape(4.dp)),
                )
            }
        }

        // Name (+ optional ownLabel) and 16dp check icon. Reserve SemiBold width so weight change never shifts.
        val labelBlock: @Composable (Modifier) -> Unit = { labelMod ->
            FlowRow(
                modifier = labelMod,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(0.dp),
            ) {
                Box {
                    Text(
                        text = id.displayName,
                        style = nameStyleSemiBold,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.alpha(0f).clearAndSetSemantics {},
                    )
                    Text(
                        text = id.displayName,
                        style = if (isSelected) nameStyleSemiBold else nameStyleMedium,
                        color = if (isSelected) c.ink else c.inkMuted,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
                if (!ownLabel.isNullOrBlank()) {
                    Text(
                        text = ownLabel,
                        style = ownStyle,
                        color = c.inkMuted,
                        modifier = Modifier.clearAndSetSemantics {},
                    )
                }
            }
        }

        val checkIcon: @Composable () -> Unit = {
            Icon(
                imageVector = HahoIcons.Check,
                contentDescription = null,
                tint = c.ink,
                modifier = Modifier
                    .size(16.dp)
                    .alpha(if (isSelected) 1f else 0f)
                    .clearAndSetSemantics {},
            )
        }

        if (checkFitsBeside) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                labelBlock(Modifier.weight(1f))
                checkIcon()
            }
        } else {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                labelBlock(Modifier.fillMaxWidth())
                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    checkIcon()
                }
            }
        }
    }
}
