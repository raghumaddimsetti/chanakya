package `in`.chanakya.assistance.guard

import android.content.Context
import android.database.sqlite.*

class SpamStore(context:Context):SQLiteOpenHelper(context,"local_spam.db",null,1) {
    override fun onCreate(db:SQLiteDatabase) {
        db.execSQL("CREATE TABLE spam(number TEXT PRIMARY KEY NOT NULL)")
    }
    override fun onUpgrade(db:SQLiteDatabase,oldVersion:Int,newVersion:Int) {
        error("Unsupported schema $oldVersion to $newVersion")
    }
    fun contains(number:String):Boolean = readableDatabase.rawQuery(
        "SELECT 1 FROM spam WHERE number=? LIMIT 1",arrayOf(number)).use { it.moveToFirst() }
    fun update(number:String,add:Boolean) {
        if(add) writableDatabase.execSQL("INSERT OR IGNORE INTO spam(number) VALUES(?)", arrayOf(number))
        else writableDatabase.delete("spam","number=?",arrayOf(number))
    }
    fun entries():List<String> = readableDatabase.rawQuery("SELECT number FROM spam ORDER BY number",null).use { c ->
        buildList { while(c.moveToNext()) add(c.getString(0)) }
    }
}
