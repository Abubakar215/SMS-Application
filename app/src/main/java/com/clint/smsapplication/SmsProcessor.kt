package com.clint.smsapplication

import android.app.PendingIntent
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.telephony.SmsManager
import android.util.Log
import androidx.lifecycle.lifecycleScope
import com.mysql.jdbc.Connection
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class SmsProcessor(private val activity: MainActivity,
                   private val dbHelper: DatabaseHelper

                   ) {


    internal fun checkForNewSMS(userId: String) {
        // Use Kotlin Coroutines to run the database operation in a background thread
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val mySQLConnection = dbHelper.connectToMySQL()
                mySQLConnection?.use { connection ->
                    if (userId.isNotBlank()) {
                        val query = "SELECT id, date_time, message, sentStatus, number FROM easysms " +
                                "WHERE userId = ? AND sentStatus = 'unsent'"
                        connection.prepareStatement(query).use { preparedStatement ->
                            preparedStatement.setString(1, userId)
                            val resultSet = preparedStatement.executeQuery()

                            while (resultSet.next()) {
                                val id = resultSet.getInt("id")
                                val datetime = resultSet.getString("date_time")
                                val message = resultSet.getString("message")
                                val number = resultSet.getString("number")
                                val sentStatus = resultSet.getString("sentStatus")
                                val sentDateTime = ""

                                if (dbHelper.isRecordExists(id)) {
                                    // Update the existing record
                                    dbHelper.updateSMS(id, datetime, message, number, userId, sentStatus, sentDateTime)
                                } else {
                                    // Insert the new record
                                    dbHelper.insertSMS(id, datetime, message, number, userId, sentStatus, sentDateTime)
                                }
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                // Handle any database operation errors
                e.printStackTrace()
            }
        }
    }


    fun sendSmsToRecipient(recipientNumber: String, recipientMessage: String, recipientId: Int) {
        val message = "Sending SMS to: $recipientNumber"

        // Use safe call operator (?) to access activity and lifecycleScope
        activity.lifecycleScope.launch {
            // Use Dispatchers.Main to switch to the main thread before showing the toast
            activity.showToast(message)

            withContext(Dispatchers.IO) {

                    // Otherwise, proceed with sending the SMS
                val requestCode = recipientId
                val sentPI: PendingIntent


                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        // Use FLAG_IMMUTABLE for Android version S (version 31) and above
                        sentPI = PendingIntent.getBroadcast(
                            activity.applicationContext,
                            requestCode,
                            Intent(activity.smsSentAction).apply {
                                putExtra(activity.extraRecipientNumber, recipientNumber)
                                putExtra(activity.extraRecipientId, recipientId)
                            },
                            PendingIntent.FLAG_IMMUTABLE
                        )
                    } else {
                        // Use FLAG_UPDATE_CURRENT for versions below Android S
                        sentPI = PendingIntent.getBroadcast(
                            activity.applicationContext,
                            requestCode,
                            Intent(activity.smsSentAction).apply {
                                putExtra(activity.extraRecipientNumber, recipientNumber)
                                putExtra(activity.extraRecipientId, recipientId)
                            },
                            PendingIntent.FLAG_UPDATE_CURRENT
                        )
                    }

                    try {
                        // Wrap the SMS sending code in a try-catch block for error handling
                        SmsManager.getDefault().sendTextMessage(
                            recipientNumber,
                            null,
                            recipientMessage,
                            sentPI,
                            null
                        )
                    } catch (e: Exception) {
                        activity.showToast("Failed to send SMS to $recipientNumber: ${e.message}")
                    }

            }
        }
    }
    private fun updateSMSStatus(id: Int, status: String, sentDateTime: String? = null) {
        // Log the values before executing the update queries
        Log.d("SMSProcessor", "Updating SMS Status - ID: $id, Status: $status, DateTime: $sentDateTime")
        CoroutineScope(Dispatchers.IO).launch {

            updateDatabase(id, status, sentDateTime, dbHelper.connectToMySQL())
            updateDatabase(id, status, sentDateTime, dbHelper.writableDatabase)
        }
    }

    private fun updateDatabase(id: Int, status: String, sentDateTime: String?, database: Any?) {
        when (database) {
            is Connection -> {
                // Handle MySQL update logic
                database.use { connection ->
                    val updateQuery = "UPDATE easysms SET sentStatus = ?" +
                            sentDateTime?.let { ", sentDateTime = ?" } +
                            " WHERE id = ?"
                    val selectionArgs = mutableListOf(status)

                    sentDateTime?.let {
                        selectionArgs.add(it)
                    }

                    selectionArgs.add(id.toString())

                    connection.prepareStatement(updateQuery).use { preparedStatement ->
                        selectionArgs.forEachIndexed { index, arg ->
                            preparedStatement?.setString(index + 1, arg)
                        }
                        preparedStatement?.executeUpdate()
                    }
                }
            }
            is SQLiteDatabase -> {
                // Handle SQLite update logic
                database.use { db ->
                    val updateQuery = "UPDATE easysms SET sentStatus = ?" +
                            sentDateTime?.let { ", sentDateTime = ?" } +
                            " WHERE id = ?"
                    val selectionArgs = mutableListOf(status)

                    sentDateTime?.let {
                        selectionArgs.add(it)
                    }

                    selectionArgs.add(id.toString())

                    db.execSQL(updateQuery, selectionArgs.toTypedArray())

                }
            }
            else -> throw IllegalArgumentException("Unsupported database type: ${database?.javaClass}")
        }
    }



    private fun getCurrentTimestamp(): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault())
        val currentDate = Calendar.getInstance().time
        return sdf.format(currentDate)
    }
 internal fun updateSMSSentStatus(id: Int) {
        val currentDateTime = getCurrentTimestamp()
     CoroutineScope(Dispatchers.IO).launch {
         Log.d("MyApp", "updateSMSSentStatus: ")

         updateSMSStatus(id, "sent", currentDateTime)
     }
    }

    internal  fun updateSMSSentStatusUndeliverable(id: Int) {
            val currentDateTime = getCurrentTimestamp()
            // Do not provide a timestamp for undeliverable status
            CoroutineScope(Dispatchers.IO).launch {

            updateSMSStatus(id, "undeliverable", currentDateTime)
        }
    }


}