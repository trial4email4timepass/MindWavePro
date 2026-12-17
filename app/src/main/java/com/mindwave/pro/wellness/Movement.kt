package com.mindwave.pro.wellness

data class Move(val name: String, val seconds: Int, val cue: String)

data class MovementRoutine(val id: String, val title: String, val position: String, val description: String, val moves: List<Move>) {
    val totalSeconds: Int get() = moves.sumOf { it.seconds }
}

/** Gentle routines, including ones that can be done lying in bed or seated. */
object MovementRoutines {
    val all = listOf(
        MovementRoutine("bed", "In-bed activation", "Lying down",
            "Gentle movement for limited mobility. Move only within a comfortable range.",
            listOf(
                Move("Ankle pumps", 45, "Point your toes away, then pull them towards you. Keep a steady rhythm."),
                Move("Fist clench and open", 40, "Squeeze both hands into fists, then spread the fingers wide."),
                Move("Arm raises", 45, "Lift one arm towards the ceiling and lower it slowly. Alternate arms."),
                Move("Shoulder squeezes", 40, "Gently draw your shoulder blades together, hold, release."),
                Move("Heel slides", 45, "If comfortable, slide one heel towards you and back. Alternate legs."),
                Move("Neck turns", 30, "Slowly turn your head to one side, then the other."),
                Move("Air punches", 45, "Punch forward with alternate arms at a brisk but comfortable pace."),
                Move("Deep breaths", 40, "Breathe in deeply through the nose and out slowly through the mouth.")
            )),
        MovementRoutine("seated", "Seated cardio", "Seated",
            "Raise your heart rate gently from a chair or wheelchair.",
            listOf(
                Move("Seated march", 60, "Lift knees alternately as if marching. Swing your arms."),
                Move("Arm circles", 40, "Arms out to the sides, small circles forward then backward."),
                Move("Seated punches", 45, "Punch forward and across your body, alternating arms."),
                Move("Toe taps", 45, "Tap toes forward and back quickly."),
                Move("Overhead reaches", 45, "Reach up with alternate arms as if climbing a rope."),
                Move("Trunk twists", 40, "Hands on chest, rotate gently left and right."),
                Move("Seated march – fast", 60, "Pick up the pace if comfortable."),
                Move("Cool-down breathing", 45, "Slow breaths, long exhale.")
            )),
        MovementRoutine("standing", "Standing brisk routine", "Standing",
            "A short brisk routine. Keep a chair nearby for support.",
            listOf(
                Move("March on the spot", 60, "Lift your knees and swing your arms."),
                Move("Chair sit-to-stand", 45, "Stand up from a chair and sit back down with control."),
                Move("Wall push-ups", 45, "Hands on a wall, bend and straighten the arms."),
                Move("Side steps", 45, "Step side to side, arms swinging."),
                Move("Heel raises", 40, "Hold the chair, rise onto your toes and lower slowly."),
                Move("Brisk march", 60, "March faster if comfortable."),
                Move("Stretch and breathe", 45, "Reach up tall, breathe slowly, relax.")
            ))
    )

    fun byId(id: String?) = all.firstOrNull { it.id == id }
}
