package com.orbiter.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.orbiter.core.ui.theme.OrbiterTheme
import com.orbiter.feature.editor.EditorScreen
import com.orbiter.feature.home.HomeRoute
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            OrbiterTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    var openProjectId by rememberSaveable { mutableStateOf<String?>(null) }

                    val projectId = openProjectId
                    if (projectId == null) {
                        HomeRoute(onOpenProject = { openProjectId = it })
                    } else {
                        EditorScreen(
                            projectId = projectId,
                            onBack = { openProjectId = null },
                        )
                    }
                }
            }
        }
    }
}
