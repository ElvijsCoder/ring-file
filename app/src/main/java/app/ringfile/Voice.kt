package app.ringfile

import android.content.Context
import android.media.MediaPlayer

// Recorded with the Kokoro speech model (voice af_nicole); one clip for each line of guide().
private val CueClips = mapOf(
    "Sit comfortably. Let your shoulders drop, and close your eyes." to R.raw.cue_00,
    "Breathe in through your nose, and let the breath out slowly." to R.raw.cue_01,
    "Let breathing be easy now. Just notice it." to R.raw.cue_02,
    "Count each breath out, up to ten. Then start again." to R.raw.cue_03,
    "If your mind wandered, that is normal. Come back to one." to R.raw.cue_04,
    "Notice your forehead and jaw. Let them soften." to R.raw.cue_05,
    "Now your shoulders, arms and hands. Heavy and still." to R.raw.cue_06,
    "Your chest and belly, rising and falling." to R.raw.cue_07,
    "Your legs and feet, resting on the ground." to R.raw.cue_08,
    "Stay with the whole body, breathing." to R.raw.cue_09,
    "Thoughts can come and go. No need to follow them." to R.raw.cue_10,
    "Think of one thing you are glad of today." to R.raw.cue_11,
    "Soften your forehead, jaw and shoulders." to R.raw.cue_12,
    "Feel your body resting, and the breath moving through it." to R.raw.cue_13,
    "Gently notice the room again. Open your eyes when you are ready." to R.raw.cue_14,
)

/** Plays one clip at a time. */
class Voice(private val context: Context) {
    private var player: MediaPlayer? = null

    fun stop() {
        player?.release()
        player = null
    }

    private fun play(clip: Int) {
        stop()
        player = MediaPlayer.create(context, clip)?.also { it.start() }
    }

    fun breath(goingIn: Boolean) = play(if (goingIn) R.raw.breath_in else R.raw.breath_out)
    fun cue(text: String) {
        CueClips[text]?.let(::play)
    }
}
