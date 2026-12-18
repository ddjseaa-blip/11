package com.vvtool.vitremote

import android.content.Context
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.ComponentActivity
import org.json.JSONArray
import org.json.JSONObject

class AppPilotSettingsActivity : ComponentActivity() {
    
    private lateinit var packageSpinner: Spinner
    private lateinit var feature1Switch: Switch
    private lateinit var feature2Switch: Switch
    private lateinit var feature3Switch: Switch
    private lateinit var feature8Switch: Switch
    private lateinit var feature9Switch: Switch
    private lateinit var selectedTarget: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        val layout = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(16, 16, 16, 16)
        }
        
        // Title
        layout.addView(TextView(this).apply {
            text = "AppPilot Settings"
            textSize = 20f
            setPadding(0, 0, 0, 16)
        })
        
        // Target package selector
        layout.addView(TextView(this).apply {
            text = "Select Target Package:"
            textSize = 16f
            setPadding(0, 8, 0, 4)
        })
        
        val apps = packageManager.getInstalledApplications(0)
            .mapNotNull { app ->
                try {
                    val label = packageManager.getApplicationLabel(app).toString()
                    Pair(app.packageName, label)
                } catch (_: Exception) { null }
            }
            .sortedBy { it.second }
        
        val labels = apps.map { "${it.second} (${it.first})" }.toTypedArray()
        val packages = apps.map { it.first }.toTypedArray()
        
        selectedTarget = AppPilotPrefs.remoteTarget(this)
        val currentIndex = packages.indexOfFirst { it == selectedTarget }.coerceAtLeast(0)
        
        packageSpinner = Spinner(this).apply {
            adapter = ArrayAdapter(this@AppPilotSettingsActivity, 
                android.R.layout.simple_spinner_dropdown_item, labels)
            setSelection(currentIndex)
            onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                    selectedTarget = packages[position]
                    AppPilotPrefs.setRemoteTarget(this@AppPilotSettingsActivity, selectedTarget)
                }
                override fun onNothingSelected(parent: AdapterView<*>?) {}
            }
        }
        layout.addView(packageSpinner)
        
        layout.addView(TextView(this).apply {
            text = " "
            textSize = 8f
        })
        
        // Feature toggles
        layout.addView(createSectionHeader("Feature Toggles"))
        
        feature1Switch = Switch(this).apply {
            text = "Feature 1: Detection & Auto-Open"
            isChecked = AppPilotPrefs.featureEnabled(this@AppPilotSettingsActivity, 1)
            setOnCheckedChangeListener { _, isChecked ->
                AppPilotPrefs.setFeatureEnabled(this@AppPilotSettingsActivity, 1, isChecked)
            }
        }
        layout.addView(feature1Switch)
        
        feature2Switch = Switch(this).apply {
            text = "Feature 2: Automation"
            isChecked = AppPilotPrefs.featureEnabled(this@AppPilotSettingsActivity, 2)
            setOnCheckedChangeListener { _, isChecked ->
                AppPilotPrefs.setFeatureEnabled(this@AppPilotSettingsActivity, 2, isChecked)
            }
        }
        layout.addView(feature2Switch)
        
        feature3Switch = Switch(this).apply {
            text = "Feature 3: Remote Control"
            isChecked = AppPilotPrefs.featureEnabled(this@AppPilotSettingsActivity, 3)
            setOnCheckedChangeListener { _, isChecked ->
                AppPilotPrefs.setFeatureEnabled(this@AppPilotSettingsActivity, 3, isChecked)
            }
        }
        layout.addView(feature3Switch)
        
        feature8Switch = Switch(this).apply {
            text = "Feature 8: Screen Content Capture"
            isChecked = AppPilotPrefs.featureEnabled(this@AppPilotSettingsActivity, 8)
            setOnCheckedChangeListener { _, isChecked ->
                AppPilotPrefs.setFeatureEnabled(this@AppPilotSettingsActivity, 8, isChecked)
            }
        }
        layout.addView(feature8Switch)
        
        feature9Switch = Switch(this).apply {
            text = "Feature 9: Event Monitoring"
            isChecked = AppPilotPrefs.featureEnabled(this@AppPilotSettingsActivity, 9)
            setOnCheckedChangeListener { _, isChecked ->
                AppPilotPrefs.setFeatureEnabled(this@AppPilotSettingsActivity, 9, isChecked)
            }
        }
        layout.addView(feature9Switch)
        
        layout.addView(TextView(this).apply {
            text = " "
            textSize = 8f
        })
        
        // Sync button
        Button(this).apply {
            text = "Sync Targets to Firebase"
            setOnClickListener {
                RemoteService.instance?.syncAppPilotTargetsToFirebase()
                Toast.makeText(this@AppPilotSettingsActivity, "Syncing...", Toast.LENGTH_SHORT).show()
            }
        }.also { layout.addView(it) }
        
        val scrollView = android.widget.ScrollView(this)
        scrollView.addView(layout)
        setContentView(scrollView)
    }
    
    private fun createSectionHeader(title: String): TextView {
        return TextView(this).apply {
            text = title
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 16, 0, 8)
        }
    }
}
