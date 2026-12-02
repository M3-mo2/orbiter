package com.orbiter.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.orbiter.core.ui.theme.OrbiterTheme
import com.orbiter.feature.home.HomeScreen
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OrbiterTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    HomeScreen(onNewProject = {})
                }
            }
        }
    }
}
