package ai.chanakya.astra

import java.util.zip.ZipInputStream

fun main(){
    check(Studio.modes.size==12)
    check(Studio.paths.values.all{it.size==7 && it.toSet().size==7})
    check(Studio.next(7,setOf(1,4))==0)
    check(Studio.next(7,setOf(0,1,3))==2)
    check(Studio.next(7,(0..6).toSet())==null)
    check(Routines.find("నా లక్ష్యం",emptyMap())==13)
    val notes="తెలుగు\n```python\nprint(123)\n```\n```Kotlin\nfun test() {}\n```"
    val archive=Studio.archive("../../demo",listOf("check" to true),notes)
    val files=mutableMapOf<String,String>()
    ZipInputStream(archive.inputStream()).use{z->
        while(true){
            val item=z.nextEntry?:break
            files[item.name]=z.readBytes().decodeToString()
        }
    }
    check(files.size==5)
    check(files["notes.txt"]==notes)
    check(files["snippets/example-1.py"]!!.trim()=="print(123)")
    check(files["snippets/example-2.kt"]!!.trim()=="fun test() {}")
    check(files.keys.none{".." in it})
    check("[x] check" in files.getValue("README.md"))
    println("12 studio checks passed")
}
