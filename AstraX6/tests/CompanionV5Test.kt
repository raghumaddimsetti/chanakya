package ai.chanakya.astra
fun main() {
  check(Smart.parse("good morning")?.kind == "Brief")
  check(Smart.parse("i feel tired")?.kind == "Emotion")
  check(Smart.parse("i feel not sad") == null)
  check(Smart.parse("call amma")?.who == "amma")
  check(Smart.parse("study sprint")?.kind == "Sprint")
  check(CompanionV5.scene(false, true, false, 14) == "Meeting")
  check(CompanionV5.scene(false, false, true, 22) == "Study")
  check(CompanionV5.scene(false, false, false, 2) == "Night")
  check(CompanionV5.scene(true, false, false, 12) == "Driving")
  check(CompanionV5.cues("All of these only; మాత్రమే") == listOf("all", "only", "మాత్రమే"))
  check(CompanionV5.repo("https://github.com/example/test") == "example/test")
  check(CompanionV5.repo("a/b/../../c") == null)
  check(CompanionV5.history("a".repeat(3000), "b".repeat(2000)).length <= 600)
  check(CompanionV5.quiz.size == 6)
  println("14 Companion 5 checks passed")
}
