package app.ringfile

import android.content.Context
import android.media.MediaPlayer

// Recorded with the Kokoro speech model (voice af_nicole); one clip for each line of guide().
private val CueClips = mapOf(
    "Sit comfortably. Let your shoulders drop, and close your eyes." to R.raw.cue_00,
    "Breathe in through your nose, and let the breath out slowly." to R.raw.cue_01,
    "Let breathing be easy now. Just notice it." to R.raw.cue_02,
    "Count each breath out, up to ten. Then start again." to R.raw.cue_03,
    "No need to count now. Rest in the quiet." to R.raw.cue_04,
    "If you have drifted, gently come back to the breath." to R.raw.cue_05,
    "Let the whole body rest, from your head to your feet." to R.raw.cue_06,
    "Nothing to do. Just sit." to R.raw.cue_07,
    "Notice how quiet you have become." to R.raw.cue_08,
    "If your mind wandered, that is normal. Come back to one." to R.raw.cue_09,
    "Notice your forehead and jaw. Let them soften." to R.raw.cue_10,
    "Now your shoulders, arms and hands. Heavy and still." to R.raw.cue_11,
    "Your chest and belly, rising and falling." to R.raw.cue_12,
    "Your legs and feet, resting on the ground." to R.raw.cue_13,
    "Stay with the whole body, breathing." to R.raw.cue_14,
    "Thoughts can come and go. No need to follow them." to R.raw.cue_15,
    "Think of one thing you are glad of today." to R.raw.cue_16,
    "Soften your forehead, jaw and shoulders." to R.raw.cue_17,
    "Feel your body resting, and the breath moving through it." to R.raw.cue_18,
    "Gently notice the room again. Open your eyes when you are ready." to R.raw.cue_19,
    "So… hum." to R.raw.cue_20,
    "My thoughts can pass. I don't need to follow them." to R.raw.cue_21,
    "I am here, in this breath." to R.raw.cue_22,
    "The air around me is the air within me." to R.raw.cue_23,
    "I am part of all of this." to R.raw.cue_24,
    "Om… shanti." to R.raw.cue_25,
    "That was then. I am here now." to R.raw.cue_26,
    "I can put this worry down for a while." to R.raw.cue_27,
    "What I cannot change, I let be." to R.raw.cue_28,
    "May I be at peace with what is around me." to R.raw.cue_29,
    "May I be happy." to R.raw.cue_30,
    "I can breathe before I react." to R.raw.cue_31,
    "Everyone is carrying something." to R.raw.cue_32,
    "May they be happy too." to R.raw.cue_33,
    "There is something good right in front of me." to R.raw.cue_34,
    "Shreem… shreem." to R.raw.cue_35,
    "I am open to wealth." to R.raw.cue_36,
    "Money can come to me with ease." to R.raw.cue_37,
    "Opportunities find me, and I notice them." to R.raw.cue_38,
    "When the door opens, I walk through." to R.raw.cue_39,
    "I am worthy of abundance." to R.raw.cue_40,
    "I can trust my judgement and decide." to R.raw.cue_41,
    "Notice the sounds around you. Let each one come and go." to R.raw.cue_42,
    "Now notice the quiet they sit in." to R.raw.cue_43,
    "Rest in that space, inside you and around you." to R.raw.cue_44,
    "Stillness is here whenever you come back." to R.raw.cue_45,
    "Picture one worry as a small cloud." to R.raw.cue_46,
    "Watch it drift across a wide sky." to R.raw.cue_47,
    "The sky stays, whatever passes through it." to R.raw.cue_48,
    "Peace does not need everything to be finished." to R.raw.cue_49,
    "Bring to mind someone you love. May they be happy." to R.raw.cue_50,
    "Now someone you barely know. May they be happy." to R.raw.cue_51,
    "Now someone who irritates you. May they be happy too, if only a little." to R.raw.cue_52,
    "You can carry this warmth into your day." to R.raw.cue_53,
    "Picture yourself facing a choice, calm and clear." to R.raw.cue_54,
    "See yourself decide, and feel sure of it." to R.raw.cue_55,
    "Picture something good arriving, and let yourself receive it." to R.raw.cue_56,
    "You have done enough for now. Good things have room to arrive." to R.raw.cue_57,
    "As you breathe out, hear this." to R.raw.cue_58,
    "Rest now. Nothing to chase." to R.raw.cue_59,
    "Close your eyes, and take one slow breath." to R.raw.cue_60,
    "Take this with you." to R.raw.cue_61,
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
