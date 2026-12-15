import ai.chanakya.astra.Commands
fun main(){
 check(Commands.activation("Hey Chanaka, time")=="time")
 check(Commands.activation("చాణకా")=="")
 check(Commands.activation("Chanakas")==null)
 check(Commands.activation("Hey Chanakya, what time is it?")=="what time is it?")
 check(Commands.activation("Chanakaya")=="")
 check(Commands.activation("చాణక్య చెప్పు")=="చెప్పు")
 check(Commands.activation("चाणक्य")=="")
 check(Commands.activation("Chanakyas") == null)
 check(Commands.activation("I said Chanakya") == null)
 check(Commands.stop("Stop listening!"))
 check(Commands.stop("వినడం ఆపు"))
 check(!Commands.stop("goodbye"))
 check(Commands.sleep("Goodbye."))
 println("10 command assertions passed")
}
