package com.alessio.forza

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.alessio.forza.platform.AppForeground
import com.alessio.forza.ui.ForzaRoot
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.theme.ForzaTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark: light status bar icons even when the phone uses the light theme
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val container = (application as ForzaApp).container
        setContent {
            ForzaRoot(container)
        }
    }

    override fun onStart() {
        super.onStart()
        AppForeground.isForeground = true
        // What the other phones changed while this one was closed
        (application as ForzaApp).container.requestSync()
    }

    override fun onStop() {
        AppForeground.isForeground = false
        super.onStop()
    }

}

// Shown by Health Connect ("why does this app want my steps?") and by the system page on permission usage
class PermissionsRationaleActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT), navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT))
        setContent {
            ForzaTheme(dark = true) {
                Surface(Modifier.fillMaxSize().systemBarsPadding(), color = MaterialTheme.colorScheme.background) {
                    Column {
                        ForzaTopBar(stringResource(R.string.hc_title), onBack = { finish() })
                        Text(stringResource(R.string.hc_rationale), style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(16.dp))
                    }
                }
            }
        }
    }
}
