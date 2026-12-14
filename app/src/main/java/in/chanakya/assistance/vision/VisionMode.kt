package `in`.chanakya.assistance.vision

enum class VisionMode(val label:String) {
    SCENE("నా ముందు • Scene"), MEDICINE("మందు లేబుల్ • Medicine label"),
    CURRENCY("నోటు • Indian currency"), DOCUMENT("పత్రం • Printed document"), CROP("పంట ఆకు • Crop leaf");
    companion object {
        fun command(phrase:String):VisionMode? {
            val words = phrase.lowercase().filter(Char::isLetter)
            return when {
                listOf("pantaaakuchudu","pantaakuchudu","పంటఆకుచూడు","పంటఆకుచుడు","pantaaakuchoodu").any(words::contains) -> CROP
                listOf("namunduemundocheppu","naamunduemundocheppu","నాముందుఏముందోచెప్పు","నాముందుఏముందిచెప్పు","నాముందుఎముందోచెప్పు").any(words::contains) -> SCENE
                else -> null
            }
        }
    }
}
