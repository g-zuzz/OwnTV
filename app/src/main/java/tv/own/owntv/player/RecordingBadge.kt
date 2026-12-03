package tv.own.owntv.player

import tv.own.owntv.ui.theme.hudShade
import tv.own.owntv.ui.theme.hudInk
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.tv.material3.Text
import kotlinx.coroutines.delay
import org.koin.compose.koinInject
import tv.own.owntv.R
import tv.own.owntv.core.recording.RecordingActivityTracker
import tv.own.owntv.core.settings.SettingsRepository
import tv.own.owntv.core.theme.AnimationLevel

/**
 * "REC", over the picture, for as long as anything is being recorded.
 *
 * The status pill carries recordings everywhere else in the app, but the shell hides the pill
 * during fullscreen playback — so this is the only thing standing between a user and an hour of
 * recording they had no idea was happening. It renders nothing at all when nothing is recording.
 *
 * It does not say *what* is recording. The programme title would be a second line over the picture,
 * and the question this badge answers is "is my provider's connection busy right now?", which needs
 * no title. The Recordings screen has the details.
 */
@Composable
fun RecordingBadge(modifier: Modifier = Modifier) {
    val tracker: RecordingActivityTracker = koinInject()
    val settings: SettingsRepository = koinInject()
    val active by tracker.active.collectAsStateWithLifecycle()
    if (active.isEmpty()) return

    val animation by settings.animationLevel.collectAsStateWithLifecycle(initialValue = AnimationLevel.FULL)

    // The blink is what makes a red dot read as "recording" rather than as an error marker; with
    // Animations off the dot stays lit and nothing runs.
    //
    // A stepped blink, not a smooth pulse: this sits over full-screen video for as long as a recording
    // runs, and an infinite animation makes the UI draw a new frame on every vsync over the picture,
    // on a box that is also decoding it. Flipping once a second costs one frame a second. The value is
    // read in the draw phase, so a flip redraws the dot without recomposing the badge.
    val blink = animation != AnimationLevel.OFF
    var dim by remember { mutableStateOf(false) }
    if (blink) {
        LaunchedEffect(Unit) {
            try {
                while (true) {
                    delay(BLINK_MS)
                    dim = !dim
                }
            } finally {
                dim = false
            }
        }
    }

    Row(
        modifier = modifier
            .padding(top = 18.dp, end = 22.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(hudShade(0.55f))
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(
            Modifier
                .size(8.dp)
                .graphicsLayer { alpha = if (dim) DIM_ALPHA else 1f }
                .clip(CircleShape)
                .background(RecordingRed),
        )
        Text(
            text = stringResource(R.string.recording_badge),
            color = hudInk,
            fontSize = 11.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** The same warning red the rest of the app uses for a failure, which is also what a REC dot is. */
private val RecordingRed = Color(0xFFEF4444)

private const val BLINK_MS = 1_000L
private const val DIM_ALPHA = 0.25f
