package com.orbiter.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.orbiter.core.ui.theme.OrbiterTheme
import com.orbiter.feature.editor.EditorMotion
import com.orbiter.feature.editor.EditorRoute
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

                    // fui_slide_in_right.xml / slide_in_right.xml: a 400 ms destination
                    // slide, not a hard composable swap.
                    AnimatedContent(
                        targetState = openProjectId,
                        transitionSpec = {
                            val opening = targetState != null
                            if (opening) {
                                (slideInHorizontally(
                                    animationSpec = tween(
                                        durationMillis = EditorMotion.DESTINATION_MS,
                                        easing = EditorMotion.Standard,
                                    ),
                                ) { it } + fadeIn(
                                    animationSpec = tween(
                                        durationMillis = EditorMotion.FADE_MS,
                                    ),
                                )) togetherWith (slideOutHorizontally(
                                    animationSpec = tween(
                                        durationMillis = EditorMotion.DESTINATION_MS,
                                        easing = EditorMotion.Standard,
                                    ),
                                ) { -it / 6 } + fadeOut(
                                    animationSpec = tween(
                                        durationMillis = EditorMotion.FADE_MS,
                                    ),
                                ))
                            } else {
                                (slideInHorizontally(
                                    animationSpec = tween(
                                        durationMillis = EditorMotion.DESTINATION_MS,
                                        easing = EditorMotion.Standard,
                                    ),
                                ) { -it / 6 } + fadeIn(
                                    animationSpec = tween(
                                        durationMillis = EditorMotion.FADE_MS,
                                    ),
                                )) togetherWith (slideOutHorizontally(
                                    animationSpec = tween(
                                        durationMillis = EditorMotion.DESTINATION_MS,
                                        easing = EditorMotion.Standard,
                                    ),
                                ) { it } + fadeOut(
                                    animationSpec = tween(
                                        durationMillis = EditorMotion.FADE_MS,
                                    ),
                                ))
                            }
                        },
                        label = "editor-destination",
                    ) { projectId ->
                        if (projectId == null) {
                            HomeRoute(onOpenProject = { openProjectId = it })
                        } else {
                            EditorRoute(
                                projectId = projectId,
                                onBack = { openProjectId = null },
                            )
                        }
                    }
                }
            }
        }
    }
}
