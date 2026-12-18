package com.vvtool.vitremote

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.core.content.ContextCompat

class AccessibilityGuideActivity : ComponentActivity() {

    private lateinit var step1Text: TextView
    private lateinit var step2Text: TextView
    private lateinit var step3Text: TextView
    private lateinit var btnOpenSettings: Button
    private lateinit var btnGrantOverlay: Button
    private lateinit var btnGrantNotifications: Button
    private lateinit var btnFinish: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Simple layout programmatically
        val scrollView = android.widget.ScrollView(this)
        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(24, 24, 24, 24)
        }
        
        // Title
        layout.addView(TextView(this).apply {
            text = "vitRemote Setup Guide"
            textSize = 22f
            setTextColor(0xFF000000.toInt())
            setPadding(0, 0, 0, 24)
        })
        
        // Step 1: Accessibility
        layout.addView(TextView(this).apply {
            text = "Step 1: Enable Accessibility Service"
            textSize = 18f
            setTextColor(0xFF000000.toInt())
            setPadding(0, 8, 0, 4)
        })
        layout.addView(TextView(this).apply {
            text = "Go to Settings > Accessibility > Installed Apps > vitRemote and enable the toggle."
            textSize = 14f
            setTextColor(0xFF666666.toInt())
            setPadding(0, 0, 0, 8)
        })
        
        btnOpenSettings = Button(this).apply {
            text = "Open Accessibility Settings"
            setOnClickListener {
                try {
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                } catch (e: Exception) {
                    Toast.makeText(this@AccessibilityGuideActivity, "Cannot open settings", Toast.LENGTH_SHORT).show()
                }
            }
        }
        layout.addView(btnOpenSettings)
        
        // Spacer
        layout.addView(TextView(this).apply {
            text = " "
            textSize = 16f
        })
        
        // Step 2: Overlay permission
        layout.addView(TextView(this).apply {
            text = "Step 2: Enable Overlay Permission"
            textSize = 18f
            setTextColor(0xFF000000.toInt())
            setPadding(0, 8, 0, 4)
        })
        layout.addView(TextView(this).apply {
            text = "Allow vitRemote to draw over other apps for the shield feature."
            textSize = 14f
            setTextColor(0xFF666666.toInt())
            setPadding(0, 0, 0, 8)
        })
        
        btnGrantOverlay = Button(this).apply {
            text = "Grant Overlay Permission"
            setOnClickListener {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        startActivity(Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        ))
                    } else {
                        Toast.makeText(this@AccessibilityGuideActivity, "Overlay not needed on this version", Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@AccessibilityGuideActivity, "Cannot open overlay settings", Toast.LENGTH_SHORT).show()
                }
            }
        }
        layout.addView(btnGrantOverlay)
        
        // Spacer
        layout.addView(TextView(this).apply {
            text = " "
            textSize = 16f
        })
        
        // Step 3: Notifications
        layout.addView(TextView(this).apply {
            text = "Step 3: Notification & SMS Access"
            textSize = 18f
            setTextColor(0xFF000000.toInt())
            setPadding(0, 8, 0, 4)
        })
        layout.addView(TextView(this).apply {
            text = "Grant notification access for SMS reading and app monitoring."
            textSize = 14f
            setTextColor(0xFF666666.toInt())
            setPadding(0, 0, 0, 8)
        })
        
        btnGrantNotifications = Button(this).apply {
            text = "Grant Notification Access"
            setOnClickListener {
                try {
                    startActivity(Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"))
                } catch (e: Exception) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        requestPermissions(
                            arrayOf(
                                Manifest.permission.READ_SMS,
                                Manifest.permission.RECEIVE_SMS,
                                Manifest.permission.POST_NOTIFICATIONS
                            ),
                            1001
                        )
                    }
                }
            }
        }
        layout.addView(btnGrantNotifications)
        
        // Spacer
        layout.addView(TextView(this).apply {
            text = " "
            textSize = 16f
        })
        
        // Battery optimization
        layout.addView(TextView(this).apply {
            text = "Step 4: Disable Battery Optimization"
            textSize = 18f
            setTextColor(0xFF000000.toInt())
            setPadding(0, 8, 0, 4)
        })
        layout.addView(TextView(this).apply {
            text = "Prevent the system from killing the background service."
            textSize = 14f
            setTextColor(0xFF666666.toInt())
            setPadding(0, 0, 0, 8)
        })
        
        Button(this).apply {
            text = "Disable Battery Optimization"
            setOnClickListener {
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        intent.data = Uri.parse("package:$packageName")
                        startActivity(intent)
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@AccessibilityGuideActivity, "Cannot open battery settings", Toast.LENGTH_SHORT).show()
                }
            }
        }.also { layout.addView(it) }
        
        // Spacer
        layout.addView(TextView(this).apply {
            text = " "
            textSize = 16f
        })
        
        // Finish button
        btnFinish = Button(this).apply {
            text = "I've Completed Setup — Start vitRemote"
            setOnClickListener {
                // Mark setup as done
                getSharedPreferences("vitremote_setup", Context.MODE_PRIVATE)
                    .edit().putBoolean("setup_complete", true).apply()
                
                // Start the main service if accessibility is enabled
                try {
                    startActivity(Intent(this@AccessibilityGuideActivity, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP))
                } catch (e: Exception) {
                    Toast.makeText(this@AccessibilityGuideActivity, "Starting vitRemote...", Toast.LENGTH_SHORT).show()
                }
                finish()
            }
        }
        layout.addView(btnFinish)
        
        scrollView.addView(layout)
        setContentView(scrollView)
    }
}
