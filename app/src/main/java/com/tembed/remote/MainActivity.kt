package com.tembed.remote

import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.tembed.remote.ui.TembedApp
import com.tembed.remote.ui.TembedTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            TembedTheme {
                val context = LocalContext.current
                val controller = remember { RemoteController(context.applicationContext) }
                Surface(color = Color(0xFF05070E), modifier = Modifier.fillMaxSize()) {
                    TembedApp(
                        controller = controller,
                        onOpenWifiSettings = {
                            runCatching {
                                startActivity(Intent(Settings.ACTION_WIFI_SETTINGS))
                            }
                        },
                    )
                }
            }
        }
    }
}
