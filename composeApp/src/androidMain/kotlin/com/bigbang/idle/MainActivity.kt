package com.bigbang.idle

import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {
    private val foreground = MutableStateFlow(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val ads = AdMobProvider(this)
        val platform = PlatformServices(
            storage = PrefsSaveStorage(applicationContext),
            ads = ads,
            clock = GameClock { System.currentTimeMillis() },
            foreground = foreground,
        )
        setContent { App(platform, ads) }
    }

    // Pausing the loop in the background is what makes "welcome back" offline earnings (and its video offer) work.
    override fun onStart() {
        super.onStart()
        foreground.value = true
    }

    override fun onStop() {
        super.onStop()
        foreground.value = false
    }
}

class PrefsSaveStorage(context: Context) : SaveStorage {
    private val prefs = context.getSharedPreferences("bigbang_idle", Context.MODE_PRIVATE)
    override fun read(): String? = prefs.getString("save", null)
    override fun write(data: String) = prefs.edit().putString("save", data).apply()
}
