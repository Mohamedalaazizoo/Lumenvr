package com.lumen.vr

import android.app.Activity
import android.opengl.GLSurfaceView
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var surface: GLSurfaceView
    private lateinit var head: HeadTracker

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        head = HeadTracker(this)
        val stats = TextView(this).apply { setTextColor(-1); textSize = 10f; setPadding(16, 8, 16, 8) }
        val renderer = VrRenderer(head) { fps -> runOnUiThread { stats.text = "$fps fps" } }
        surface = GLSurfaceView(this).apply {
            setEGLContextClientVersion(2)
            setRenderer(renderer)
            setOnClickListener { head.recenter() }
        }
        setContentView(FrameLayout(this).apply { addView(surface); addView(stats, -2, -2) })
        if (!head.available) Toast.makeText(this, "No rotation sensor: head tracking is unavailable", Toast.LENGTH_LONG).show()
    }

    override fun onResume() { super.onResume(); surface.onResume(); head.start() }
    override fun onPause() { head.stop(); surface.onPause(); super.onPause() }

    @Suppress("DEPRECATION")
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
    }
}
