package `in`.chanakya.assistance.setup

enum class Oem {
    XIAOMI, VIVO, OPPO, REALME;

    companion object {
        fun detect(manufacturer: String, brand: String): Oem? {
            val names = setOf(manufacturer.trim().lowercase(), brand.trim().lowercase())
            return when {
                "realme" in names -> REALME
                names.any { it in setOf("xiaomi", "redmi", "poco") } -> XIAOMI
                "vivo" in names || "iqoo" in names -> VIVO
                "oppo" in names -> OPPO
                else -> null
            }
        }
    }
}
