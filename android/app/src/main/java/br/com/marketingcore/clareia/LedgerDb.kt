package br.com.marketingcore.clareia

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class LedgerDb(context: Context) : SQLiteOpenHelper(context, "clareia-local.db", null, 2) {
    data class Entry(val id: Long, val cents: Long, val kind: String, val category: String, val description: String, val timestamp: Long, val source: String)

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("CREATE TABLE entries(id INTEGER PRIMARY KEY AUTOINCREMENT, cents INTEGER NOT NULL CHECK(cents > 0), kind TEXT NOT NULL CHECK(kind IN ('INCOME','EXPENSE')), category TEXT NOT NULL, description TEXT NOT NULL, timestamp INTEGER NOT NULL, source TEXT NOT NULL)")
        db.execSQL("CREATE TABLE pending(id INTEGER PRIMARY KEY AUTOINCREMENT, cents INTEGER NOT NULL CHECK(cents > 0), kind TEXT NOT NULL, category TEXT NOT NULL, description TEXT NOT NULL, timestamp INTEGER NOT NULL, source TEXT NOT NULL, uniqueKey TEXT UNIQUE)")
        upgrade(db)
        db.execSQL("CREATE INDEX idx_entries_time ON entries(timestamp DESC)")
    }
    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) { if (oldVersion < 2) upgrade(db) }

    private fun upgrade(db:SQLiteDatabase){
        db.execSQL("CREATE TABLE bills(id INTEGER PRIMARY KEY, cents INTEGER NOT NULL CHECK(cents>0), category TEXT NOT NULL, description TEXT NOT NULL, timestamp INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE seen(k TEXT PRIMARY KEY, ts INTEGER NOT NULL)")
    }
    private fun values(d:FinanceRules.Draft,bill:Boolean=false)=ContentValues().apply{
        require(d.amountCents in 1..100_000_000_000L && d.description.isNotBlank())
        put("cents",d.amountCents); put("category",d.category.take(50));put("description",d.description.trim().take(200));put("timestamp",d.occurredAt)
        if(!bill){put("kind",d.kind.name);put("source",d.source.take(50))}
    }
    private fun atomic(work:(SQLiteDatabase)->Unit){
        val db=writableDatabase;db.beginTransaction()
        try{work(db);db.setTransactionSuccessful()}finally{db.endTransaction()}
    }
    fun saveReviewed(d:FinanceRules.Draft, pendingId:Long?=null, entryId:Long?=null, bill:Boolean=false, settleId:Long?=null)=atomic{db->
        if(pendingId!=null)check(db.delete("pending","id=?",arrayOf(pendingId.toString()))==1)
        if(settleId!=null)check(db.delete("bills","id=?",arrayOf(settleId.toString()))==1)
        when{
            entryId!=null -> check(db.update("entries",values(d),"id=?",arrayOf(entryId.toString()))==1)
            bill -> db.insertOrThrow("bills",null,values(d,true))
            else -> db.insertOrThrow("entries",null,values(d))
        }
    }
    fun bills()=readableDatabase.rawQuery("SELECT id,cents,category,description,timestamp FROM bills ORDER BY timestamp",null).use{c->
        buildList {while(c.moveToNext())add(c.getLong(0) to FinanceRules.Draft(c.getLong(1),FinanceRules.Kind.EXPENSE,c.getString(3),"bill",c.getString(2),c.getLong(4)))}
    }
    fun remove(id:Long,bill:Boolean=false){writableDatabase.delete(if(bill)"bills" else "entries","id=?",arrayOf(id.toString()))}
    fun clearAll()=atomic{db-> listOf("entries","bills","pending","seen").forEach{db.delete(it,null,null)}}
    fun queueAll(rows:List<FinanceRules.Draft>)=atomic{db-> rows.forEach{ db.insertOrThrow("pending",null,values(it)) }}
    fun queue(d:FinanceRules.Draft,uniqueKey:String)=atomic{db->
        val now=System.currentTimeMillis()
        db.delete("seen","ts<?",arrayOf((now-86400000L).toString()))
        val v=ContentValues().apply{put("k",uniqueKey);put("ts",now)}
        if(db.insertWithOnConflict("seen",null,v,SQLiteDatabase.CONFLICT_IGNORE)!=-1L)
            db.insertOrThrow("pending",null,values(d).apply{put("uniqueKey",uniqueKey)})
    }
    fun pending(): List<Pair<Long, FinanceRules.Draft>> = readableDatabase.rawQuery("SELECT id,cents,kind,category,description,timestamp,source FROM pending ORDER BY id ASC", null).use { c ->
        buildList { while (c.moveToNext()) add(c.getLong(0) to FinanceRules.Draft(c.getLong(1), FinanceRules.Kind.valueOf(c.getString(2)), c.getString(4), c.getString(6), c.getString(3), c.getLong(5))) }
    }

    fun rejectPending(id: Long) { writableDatabase.delete("pending", "id=?", arrayOf(id.toString())) }

    fun recent(limit: Int = 50): List<Entry> = readableDatabase.rawQuery("SELECT id,cents,kind,category,description,timestamp,source FROM entries ORDER BY timestamp DESC LIMIT ?", arrayOf(limit.coerceIn(1, 200).toString())).use { c ->
        buildList { while (c.moveToNext()) add(Entry(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4), c.getLong(5), c.getString(6))) }
    }
    fun allEntries(): List<Entry> = readableDatabase.rawQuery("SELECT id,cents,kind,category,description,timestamp,source FROM entries ORDER BY timestamp DESC", null).use { c ->
        buildList { while (c.moveToNext()) add(Entry(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4), c.getLong(5), c.getString(6))) }
    }
    fun entriesBetween(startInclusive: Long, endExclusive: Long): List<Entry> = readableDatabase.rawQuery("SELECT id,cents,kind,category,description,timestamp,source FROM entries WHERE timestamp>=? AND timestamp<? ORDER BY timestamp ASC", arrayOf(startInclusive.toString(), endExclusive.toString())).use { c ->
        buildList { while (c.moveToNext()) add(Entry(c.getLong(0), c.getLong(1), c.getString(2), c.getString(3), c.getString(4), c.getLong(5), c.getString(6))) }
    }
    fun totals(monthStart: Long, monthEndExclusive: Long): Pair<Long, Long> = readableDatabase.rawQuery("SELECT COALESCE(SUM(CASE WHEN kind='INCOME' THEN cents ELSE 0 END),0), COALESCE(SUM(CASE WHEN kind='EXPENSE' THEN cents ELSE 0 END),0) FROM entries WHERE timestamp>=? AND timestamp<?", arrayOf(monthStart.toString(), monthEndExclusive.toString())).use { c ->
        if (c.moveToFirst()) c.getLong(0) to c.getLong(1) else 0L to 0L
    }
    fun expensesByCategory(monthStart: Long, monthEndExclusive: Long): List<Pair<String, Long>> = readableDatabase.rawQuery("SELECT category,SUM(cents) FROM entries WHERE kind='EXPENSE' AND timestamp>=? AND timestamp<? GROUP BY category ORDER BY SUM(cents) DESC", arrayOf(monthStart.toString(), monthEndExclusive.toString())).use { c ->
        buildList { while (c.moveToNext()) add(c.getString(0) to c.getLong(1)) }
    }
}