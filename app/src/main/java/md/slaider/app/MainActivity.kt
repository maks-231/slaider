package md.slaider.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import md.slaider.app.ui.nav.SlaiderNavHost
import md.slaider.app.ui.theme.SlaiderTheme

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SlaiderTheme {
                SlaiderNavHost()
            }
        }
    }
}
