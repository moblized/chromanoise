@file:OptIn(ExperimentalMaterial3Api::class)

package app.chromanoise.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.chromanoise.alarm.Alarm
import app.chromanoise.alarm.AlarmText
import app.chromanoise.alarm.TimeFormat
import app.chromanoise.audio.Preset
import app.chromanoise.audio.Presets
import app.chromanoise.data.TriggerSettings
import app.chromanoise.data.TriggerStore
import app.chromanoise.playback.ChargerWatch
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

private val TIMER_OPTIONS = listOf(15, 30, 60, 120, 480)

private val PRESET_DOTS = mapOf(
    "White" to Color(0xFFEDEDF2),
    "Pink" to Color(0xFFF4A6C6),
    "Brown" to Color(0xFFB0835E),
    "Grey" to Color(0xFF9C9CA8),
    "Blue" to Color(0xFF86B6FF),
    "Violet" to Color(0xFFB99CFF),
)

private val Tabular = TextStyle(fontFeatureSettings = "tnum")

/**
 * The Noise tab, laid out as cards for tonight: what's playing, the sleep timer, the next
 * alarm, the bedside-charger auto-start and the sounds. "Shape" opens the full spectrum
 * editor in place of the cards.
 *
 * @param alarms every alarm, for the "Next alarm" card.
 */
@Composable
fun NoiseScreen(
    vm: MainViewModel,
    alarms: List<Alarm>,
    onAlarmToggle: (Alarm, Boolean) -> Unit,
    onOpenAlarms: () -> Unit,
    onNewAlarm: () -> Unit,
    onOpenAppearance: () -> Unit,
    onPlayPressed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bands by vm.bands.collectAsStateWithLifecycle()
    val presetName by vm.presetName.collectAsStateWithLifecycle()
    val volume by vm.volume.collectAsStateWithLifecycle()
    val saved by vm.savedPresets.collectAsStateWithLifecycle()
    val playing by vm.isPlaying.collectAsStateWithLifecycle()
    val active by vm.isActive.collectAsStateWithLifecycle()
    val timerEndsAt by vm.timerEndsAt.collectAsStateWithLifecycle()
    val timerChoice by vm.timerChoice.collectAsStateWithLifecycle()
    val playingName by vm.playingName.collectAsStateWithLifecycle()

    // While playing, show what's really playing: the bedside charger may have started another sound.
    val shownName = if (active) playingName else presetName
    val otherSound = if (shownName == presetName) null else (Presets.builtIn + saved).find { it.name == shownName }

    var shaping by rememberSaveable { mutableStateOf(false) }
    var showSave by rememberSaveable { mutableStateOf(false) }
    var showTrigger by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<Preset?>(null) }
    // The alarm switched from the card stays on the card (now off) instead of jumping to the next one.
    var pinnedAlarmId by rememberSaveable { mutableStateOf<Int?>(null) }

    val togglePlay = {
        onPlayPressed()
        vm.togglePlay()
    }

    if (shaping) {
        ShapeScreen(
            bands = bands,
            presetName = presetName,
            playing = playing,
            active = active,
            onBandsChange = vm::editBands,
            onEditFinished = vm::finishEdit,
            onTogglePlay = togglePlay,
            onSave = { showSave = true },
            onDone = { shaping = false },
            modifier = modifier,
        )
    } else {
        val next = alarms.filter { it.isOn && it.nextAt != null }.minByOrNull { it.nextAt!! }
        val cardAlarm = pinnedAlarmId?.let { id -> alarms.find { it.id == id } } ?: next
        Column(
            modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header(onOpenAppearance)
            NowPlayingCard(
                presetName = shownName,
                bands = otherSound?.bands ?: bands,
                playing = playing,
                active = active,
                volume = volume,
                onVolume = vm::setVolume,
                onShape = {
                    otherSound?.let(vm::applyPreset) // edit the sound you're hearing
                    shaping = true
                },
                onTogglePlay = togglePlay,
            )
            Row(
                Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SleepTimerCard(
                    endsAt = timerEndsAt,
                    choice = timerChoice,
                    onPick = vm::setTimer,
                    onExtend = vm::extendTimer,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
                NextAlarmCard(
                    alarm = cardAlarm,
                    onToggle = { alarm, on ->
                        pinnedAlarmId = alarm.id
                        onAlarmToggle(alarm, on)
                    },
                    onOpen = onOpenAlarms,
                    onNew = onNewAlarm,
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                )
            }
            BedsideCard(onOpenSettings = { showTrigger = true })
            SoundsSection(
                selected = shownName,
                saved = saved,
                onPick = vm::applyPreset,
                onSave = { showSave = true },
                onDelete = { pendingDelete = it },
            )
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showSave) SaveDialog(onSave = { vm.savePreset(it); showSave = false }, onDismiss = { showSave = false })

    if (showTrigger) TriggerDialog(onDismiss = { showTrigger = false })

    pendingDelete?.let { p ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete “${p.name}”?") },
            confirmButton = {
                TextButton(onClick = { vm.deletePreset(p); pendingDelete = null }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { pendingDelete = null }) { Text("Cancel") } },
        )
    }
}

/** "Pink noise" for a built-in sound, the name itself for a saved one. */
private fun soundTitle(name: String): String = when {
    name == MainViewModel.CUSTOM -> "Custom sound"
    Presets.builtIn.any { it.name == name } -> "$name noise"
    else -> name
}

@Composable
private fun Header(onOpenAppearance: () -> Unit) {
    val now = rememberMinuteClock()
    val (title, date) = remember(now / 60_000) {
        val hour = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault()).hour
        val title = when (hour) {
            in 4..11 -> "This morning"
            in 12..16 -> "Today"
            else -> "Tonight"
        }
        title to TimeFormat.longDate(now)
    }
    Row(Modifier.padding(top = 8.dp), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
            Text(date, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        AppearanceButton(onOpenAppearance)
    }
}

@Composable
private fun NowPlayingCard(
    presetName: String,
    bands: List<Float>,
    playing: Boolean,
    active: Boolean,
    volume: Float,
    onVolume: (Float) -> Unit,
    onShape: () -> Unit,
    onTogglePlay: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val onCard = scheme.onPrimaryContainer
    Surface(
        shape = RoundedCornerShape(28.dp),
        color = scheme.primaryContainer,
        contentColor = onCard,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        when {
                            playing -> "NOW PLAYING"
                            active -> "FADING OUT"
                            else -> "READY"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        letterSpacing = 1.sp,
                        color = onCard.copy(alpha = 0.85f),
                    )
                    Text(
                        soundTitle(presetName),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onShape,
                    border = BorderStroke(1.dp, onCard.copy(alpha = 0.4f)),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = onCard),
                    contentPadding = PaddingValues(horizontal = 14.dp),
                ) { Text("Shape") }
                FilledIconButton(onClick = onTogglePlay, modifier = Modifier.size(56.dp), shape = CircleShape) {
                    Icon(
                        if (playing) AppIcons.Pause else AppIcons.Play,
                        contentDescription = if (playing) "Stop" else "Play",
                        modifier = Modifier.size(28.dp),
                    )
                }
            }
            MiniSpectrum(
                bands = bands,
                lit = playing || active,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .clickable(onClickLabel = "Shape the sound", onClick = onShape),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(AppIcons.Speaker, contentDescription = null, tint = onCard.copy(alpha = 0.85f))
                Spacer(Modifier.width(12.dp))
                Slider(
                    value = volume,
                    onValueChange = onVolume,
                    colors = SliderDefaults.colors(
                        thumbColor = onCard,
                        activeTrackColor = onCard,
                        inactiveTrackColor = onCard.copy(alpha = 0.25f),
                    ),
                    modifier = Modifier.weight(1f).semantics { contentDescription = "Volume" },
                )
            }
        }
    }
}

/** The sound's shape as small rainbow bars; brighter while it plays. Tap opens the editor. */
@Composable
private fun MiniSpectrum(bands: List<Float>, lit: Boolean, modifier: Modifier = Modifier) {
    val colors = if (LocalDarkTheme.current) BAND_COLORS_DARK else BAND_COLORS_LIGHT
    val alpha by animateFloatAsState(if (lit) 1f else 0.6f, label = "spectrum")
    Canvas(modifier.semantics { contentDescription = "Sound shape" }) {
        val n = bands.size
        if (n == 0) return@Canvas
        val gap = 3.dp.toPx()
        val w = (size.width - gap * (n - 1)) / n
        val minH = 3.dp.toPx()
        val r = minOf(w / 2, 3.dp.toPx())
        bands.forEachIndexed { i, v ->
            val h = maxOf(v * size.height, minH)
            drawRoundRect(
                color = colors[i % colors.size].copy(alpha = alpha * if (v <= 0.005f) 0.4f else 1f),
                topLeft = Offset(i * (w + gap), size.height - h),
                size = Size(w, h),
                cornerRadius = CornerRadius(r),
            )
        }
    }
}

/** A rounded card in the surface colour; tappable when [onClick] is given. */
@Composable
private fun HomeCard(onClick: (() -> Unit)?, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(24.dp)
    val color = MaterialTheme.colorScheme.surfaceContainerHigh
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = color, modifier = modifier, content = content)
    } else {
        Surface(shape = shape, color = color, modifier = modifier, content = content)
    }
}

@Composable
private fun CardLabel(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun SleepTimerCard(
    endsAt: Long?,
    choice: Int?,
    onPick: (Int?) -> Unit,
    onExtend: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val remaining = rememberCountdown(endsAt)
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        HomeCard(onClick = { menu = true }, modifier = Modifier.fillMaxSize()) {
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                CardLabel("Sleep timer")
                Text(
                    if (endsAt == null) "Off" else formatRemaining(remaining),
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Light,
                    style = Tabular,
                    maxLines = 1,
                )
                Text(
                    when {
                        endsAt == null -> "Tap for more lengths"
                        choice != null -> "left of ${timerText(choice)}"
                        else -> "left"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val pad = PaddingValues(horizontal = 4.dp)
                    if (endsAt == null) {
                        FilledTonalButton(onClick = { onPick(30) }, contentPadding = pad, modifier = Modifier.weight(1f)) {
                            Text("30 min", maxLines = 1)
                        }
                        FilledTonalButton(onClick = { onPick(60) }, contentPadding = pad, modifier = Modifier.weight(1f)) {
                            Text("1 h", maxLines = 1)
                        }
                    } else {
                        FilledTonalButton(onClick = { onExtend(15) }, contentPadding = pad, modifier = Modifier.weight(1f)) {
                            Text("+15 min", maxLines = 1)
                        }
                        OutlinedButton(onClick = { onPick(null) }, contentPadding = pad, modifier = Modifier.weight(1f)) {
                            Text("Off", maxLines = 1)
                        }
                    }
                }
            }
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            DropdownMenuItem(text = { Text("Off") }, onClick = { onPick(null); menu = false })
            TIMER_OPTIONS.forEach { m ->
                DropdownMenuItem(text = { Text(timerText(m)) }, onClick = { onPick(m); menu = false })
            }
        }
    }
}

private fun timerText(minutes: Int) = if (minutes < 60) "$minutes min" else "${minutes / 60} h"

@Composable
private fun NextAlarmCard(
    alarm: Alarm?,
    onToggle: (Alarm, Boolean) -> Unit,
    onOpen: () -> Unit,
    onNew: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val now = rememberMinuteClock()
    HomeCard(onClick = if (alarm == null) onNew else onOpen, modifier = modifier) {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            CardLabel("Next alarm")
            if (alarm == null) {
                Text("None", fontSize = 32.sp, fontWeight = FontWeight.Light, maxLines = 1)
                Text(
                    "No alarms on",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                FilledTonalButton(onClick = onNew, modifier = Modifier.fillMaxWidth()) { Text("New alarm", maxLines = 1) }
            } else {
                val (time, suffix) = TimeFormat.timeParts(context, alarm.hour, alarm.minute)
                val faded = if (alarm.isOn) 1f else 0.6f
                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        time,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Light,
                        style = Tabular,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = faded),
                    )
                    if (suffix != null) {
                        Spacer(Modifier.width(4.dp))
                        Text(
                            suffix,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp),
                        )
                    }
                }
                val at = alarm.nextAt
                val snoozed = alarm.snoozedUntil
                Text(
                    when {
                        snoozed != null -> "Snoozed until ${TimeFormat.time(context, snoozed)}"
                        alarm.isOn && at != null -> "${TimeFormat.day(at)} · in ${AlarmText.duration(at - now)}"
                        else -> AlarmText.describeDays(alarm.days, Locale.getDefault())
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.weight(1f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (alarm.isOn) "On" else "Off",
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Switch(
                        checked = alarm.isOn,
                        onCheckedChange = { onToggle(alarm, it) },
                        modifier = Modifier.semantics { contentDescription = "Alarm on" },
                    )
                }
            }
        }
    }
}

/** On/off for "start on the wireless charger"; tapping the card opens all the Auto-start settings. */
@Composable
private fun BedsideCard(onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val store = remember { TriggerStore.get(context) }
    val s by store.settings.collectAsStateWithLifecycle()
    HomeCard(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconBadge(AppIcons.Moon)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text("Bedside charger", style = MaterialTheme.typography.titleSmall)
                Text(
                    bedsideText(context, s),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (s.scheduleEnabled) {
                    Text(
                        "Also starts every night at ${TimeFormat.time(context, s.hour, s.minute)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Switch(
                checked = s.chargerEnabled,
                onCheckedChange = { on ->
                    store.update { it.copy(chargerEnabled = on) }
                    ChargerWatch.sync(context)
                    // Samsung may put the watcher to sleep overnight: show the "Allow" step.
                    if (on && !isUnrestricted(context)) onOpenSettings()
                },
                modifier = Modifier.semantics { contentDescription = "Start on the wireless charger" },
            )
        }
    }
}

private fun bedsideText(context: Context, s: TriggerSettings): String {
    val sound = s.preset.ifBlank { "your last sound" }
    if (!s.chargerEnabled) return "Off · starts $sound when you put the phone on your wireless charger"
    val window = if (s.chargerNightOnly) {
        ", ${TimeFormat.time(context, s.nightFrom / 60, s.nightFrom % 60)} – ${TimeFormat.time(context, s.nightTo / 60, s.nightTo % 60)}"
    } else ""
    return "Starts $sound when you charge wirelessly$window"
}

@Composable
internal fun IconBadge(icon: ImageVector) {
    Box(
        Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.secondaryContainer),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun SoundsSection(
    selected: String,
    saved: List<Preset>,
    onPick: (Preset) -> Unit,
    onSave: () -> Unit,
    onDelete: (Preset) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Sounds",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onSave) {
                Icon(AppIcons.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("Save current")
            }
        }
        (Presets.builtIn + saved).chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { p ->
                    SoundChip(
                        preset = p,
                        selected = selected == p.name,
                        onClick = { onPick(p) },
                        onDelete = { onDelete(p) },
                        modifier = Modifier.weight(1f),
                    )
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun SoundChip(
    preset: Preset,
    selected: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        selected = selected,
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) scheme.primaryContainer else scheme.surfaceContainer,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        border = if (selected) BorderStroke(1.5.dp, scheme.primary) else BorderStroke(1.dp, scheme.outlineVariant),
        modifier = modifier.height(48.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                Modifier
                    .size(12.dp)
                    .clip(CircleShape)
                    .background(PRESET_DOTS[preset.name] ?: scheme.primary)
                    // Outline so the White dot still shows on the light theme.
                    .border(1.dp, scheme.outline.copy(alpha = 0.6f), CircleShape),
            )
            Text(
                preset.name,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (!preset.builtIn && selected) {
                Icon(
                    AppIcons.Close,
                    contentDescription = "Delete ${preset.name}",
                    modifier = Modifier.size(18.dp).clip(CircleShape).clickable(onClick = onDelete),
                )
            }
        }
    }
}

/** The full spectrum editor, shown in place of the cards while shaping the sound. */
@Composable
private fun ShapeScreen(
    bands: List<Float>,
    presetName: String,
    playing: Boolean,
    active: Boolean,
    onBandsChange: (List<Float>) -> Unit,
    onEditFinished: () -> Unit,
    onTogglePlay: () -> Unit,
    onSave: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    BackHandler(onBack = onDone)
    Column(
        modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDone) { Icon(AppIcons.Close, contentDescription = "Close") }
            Spacer(Modifier.width(4.dp))
            Column(Modifier.weight(1f)) {
                Text("Shape the sound", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    soundTitle(presetName),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            "Drag across the bars. Low pitches are on the left, high on the right.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SpectrumEditor(
            bands = bands,
            playing = active,
            onBandsChange = onBandsChange,
            onEditFinished = onEditFinished,
            modifier = Modifier.fillMaxWidth().weight(1f),
        )
        Row(
            Modifier.padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            FilledIconButton(onClick = onTogglePlay, modifier = Modifier.size(52.dp), shape = CircleShape) {
                Icon(
                    if (playing) AppIcons.Pause else AppIcons.Play,
                    contentDescription = if (playing) "Stop" else "Play",
                )
            }
            OutlinedButton(onClick = onSave, modifier = Modifier.weight(1f).height(52.dp)) { Text("Save as sound") }
            Button(onClick = onDone, modifier = Modifier.weight(1f).height(52.dp)) { Text("Done") }
        }
    }
}

@Composable
private fun SaveDialog(onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val trimmed = name.trim()
    val taken = trimmed.equals(MainViewModel.CUSTOM, ignoreCase = true) ||
        Presets.builtIn.any { it.name.equals(trimmed, ignoreCase = true) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save this sound") },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(24) },
                singleLine = true,
                label = { Text("Name") },
                isError = taken,
                supportingText = { if (taken) Text("That name is already used by a built-in sound") },
            )
        },
        confirmButton = {
            TextButton(enabled = trimmed.isNotEmpty() && !taken, onClick = { onSave(trimmed) }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Milliseconds left until [endsAt], ticking once a second; 0 when there's no timer. */
@Composable
private fun rememberCountdown(endsAt: Long?): Long {
    val remaining by produceState(initialValue = 0L, endsAt) {
        if (endsAt == null) {
            value = 0L
            return@produceState
        }
        while (true) {
            val left = (endsAt - System.currentTimeMillis()).coerceAtLeast(0L)
            value = left
            if (left == 0L) break
            delay((left - 1) % 1000 + 1)
        }
    }
    return remaining
}

private fun formatRemaining(ms: Long): String {
    val totalSeconds = (ms + 999) / 1000
    val h = totalSeconds / 3600
    val m = (totalSeconds % 3600) / 60
    val s = totalSeconds % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
