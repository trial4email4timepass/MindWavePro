package com.mindwave.pro.wellness

/** One spoken line followed by a silent pause. */
data class ScriptLine(val text: String, val pauseSec: Int)

data class GuidedScript(
    val id: String,
    val title: String,
    val category: String,
    val description: String,
    val backgroundPresetId: String?,
    val lines: List<ScriptLine>
) {
    val approxMinutes: Int
        get() = ((lines.sumOf { it.pauseSec } + lines.sumOf { it.text.split(" ").size } * 0.4) / 60.0).toInt() + 1
}

private fun l(text: String, pause: Int = 6) = ScriptLine(text, pause)

object Scripts {

    val all: List<GuidedScript> = listOf(
        GuidedScript(
            "mindful_breath", "Mindfulness of Breathing", "Mindfulness",
            "Rest attention on the breath and gently return when the mind wanders.", "relaxation",
            listOf(
                l("Welcome. Find a comfortable position, sitting or lying down.", 4),
                l("Let your eyes close, or rest your gaze softly on one spot.", 5),
                l("Take one slow breath in through your nose, and let it go.", 6),
                l("Now let the breath find its own natural rhythm. There is nothing to change.", 8),
                l("Notice where you feel the breath most clearly. The nostrils, the chest, or the belly.", 10),
                l("Rest your attention there, feeling each breath arrive and leave.", 15),
                l("The mind will wander. That is normal. When you notice it, simply return to the breath.", 20),
                l("Each return is one repetition of attention training.", 20),
                l("Notice the small pause at the end of each out breath.", 20),
                l("If thoughts appear, label them gently: thinking. Then come back.", 25),
                l("Stay with the next ten breaths, counting each out breath silently.", 40),
                l("Now widen your attention to the whole body sitting here.", 12),
                l("Notice the sounds around you, without judging them.", 12),
                l("When you are ready, open your eyes and carry this steadiness with you.", 3)
            )
        ),
        GuidedScript(
            "body_scan", "Progressive Muscle Relaxation", "Relaxation",
            "Tense and release muscle groups from feet to face.", "alpha_rain",
            listOf(
                l("Lie or sit comfortably. We will tense each muscle group for a few seconds, then release.", 4),
                l("Curl your toes and tense your feet. Hold.", 5),
                l("And release. Notice the difference between tension and relaxation.", 10),
                l("Tighten your calves by pointing your toes upward. Hold.", 5),
                l("Release, and let the legs become heavy.", 10),
                l("Squeeze your thighs and buttocks. Hold.", 5),
                l("Let go completely.", 10),
                l("Tighten your stomach muscles. Hold.", 5),
                l("Release, and breathe freely into the belly.", 10),
                l("Make fists with both hands and tense your arms. Hold.", 5),
                l("Open your hands and let the arms rest.", 10),
                l("Raise your shoulders up towards your ears. Hold.", 5),
                l("Drop the shoulders and feel the release.", 10),
                l("Scrunch your face, eyes and jaw. Hold.", 5),
                l("Release. Let the jaw soften and the forehead smooth.", 12),
                l("Scan the whole body for any remaining tension, and breathe into it.", 25),
                l("Rest here for a few more breaths.", 20),
                l("When you are ready, gently move your fingers and toes and return.", 3)
            )
        ),
        GuidedScript(
            "self_hypnosis", "Self-Hypnosis-Style Deep Relaxation", "Self-hypnosis",
            "A counting-down relaxation with imagery. A relaxation technique, not clinical hypnotherapy.", "self_hypnosis",
            listOf(
                l("This is a guided relaxation using focused imagery. You remain aware and in control the whole time.", 4),
                l("Fix your eyes on a point slightly above eye level, and keep looking at it.", 10),
                l("Notice your eyelids becoming heavier. When they want to close, let them close.", 10),
                l("Take a deep breath, and as you breathe out, let your body sink a little deeper.", 8),
                l("In a moment I will count down from ten. With each number, allow yourself to relax twice as deeply.", 4),
                l("Ten. Nine. Letting go.", 6),
                l("Eight. Seven. Heavier and calmer.", 6),
                l("Six. Five. Drifting deeper.", 6),
                l("Four. Three. Comfortable and safe.", 6),
                l("Two. One. Deeply relaxed.", 10),
                l("Imagine a staircase leading down to a peaceful place. Each step takes you further into calm.", 15),
                l("At the bottom is a place where you feel completely at ease. Notice what you see there.", 20),
                l("Notice the sounds, the temperature, and the feeling of being calm.", 20),
                l("Choose one helpful suggestion for yourself, such as: I stay calm and focused when it matters.", 5),
                l("Repeat it silently three times.", 20),
                l("Now I will count from one to five. At five you will be fully alert and refreshed.", 3),
                l("One. Two. Energy returning.", 4),
                l("Three. Four. Becoming alert.", 4),
                l("Five. Eyes open, wide awake and refreshed.", 2)
            )
        ),
        GuidedScript(
            "visualization", "Safe-Place Visualisation", "Visualisation",
            "Build a detailed calming place in the mind's eye.", "theta_imagery",
            listOf(
                l("Close your eyes and take three slow breaths.", 12),
                l("Picture a place where you feel safe and relaxed. Real or imagined.", 12),
                l("Look around. What colours do you see?", 12),
                l("What can you hear in this place?", 12),
                l("Notice the air. Is it warm or cool? Is there a breeze?", 12),
                l("Feel the ground beneath you.", 12),
                l("Let a feeling of ease spread through your whole body.", 20),
                l("Know that you can return here whenever you need a moment of calm.", 15),
                l("Take one more slow breath, and open your eyes.", 2)
            )
        ),
        GuidedScript(
            "affirmations", "Positive Affirmations", "Affirmations",
            "Slow, realistic affirmations with space to repeat them.", "relaxation",
            listOf(
                l("Breathe slowly. Repeat each phrase silently after you hear it.", 4),
                l("I can learn and improve with practice.", 8),
                l("I give my full attention to one thing at a time.", 8),
                l("Mistakes are part of learning.", 8),
                l("I can stay calm even when things are difficult.", 8),
                l("I treat myself with the same kindness I give others.", 8),
                l("Small steps every day add up.", 8),
                l("I rest well, and I wake ready for the day.", 8),
                l("Take one more slow breath, and carry these words with you.", 2)
            )
        ),
        GuidedScript(
            "stress_reset", "Five-Minute Stress Reset", "Stress management",
            "Grounding with the 5-4-3-2-1 senses technique and slow breathing.", "stress_relief",
            listOf(
                l("Let's take a short pause. Sit comfortably and breathe out slowly.", 6),
                l("Look around and notice five things you can see.", 15),
                l("Notice four things you can feel, such as your feet on the floor.", 15),
                l("Listen for three things you can hear.", 15),
                l("Notice two things you can smell, or two scents you like.", 12),
                l("And one thing you can taste.", 8),
                l("Now breathe in for four counts, and out for six counts.", 30),
                l("Ask yourself: what is the one next step I can take?", 12),
                l("You can return to this reset any time.", 2)
            )
        ),
        GuidedScript(
            "sleep_prep", "Sleep Preparation", "Sleep",
            "Slow the body and mind down for bed.", "delta_sleep",
            listOf(
                l("Lie down in bed and let the mattress take your full weight.", 8),
                l("Breathe in gently, and let a long, slow breath out.", 10),
                l("Let today be finished. Anything left to do can wait for tomorrow.", 10),
                l("Relax your forehead. Your eyes. Your jaw.", 12),
                l("Let your shoulders sink and your arms grow heavy.", 12),
                l("Let your legs and feet become heavy and warm.", 12),
                l("Picture a slow wave rolling up the beach, and slowly back out.", 20),
                l("With each wave, you drift a little further towards sleep.", 30),
                l("There is nothing you need to do now except rest.", 40)
            )
        )
    )

    fun byId(id: String?): GuidedScript? = all.firstOrNull { it.id == id }
}

data class BreathPattern(val name: String, val description: String, val phases: List<Pair<String, Int>>)

object BreathPatterns {
    val all = listOf(
        BreathPattern("Box breathing", "4-4-4-4 · steadying and focus",
            listOf("Breathe in" to 4, "Hold" to 4, "Breathe out" to 4, "Hold" to 4)),
        BreathPattern("4-7-8", "Long exhale · winding down",
            listOf("Breathe in" to 4, "Hold" to 7, "Breathe out" to 8)),
        BreathPattern("Coherent", "About 5.5 breaths per minute",
            listOf("Breathe in" to 5, "Breathe out" to 6)),
        BreathPattern("Calming 4-6", "Exhale longer than inhale",
            listOf("Breathe in" to 4, "Breathe out" to 6))
    )
}
