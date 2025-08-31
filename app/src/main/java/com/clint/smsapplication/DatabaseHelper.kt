package com.clint.smsapplication
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.util.Log
import java.sql.Connection
import java.sql.DriverManager
import java.sql.SQLException

class DatabaseHelper(context: Context) : SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {
    companion object {
        private const val DATABASE_VERSION = 1
        private const val DATABASE_NAME = "easysms_mysms"
        private const val TABLE_SMS = "easysms"
        private const val COLUMN_ID = "id"
        private const val COLUMN_DATE_TIME = "date_time"
        private const val COLUMN_MESSAGE = "message"
        private const val COLUMN_NUMBER = "number"
        private const val COLUMN_USER_ID = "userId"
        private const val COLUMN_SENT_STATUS = "sentStatus"
        private const val COLUMN_SENT_DATE_TIME = "sentDateTime"

    }

    override fun onCreate(db: SQLiteDatabase) {

        val createTableSQL = """
        CREATE TABLE $TABLE_SMS (
            $COLUMN_ID INTEGER PRIMARY KEY,
            $COLUMN_DATE_TIME TEXT,
            $COLUMN_MESSAGE TEXT,
            $COLUMN_NUMBER TEXT,
            $COLUMN_USER_ID TEXT,
            $COLUMN_SENT_STATUS TEXT,
            $COLUMN_SENT_DATE_TIME TEXT
        )
    """.trimIndent()
        db.execSQL(createTableSQL)

    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Check if the table needs to be updated based on the oldVersion and newVersion.
        if (oldVersion < 2) {
            // Perform necessary database schema changes for version 2.
            db.execSQL("ALTER TABLE $TABLE_SMS ADD COLUMN new_column TEXT")
        }
        // You can add more version-specific upgrade logic here as needed.
    }

    fun insertSMS(id: Int,datetime: String, message: String, number: String, userId: String, sentStatus: String, sentDateTime: String ) {
        val values = ContentValues()
        values.put(COLUMN_ID, id)
        values.put(COLUMN_DATE_TIME, datetime)
        values.put(COLUMN_MESSAGE, message)
        values.put(COLUMN_NUMBER, number)
        values.put(COLUMN_USER_ID, userId)
        values.put(COLUMN_SENT_STATUS, sentStatus)
        values.put(COLUMN_SENT_DATE_TIME, sentDateTime)

        val db = writableDatabase

        writableDatabase.insert(TABLE_SMS, null, values)
        db.close()
    }
    fun updateSMS(id: Int, datetime: String, message: String, number: String, userId: String, sentStatus: String, sentDateTime: String) {
        val values = ContentValues()
        values.put(COLUMN_DATE_TIME, datetime)
        values.put(COLUMN_MESSAGE, message)
        values.put(COLUMN_NUMBER, number)
        values.put(COLUMN_USER_ID, userId)
        values.put(COLUMN_SENT_STATUS, sentStatus)
        values.put(COLUMN_SENT_DATE_TIME, sentDateTime)

        val db = writableDatabase

        // Update the record with the specified id
        db.update(TABLE_SMS, values, "$COLUMN_ID = ?", arrayOf(id.toString()))

        db.close()
    }
    fun isRecordExists(id: Int): Boolean {
        val db = readableDatabase
        val query = "SELECT $COLUMN_ID FROM $TABLE_SMS WHERE $COLUMN_ID = ?"
        val selectionArgs = arrayOf(id.toString())

        val cursor = db.rawQuery(query, selectionArgs)
        val exists = cursor.count > 0
        cursor.close()
        db.close()

        return exists
    }


    internal fun connectToMySQL(): Connection? {
        return try {
            Class.forName("com.mysql.jdbc.Driver") // Updated driver class name (assuming you are using MySQL Connector/J 8)
            val url = "jdbc:mysql://77.125.135.44:3306/easysms_mysms" +
                    "?useSSL=true" +          // Enable SSL
                    "&requireSSL=true" +      // Require SSL
                    "&serverTimezone=UTC" +   // Specify the server's timezone (adjust as needed)
                    "&verifyServerCertificate=false" // Disable server certificate verification (only for development/testing)

            val user = "test"
            val password = "test123"
            Log.d("connectionHelper", "Connection created successfully")

            DriverManager.getConnection(url, user, password)

        } catch (e: SQLException) {
            e.printStackTrace()
            null // Handle the error as needed
        }
    }

    fun getUnsentSMS(userId: String): List<SMSMessage> {
        val smsList = mutableListOf<SMSMessage>()
        val db = readableDatabase

        val columns = arrayOf(
            COLUMN_ID,
            COLUMN_MESSAGE,
            COLUMN_NUMBER,
            COLUMN_SENT_STATUS,
            COLUMN_SENT_DATE_TIME
        )

        val selection = "$COLUMN_USER_ID = ? AND ($COLUMN_SENT_STATUS = ? OR $COLUMN_SENT_STATUS IS NULL OR $COLUMN_SENT_STATUS = ?)"
        val selectionArgs = arrayOf(userId, "unsent", "undeliverable")

        val cursor = db.query(
            TABLE_SMS,
            columns,
            selection,
            selectionArgs,
            null,
            null,
            "$COLUMN_ID DESC"
        )

        cursor.use {
            val idIndex = cursor.getColumnIndex(COLUMN_ID)
            val datetimeIndex = cursor.getColumnIndex(COLUMN_DATE_TIME)
            val messageIndex = cursor.getColumnIndex(COLUMN_MESSAGE)
            val numberIndex = cursor.getColumnIndex(COLUMN_NUMBER)
            val sentStatusIndex = cursor.getColumnIndex(COLUMN_SENT_STATUS)
            val sentDateTimeIndex = cursor.getColumnIndex(COLUMN_SENT_DATE_TIME)

            while (cursor.moveToNext()) {
                val id =if (idIndex >= 0) cursor.getInt(idIndex) else 0
                val datetime= if (datetimeIndex != -1)cursor.getString(datetimeIndex) else ""
                val message = if (messageIndex != -1) cursor.getString(messageIndex) else ""
                val number = if (numberIndex != -1) cursor.getString(numberIndex) else ""
                val sentDateTime = if (sentDateTimeIndex != -1) cursor.getString(sentDateTimeIndex) else ""
                val status =  if (sentStatusIndex >= 0) cursor.getString(sentStatusIndex) else ""
                smsList.add(SMSMessage(id, userId, datetime,  message,number ,status ,sentDateTime ))
            }
        }

        // Close the database connection
        db.close()

        return smsList
    }

    fun getSentSMS(userId: String): List<SMSMessage> {
        val smsList = mutableListOf<SMSMessage>()
        val db = readableDatabase

        val cursor: Cursor = readableDatabase.query(
            TABLE_SMS,
            null,
            "$COLUMN_USER_ID = ? AND $COLUMN_SENT_STATUS = ?",
            arrayOf(userId, "sent"),
            null,
            null,
            "$COLUMN_SENT_STATUS DESC",
            "30"

        )

        cursor.use {
            val idIndex = cursor.getColumnIndex(COLUMN_ID)
            val datetimeIndex = cursor.getColumnIndex(COLUMN_DATE_TIME)
            val messageIndex = cursor.getColumnIndex(COLUMN_MESSAGE)
            val numberIndex = cursor.getColumnIndex(COLUMN_NUMBER)
            val sentStatusIndex = cursor.getColumnIndex(COLUMN_SENT_STATUS)
            val sentDateTimeIndex = cursor.getColumnIndex(COLUMN_SENT_DATE_TIME)

            while (cursor.moveToNext()) {
                val id = if (idIndex >= 0) cursor.getInt(idIndex) else 0
                val datetime= if (datetimeIndex != -1)cursor.getString(datetimeIndex) else ""
                val message = if (messageIndex >= 0) cursor.getString(messageIndex) else ""
                val number = if (numberIndex >= 0) cursor.getString(numberIndex) else ""
                val status =  if (sentStatusIndex >= 0) cursor.getString(sentStatusIndex) else ""
                val sentDateTime = if (sentDateTimeIndex != -1) cursor.getString(sentDateTimeIndex) else ""

                smsList.add(SMSMessage(id, userId, datetime, message, number, status, sentDateTime))
            }
        }
        db.close()
        if (smsList.size > 15) {
            val excessRecords = smsList.size - 15
            deleteExcessRecords(excessRecords)
        }

        return smsList.take(15)
    }
    private fun deleteExcessRecords(excessRecords: Int) {
        val db = writableDatabase

        // Sort records by ID in ascending order and delete the oldest ones
        val cursor: Cursor = db.query(
            TABLE_SMS,
            arrayOf(COLUMN_ID),
            "$COLUMN_SENT_STATUS = ?",
            arrayOf("sent"),
            null,
            null,
            "$COLUMN_ID ASC",  // Sort by ID in ascending order
            "$excessRecords"   // Limit the query to excessRecords
        )

        cursor.use {
            val idIndex = cursor.getColumnIndex(COLUMN_ID)

            while (cursor.moveToNext()) {
                val id = if (idIndex >= 0) cursor.getInt(idIndex) else 0
                // Delete the record with the specified ID
                db.delete(TABLE_SMS, "$COLUMN_ID = ?", arrayOf(id.toString()))
            }
        }

        db.close()
    }

}
