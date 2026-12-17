package com.mindwave.pro.audio

/** How well-supported a programme's intended effect is. Shown on every programme. */
enum class Evidence(val label: String) {
    BACKGROUND("Background sound"),
    EXPLORATORY("Exploratory – evidence mixed"),
    EXPERIMENTAL("Experimental research"),
    ALTERNATIVE("Alternative tuning – not a proven treatment")
}

data class SoundPreset(
    val id: String,
    val name: String,
    val category: String,
    val config: SoundConfig,
    val description: String,
    val evidence: Evidence,
    val headphonesRequired: Boolean = config.toneMode == ToneMode.BINAURAL,
    val custom: Boolean = false
)

/** A goal on the "What do you want to achieve?" selector. */
data class Goal(
    val id: String,
    val title: String,
    val presetId: String,
    val activityRoute: String,
    val activityLabel: String,
    val suggestedMinutes: Int
)

object Presets {

    private fun binaural(carrier: Double, beat: Double, min: Int, fade: Int = 15, sweep: Double? = null,
                         noise: NoiseType = NoiseType.NONE, nature: NatureSound = NatureSound.NONE) =
        SoundConfig(ToneMode.BINAURAL, carrier, beat, sweep, 0.7, noise, 0.25, nature, 0.4, 0.5, min, fade)

    private fun iso(carrier: Double, beat: Double, min: Int, noise: NoiseType = NoiseType.NONE,
                    nature: NatureSound = NatureSound.NONE) =
        SoundConfig(ToneMode.ISOCHRONIC, carrier, beat, null, 0.6, noise, 0.25, nature, 0.4, 0.5, min, 10)

    private fun tone(hz: Double, min: Int, nature: NatureSound = NatureSound.NONE) =
        SoundConfig(ToneMode.PURE_TONE, hz, 1.0, null, 0.5, NoiseType.NONE, 0.0, nature, 0.4, 0.4, min, 10)

    private fun ambience(noise: NoiseType, nature: NatureSound, min: Int) =
        SoundConfig(ToneMode.OFF, 200.0, 1.0, null, 0.0, noise, 0.5, nature, 0.6, 0.5, min, 10)

    val all: List<SoundPreset> = listOf(
        // Delta
        SoundPreset("delta_sleep", "Deep Sleep Delta", "Delta", binaural(180.0, 2.5, 45, 60, nature = NatureSound.RAIN),
            "2.5 Hz beat over gentle rain for winding down at night.", Evidence.EXPLORATORY),
        SoundPreset("delta_descent", "Sleep Descent Sweep", "Delta", binaural(180.0, 8.0, 30, 30, sweep = 2.0, noise = NoiseType.BROWN),
            "Beat glides from 8 Hz to 2 Hz across the session.", Evidence.EXPLORATORY),
        SoundPreset("delta_ocean", "Ocean Delta", "Delta", binaural(160.0, 3.0, 40, 45, nature = NatureSound.OCEAN),
            "Slow ocean swell with a 3 Hz beat.", Evidence.EXPLORATORY),
        SoundPreset("delta_iso", "Delta Pulses (speakers)", "Delta", iso(150.0, 3.0, 30, NoiseType.BROWN),
            "Isochronic 3 Hz pulses – works on TV speakers.", Evidence.EXPLORATORY),
        // Theta
        SoundPreset("meditation", "Theta Meditation", "Theta", binaural(200.0, 6.0, 30),
            "6 Hz beat for meditation and imagery.", Evidence.EXPLORATORY),
        SoundPreset("theta_imagery", "Visualisation Theta", "Theta", binaural(210.0, 5.0, 25, nature = NatureSound.STREAM),
            "5 Hz beat with a flowing stream.", Evidence.EXPLORATORY),
        SoundPreset("self_hypnosis", "Self-Hypnosis Descent", "Theta", binaural(200.0, 10.0, 25, 20, sweep = 5.0, noise = NoiseType.PINK),
            "Beat glides from 10 Hz to 5 Hz for relaxation scripts.", Evidence.EXPLORATORY),
        SoundPreset("theta_iso", "Theta Pulses (speakers)", "Theta", iso(220.0, 6.0, 20, NoiseType.PINK),
            "Isochronic 6 Hz pulses.", Evidence.EXPLORATORY),
        SoundPreset("creative", "Creative Flow", "Theta", binaural(200.0, 7.5, 20, nature = NatureSound.STREAM),
            "Alpha–theta border beat for brainstorming.", Evidence.EXPLORATORY),
        // Alpha
        SoundPreset("relaxation", "Alpha Relaxation", "Alpha", binaural(200.0, 10.0, 20),
            "10 Hz beat for relaxed attention.", Evidence.EXPLORATORY),
        SoundPreset("stress_relief", "Stress Release", "Alpha", binaural(190.0, 9.0, 20, nature = NatureSound.OCEAN),
            "9 Hz beat with ocean waves.", Evidence.EXPLORATORY),
        SoundPreset("alpha_rain", "Calm Rain Alpha", "Alpha", binaural(200.0, 10.0, 30, nature = NatureSound.RAIN),
            "Rain with a 10 Hz beat.", Evidence.EXPLORATORY),
        SoundPreset("clear_thinking", "Clear Thinking", "Alpha", binaural(220.0, 12.0, 20, noise = NoiseType.PINK),
            "12 Hz beat over soft pink noise.", Evidence.EXPLORATORY),
        SoundPreset("memory", "Memory Session", "Alpha", binaural(210.0, 10.0, 20, noise = NoiseType.PINK),
            "Calm 10 Hz background for memory practice.", Evidence.EXPLORATORY),
        SoundPreset("alpha_iso", "Alpha Pulses (speakers)", "Alpha", iso(200.0, 10.0, 20),
            "Isochronic 10 Hz pulses.", Evidence.EXPLORATORY),
        SoundPreset("reading", "Reading & Study", "Alpha", binaural(220.0, 11.0, 45, noise = NoiseType.BROWN),
            "Low 11 Hz beat with brown noise for long study blocks.", Evidence.EXPLORATORY),
        // Beta
        SoundPreset("focus", "Beta Focus", "Beta", binaural(220.0, 15.0, 25),
            "15 Hz beat for concentration sessions.", Evidence.EXPLORATORY),
        SoundPreset("problem_solving", "Problem Solving", "Beta", binaural(230.0, 14.0, 25, noise = NoiseType.PINK),
            "14 Hz beat with pink noise.", Evidence.EXPLORATORY),
        SoundPreset("performance", "Alert Performance", "Beta", binaural(240.0, 18.0, 20),
            "18 Hz beat for alertness.", Evidence.EXPLORATORY),
        SoundPreset("beta_iso", "Beta Pulses (speakers)", "Beta", iso(240.0, 16.0, 20),
            "Isochronic 16 Hz pulses.", Evidence.EXPLORATORY),
        SoundPreset("reasoning", "Reasoning Session", "Beta", binaural(220.0, 14.0, 20, noise = NoiseType.BROWN),
            "14 Hz beat with brown noise.", Evidence.EXPLORATORY),
        SoundPreset("energy_sweep", "Wake-Up Sweep", "Beta", binaural(220.0, 8.0, 15, 10, sweep = 18.0),
            "Beat glides from 8 Hz up to 18 Hz.", Evidence.EXPLORATORY),
        // Gamma
        SoundPreset("gamma", "40 Hz Gamma Research", "Gamma", binaural(200.0, 40.0, 15),
            "40 Hz binaural difference. A single-session study found no attention benefit.", Evidence.EXPERIMENTAL),
        SoundPreset("gamma_iso", "40 Hz Pulses Research", "Gamma", iso(250.0, 40.0, 15),
            "40 Hz isochronic stimulation for experiments.", Evidence.EXPERIMENTAL),
        SoundPreset("gamma_35", "35 Hz Gamma", "Gamma", binaural(220.0, 35.0, 15),
            "35 Hz binaural difference.", Evidence.EXPERIMENTAL),
        // Tones
        SoundPreset("tone_432", "432 Hz Tone", "Tones", tone(432.0, 15),
            "432 Hz alternative-tuning reference tone.", Evidence.ALTERNATIVE, false),
        SoundPreset("tone_528", "528 Hz Tone", "Tones", tone(528.0, 15),
            "528 Hz audible tone for listening exploration.", Evidence.ALTERNATIVE, false),
        SoundPreset("tone_432_stream", "432 Hz with Stream", "Tones", tone(432.0, 20, NatureSound.STREAM),
            "432 Hz tone mixed with a stream.", Evidence.ALTERNATIVE, false),
        // Ambience
        SoundPreset("rain", "Rain", "Ambience", ambience(NoiseType.NONE, NatureSound.RAIN, 60),
            "Synthesised rain – no tones.", Evidence.BACKGROUND, false),
        SoundPreset("ocean", "Ocean Waves", "Ambience", ambience(NoiseType.NONE, NatureSound.OCEAN, 60),
            "Synthesised ocean swell.", Evidence.BACKGROUND, false),
        SoundPreset("wind", "Wind", "Ambience", ambience(NoiseType.NONE, NatureSound.WIND, 60),
            "Gusting wind.", Evidence.BACKGROUND, false),
        SoundPreset("stream", "Forest Stream", "Ambience", ambience(NoiseType.NONE, NatureSound.STREAM, 60),
            "Flowing stream.", Evidence.BACKGROUND, false),
        SoundPreset("white", "White Noise", "Ambience", ambience(NoiseType.WHITE, NatureSound.NONE, 60),
            "Masks distracting sounds.", Evidence.BACKGROUND, false),
        SoundPreset("pink", "Pink Noise", "Ambience", ambience(NoiseType.PINK, NatureSound.NONE, 60),
            "Softer, balanced noise.", Evidence.BACKGROUND, false),
        SoundPreset("brown", "Brown Noise", "Ambience", ambience(NoiseType.BROWN, NatureSound.NONE, 60),
            "Deep, rumbling noise.", Evidence.BACKGROUND, false),
        SoundPreset("silence_control", "Neutral Control (pink noise)", "Ambience", ambience(NoiseType.PINK, NatureSound.NONE, 30),
            "Use as the control condition in sound-versus-silence experiments.", Evidence.BACKGROUND, false)
    )

    val categories: List<String> = listOf("Delta", "Theta", "Alpha", "Beta", "Gamma", "Tones", "Ambience")

    fun byId(id: String?): SoundPreset? = all.firstOrNull { it.id == id }

    val goals: List<Goal> = listOf(
        Goal("relax", "Relax and release stress", "stress_relief", "breathing", "Breathing exercise", 20),
        Goal("meditate", "Deep meditation", "meditation", "wellness", "Guided meditation", 30),
        Goal("study", "Concentration and study", "focus", "exercise/ATTENTION", "Attention training", 25),
        Goal("create", "Creative brainstorming", "creative", "exercise/CREATIVITY", "Creativity exercise", 20),
        Goal("sleep", "Sleep preparation", "delta_sleep", "sleep", "Sleep & recovery", 30),
        Goal("hypnosis", "Self-hypnosis", "self_hypnosis", "guided/self_hypnosis", "Relaxation script", 25),
        Goal("clear", "Clear thinking", "clear_thinking", "exercise/REASONING", "Reasoning training", 20),
        Goal("memory", "Memory training", "memory", "exercise/WORKING_MEMORY", "Working-memory training", 20)
    )
}
