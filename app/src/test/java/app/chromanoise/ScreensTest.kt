package app.chromanoise

import android.app.Application
import androidx.activity.ComponentActivity
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import app.chromanoise.alarm.Alarm
import app.chromanoise.alarm.AlarmStore
import app.chromanoise.audio.Presets
import app.chromanoise.data.TriggerSettings
import app.chromanoise.alarm.Ringing
import app.chromanoise.alarm.SnoozeLength
import app.chromanoise.audio.NoiseEngine
import app.chromanoise.data.AppearanceStore
import app.chromanoise.data.ThemeMode
import app.chromanoise.data.TriggerStore
import app.chromanoise.ui.AlarmsViewModel
import app.chromanoise.ui.AppRoot
import app.chromanoise.ui.ChromaNoiseTheme
import app.chromanoise.ui.MainViewModel
import app.chromanoise.ui.RingingScreen
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w384dp-h772dp-night-xhdpi")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<Application>()

    @Before fun reset() { playing(false); NoiseEngine.setTimer(null) }

    private fun playing(on: Boolean) = listOf("_isPlaying", "_isActive").forEach { name ->
        val f = NoiseEngine::class.java.getDeclaredField(name).apply { isAccessible = true }
        @Suppress("UNCHECKED_CAST")
        (f.get(NoiseEngine) as MutableStateFlow<Boolean>).value = on
    }

    private fun theme(mode: ThemeMode, black: Boolean = false) =
        AppearanceStore.get(app).let { it.update(it.appearance.value.copy(mode = mode, pureBlack = black)) }

    private fun shot(name: String) = rule.onRoot().captureRoboImage("shots/$name.png")

    private fun show(content: @Composable () -> Unit) = rule.setContent { ChromaNoiseTheme(content) }

    private fun home(full: Boolean) {
        val vm = MainViewModel(app)
        val alarms = AlarmsViewModel(app)
        if (full) {
            alarms.save(Alarm(id = 1, hour = 7, minute = 30, days = 31))
            alarms.save(Alarm(id = 2, hour = 9, minute = 0, days = 96))
            vm.savePreset("Rainy tent")
            TriggerStore.get(app).update { it.copy(chargerEnabled = true, preset = "Pink", scheduleEnabled = true) }
            NoiseEngine.setTimer(60)
            playing(true)
        } else {
            val store = AlarmStore.get(app)
            store.alarms.value.toList().forEach { store.delete(it.id) }
            TriggerStore.get(app).update { TriggerSettings() }
            vm.applyPreset(Presets.default)
        }
        show { AppRoot(vm, alarms, null, {}, {}, {}, {}) }
    }

    @Test fun homeFull() { theme(ThemeMode.DARK); home(true); shot("home-full-dark")
        rule.onNodeWithContentDescription("Next alarm").performClick(); shot("home-alarm-switched") }
    @Test fun homeEmpty() { theme(ThemeMode.DARK); home(false); shot("home-empty-dark") }
    @Test fun homeCustom() { theme(ThemeMode.DARK); val vm = MainViewModel(app); vm.editBands(List(32) { if (it % 5 < 3) 0.8f - it / 60f else 0.3f }); vm.finishEdit()
        show { AppRoot(vm, AlarmsViewModel(app), null, {}, {}, {}, {}) }; shot("home-custom-dark"); vm.applyPreset(Presets.default) }
    @Test fun homeLight() { theme(ThemeMode.LIGHT); home(true); shot("home-full-light") }
    @Test fun homeBlack() { theme(ThemeMode.DARK, black = true); home(true); shot("home-full-black") }
    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi", fontScale = 1.3f)
    fun homeSmallBigText() { theme(ThemeMode.DARK); home(true); shot("home-small-bigtext") }
    @Test fun shape() { theme(ThemeMode.DARK); home(true); rule.onNodeWithText("Shape").performClick(); shot("shape-dark") }

    private fun ring(r: Ringing) {
        var state by mutableStateOf(r)
        show { RingingScreen(state, {}, { state = state.copy(snoozeMinutes = it) }, {}) }
    }

    private val alarm = Ringing(1, "Alarm", 10)
    @Test fun ringDark() { theme(ThemeMode.DARK); ring(alarm); shot("ring-dark")
        rule.onNodeWithContentDescription("Longer snooze").performClick()
        rule.onNodeWithText("Snooze 15\u00A0min").assertExists(); shot("ring-plus") }
    @Test fun ringLight() { theme(ThemeMode.LIGHT); ring(alarm); shot("ring-light") }
    @Test fun ringBlack() { theme(ThemeMode.DARK, black = true); ring(alarm); shot("ring-black") }
    @Test fun ringTimer() { theme(ThemeMode.DARK)
        ring(Ringing(-1, "Time's up", 1, isTimer = true, detail = "5 min timer", endedAt = System.currentTimeMillis() - 65_000)); shot("ring-timer") }
    @Test fun ringOther() { theme(ThemeMode.DARK)
        ring(Ringing(-2, "Brisket is ready", 0, detail = "203°F", fromApp = "TempWatch")); shot("ring-other-app") }
    @Test @Config(qualifiers = "w360dp-h640dp-night-xhdpi", fontScale = 1.3f)
    fun ringSmallBigText() { theme(ThemeMode.DARK); ring(alarm.copy(label = "Wake up and feed the dogs", snoozeMinutes = SnoozeLength.MAX)); shot("ring-small-bigtext") }
}
