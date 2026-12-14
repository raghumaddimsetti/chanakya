package ai.chanakya.astra

object Routines {
    val modes =
        listOf(
            "Morning briefing",
            "Study sprint",
            "Good night",
            "Driving",
            "Interview",
            "Emergency",
            "Vision",
            "Village",
            "Niti",
            "Check calls","Check messages","Projects","Mood check-in","Mission",
        )
    val defaults =
        mapOf(
            "check my calls" to 9,"check calls" to 9,"missed calls" to 9,"నా కాల్స్" to 9,"కాల్స్ చూపించు" to 9,
            "check my messages" to 10,"check messages" to 10,"unread messages" to 10,"నా మెసేజ్లు" to 10,"మెసేజ్లు చూపించు" to 10,
            "my projects" to 11,"new project" to 11,"నా ప్రాజెక్టులు" to 11,
            "mood check" to 12,"how i feel" to 12,"నా మూడ్" to 12,
            "my mission" to 13,"నా లక్ష్యం" to 13,"mission mode" to 13,"good morning" to 0,
            "study mode" to 1,
            "good night" to 2,
            "driving mode" to 3,
            "interview mode" to 4,
            "emergency" to 5,
            "అత్యవసరం" to 5,
            "చదువు" to 1,
            "శుభోదయం" to 0,
        )

    fun key(s: String) = s.trim().lowercase().trimEnd('.', '!', '?').replace(Regex("\\s+"), " ")

    fun valid(s: String) =
        key(s).length in 2..48 &&
            key(s) !in defaults &&
            !Commands.stop(s) &&
            !Commands.sleep(s) &&
            Actions.parse(s) == null &&
            !key(s).startsWith("chanakya")

    fun find(s: String, custom: Map<String, Int>) =
        (defaults[key(s)] ?: custom[key(s)])?.takeIf { it in modes.indices }
}

data class Review(val level: Int, val due: Long) {
    fun next(correct: Boolean, today: Long): Review {
        if (!correct) return Review(0, today + 1)
        val step = (level + 1).coerceIn(1, 4)
        return Review(step, today + listOf(1, 3, 7, 14)[step - 1])
    }
}

object Mentor {
    val topics = listOf("Percentages", "Ratios", "Averages", "Speed")

    fun weakest(ids: Set<Int>) = ids.groupingBy { it % 4 }.eachCount().maxByOrNull { it.value }?.key

    fun extremes(s: String) =
        Regex(
                """(?i)\b(always|never|only|all|none|every|entirely|exclusively|must|cannot)\b|ఎల్లప్పుడూ|మాత్రమే|అన్నీ|ఎప్పుడూ"""
            )
            .findAll(s)
            .map { it.value.lowercase() }
            .distinct()
            .toList()
}
