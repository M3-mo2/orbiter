package com.orbiter.core.model

data class ProjectGraph(
    val project: Project,
    val clips: List<Clip>,
    val layers: List<Layer>,
)
