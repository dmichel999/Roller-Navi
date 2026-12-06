// thought up by human, coded by ai
package de.rollernavi

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import de.rollernavi.ui.RollerNaviApp
import org.maplibre.android.MapLibre
import org.maplibre.android.offline.OfflineManager

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        MapLibre.getInstance(this)
        // Keep viewed map tiles on the phone (default cache is only 50 MB)
        OfflineManager.getInstance(this).setMaximumAmbientCacheSize(400L * 1024 * 1024, object : OfflineManager.FileSourceCallback {
            override fun onSuccess() = Unit
            override fun onError(message: String) = Unit
        })
        enableEdgeToEdge()
        setContent { RollerNaviApp() }
    }
}
