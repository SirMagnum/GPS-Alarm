package com.gpsalarm.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.gpsalarm.app.data.Alarm
import com.gpsalarm.app.data.AlarmType
import com.gpsalarm.app.data.AlarmWithDetails
import com.gpsalarm.app.ui.theme.ArcadeRadius
import com.gpsalarm.app.ui.theme.TactileSurface
import com.gpsalarm.app.ui.theme.TactileToggle
import com.gpsalarm.app.ui.theme.arcadeColors
import com.gpsalarm.app.ui.theme.arcadeType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun AlarmListScreen(
    onOpenDiagnostics: () -> Unit,
    viewModel: AlarmListViewModel = alarmListViewModel(),
) {
    val alarms by viewModel.alarms.collectAsStateWithLifecycle()
    val colors = arcadeColors

    // Only one card is expanded (editing) at a time — tapping a card expands it in place and
    // collapses whichever other card was open, rather than navigating to a new screen.
    var expandedAlarmId by remember { mutableStateOf<Long?>(null) }
    // Settings and "new alarm" are floating trays that slide up over a dimmed home screen,
    // rather than separate screens — same mechanism (FloatingTray) for all three.
    var settingsOpen by remember { mutableStateOf(false) }
    var addAlarmType by remember { mutableStateOf<AlarmType?>(null) }

    // None of the above are nav destinations, so the system back button doesn't know about them
    // on its own — without this, back always fell straight through to exiting the app instead of
    // closing whatever's open first. A tray sits visually on top of an expanded card, so it takes
    // priority; only once everything's closed does back do its normal "exit app" thing.
    BackHandler(enabled = settingsOpen || addAlarmType != null || expandedAlarmId != null) {
        when {
            settingsOpen -> settingsOpen = false
            addAlarmType != null -> addAlarmType = null
            expandedAlarmId != null -> expandedAlarmId = null
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.background(colors.bgBase),
            containerColor = colors.bgBase,
            contentColor = colors.textPrimary,
            floatingActionButton = {
                // Hidden while a card is expanded: the editor's own Save button is the one
                // confirm action then, so a second "+" floating nearby would be ambiguous.
                if (expandedAlarmId == null) {
                    AddAlarmFab(onAdd = { type -> addAlarmType = type })
                }
            },
        ) { contentPadding ->
            Column(modifier = Modifier.fillMaxSize().padding(contentPadding)) {
                ClockHeader(onOpenSettings = { settingsOpen = true })

                if (alarms.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.Schedule, contentDescription = null, tint = colors.textDisabled, modifier = Modifier.size(56.dp))
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(alarms, key = { it.alarm.id }) { item ->
                            AlarmRow(
                                item = item,
                                expanded = expandedAlarmId == item.alarm.id,
                                onToggleExpanded = {
                                    expandedAlarmId = if (expandedAlarmId == item.alarm.id) null else item.alarm.id
                                },
                                onCollapse = { expandedAlarmId = null },
                                onToggle = { enabled -> viewModel.setEnabled(item.alarm, enabled) },
                                onDelete = { viewModel.delete(item.alarm) },
                                modifier = Modifier.animateItem(),
                            )
                        }
                    }
                }
            }
        }

        FloatingTray(visible = settingsOpen, onDismiss = { settingsOpen = false }) {
            SettingsPanel(onClose = { settingsOpen = false }, onOpenDiagnostics = onOpenDiagnostics)
        }
        FloatingTray(visible = addAlarmType == AlarmType.TIME, onDismiss = { addAlarmType = null }) {
            NewTimeAlarmTray(onClose = { addAlarmType = null })
        }
        FloatingTray(visible = addAlarmType == AlarmType.LOCATION, onDismiss = { addAlarmType = null }) {
            NewLocationAlarmTray(onClose = { addAlarmType = null })
        }
    }
}

/**
 * The shared "floating container" chrome for Settings and the two new-alarm trays: a scrim that
 * fades in on its own, and a tray — already reading as a bottom-sheet-style slab — that slides up
 * from off-screen rather than scaling in from whichever icon triggered it. Closable either by the
 * host's own "X" button (via [onDismiss]), or by dragging the tray down from anywhere on it.
 */
@Composable
private fun FloatingTray(visible: Boolean, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    val colors = arcadeColors
    val coroutineScope = rememberCoroutineScope()
    // A plain float, not an Animatable, while the finger is down: it's written synchronously from
    // the gesture callbacks below with no coroutine in between, so there's nothing for the single
    // settle animation launched on release to race against.
    var dragOffsetPx by remember { mutableFloatStateOf(0f) }
    var trayHeightPx by remember { mutableIntStateOf(0) }

    // Reset position each time the tray (re)opens, so a drag that didn't quite reach the
    // threshold last time doesn't leave it part-closed the next time it's shown.
    LaunchedEffect(visible) { if (visible) dragOffsetPx = 0f }

    fun settle(target: Float) {
        coroutineScope.launch {
            animate(initialValue = dragOffsetPx, targetValue = target, animationSpec = tween(220)) { value, _ ->
                dragOffsetPx = value
            }
            if (target != 0f) onDismiss()
        }
    }

    // Shared by both drag sources below: wherever the drag started, the decision at release is
    // always the same — past a third of the tray's own height, keep going from exactly where the
    // finger let go instead of snapping back first (an intentional close shouldn't read as "it
    // fought me, then gave up"); short of that, it's a near-miss and springs back, so an
    // accidental drag never closes the tray.
    fun releaseDrag() {
        if (dragOffsetPx >= trayHeightPx / 3f) {
            settle(trayHeightPx.toFloat() + 400f)
        } else {
            settle(0f)
        }
    }

    // Dragging from anywhere needs two cooperating mechanisms, not one, because the tray's body
    // is a mix of plain static content and genuinely scrollable content (Settings' and the new-
    // alarm trays' own scrollable column):
    //  - This nested scroll connection lets a drag that starts over that scrollable content hand
    //    off to dragging the tray once the content is already at its own scroll boundary, the same
    //    way any properly cooperating draggable sheet does — so you don't fight the list, you just
    //    keep dragging past where it stops.
    //  - The plain pointerInput drag detector further down covers everywhere else (headers,
    //    labels, spacers, buttons) that has no scrollable descendant to hand off through here at
    //    all. Compose's own scrollable already consumes the pointer input it uses before that
    //    detector would otherwise see it, so the two don't double-handle the same drag.
    val nestedScrollConnection = remember {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (dragOffsetPx <= 0f) return Offset.Zero
                val newOffset = (dragOffsetPx + available.y).coerceAtLeast(0f)
                val consumedY = newOffset - dragOffsetPx
                dragOffsetPx = newOffset
                return Offset(0f, consumedY)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (available.y <= 0f) return Offset.Zero
                dragOffsetPx += available.y
                return Offset(0f, available.y)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (dragOffsetPx <= 0f) return Velocity.Zero
                releaseDrag()
                return available
            }
        }
    }

    AnimatedVisibility(visible = visible, enter = fadeIn(tween(200)), exit = fadeOut(tween(200))) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.5f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        )
    }

    AnimatedVisibility(
        visible = visible,
        enter = slideInVertically(tween(320)) { fullHeight -> fullHeight },
        exit = slideOutVertically(tween(260)) { fullHeight -> fullHeight },
    ) {
        TactileSurface(
            shape = RoundedCornerShape(topStart = ArcadeRadius.lg, topEnd = ArcadeRadius.lg, bottomStart = 0.dp, bottomEnd = 0.dp),
            fillColor = colors.bgBase,
            outlineColor = colors.outline,
            shadowColor = colors.outline,
            pressed = false,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 72.dp)
                .offset { IntOffset(0, dragOffsetPx.roundToInt()) }
                .onSizeChanged { trayHeightPx = it.height }
                .nestedScroll(nestedScrollConnection)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragEnd = { releaseDrag() },
                        onDragCancel = { releaseDrag() },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            dragOffsetPx = (dragOffsetPx + dragAmount).coerceAtLeast(0f)
                        },
                    )
                }
                // Swallow taps so they don't fall through to the scrim's dismiss handler.
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Still a visible grab handle — the most discoverable spot even though the whole
                // tray can be dragged now.
                Box(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 36.dp, height = 4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(colors.outline),
                    )
                }
                content()
            }
        }
    }
}

/** Large live clock + date — the one headline numeral every other screen's clock shares visually. */
@Composable
private fun ClockHeader(onOpenSettings: () -> Unit) {
    val colors = arcadeColors
    var now by remember { mutableStateOf(LocalDateTime.now()) }
    LaunchedEffectTicker { now = LocalDateTime.now() }

    var gearSpin by remember { mutableStateOf(0f) }
    val gearRotation by animateFloatAsState(gearSpin, animationSpec = tween(260), label = "gearSpin")

    Row(
        modifier = Modifier.fillMaxWidth().padding(start = 24.dp, end = 16.dp, top = 32.dp, bottom = 16.dp),
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column {
            Row(verticalAlignment = Alignment.Top) {
                // Keyed on the formatted string itself, so this only replays when the displayed
                // minute actually changes — a quiet roll rather than a jump cut once a minute.
                AnimatedContent(
                    targetState = now.format(DateTimeFormatter.ofPattern("h:mm", Locale.US)),
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInVertically(tween(220)) { h -> h / 3 }) togetherWith
                            (fadeOut(tween(140)) + slideOutVertically(tween(140)) { h -> -h / 3 })
                    },
                    label = "clockTime",
                ) { timeText ->
                    Text(timeText, style = arcadeType.displayTime, color = colors.textPrimary)
                }
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    now.format(DateTimeFormatter.ofPattern("a", Locale.US)).uppercase(),
                    style = arcadeType.ticker,
                    color = colors.accentPrimary,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            Text(
                now.format(DateTimeFormatter.ofPattern("EEEE, MMM d, yyyy", Locale.US)).uppercase(),
                style = arcadeType.ticker,
                color = colors.textSecondary,
            )
        }
        IconButton(onClick = { gearSpin -= 90f; onOpenSettings() }) {
            Icon(
                Icons.Filled.Settings,
                contentDescription = "Settings",
                tint = colors.textPrimary,
                modifier = Modifier.rotate(gearRotation),
            )
        }
    }
}

@Composable
private fun LaunchedEffectTicker(onTick: () -> Unit) {
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            onTick()
            delay(15_000)
        }
    }
}

@Composable
private fun AlarmRow(
    item: AlarmWithDetails,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onCollapse: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = arcadeColors
    val alarm = item.alarm
    val isTime = alarm.type == AlarmType.TIME
    val accent = if (isTime) colors.accentPrimary else colors.accentSecondary
    val subtitle = if (isTime) {
        item.timeDetails?.let(::formatTimeSubtitle)
    } else {
        item.locationDetails?.let(::formatLocationSubtitle)
    }
    val cardShape = RoundedCornerShape(ArcadeRadius.md)
    val disabledAlpha = if (alarm.isEnabled) 1f else 0.55f

    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val cardContent: @Composable () -> Unit = {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(interactionSource = interactionSource, indication = null, onClick = onToggleExpanded),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = disabledAlpha))
                        .then(Modifier),
                    contentAlignment = Alignment.Center,
                ) {
                    val icon = if (isTime) Icons.Filled.Schedule else Icons.Filled.LocationOn
                    Icon(icon, contentDescription = null, tint = Color.White)
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    if (isTime && item.timeDetails != null) {
                        Text(
                            formatAlarmHeadline(item.timeDetails.hour, item.timeDetails.minute),
                            style = arcadeType.alarmTime,
                            color = if (alarm.isEnabled) colors.textPrimary else colors.textDisabled,
                        )
                    } else {
                        Text(
                            alarm.label,
                            style = arcadeType.title,
                            color = if (alarm.isEnabled) colors.textPrimary else colors.textDisabled,
                        )
                    }
                    if (!subtitle.isNullOrEmpty()) {
                        Text(
                            subtitle.uppercase(),
                            style = arcadeType.ticker,
                            color = colors.textSecondary,
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                TactileToggle(checked = alarm.isEnabled, onCheckedChange = onToggle)

                Spacer(modifier = Modifier.width(20.dp))

                val chevronRotation by animateFloatAsState(if (expanded) 180f else 0f, label = "chevron")
                Icon(
                    Icons.Filled.ExpandMore,
                    contentDescription = if (expanded) "Collapse" else "Expand to edit",
                    tint = colors.textSecondary,
                    modifier = Modifier.rotate(chevronRotation),
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(tween(260)) + fadeIn(tween(200, delayMillis = 80)),
                exit = shrinkVertically(tween(220)) + fadeOut(tween(140)),
            ) {
                Column(modifier = Modifier.fillMaxWidth().padding(top = 16.dp)) {
                    if (isTime) {
                        InlineTimeAlarmEditor(alarm = alarm, details = item.timeDetails, onDone = onCollapse)
                    } else {
                        InlineLocationAlarmEditor(alarm = alarm, details = item.locationDetails, onDone = onCollapse)
                    }
                }
            }
        }
    }

    // Always the same SwipeToDismissBox -> TactileSurface -> cardContent tree shape, whether
    // expanded or not — only the swipe-enable flags and press source change with [expanded].
    // Switching between two differently-shaped trees (e.g. an `if/else` that only wraps the
    // swipe box around the collapsed case) tears the whole subtree down and rebuilds it on every
    // expand/collapse, so the AnimatedVisibility inside cardContent() would be recreated already
    // in its target state instead of animating into it — the expand would just snap open instead
    // of sliding, no matter what enter/exit transition it's given.
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            val dismissed = value == SwipeToDismissBoxValue.StartToEnd
            if (dismissed) onDelete()
            dismissed
        },
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = modifier,
        // Slide-right-only: the other direction's gesture is disabled outright (not just
        // rejected in confirmValueChange) so the card doesn't even drag that way. Disabled
        // entirely while expanded — the card's own content has sliders/a map that would fight
        // a swipe gesture, so dismiss-by-swipe only applies to a collapsed card.
        enableDismissFromStartToEnd = !expanded,
        enableDismissFromEndToStart = false,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(cardShape)
                    .background(colors.danger)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color.White)
            }
        },
    ) {
        TactileSurface(
            shape = cardShape,
            fillColor = colors.bgSurface,
            outlineColor = colors.outline,
            shadowColor = colors.outline,
            pressed = !expanded && pressed,
            modifier = Modifier.fillMaxWidth(),
        ) {
            cardContent()
        }
    }
}

private fun formatAlarmHeadline(hour: Int, minute: Int): String {
    val h = if (hour % 12 == 0) 12 else hour % 12
    return "%d:%02d %s".format(Locale.US, h, minute, if (hour < 12) "AM" else "PM")
}

@Composable
private fun AddAlarmFab(onAdd: (AlarmType) -> Unit) {
    val colors = arcadeColors
    var expanded by remember { mutableStateOf(false) }

    // IntrinsicSize.Max makes both pills exactly as wide as whichever label is longer, rather
    // than guessing a fixed width — shared across both staggered items below.
    Column(horizontalAlignment = Alignment.End, modifier = Modifier.width(IntrinsicSize.Max)) {
        // Cascades outward from the FAB rather than both popping in together: the pill closer
        // to the trigger (Time) leads, Location follows a beat later.
        StaggeredFabReveal(visible = expanded, delayMillis = 70) {
            LabeledMiniFab(
                icon = Icons.Filled.LocationOn,
                label = "Location",
                iconColor = colors.accentSecondary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                expanded = false
                onAdd(AlarmType.LOCATION)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
        StaggeredFabReveal(visible = expanded, delayMillis = 0) {
            LabeledMiniFab(
                icon = Icons.Filled.Schedule,
                label = "Time",
                iconColor = colors.accentPrimary,
                modifier = Modifier.fillMaxWidth(),
            ) {
                expanded = false
                onAdd(AlarmType.TIME)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))

        val fabInteraction = remember { MutableInteractionSource() }
        val fabPressed by fabInteraction.collectIsPressedAsState()
        // The trigger morphs into a "close" cross rather than just sitting still while its own
        // pills fly out — one less static element in an otherwise very animated corner.
        val fabRotation by animateFloatAsState(if (expanded) 135f else 0f, animationSpec = tween(220), label = "fabRotate")
        TactileSurface(
            shape = CircleShape,
            fillColor = colors.accentPrimary,
            outlineColor = colors.outline,
            shadowColor = colors.outline,
            pressed = fabPressed,
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .clickable(interactionSource = fabInteraction, indication = null) { expanded = !expanded },
        ) {
            Icon(
                Icons.Filled.Add,
                contentDescription = if (expanded) "Close" else "Add alarm",
                tint = Color.White,
                modifier = Modifier.rotate(fabRotation),
            )
        }
    }
}

/** Delays its own reveal by [delayMillis] after [visible] turns true, so sibling calls with
 *  different delays cascade one after another instead of all animating at once. Collapses
 *  immediately (no delay) so closing the speed dial still feels snappy. */
@Composable
private fun StaggeredFabReveal(visible: Boolean, delayMillis: Int, content: @Composable () -> Unit) {
    var show by remember { mutableStateOf(false) }
    LaunchedEffect(visible) {
        if (visible) {
            delay(delayMillis.toLong())
            show = true
        } else {
            show = false
        }
    }
    AnimatedVisibility(
        visible = show,
        enter = fadeIn(tween(180)) + slideInVertically(
            animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow),
        ) { fullHeight -> fullHeight / 2 },
        exit = fadeOut(tween(120)) + slideOutVertically(tween(140)) { fullHeight -> fullHeight / 2 },
    ) {
        content()
    }
}

/** A type-choice button: icon kept (it's the recognizable part), now with its label alongside —
 *  neutral fill with just the icon colored, so it still reads as "a choice" against the solid
 *  primary "+" trigger below it. */
@Composable
private fun LabeledMiniFab(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    iconColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val colors = arcadeColors
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    TactileSurface(
        shape = RoundedCornerShape(ArcadeRadius.lg),
        fillColor = colors.bgSurfaceRaised,
        outlineColor = colors.outline,
        shadowColor = colors.outline,
        pressed = pressed,
        contentAlignment = Alignment.Center,
        modifier = modifier
            .height(52.dp)
            .clickable(interactionSource = interactionSource, indication = null, onClick = onClick),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(horizontal = 18.dp),
        ) {
            Icon(icon, contentDescription = null, tint = iconColor)
            Text(label, style = arcadeType.button, color = colors.textPrimary)
        }
    }
}
