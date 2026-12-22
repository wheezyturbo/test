package com.wheezyturbo.cilab

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    private var taps = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val version = packageManager.getPackageInfo(packageName, 0).versionName

        val title = TextView(this).apply {
            text = "CI Lab build $version"
            textSize = 24f
            gravity = Gravity.CENTER
        }
        val counter = TextView(this).apply {
            text = "Taps: 0"
            textSize = 18f
            gravity = Gravity.CENTER
            setPadding(0, 48, 0, 48)
        }
        val button = Button(this).apply {
            text = "Tap me"
            setOnClickListener {
                taps++
                counter.text = "Taps: $taps"
            }
        }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(64, 64, 64, 64)
            addView(title)
            addView(counter)
            addView(button)
        }
        setContentView(root)
    }
}
