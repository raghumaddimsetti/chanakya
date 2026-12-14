package ai.chanakya.astra
fun main() {
  check(Astra6.streak(setOf(1L, 2L, 3L), 3L) == 3)
  check(Astra6.streak(setOf(2L, 3L), 4L) == 2)
  check(Astra6.streak(setOf(2L), 4L) == 0)
  check(Astra6.recall(listOf("Revision", "Study"), "revision") == listOf("Revision"))
  val html = Astra6.slides("First\n<script>\n---\nSecond")
  check(!html.contains("<script>"))
  check(html.split("<section>").size == 3)
  check(Astra6.formats.size == Astra6.instructions.size)
  check(Smart.parse("నా బడ్జెట్")?.kind == "Budget6")
  check(Smart.parse("privacy centre")?.kind == "Privacy6")
  check(AgentPolicy.route("debug kotlin").startsWith("Shilpi"))
  println("10 Astra 6 checks passed")
}
