package app.ringfile

import java.time.DayOfWeek

enum class Count(val suffix: String) { REPS("reps"), LEG("each leg"), ARM("each arm"), SIDE("each side"), SEC("seconds"), SECSIDE("seconds each side") }

class Move(
    val id: String,
    val name: String,
    val start: Int,
    val unit: Count,
    val how: List<String>,
    val easier: String? = null,
) {
    val timed get() = unit == Count.SEC || unit == Count.SECSIDE
}

val Moves: Map<String, Move> = listOf(
    Move("pushup", "Push-up", 12, Count.REPS, listOf("Hands under shoulders, slightly wider.", "Body in one line. Lower until your chest nearly touches.", "Push back up. Breathe out."), "wallpush"),
    Move("row", "Backpack row", 12, Count.REPS, listOf("Load a backpack with books. Hinge at the hips, back flat.", "Pull the bag to your ribs, elbows close.", "Lower it slowly."), "onearmrow"),
    Move("split", "Split squat", 10, Count.LEG, listOf("Long stance, front foot flat.", "Drop the back knee straight down.", "Push up through the front heel. Calf raises in the rest."), "chairsquat"),
    Move("pike", "Pike push-up", 8, Count.REPS, listOf("Hands and feet down, hips high.", "Bend elbows, head towards the floor ahead of your hands.", "Press back up."), "wallangel"),
    Move("slbridge", "Single-leg glute bridge", 12, Count.LEG, listOf("Lie back, one foot flat, other leg straight.", "Lift hips until shoulders to knee is one line.", "Squeeze, then lower slowly."), "bridge"),
    Move("plank", "Plank", 35, Count.SEC, listOf("Elbows under shoulders.", "Squeeze stomach and glutes, body in one line.", "Breathe. Stop if your back sags."), "deadbug"),
    Move("deadlift", "Single-leg deadlift", 8, Count.LEG, listOf("Stand on one leg, knee soft.", "Tip forward, free leg reaching back, back flat.", "Stand tall again, squeezing the glute."), "bridge"),
    Move("sideplank", "Side plank", 20, Count.SECSIDE, listOf("Elbow under shoulder, feet stacked.", "Lift hips into one straight line.", "Breathe, then change side."), "deadbug"),
    Move("wallpush", "Wall push-up", 12, Count.REPS, listOf("Hands on the wall at chest height.", "Body in one line. Chest towards the wall.", "Push back. Breathe out.")),
    Move("onearmrow", "One-arm backpack row", 12, Count.ARM, listOf("One hand on a chair, back flat.", "Pull the bag to your ribs with one arm.", "Lower it slowly.")),
    Move("chairsquat", "Chair squat", 10, Count.REPS, listOf("Stand in front of a chair, feet hip wide.", "Sit back until you touch the seat.", "Stand up through your heels.")),
    Move("wallangel", "Wall angel", 10, Count.REPS, listOf("Back and head against the wall.", "Arms up in a W, slide them overhead.", "Slide down slowly.")),
    Move("bridge", "Glute bridge", 12, Count.REPS, listOf("Lie back, both feet flat.", "Lift hips until shoulders to knees is one line.", "Squeeze, then lower slowly.")),
    Move("deadbug", "Dead bug", 8, Count.SIDE, listOf("Lie back, arms up, knees over hips.", "Reach one arm and the opposite leg away.", "Keep your lower back down.")),
).associateBy { it.id }

/** Seconds per item, then what to do. */
val WarmUp = listOf("March on the spot" to "Lift the knees, swing the arms.", "Arm circles" to "Small to big, forwards then back.", "Hip circles" to "Hands on hips, both directions.", "Easy squats" to "Half depth, slow and loose.", "Cat-cow" to "On hands and knees, round then arch.", "Leg swings" to "Hold a wall, each leg.")
val CoolDown = listOf("Chest stretch" to "Forearm on a doorway, turn away. Both sides.", "Thigh stretch" to "Hold a wall, heel to seat. Both sides.", "Hamstring stretch" to "One leg out, reach forward. Both sides.", "Hip flexor stretch" to "Kneel on one knee, ease forward. Both sides.", "Child's pose" to "Sit back on your heels, arms long.", "Slow breathing" to "In for 4, out for 6.")

/** One set of one move. */
data class Step(val move: String, val set: Int, val sets: Int, val pair: Int, val pairs: Int)

/** Moves in pairs, taking turns. The short one is for bad days. */
fun plan(day: DayOfWeek, week: Int, short: Boolean): List<Step> {
    val wed = day == DayOfWeek.WEDNESDAY
    val pairs = if (short) listOf(listOf("pushup", "split"), listOf("plank"))
    else listOf(listOf("pushup", "row"), listOf("split", "pike"), listOf(if (wed) "deadlift" else "slbridge", if (wed) "sideplank" else "plank"))
    // ponytail: weeks 9-12 harder variations and the week 13 re-test are not built yet
    val sets = if (short) 2 else if (week >= 4) 4 else 3
    return pairs.flatMapIndexed { p, pair -> (1..sets).flatMap { s -> pair.map { Step(it, s, sets, p + 1, pairs.size) } } }
}

/** Seconds to rest after step i: short when switching to the partner move, full after a round. */
fun restAfter(steps: List<Step>, i: Int, short: Boolean): Int {
    val now = steps[i]
    val next = steps.getOrNull(i + 1) ?: return 0
    val sameRound = next.pair == now.pair && next.set == now.set
    return if (sameRound) (if (short) 20 else 30) else (if (short) 45 else 75)
}

enum class Feel { EASY, RIGHT, HARD }

/** What to aim for next time. */
fun nextTarget(now: Int, timed: Boolean, feel: Feel): Int {
    val one = if (timed) 5 else 1
    val change = when (feel) { Feel.EASY -> 2 * one; Feel.RIGHT -> one; Feel.HARD -> -2 * one }
    return (now + change).coerceIn(if (timed) 15 else 5, if (timed) 60 else 20)
}
