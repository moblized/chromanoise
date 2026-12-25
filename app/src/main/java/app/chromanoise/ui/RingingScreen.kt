package app.chromanoise.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedIconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.chromanoise.alarm.Ringing
import app.chromanoise.alarm.SnoozeLength
import app.chromanoise.alarm.TimeFormat
import app.chromanoise.clock.ClockText
import kotlinx.coroutines.delay
import java.time.Instant
import java.time.ZoneId

private val ClockDigits = TextStyle(fontFeatureSettings = "tnum")

/**
 * Full-screen "alarm is ringing" view, in the same card style as the Noise tab: a big clock,
 * a Snooze card with − / + for how long, and a large Stop.
 */
@Composable
fun RingingScreen(
    ringing: Ringing,
    onSnooze: () -> Unit,
    onSnoozeMinutes: (Int) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val now by produceState(System.currentTimeMillis()) {
        while (true) {
            value = System.currentTimeMillis()
            delay(1_000 - value % 1_000)
        }
    }
    val minute = now / 60_000
    val (time, suffix) = remember(minute) {
        val t = Instant.ofEpochMilli(now).atZone(ZoneId.systemDefault())
        TimeFormat.timeParts(context, t.hour, t.minute)
    }
    val date = remember(minute) { TimeFormat.longDate(now) }
    val glow = rememberInfiniteTransition(label = "glow").animateFloat(
        initialValue = 0.85f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(1_800, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow",
    )
    val scheme = MaterialTheme.colorScheme

    Column(
        modifier
            .fillMaxSize()
            .background(scheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 16.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // The clock gets the room the buttons leave, so a small screen can't push Stop off the bottom.
        Column(
            Modifier.fillMaxWidth().weight(1f),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(shape = CircleShape, color = scheme.surfaceContainerHigh, contentColor = scheme.onSurface) {
                Row(
                    Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        if (ringing.isTimer) AppIcons.Hourglass else AppIcons.Alarm,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        ringing.label,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().heightIn(min = 144.dp), contentAlignment = Alignment.Center) {
                // A slow, soft glow in the theme's colour behind the clock.
                Canvas(Modifier.matchParentSize()) {
                    val center = Offset(size.width / 2, size.height / 2)
                    val r = size.minDimension * 0.85f * glow.value
                    drawCircle(
                        Brush.radialGradient(
                            listOf(scheme.primaryContainer.copy(alpha = 0.85f), Color.Transparent),
                            center = center,
                            radius = r,
                        ),
                        radius = r,
                        center = center,
                    )
                }
                val endedAt = ringing.endedAt
                if (ringing.isTimer && endedAt != null) {
                    // Like Google Clock: how long ago it ran out, counting up — "−0:05".
                    Text(
                        "−" + ClockText.clock(now - endedAt),
                        fontSize = 88.sp,
                        fontWeight = FontWeight.Light,
                        color = scheme.onBackground,
                        style = ClockDigits,
                        maxLines = 1,
                    )
                } else Row {
                    Text(
                        time,
                        fontSize = 96.sp,
                        fontWeight = FontWeight.Light,
                        color = scheme.onBackground,
                        style = ClockDigits,
                        maxLines = 1,
                        modifier = Modifier.alignByBaseline(),
                    )
                    if (suffix != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            suffix,
                            fontSize = 26.sp,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.alignByBaseline(),
                        )
                    }
                }
            }
            // Which timer it was, or the other app's message; your own alarms show the date.
            if (ringing.detail.isNotBlank()) {
                Text(ringing.detail, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            }
            if (!ringing.isTimer && ringing.fromApp == null) {
                Text(date, style = MaterialTheme.typography.bodyLarge, color = scheme.onSurfaceVariant)
            }
            ringing.fromApp?.let {
                Text(
                    "From $it",
                    style = MaterialTheme.typography.bodyMedium,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (ringing.flipEnabled) {
                FlipTip(
                    if (ringing.isTimer || !ringing.canSnooze) "Turn the phone face down to stop" else "Turn the phone face down to snooze",
                )
            }
            if (ringing.canSnooze) {
                if (ringing.isTimer) {
                    AddMinuteCard(onClick = onSnooze)
                } else {
                    SnoozeCard(
                        minutes = ringing.snoozeMinutes,
                        ringsAt = TimeFormat.time(context, now + ringing.snoozeMinutes * 60_000L),
                        onSnooze = onSnooze,
                        onMinutes = onSnoozeMinutes,
                    )
                }
            }
            Button(
                onClick = onStop,
                shape = RoundedCornerShape(32.dp),
                modifier = Modifier.fillMaxWidth().height(96.dp),
            ) {
                Icon(AppIcons.Stop, contentDescription = null, modifier = Modifier.size(28.dp))
                Spacer(Modifier.width(12.dp))
                Text("Stop", fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun FlipTip(text: String) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconBadge(AppIcons.Phone)
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Tap to snooze. The round − / + on either side change for how long, without snoozing yet. */
@Composable
private fun SnoozeCard(minutes: Int, ringsAt: String, onSnooze: () -> Unit, onMinutes: (Int) -> Unit) {
    Surface(
        onClick = onSnooze,
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().heightIn(min = 96.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            StepButton(AppIcons.Minus, "Shorter snooze", enabled = minutes > SnoozeLength.MIN) {
                onMinutes(SnoozeLength.shorter(minutes))
            }
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Snooze ${"$minutes min".unbroken()}",
                    style = MaterialTheme.typography.titleLarge.merge(ClockDigits),
                    textAlign = TextAlign.Center,
                )
                Text(
                    "Rings again at ${ringsAt.unbroken()}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            StepButton(AppIcons.Add, "Longer snooze", enabled = minutes < SnoozeLength.MAX) {
                onMinutes(SnoozeLength.longer(minutes))
            }
        }
    }
}

/** Big enough to hit half asleep. */
@Composable
private fun StepButton(icon: ImageVector, description: String, enabled: Boolean, onClick: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    OutlinedIconButton(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        colors = IconButtonDefaults.outlinedIconButtonColors(
            containerColor = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
        ),
        border = BorderStroke(1.dp, if (enabled) scheme.primary.copy(alpha = 0.5f) else scheme.outlineVariant),
        modifier = Modifier.size(64.dp),
    ) {
        Icon(icon, contentDescription = description, modifier = Modifier.size(28.dp))
    }
}

/** A finished timer: one more minute. */
@Composable
private fun AddMinuteCard(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp),
    ) {
        Row(
            Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            IconBadge(AppIcons.Add)
            Column {
                Text("1 more minute", style = MaterialTheme.typography.titleLarge)
                Text(
                    "Then it rings again",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
