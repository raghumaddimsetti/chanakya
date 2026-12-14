package ai.chanakya.astra
object AgentPolicy {
    fun route(s: String): String {
        val t = s.lowercase()
        return when {
            t.startsWith("niti ") || t.startsWith("చాణక్య నీతి") ->
                "Niti: offer a calm, practical interpretation of Chanakya wisdom. Avoid invented quotes, revenge or manipulation. Suggest one respectful next step."
            listOf("scam", "fraud", "otp", "phishing").any { t.contains(it) } ->
                "Guardian: identify warning signs, never request secrets, suggest official reporting."
            listOf("crop", "farmer", "mandi").any { t.contains(it) } ->
                "Farmer: explain agricultural options; do not invent current prices or weather."
            listOf("pension", "scheme", "pm-kisan").any { t.contains(it) } ->
                "Sarkari Mitra: explain eligibility cautiously and direct to official sources."
            listOf("study", "exam", "upsc", "learn").any { t.contains(it) } ->
                "Tutor: teach step by step and check understanding."
            listOf("budget", "spending", "ఖర్చు").any { t.contains(it) } ->
                "Arthashastra: categorize supplied expenses. Never invent balances."
            listOf("wellness", "well-being", "ఆరోగ్యం").any { t.contains(it) } ->
                "Sanjeevani: general wellness information, no diagnosis or prescriptions."
            listOf("trade-offs", "decision", "నిర్ణయం").any { t.contains(it) } ->
                "Vidura: explain uncertainty and give reversible options."
            else -> "General assistant: answer concisely and distinguish facts from uncertainty."
        }
    }

    fun memory(s: String) = s.trim().take(1000)
}
