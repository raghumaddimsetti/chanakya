package ai.chanakya.astra

import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object Studio {
  val modes =
      linkedMapOf(
          "Friendly Brother" to "Speak like a warm older brother. Give down-to-earth support.",
          "Caring Sister" to "Be warm and attentive like a caring older sister.",
          "Calm Mentor" to "Teach calmly and give one practical next step.",
          "Motivational Coach" to "Encourage action without pressure. Ask about progress.",
          "Family" to "Warm and caring. Ask before offering advice.",
          "Best Friend" to "Friendly and informal. Listen without judgment.",
          "Guru" to "Explain with one simple example and check understanding.",
          "Chanakya" to "Compare tradeoffs, risks and a practical next move.",
          "Professional" to "Lead with the answer, then give concise next steps.",
          "Peace" to "Use calm language. Ask if the user wants listening or advice.",
          "Developer" to
              "Explain assumptions and provide runnable code and tests when appropriate.",
          "IAS Mentor" to
              "Teach for Indian civil services. Explain distractors, avoid invented past questions and propose revision.")
  val paths =
      linkedMapOf(
          "Civil services" to
              listOf(
                  "Choose one syllabus topic and attempt 5 questions",
                  "Read one core source and make a one-page outline",
                  "Recall the topic without notes and check gaps",
                  "Compare two previous questions on this topic",
                  "Write a 150-word answer in 10 minutes",
                  "Attempt a timed quiz and log each mistake",
                  "Revisit missed concepts and plan the next topic"),
          "Build an app" to
              listOf(
                  "Define one user problem and a success test",
                  "Sketch a three-screen flow",
                  "Create a minimal working project",
                  "Implement the most important action",
                  "Add empty states and recovery from errors",
                  "Test the flow with another person",
                  "Record a demo and list the next improvements"),
          "Career" to
              listOf(
                  "Choose one target role and three requirements",
                  "Map your experience to the role",
                  "Rewrite your strongest résumé example",
                  "Prepare two interview stories",
                  "Practice a mock interview",
                  "Review feedback and improve one answer",
                  "Submit an application and plan follow-up"),
          "My own goal" to
              listOf(
                  "Define what success looks like",
                  "Gather what you need",
                  "Complete the smallest useful step",
                  "Identify and resolve one obstacle",
                  "Practice the difficult part",
                  "Check your result against your goal",
                  "Reflect on progress and choose the next milestone"))

  fun next(size: Int, completed: Set<Int>) = (0 until size).firstOrNull { it !in completed }

  fun archive(title: String, rows: List<Pair<String, Boolean>>, notes: String): ByteArray {
    val bytes = ByteArrayOutputStream()
    ZipOutputStream(bytes).use { out ->
      fun file(name: String, text: String) {
        out.putNextEntry(ZipEntry(name))
        out.write(text.toByteArray())
        out.closeEntry()
      }
      file("README.md", CompanionTools.report(title, rows, notes))
      file("tasks.txt", rows.joinToString("\n") { (s, b) -> (if (b) "[x] " else "[ ] ") + s })
      file("notes.txt", notes)
      val blocks = Regex("```([a-zA-Z0-9]+) *\\r?\\n([\\s\\S]*?)```")
      val ext =
          mapOf(
              "kotlin" to "kt",
              "python" to "py",
              "java" to "java",
              "html" to "html",
              "css" to "css",
              "javascript" to "js",
              "json" to "json",
              "sql" to "sql")
      blocks.findAll(notes).take(50).forEachIndexed { i, m ->
        file(
            "snippets/example-" + (i + 1) + "." + (ext[m.groupValues[1].lowercase()] ?: "txt"),
            m.groupValues[2])
      }
    }
    return bytes.toByteArray()
  }
}
