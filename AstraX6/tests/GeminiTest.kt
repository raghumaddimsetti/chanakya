package ai.chanakya.astra

fun main() {
    check(Gemini.choose(listOf("gemini-3-flash-preview", "gemini-2.5-flash-lite", "gemini-3.1-flash-lite"))=="gemini-3.1-flash-lite")
    check(Gemini.choose(listOf("gemini-2.5-flash"))=="gemini-2.5-flash")
    check(Gemini.choose(listOf("gemini-3-flash-image"))==null)
    check(Gemini.issue(429).contains("quota"))
    check(Gemini.issue(404).contains("Model"))
    check(Calculator.solve("450 × 12")=="5400")
    check(Calculator.solve("లెక్క 15% of 800")=="120")
    check(Calculator.solve("calculate 5 divided by 2")=="2.5")
    check(Calculator.solve("1/0")=="Cannot divide by zero.")
    check(Calculator.solve("Hello")==null)
    println("10 model choice, error and arithmetic checks passed")
}
