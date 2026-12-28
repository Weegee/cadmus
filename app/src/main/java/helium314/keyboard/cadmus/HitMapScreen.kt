// SPDX-License-Identifier: GPL-3.0-only
package helium314.keyboard.cadmus

import android.content.Context
import android.graphics.Rect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import helium314.keyboard.keyboard.internal.keyboard_parser.floris.KeyCode
import helium314.keyboard.latin.R
import helium314.keyboard.latin.common.Constants
import helium314.keyboard.latin.utils.BackButton
import helium314.keyboard.latin.utils.NextScreenIcon
import helium314.keyboard.settings.Setting
import helium314.keyboard.settings.SettingsDestination
import helium314.keyboard.settings.preferences.Preference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

const val HIT_MAP = "cadmus_hit_map"
private const val MAX_POINTS = 3000
private const val MIN_SHOWN = 0.05f // of a key; less cannot be seen

fun createHitMapSetting(context: Context) =
    Setting(context, HIT_MAP, R.string.cadmus_hit_map, R.string.cadmus_hit_map_summary) {
        Preference(it.title, { SettingsDestination.navigateTo(SettingsDestination.HitMap) }, description = it.description) { NextScreenIcon() }
    }

@Composable
fun HitMapScreen(onClickBack: () -> Unit) {
    val ctx = LocalContext.current
    val result by produceState<Result<HitMap?>?>(null) {
        value = withContext(Dispatchers.IO) { runCatching { TypingRecorder.readNewest(ctx) { HitMap.of(it) } } }
    }
    HitMapContent(result?.getOrNull(), result == null, onClickBack)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HitMapContent(map: HitMap?, isLoading: Boolean, onClickBack: () -> Unit) = Scaffold(
    contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top),
    topBar = { TopAppBar(title = { Text(stringResource(R.string.cadmus_hit_map)) }, navigationIcon = { BackButton(onClickBack) }) },
) { innerPadding ->
    if (isLoading) return@Scaffold Box(Modifier.padding(innerPadding).fillMaxSize(), Alignment.Center) { CircularProgressIndicator() }
    if (map?.hasEnough != true) return@Scaffold Column(Modifier.padding(innerPadding).padding(horizontal = 16.dp)) {
        Text(stringResource(R.string.cadmus_hit_map_empty), Modifier.padding(vertical = 16.dp))
        SettingsCard(listOf { TypingRecorderSwitch() })
    }
    val context = LocalContext.current
    val learned = remember(map) {
        TouchLearning.ensure(context)
        TouchLearning.learnedOn(context, map.keys.filterKeys { Character.isLetter(it) })
    }
    var showsTaps by rememberSaveable { mutableStateOf(false) }
    BoxWithConstraints(Modifier.padding(innerPadding)) {
        // sideways the keyboard would leave no room for the text
        val share = if (maxWidth > maxHeight) 0.45f else 0.6f
        val keyboardWidth = min(maxWidth, maxHeight * share * (map.width.toFloat() / map.height))
        Column(Modifier.fillMaxSize()) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                SettingsCard(listOf {
                    Preference(stringResource(R.string.cadmus_show_taps), { showsTaps = !showsTaps },
                        description = stringResource(R.string.cadmus_show_taps_summary)) { Switch(showsTaps, { showsTaps = it }) }
                })
                if (map.misses.isEmpty()) Text(stringResource(R.string.cadmus_no_misses), Modifier.padding(vertical = 16.dp))
                else {
                    SettingsHeading(stringResource(R.string.cadmus_misses))
                    SettingsCard(map.misses.map { { MissRow(it) } })
                }
                if (learned != null && learned.keys.keys.any { learned.isShown(it) }) Text(stringResource(R.string.cadmus_learned_legend),
                    Modifier.padding(start = 16.dp, top = 16.dp, end = 16.dp),
                    MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                Text(pluralStringResource(R.plurals.cadmus_hit_map_taps, map.taps.size, map.taps.size), Modifier.padding(16.dp),
                    MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
            }
            Box(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom)), Alignment.Center) {
                KeyboardWithTaps(map, learned, showsTaps, Modifier.width(keyboardWidth).aspectRatio(map.width.toFloat() / map.height))
            }
        }
    }
}

private fun TouchModel.Profile.isShown(code: Int) =
    abs(offsetX(code, 0f)) >= MIN_SHOWN || abs(offsetY(code, 0f)) >= MIN_SHOWN

@Composable
private fun MissRow(miss: HitMap.Miss) {
    val key = keyName(miss.key)
    val title = when (miss.direction) {
        HitMap.Direction.LEFT -> R.string.cadmus_miss_left
        HitMap.Direction.RIGHT -> R.string.cadmus_miss_right
        HitMap.Direction.UP -> R.string.cadmus_miss_up
        HitMap.Direction.DOWN -> R.string.cadmus_miss_down
    }
    val hit = miss.hit.map { keyName(it) }
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
        Text(stringResource(title, key), style = MaterialTheme.typography.bodyLarge)
        Text(if (hit.size > 1) stringResource(R.string.cadmus_miss_two, miss.percent, hit[0], hit[1])
            else stringResource(R.string.cadmus_miss_one, miss.percent, hit[0]),
            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun keyName(code: Int) = if (code == Constants.CODE_SPACE) stringResource(R.string.cadmus_section_space_bar)
    else String(Character.toChars(code))

@Composable
private fun KeyboardWithTaps(map: HitMap, learned: TouchModel.Profile?, showsTaps: Boolean, modifier: Modifier) {
    val colors = MaterialTheme.colorScheme
    val textMeasurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.titleLarge.copy(color = colors.onSurface)
    val smallStyle = MaterialTheme.typography.labelLarge.copy(color = colors.onSurface)
    val description = stringResource(R.string.cadmus_hit_map_picture)
    val icons = mapOf(
        KeyCode.SHIFT to painterResource(R.drawable.sym_keyboard_shift_rounded),
        KeyCode.DELETE to painterResource(R.drawable.sym_keyboard_delete_rounded),
        KeyCode.EMOJI to painterResource(R.drawable.sym_keyboard_smiley_rounded),
        Constants.CODE_ENTER to painterResource(R.drawable.sym_keyboard_return_rounded),
    )
    val missed = map.misses.map { it.key }
    Canvas(modifier.semantics { contentDescription = description }) {
        val scale = size.width / map.width
        val gap = 3.dp.toPx()
        fun middle(key: Rect) = Offset(key.exactCenterX() * scale, key.exactCenterY() * scale)
        map.keys.forEach { (code, key) ->
            val isLetter = code > ' '.code
            drawRoundRect(if (isLetter || code == ' '.code) colors.surface else colors.surfaceContainerHighest,
                Offset(key.left * scale + gap, key.top * scale + gap), Size(key.width() * scale - 2 * gap, key.height() * scale - 2 * gap),
                CornerRadius(8.dp.toPx()))
            if (isLetter || code == KeyCode.SYMBOL_ALPHA || code == KeyCode.SYMBOL) {
                val text = textMeasurer.measure(if (isLetter) String(Character.toChars(code)) else "123", if (isLetter) style else smallStyle)
                drawText(text, topLeft = middle(key) - Offset(text.size.width / 2f, text.size.height / 2f))
            } else icons[code]?.let { icon ->
                val side = 24.dp.toPx()
                translate(middle(key).x - side / 2, middle(key).y - side / 2) {
                    with(icon) { draw(Size(side, side), colorFilter = ColorFilter.tint(colors.onSurface)) }
                }
            }
        }
        if (showsTaps) map.taps.takeLast(MAX_POINTS).sortedBy { it.hit != it.meant }.forEach { tap -> // misses on top
            val key = map.keys[tap.meant] ?: return@forEach
            drawCircle(if (tap.hit == tap.meant) colors.primary.copy(alpha = 0.5f) else colors.error, 2.dp.toPx(),
                Offset(map.positionX(key, tap.x) * scale, map.positionY(key, tap.y) * scale))
        } else map.areas.sortedBy { it.key in missed }.forEach { area ->
            val color = if (area.key in missed) colors.error else colors.primary
            val topLeft = Offset((area.x - area.radiusX) * scale, (area.y - area.radiusY) * scale)
            val oval = Size(2 * area.radiusX * scale, 2 * area.radiusY * scale)
            drawOval(color.copy(alpha = if (area.key in missed) 0.3f else 0.12f), topLeft, oval)
            drawOval(color, topLeft, oval, style = Stroke((if (area.key in missed) 2 else 1).dp.toPx()))
        }
        learned?.keys?.keys?.forEach { code -> // crosses, so that they differ from taps and ovals by shape
            val key = map.keys[code] ?: return@forEach
            if (!learned.isShown(code)) return@forEach
            val at = Offset(map.positionX(key, learned.offsetX(code, 0f)) * scale,
                map.positionY(key, learned.offsetY(code, 0f)) * scale)
            val inner = 7.dp.toPx() // open in the middle, where the letter stands
            val outer = 13.dp.toPx()
            listOf(Offset(1f, 0f), Offset(-1f, 0f), Offset(0f, 1f), Offset(0f, -1f)).forEach {
                drawLine(colors.onSurface, at + it * inner, at + it * outer, 2.dp.toPx())
            }
        }
    }
}
