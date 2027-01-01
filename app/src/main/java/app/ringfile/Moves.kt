package app.ringfile

import java.time.DayOfWeek

// The programme as data and rules. No Android here, so all of it is unit tested.

enum class Count(val suffix: String) { REPS("reps"), LEG("each leg"), ARM("each arm"), SIDE("each side"), SEC("seconds"), SECSIDE("seconds each side") }

class Move(val id: String, val name: String, val group: String, val start: Int, val unit: Count, val how: List<String>) {
    val timed get() = unit == Count.SEC || unit == Count.SECSIDE
}

private fun m(group: String, id: String, name: String, start: Int, unit: Count, vararg how: String) =
    Move(id, name, group, start, unit, how.toList())

val Library: List<Move> = listOf(
    m("Push", "wallpush", "Wall push-up", 12, Count.REPS, "Hands on the wall at chest height.", "Body in one line. Chest towards the wall.", "Push back. Breathe out."),
    m("Push", "tablepush", "Table-edge push-up", 10, Count.REPS, "Hands on a sturdy table edge.", "Lower your chest to the edge.", "Push back up in one line."),
    m("Push", "kneepush", "Knee push-up", 10, Count.REPS, "Knees down, hands under shoulders.", "Lower your chest, hips in line.", "Push back up."),
    m("Push", "pushup", "Push-up", 12, Count.REPS, "Hands under shoulders, slightly wider.", "Body in one line. Lower until your chest nearly touches.", "Push back up. Breathe out."),
    m("Push", "slowpush", "Slow push-up", 8, Count.REPS, "Set up as for a push-up.", "Take three seconds to lower.", "Pause just off the floor, then push up."),
    m("Push", "feetpush", "Feet-raised push-up", 8, Count.REPS, "Feet on a chair, hands on the floor.", "Lower slowly, body in one line.", "Push back up."),

    m("Pull", "ytraise", "Back Y-T raise", 10, Count.REPS, "Lie face down, arms forward in a Y.", "Lift arms and chest a little.", "Move to a T, then lower."),
    m("Pull", "onearmrow", "One-arm backpack row", 12, Count.ARM, "One hand on a chair, back flat.", "Pull the bag to your ribs with one arm.", "Lower it slowly."),
    m("Pull", "row", "Backpack row", 12, Count.REPS, "Load a backpack with books. Hinge at the hips, back flat.", "Pull the bag to your ribs, elbows close.", "Lower it slowly."),
    m("Pull", "pausedrow", "Paused backpack row", 10, Count.REPS, "Use a heavier backpack.", "Pull to your ribs and hold for two seconds.", "Lower it slowly."),
    m("Pull", "bandrow", "Band row", 12, Count.REPS, "Sit, legs straight, band around your feet.", "Pull your hands to your ribs.", "Return slowly. For when you have bands."),
    m("Pull", "pullapart", "Band pull-apart", 12, Count.REPS, "Hold a band in front, arms straight.", "Pull it apart to your chest.", "Return slowly. For when you have bands."),

    m("Legs", "chairsquat", "Chair squat", 10, Count.REPS, "Stand in front of a chair, feet hip wide.", "Sit back until you touch the seat.", "Stand up through your heels."),
    m("Legs", "squat", "Squat", 12, Count.REPS, "Feet shoulder wide.", "Sit back and down, chest up.", "Drive up through your heels."),
    m("Legs", "packsquat", "Backpack squat", 10, Count.REPS, "Hug a loaded backpack to your chest.", "Squat down, chest up.", "Stand tall."),
    m("Legs", "lunge", "Reverse lunge", 8, Count.LEG, "Stand tall.", "Step back and drop the back knee.", "Push through the front heel to return."),
    m("Legs", "split", "Split squat", 10, Count.LEG, "Long stance, front foot flat.", "Drop the back knee straight down.", "Push up through the front heel. Calf raises in the rest."),
    m("Legs", "rearsplit", "Rear-foot-raised split squat", 8, Count.LEG, "Back foot on a chair, front foot well forward.", "Lower the back knee towards the floor.", "Push up through the front heel."),
    m("Legs", "calf", "Calf raise", 15, Count.REPS, "Hold a wall for balance.", "Rise onto your toes.", "Lower slowly."),

    m("Shoulders", "wallangel", "Wall angel", 10, Count.REPS, "Back and head against the wall.", "Arms up in a W, slide them overhead.", "Slide down slowly."),
    m("Shoulders", "frontraise", "Backpack front raise", 10, Count.REPS, "Hold a light backpack in both hands.", "Lift it to shoulder height, arms straight.", "Lower slowly."),
    m("Shoulders", "overhead", "Backpack overhead press", 10, Count.REPS, "Hold the backpack at your chest.", "Press it overhead, ribs down.", "Lower to your chest."),
    m("Shoulders", "pikehands", "Pike push-up, hands raised", 8, Count.REPS, "Hands on a sturdy chair, hips high.", "Bend elbows, head towards the seat.", "Press back up."),
    m("Shoulders", "pike", "Pike push-up", 8, Count.REPS, "Hands and feet down, hips high.", "Bend elbows, head towards the floor ahead of your hands.", "Press back up."),
    m("Shoulders", "feetpike", "Feet-raised pike push-up", 6, Count.REPS, "Feet on a chair, hips high.", "Lower your head slowly.", "Press back up."),

    m("Hips", "bridge", "Glute bridge", 12, Count.REPS, "Lie back, both feet flat.", "Lift hips until shoulders to knees is one line.", "Squeeze, then lower slowly."),
    m("Hips", "slbridge", "Single-leg glute bridge", 12, Count.LEG, "Lie back, one foot flat, other leg straight.", "Lift hips until shoulders to knee is one line.", "Squeeze, then lower slowly."),
    m("Hips", "thrust", "Shoulders-raised hip thrust", 10, Count.REPS, "Shoulders on a sofa or chair, feet flat.", "A backpack across your hips. Lift to level.", "Squeeze, then lower."),
    m("Hips", "packdeadlift", "Backpack deadlift", 10, Count.REPS, "Backpack on the floor, feet hip wide.", "Hinge at the hips, back flat, and grip it.", "Stand tall by pushing your hips forward."),
    m("Hips", "deadlift", "Single-leg deadlift", 8, Count.LEG, "Stand on one leg, knee soft.", "Tip forward, free leg reaching back, back flat.", "Stand tall again, squeezing the glute."),

    m("Core", "deadbug", "Dead bug", 8, Count.SIDE, "Lie back, arms up, knees over hips.", "Reach one arm and the opposite leg away.", "Keep your lower back down."),
    m("Core", "birddog", "Bird dog", 8, Count.SIDE, "On hands and knees.", "Reach one arm and the opposite leg long.", "Hold a moment, then swap."),
    m("Core", "plank", "Plank", 35, Count.SEC, "Elbows under shoulders.", "Squeeze stomach and glutes, body in one line.", "Breathe. Stop if your back sags."),
    m("Core", "sideplank", "Side plank", 20, Count.SECSIDE, "Elbow under shoulder, feet stacked.", "Lift hips into one straight line.", "Breathe, then change side."),
    m("Core", "longplank", "Long-lever plank", 25, Count.SEC, "Elbows a little ahead of your shoulders.", "Squeeze everything, body in one line.", "Stop before your back sags."),
    m("Core", "hollow", "Hollow hold", 20, Count.SEC, "Lie back, lower back pressed down.", "Lift shoulders and straight legs a little.", "Bend your knees if your back lifts."),

    m("Warm-up", "march", "March on the spot", 50, Count.SEC, "Lift the knees.", "Swing the arms.", "Breathe easily."),
    m("Warm-up", "armcircles", "Arm circles", 50, Count.SEC, "Arms out to the sides.", "Small circles to big.", "Forwards, then back."),
    m("Warm-up", "hipcircles", "Hip circles", 50, Count.SEC, "Hands on hips.", "Draw slow circles.", "Both directions."),
    m("Warm-up", "easysquat", "Easy squats", 50, Count.SEC, "Half depth.", "Slow and loose.", "Stand tall each time."),
    m("Warm-up", "catcow", "Cat-cow", 50, Count.SEC, "On hands and knees.", "Round your back.", "Then arch it gently."),
    m("Warm-up", "legswing", "Leg swings", 50, Count.SEC, "Hold a wall.", "Swing one leg forward and back.", "Then the other."),

    m("Cool-down", "chest", "Chest stretch", 50, Count.SEC, "Forearm on a doorway.", "Turn your body away.", "Both sides."),
    m("Cool-down", "thigh", "Thigh stretch", 50, Count.SEC, "Hold a wall.", "Bring your heel to your seat.", "Both sides."),
    m("Cool-down", "hamstring", "Hamstring stretch", 50, Count.SEC, "One leg out in front.", "Reach forward with a flat back.", "Both sides."),
    m("Cool-down", "hipflexor", "Hip flexor stretch", 50, Count.SEC, "Kneel on one knee.", "Ease your hips forward.", "Both sides."),
    m("Cool-down", "child", "Child's pose", 50, Count.SEC, "Sit back on your heels.", "Arms long in front.", "Let your back soften."),
    m("Cool-down", "breathing", "Slow breathing", 50, Count.SEC, "Sit comfortably.", "Breathe in for 4.", "Out for 6."),
)

val Moves: Map<String, Move> = Library.associateBy { it.id }
val WarmUp = Library.filter { it.group == "Warm-up" }
val CoolDown = Library.filter { it.group == "Cool-down" }

/** Each place in a session has a ladder of moves, easiest first. */
class Slot(val ladder: List<String>, val start: Int, val hard: Int)

val Slots: Map<String, Slot> = mapOf(
    "push" to Slot(listOf("wallpush", "tablepush", "kneepush", "pushup", "slowpush", "feetpush"), 3, 5),
    "pull" to Slot(listOf("ytraise", "onearmrow", "row", "pausedrow"), 2, 3),
    "legs" to Slot(listOf("chairsquat", "squat", "packsquat", "lunge", "split", "rearsplit"), 4, 5),
    "shoulders" to Slot(listOf("wallangel", "frontraise", "overhead", "pikehands", "pike", "feetpike"), 4, 5),
    "hips" to Slot(listOf("bridge", "slbridge", "thrust"), 1, 2),
    "core" to Slot(listOf("deadbug", "birddog", "plank", "longplank", "hollow"), 2, 3),
    "hinge" to Slot(listOf("bridge", "packdeadlift", "deadlift"), 2, 2),
    "side" to Slot(listOf("deadbug", "sideplank"), 1, 1),
    "squat" to Slot(listOf("chairsquat", "squat"), 1, 1),
)

/** The moves tried in the first session. */
val Tested = listOf("push", "pull", "legs", "shoulders", "hips", "core")

/** Weeks of a block count from 0; 12 is week 13, the easy week. */
fun blockWeek(daysSinceStart: Long): Int = (daysSinceStart / 7).toInt().coerceIn(0, 12)

fun setsFor(week: Int, short: Boolean) = when {
    short || week >= 12 -> 2
    week >= 4 -> 4
    else -> 3
}

fun minutesFor(week: Int) = when {
    week >= 12 -> 30
    week >= 4 -> 50
    else -> 40
}

/** Which rung of a slot's ladder to do today. [down] counts "This hurts" taps. */
fun rung(slot: String, level: Int, down: Int, week: Int): Int {
    val s = Slots.getValue(slot)
    // weeks 9 to 12 use at least the harder variation
    val base = if (week in 8..11) maxOf(level, s.hard) else level
    return (base - down).coerceIn(0, s.ladder.lastIndex)
}

fun moveAt(slot: String, rung: Int): Move = Moves.getValue(Slots.getValue(slot).ladder[rung])

/** One set of one slot. */
data class Step(val slot: String, val set: Int, val sets: Int, val pair: Int, val pairs: Int)

/** Moves in pairs, taking turns. The short one is for bad days. */
fun plan(day: DayOfWeek, week: Int, short: Boolean): List<Step> {
    val wed = day == DayOfWeek.WEDNESDAY
    val pairs = if (short) listOf(listOf("push", "squat"), listOf("core"))
    else listOf(listOf("push", "pull"), listOf("legs", "shoulders"), listOf(if (wed) "hinge" else "hips", if (wed) "side" else "core"))
    val sets = setsFor(week, short)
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

/** Easy at the top of the range moves up a level; otherwise only the number changes. */
fun movesUp(target: Int, timed: Boolean, feel: Feel, rung: Int, ladderSize: Int) =
    feel == Feel.EASY && target >= (if (timed) 45 else 15) && rung < ladderSize - 1

/** Level and target from the most clean reps (or seconds) managed in the first session. */
fun fromTest(slot: String, count: Int): Pair<Int, Int> {
    val s = Slots.getValue(slot)
    val move = moveAt(slot, s.start)
    val low = if (move.timed) 20 else 6
    val high = if (move.timed) 50 else 18
    val level = when {
        count < low -> s.start - 1
        count > high -> s.start + 1
        else -> s.start
    }.coerceIn(0, s.ladder.lastIndex)
    val target = if (level != s.start) moveAt(slot, level).start
    // leave a few in the tank
    else if (move.timed) (count - 10).coerceIn(20, 45) else (count - 3).coerceIn(6, 15)
    return level to target
}

/** Average of the entries from the last seven days, or null if there are none. */
fun weekAverage(entries: List<Pair<java.time.LocalDate, Double>>, today: java.time.LocalDate): Double? =
    entries.filter { it.first > today.minusDays(7) && it.first <= today }.map { it.second }.takeIf { it.isNotEmpty() }?.average()

/** Waist divided by height, both in cm. The aim is under 0.50. */
fun waistToHeight(waist: Double, height: Double): Double? = if (waist > 0 && height > 0) waist / height else null

/** Is a lab value outside the lab's own range? A missing end of the range is ignored. */
fun outsideRange(value: Double, low: Double?, high: Double?) = (low != null && value < low) || (high != null && value > high)

/** "12,5" and "12.5" both work; anything else is null. */
fun number(text: String): Double? = text.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it >= 0 && it < 1_000_000 }
