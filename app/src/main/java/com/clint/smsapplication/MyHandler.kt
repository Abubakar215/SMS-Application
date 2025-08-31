package com.clint.smsapplication

import android.content.Context
import android.content.SharedPreferences
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MyHandler private constructor(
    private val context: Context,
    private val smsProcessor: SmsProcessor,
    private val activity: MainActivity
) {
    private val coroutineScope = CoroutineScope(Dispatchers.Main)

    // Shared preferences for storing data
    private val sharedPreferences: SharedPreferences =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // Flag to track whether initial startup code has been completed
    private var initialStartupCompleted: Boolean
        get() = sharedPreferences.getBoolean(INITIAL_STARTUP_COMPLETED, false)
        set(value) = sharedPreferences.edit().putBoolean(INITIAL_STARTUP_COMPLETED, value).apply()

    // Function to schedule periodic tasks
    fun schedulePeriodicTask(userId: String, interval: Long) {
        // Run initial startup code only if it hasn't been executed yet
        if (!initialStartupCompleted) {
            activity.lifecycleScope.launch {
                println("Running initial startup code for userId: $userId")
                runInitialStartupCode(userId)
            }
        }

        // Schedule the next periodic execution using coroutine-based delay
        activity.lifecycleScope.launch {
            delay(interval)

            // Perform your periodic task here
            val message = "Checking for new SMS messages for SMSID: $userId"
            activity.showToast(message)
            smsProcessor.checkForNewSMS(userId)

            // Proceed with the next steps
            delay(5000)
            activity.displayUnsentSMS(userId)

            delay(10000)
            activity.requestSmsPermission()

            // Save the current time as the last execution time
            saveLastExecutionTime()

            // Schedule the next execution
            schedulePeriodicTask(userId, interval)
        }
    }

    // Function to save the last execution time to shared preferences
    private fun saveLastExecutionTime() {
        sharedPreferences.edit().putLong(LAST_EXECUTION_TIME, System.currentTimeMillis()).apply()
    }

    // Function to run the initial startup code
    internal suspend fun runInitialStartupCode(userId: String) {
        // Your initial startup code goes here

        val message = "Checking for new SMS messages for SMSID: $userId"
        activity.showToast(message)
        smsProcessor.checkForNewSMS(userId)

        // Proceed with the next steps
        delay(4000)
        activity.displayUnsentSMS(userId)

        delay(8000)
        activity.requestSmsPermission()
        println("Initial startup code executed for userId: $userId")
        // Set the flag to true after the code has been executed
        initialStartupCompleted = true
    }

    // Function to cancel all ongoing coroutines
    fun cancelPendingTasks() {
        coroutineScope.coroutineContext.cancelChildren()

        // Add any additional cleanup logic here

        // Set initialStartupCompleted to false to ensure the initial startup
        // code runs again when the handler is next scheduled
        initialStartupCompleted = false
    }

    companion object {
        // Constants for shared preferences keys
        private const val LAST_EXECUTION_TIME = "lastExecutionTime"
        private const val PREFS_NAME = "MyPrefsFile"
        private const val INITIAL_STARTUP_COMPLETED = "initialStartupCompleted"


        fun getInstance(context: Context, smsProcessor: SmsProcessor, activity: MainActivity): MyHandler {
            return MyHandler(context.applicationContext, smsProcessor, activity)
        }
    }
}
