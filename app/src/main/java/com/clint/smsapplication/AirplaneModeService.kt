package com.clint.smsapplication

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.Toast
import androidx.appcompat.app.ActionBarDrawerToggle
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.GravityCompat
import androidx.drawerlayout.widget.DrawerLayout

import com.google.android.material.navigation.NavigationView


class AirplaneModeService : AppCompatActivity() {
    private lateinit var drawerLayout: DrawerLayout
    private lateinit var toggle: ActionBarDrawerToggle

    private var interval2: Long = 0



    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.airplane_mode_service)




        // Initialize Drawer Layout
        drawerLayout = findViewById(R.id.drawer_layout)
        val navigationView: NavigationView = findViewById(R.id.navigation_view)
        val menuButton: ImageButton = findViewById(R.id.menu_button)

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
                R.id.nav_home -> {
                    val intent = Intent(this, MainActivity::class.java)
                    startActivity(intent)
                }
            }
            drawerLayout.closeDrawer(GravityCompat.START)
            true
        }

        val sharedPreferences = getSharedPreferences("MyPreferences", Context.MODE_PRIVATE)
        val editor = sharedPreferences.edit()
        val update: Button = findViewById(R.id.button25)




// Initialize with default values or values from SharedPreferences
        var intervalStr2 = sharedPreferences.getString("intervalStr2", "300") ?: "300"


// Update interval based on the current value of intervalStr
        interval2 = intervalStr2.toLong() * 1000

// Initialize your EditText fields
        val intervalEditText2 = findViewById<EditText>(R.id.editTextText25)

// Set the initial values in the EditText fields
        intervalEditText2.setText(intervalStr2)



        update.setOnClickListener {
            intervalStr2 = intervalEditText2.text.toString()

            if (intervalStr2.isEmpty()) {
                intervalStr2 = "300"
            }

            // Save userId and intervalStr
            editor.putString("intervalStr2", intervalStr2)
            editor.apply()

            // Update interval based on the current value of intervalStr
            interval2 = intervalStr2.toLong() * 1000

            Toast.makeText(it.context, "Updated successfully", Toast.LENGTH_SHORT).show()


        }




    }


}
