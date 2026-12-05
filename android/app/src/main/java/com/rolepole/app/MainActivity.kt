// android/app/src/main/java/com/rolepole/app/MainActivity.kt
package com.rolepole.app

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.rolepole.app.data.Repository
import com.rolepole.app.ui.RolePoleApp
import com.rolepole.app.ui.theme.RolePoleTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        val repo = Repository(applicationContext)
        setContent {
            RolePoleTheme {
                RolePoleApp(repo = repo)
            }
        }
    }
}
