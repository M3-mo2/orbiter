package com.orbiter.feature.home

import com.orbiter.core.domain.usecase.CreateProject
import com.orbiter.core.model.AspectRatio
import com.orbiter.core.model.ImageFit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CreateProjectViewModelTest {
    @Test
    fun `creating with a name and a ratio persists both`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = CreateProjectTestRepository()
            val viewModel = CreateProjectViewModel(repository)

            viewModel.onEvent(CreateProjectEvent.SetName("Holiday cut"))
            viewModel.onEvent(
                CreateProjectEvent.SelectAspectRatio(AspectRatio.RATIO_9_16),
            )
            viewModel.onEvent(CreateProjectEvent.SelectImageFit(ImageFit.RANDOM))
            viewModel.onEvent(CreateProjectEvent.SetPhotoDuration(5_000L))
            viewModel.onEvent(CreateProjectEvent.SetTransitionDuration(1_200L))
            viewModel.onEvent(CreateProjectEvent.Create)
            advanceUntilIdle()

            val project = repository.projects.single()

            assertEquals("Holiday cut", project.name)
            assertEquals(AspectRatio.RATIO_9_16, project.aspectRatio)
            assertEquals(ImageFit.RANDOM, project.imageFit)
            assertEquals(5_000L, project.defaultPhotoDurationMs)
            assertEquals(1_200L, project.defaultTransitionMs)
            assertEquals(project.id, viewModel.uiState.value.createdProjectId)
        } finally {
            Dispatchers.resetMain()
        }
    }

    @Test
    fun `a blank name falls back to a generated one`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        try {
            val repository = CreateProjectTestRepository()
            val viewModel = CreateProjectViewModel(repository)

            viewModel.onEvent(CreateProjectEvent.SetName("   "))
            viewModel.onEvent(CreateProjectEvent.Create)
            advanceUntilIdle()

            val project = repository.projects.single()

            assertTrue(project.name.isNotBlank())
            assertEquals(CreateProject.DEFAULT_NAME, project.name)
        } finally {
            Dispatchers.resetMain()
        }
    }
}
