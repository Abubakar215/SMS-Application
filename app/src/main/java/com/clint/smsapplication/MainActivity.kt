package com.clint.smsapplication

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.database.sqlite.SQLiteDatabase
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.telephony.SmsManager
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.drawerlayout.widget.DrawerLayout
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import java.util.concurrent.ConcurrentHashMap
import android.widget.ImageButton
import androidx.core.view.GravityCompat
import com.google.android.material.navigation.NavigationView
import java.io.DataOutputStream

class MainActivity : AppCompatActivity() {
//    private lateinit var userIdEditText: EditText
 //   private lateinit var intervalEditText: EditText
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toggle: ActionBarDrawerToggle

    private lateinit var smsProcessor: SmsProcessor
     val smsSentAction = "SMS_SENT"
     val extraRecipientNumber = "recipientNumber"
     val extraRecipientId = "recipientId"
    private val smsPermissionCode = 56236
    private lateinit var listView: ListView
    private lateinit var headingView: TextView
    private lateinit var adapter: ArrayAdapter<String>
    private lateinit var dbHelper: DatabaseHelper
    private lateinit var db: SQLiteDatabase
    private val unsentRecipients = mutableListOf<UnsentSMS>()

    private val handler = Handler(Looper.getMainLooper())
    private var backgroundThread: HandlerThread? = null
    private val toastChannel = Channel<String>()
    private lateinit var myHandler: MyHandler

    private var interval: Long = 0
    private var interval2: Long = 0

    private val sendSmsAttemptCountMap: MutableMap<Int, Int> = ConcurrentHashMap()
    private lateinit var checkForNewSMSTask: Runnable

    private lateinit var appLifecycleObserver: AppLifecycleObserver
    private lateinit var toolbar : Toolbar


    companion object {
        var isAppInForeground = false
            private set
    }
    private val sentBroadcastReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == smsSentAction) {
                val recipientNumber = intent.getStringExtra("recipientNumber")
                val recipientId = intent.getIntExtra("recipientId", 0)

                // Use safe call operator (?) to access activity and lifecycleScope
                (this@MainActivity).lifecycleScope.launch(Dispatchers.IO) {
                    when (resultCode) {
                        Activity.RESULT_OK -> {
                            Log.d("MyApp", "Broadcast received: recipientNumber=$recipientNumber, recipientId=$recipientId")

                            // SMS was sent successfully
                            smsProcessor.updateSMSSentStatus(recipientId)
                            showToast("SMS sent successfully to $recipientNumber")
                        }

                        SmsManager.RESULT_ERROR_GENERIC_FAILURE,
                        SmsManager.RESULT_ERROR_NO_SERVICE -> {
                            // Handle generic failure or no service

                            showToast("Failed to send SMS to $recipientNumber: Generic failure or No service")
                        }

                        // Handle other error codes as needed
                        else -> {

                            showToast("Failed to send SMS to $recipientNumber: Error code $resultCode")
                        }
                    }
                }
            }
        }
    }





    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.main_activity)



        // Initialize Drawer Layout
//        drawerLayout = findViewById(R.id.drawer_layout)
        val navigationView: NavigationView = findViewById(R.id.navigation_view)
 //       val menuButton: ImageButton = findViewById(R.id.menu_button)

        val drawerLayout = findViewById<DrawerLayout>(R.id.drawer_layout)
        val menuButton = findViewById<ImageButton>(R.id.menu_button)
        // Set up Drawer Toggle
        toggle = ActionBarDrawerToggle(this, drawerLayout, R.string.open, R.string.close)
        drawerLayout.addDrawerListener(toggle)
        toggle.syncState()

        // Open Navigation Drawer on Menu Button Click
        menuButton.setOnClickListener {
            drawerLayout.openDrawer(GravityCompat.START)
        }


        // Handle Navigation Item Clicks
        navigationView.setNavigationItemSelectedListener { menuItem ->
            when (menuItem.itemId) {
                R.id.nav_airplane_mode -> {
                    val intent = Intent(this, AirplaneModeService::class.java)
                    startActivity(intent)
                }
            }
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }



        toolbar = findViewById(R.id.toolbar)
        setSupportActionBar(toolbar)
        val actionBar = supportActionBar
        actionBar?.setDisplayHomeAsUpEnabled(false)
        actionBar?.setDisplayShowHomeEnabled(false)

        appLifecycleObserver = AppLifecycleObserver()
        application.registerActivityLifecycleCallbacks(appLifecycleObserver)

        dbHelper = DatabaseHelper(this)
        db = dbHelper.writableDatabase
        val backgroundThread = HandlerThread("BackgroundThread")
        backgroundThread.start()
        isAppInForeground = true
        smsProcessor = SmsProcessor(this, dbHelper)

        val myHandler = MyHandler.getInstance(applicationContext, smsProcessor, this)



        headingView =findViewById(R.id.headingView)
        listView = findViewById(R.id.listView)
        adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1)
        listView.adapter = adapter
        val checkNowButton: Button = findViewById(R.id.button6)
        val sentSmsButton: Button = findViewById(R.id.button4)
        val unsentSmsButton: Button = findViewById(R.id.button5)
        val sharedPreferences = getSharedPreferences("MyPreferences", Context.MODE_PRIVATE)
        val editor = sharedPreferences.edit()

// Initialize with default values or values from SharedPreferences
        var userId = sharedPreferences.getString("userId", "") ?: ""
        var intervalStr = sharedPreferences.getString("intervalStr", "120") ?: "120"
        var intervalStr2 = sharedPreferences.getString("intervalStr2", "300") ?: "300"




// Update interval based on the current value of intervalStr
         interval = intervalStr.toLong() * 1000
         interval2 = intervalStr2.toLong() * 1000
// Initialize your EditText fields
        val userIdEditText = findViewById<EditText>(R.id.editTextText)
        val intervalEditText = findViewById<EditText>(R.id.editTextText3)

// Set the initial values in the EditText fields
        userIdEditText.setText(userId)
        intervalEditText.setText(intervalStr)

        lifecycleScope.launch(Dispatchers.IO) {
            while (isActive) {
                val message = toastChannel.receive()

                // Switch to the main thread to show Toast
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                }
            }
        }
if(userId != "") {
    Thread {
        lifecycleScope.launch {
        myHandler.runInitialStartupCode(userId)}
        myHandler.schedulePeriodicTask(userId, interval)
    }.start()
    startFlightModeScheduler(interval2)
}
        checkNowButton.setOnClickListener {
            // Update userId and intervalStr based on user input
            userId = userIdEditText.text.toString()
            intervalStr = intervalEditText.text.toString()

            if (intervalStr.isEmpty()) {
                intervalStr = "120"
            }

            // Save userId and intervalStr
            editor.putString("userId", userId)
            editor.putString("intervalStr", intervalStr)
            editor.apply()

            // Update interval based on the current value of intervalStr
            interval = intervalStr.toLong() * 1000

            // Execute the immediate code when the button is clicked
            val message = "Checking for new SMS messages for SMSID: $userId"
            showToast(message)

            smsProcessor.checkForNewSMS(userId)

            Handler(Looper.getMainLooper()).postDelayed({
                displayUnsentSMS(userId)
            }, 3000)
            Thread {
                myHandler.schedulePeriodicTask(userId, interval)
            }.start()

        }





        val sendSmsButton: Button = findViewById(R.id.button12)

        sendSmsButton.setOnClickListener {
            val message = "Send Button Clicked"
            showToast(message)
            lifecycleScope.launch(Dispatchers.IO) {
                requestSmsPermission()
            }
        }



        sentSmsButton.setOnClickListener {
            displaySentSMS(userId)
        }

        unsentSmsButton.setOnClickListener {
            displayUnsentSMS(userId)
        }
 //       val filter = IntentFilter("SMS_SENT")
       // registerReceiver(sentBroadcastReceiver, filter)

//        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
//            registerReceiver(sentBroadcastReceiver, filter, null, null, Context.RECEIVER_NOT_EXPORTED)
//        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) { // Android 13+
            registerReceiver(sentBroadcastReceiver, IntentFilter("SMS_SENT"), Context.RECEIVER_NOT_EXPORTED)
        } else {
            registerReceiver(sentBroadcastReceiver, IntentFilter("SMS_SENT"))
        }

//        val intent = Intent(this, AirplaneModeService::class.java)
//        startService(intent)

    }


// bundle end



    internal fun displayUnsentSMS(userId: String) {
        // Start a coroutine to fetch data from the database on a background thread
        CoroutineScope(Dispatchers.IO).launch {
            val unsentSmsList = dbHelper.getUnsentSMS(userId)

            // Switch to the main thread to update the UI
            withContext(Dispatchers.Main) {
                val message = "Number of unsent SMS messages for user ID: $userId is ${unsentSmsList.size}"
                showToast(message)

                adapter.apply {
                    clear()

                    headingView.text = getString(R.string.unsent_messages_heading)

                    // Add new data to the adapter
                    unsentRecipients.clear()
                    unsentRecipients.addAll(unsentSmsList.map { smsMessage ->
                        UnsentSMS(id = smsMessage.id, number = smsMessage.number, message = smsMessage.message, status = smsMessage.sentStatus)
                    })

                    adapter.addAll(unsentSmsList.map { smsMessage ->
                        val statusText = if (smsMessage.sentStatus == "undeliverable") {
                            smsMessage.sentStatus
                        } else {
                            "Attempt Count: ${getSendSmsAttemptCountForNumber(smsMessage.id)}"
                        }

                        "Message: ${smsMessage.message}\nNumber: ${smsMessage.number}\n$statusText"
                    })

                    notifyDataSetChanged()
                }

                // Check if the view is still valid before updating
                if (!isFinishing && !isDestroyed) {
                    listView.adapter = adapter
                }
            }
        }
    }

    internal suspend fun requestSmsPermission() {
        if (ContextCompat.checkSelfPermission(
                this@MainActivity,
                Manifest.permission.SEND_SMS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            withContext(Dispatchers.Main) {
                ActivityCompat.requestPermissions(
                    this@MainActivity,
                    arrayOf(Manifest.permission.SEND_SMS),
                    smsPermissionCode
                )
            }
        } else {
            val unsentRecipientsCopy = ArrayList(unsentRecipients)

            // Permission is already granted, proceed with background work
                for (recipient in unsentRecipientsCopy) {
                    val recipientId = recipient.id
                    val recipientNumber = recipient.number
                    val recipientMessage = recipient.message

                    when (recipient.status) {
                        "undeliverable" -> {
                            // Handle undeliverable status
                          //  showToast("SMS undeliverable for $recipientNumber")
                        }
                        else -> {

                            val ttemptCount = getSendSmsAttemptCountForNumber(recipientId)
                            if (ttemptCount >= 2) {
                                // If attempt count reaches 2, update status to "undeliverable"
                                withContext(Dispatchers.IO) {
                                smsProcessor.updateSMSSentStatusUndeliverable(recipientId)}
                                showToast("SMS undeliverable for $recipientNumber after 2 attempts.")
                            }
                            else {
                                val currentAttemptCount = sendSmsAttemptCountMap.getOrPut(recipientId) { 0 }
                                sendSmsAttemptCountMap[recipientId] = currentAttemptCount + 1
                                runOnUiThread {
                                    listView.adapter = adapter
                                    adapter.notifyDataSetChanged()
                                }
                                this@MainActivity.lifecycleScope.launch {
                                    smsProcessor.sendSmsToRecipient(
                                        recipientNumber,
                                        recipientMessage,
                                        recipientId
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }





  private suspend fun getSendSmsAttemptCountForNumber(recipientId: Int): Int = withContext(Dispatchers.IO) {
        // Use indexing operator [] to access sendSmsAttemptCountMap
        sendSmsAttemptCountMap[recipientId] ?: 0
    }




    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)

        if (requestCode == smsPermissionCode) {
            if (grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
                // Permission was granted, you can proceed to send the SMS.
                // Implement your SMS sending logic here
                when {
                    hasSmsPermission() -> {
                        for (recipient in unsentRecipients) {
                            val recipientId = recipient.id
                            val recipientNumber = recipient.number
                            val recipientMessage = recipient.message

                            // Use the recipient information to send the SMS (implementation depends on your SMS sending logic)
                            // You can use Android's SMSManager or any other SMS sending method here
                            smsProcessor.sendSmsToRecipient(recipientNumber, recipientMessage, recipientId)
                        }
                    }
                    else -> {
                        showToast("SMS permission denied. You cannot send SMS without this permission.")
                    }
                }
            } else {
                // Permission was denied. Handle this case accordingly, e.g., show a message to the user.
                showToast("SMS permission denied. You cannot send SMS without this permission.")
            }
        }
    }

    private fun hasSmsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED
    }




    private fun displaySentSMS(userId: String) {
        // Start a coroutine to fetch data from the database on a background thread
        lifecycleScope.launch(Dispatchers.IO) {
            val sentSmsList = dbHelper.getSentSMS(userId)

            // Switch to the main thread to update the UI
            lifecycleScope.launch(Dispatchers.Main) {
                val message = "Number of sent SMS messages for user ID: $userId is ${sentSmsList.size}"
                showToast(message)

                // Clear the existing adapter data
                adapter.clear()

                headingView.text = getString(R.string.sent_messages_heading)

                // Add new data to the adapter
                adapter.addAll(sentSmsList.map { "Message: ${it.message}\nNumber: ${it.number}" })
                adapter.notifyDataSetChanged()
                listView.adapter = adapter
            }
        }
    }


    fun showToast(message: String) {
        // Check if the app is in the foreground before showing the toast
        if (appLifecycleObserver.isAppInForeground()) {
            // Add the message to the channel
            lifecycleScope.launch(Dispatchers.Main) {
                delay(100)
                toastChannel.send(message)
            }
        }
    }
    private fun startFlightModeScheduler(interval2: Long) {
        showToast("Flight mode scheduler started with interval: $interval2 minutes")
        Log.d("FlightModeScheduler", "Scheduler started with interval: $interval2 minutes")

        lifecycleScope.launch(Dispatchers.IO) {
            while (true) {  // Infinite loop to run repeatedly
                toggleFlightMode()  // Turn on/off flight mode
                showToast("Flight mode toggled")
          //      Log.d("FlightModeScheduler", "Toggled flight mode")
                delay(interval2)  // Convert minutes to milliseconds
            }
        }
    }

    private fun toggleFlightMode() {
        try {
            showToast("Turning ON flight mode...")
        //    Log.d("FlightModeScheduler", "Turning on flight mode...")
            val process = Runtime.getRuntime().exec("su -c svc airplane_mode enable")
            process.waitFor()

            Thread.sleep(10000) // Keep flight mode ON for 10 seconds

            showToast("Turning OFF flight mode...")
        //    Log.d("FlightModeScheduler", "Turning off flight mode...")
            Runtime.getRuntime().exec("su -c svc airplane_mode disable").waitFor()

        } catch (e: Exception) {
            e.printStackTrace()
            showToast("Error toggling flight mode")
        //    Log.e("FlightModeScheduler", "Error toggling flight mode", e)
        }
    }


    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(checkForNewSMSTask)
        unregisterReceiver(sentBroadcastReceiver)
        backgroundThread?.quitSafely()
        myHandler.cancelPendingTasks()

    }



}

