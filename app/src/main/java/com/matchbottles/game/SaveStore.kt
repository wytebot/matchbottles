package com.matchbottles.game

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * Key-value game save in SQLite. Every write is mirrored to SharedPreferences,
 * which seeds the database when it is first created (including existing saves)
 * or re-created after corruption.
 */
class SaveStore(context: Context) {
    private val mirror = context.getSharedPreferences("matchbottles", Context.MODE_PRIVATE)

    private val helper = object : SQLiteOpenHelper(context, "matchbottles.db", null, 1) {
        override fun onConfigure(db: SQLiteDatabase) {
            db.execSQL("PRAGMA synchronous=FULL")
        }
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE save (key TEXT PRIMARY KEY, value TEXT NOT NULL)")
            mirror.all.forEach { (key, value) -> if (value != null) write(db, key, value.toString()) }
        }
        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    private fun write(db: SQLiteDatabase, key: String, value: String) {
        val row = ContentValues().apply { put("key", key); put("value", value) }
        db.insertWithOnConflict("save", null, row, SQLiteDatabase.CONFLICT_REPLACE)
    }

    private fun read(key: String): String? = runCatching {
        helper.readableDatabase.rawQuery("SELECT value FROM save WHERE key = ?", arrayOf(key)).use {
            if (it.moveToFirst()) it.getString(0) else null
        }
    }.getOrElse { mirror.all[key]?.toString() }

    fun getString(key: String): String? = read(key)
    fun getInt(key: String, default: Int): Int = read(key)?.toIntOrNull() ?: default
    fun getBoolean(key: String, default: Boolean): Boolean = read(key)?.toBooleanStrictOrNull() ?: default

    fun putInt(key: String, value: Int) {
        mirror.edit().putInt(key, value).apply()
        persist(key, value.toString())
    }
    fun putBoolean(key: String, value: Boolean) {
        mirror.edit().putBoolean(key, value).apply()
        persist(key, value.toString())
    }
    fun putString(key: String, value: String?) {
        mirror.edit().putString(key, value).apply()
        persist(key, value)
    }

    private fun persist(key: String, value: String?) {
        runCatching {
            val db = helper.writableDatabase
            if (value == null) db.delete("save", "key = ?", arrayOf(key)) else write(db, key, value)
        }
    }
}
