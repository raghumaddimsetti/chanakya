package ai.chanakya.astra
fun main() {
  for (s in listOf("Amma ki call chey", "అమ్మకి కాల్ చేయి", "call Mom", "Call Amma")) {
    val x = Smart.parse(s)!!
    check(x.kind == "Call" && x.who == "amma") { s + " " + x.who }
  }
  check(Smart.parse("నా best friendకి message చేయి")!!.who == "best friend")
  check(Smart.parse("message Ravi: Hi Bro")!!.body == "Hi Bro")
  check(Smart.parse("WhatsApp Ravi saying hello")!!.kind == "WhatsApp")
  check(Smart.parse("naku repu interview undi")!!.kind == "Interview")
  check(Smart.parse("నా location చెప్పు")!!.kind == "Location")
  check(Smart.parse("open maps") == null)
  check(Smart.sensitive("OTP 4567"))
  check(Smart.number("*123#") == null)
  check(Smart.number("+91 98765-00000") == "+919876500000")
  check(Smart.parse("అమ్మకి వస్తున్నాను అని మెసేజ్ పంపు")!!.body == "వస్తున్నాను")
  check(Smart.parse("Ravi ki hello ani whatsapp pampu")!!.who == "ravi")
  println("Smart Desk tests passed")
}
