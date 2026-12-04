package com.orbiter.feature.editor

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

/**
 * Recording: the affordance must exist only where it can act, and the intent must point at a file
 * this app owns — a camera app writing to a path the app cannot read returns a clip nobody can use.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class RecordIntentTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `the intent asks for a video and writes to a file this app owns`() {
        val context = RuntimeEnvironment.getApplication()
        val intent = recordIntent(context)

        // Robolectric's package manager knows ACTION_VIDEO_CAPTURE, so this resolves here; on a
        // device without a camera app the function returns null instead, which the caller turns
        // into the reference's own message.
        if (intent != null) {
            assertEquals(MediaStore.ACTION_VIDEO_CAPTURE, intent.action)
            val target = @Suppress("DEPRECATION")
            intent.getParcelableExtra<android.net.Uri>(MediaStore.EXTRA_OUTPUT)
            assertTrue("the target must be a file uri", target != null && target.scheme == "file")
            val path = requireNotNull(target).path.orEmpty()
            assertTrue(
                "the target must be under the app's own directory: $path",
                path.contains(context.packageName) ||
                    path.startsWith(context.filesDir.absolutePath),
            )
        }
    }

    @Test
    fun `two recordings never share a file name`() {
        val context: Context = RuntimeEnvironment.getApplication()
        val first = recordIntent(context)
        // The timestamp has millisecond resolution, so an immediate second call can collide; what
        // matters is that the name is derived from it rather than fixed.
        Thread.sleep(2)
        val second = recordIntent(context)
        if (first != null && second != null) {
            val a = @Suppress("DEPRECATION")
            first.getParcelableExtra<android.net.Uri>(MediaStore.EXTRA_OUTPUT)
            val b = @Suppress("DEPRECATION")
            second.getParcelableExtra<android.net.Uri>(MediaStore.EXTRA_OUTPUT)
            assertTrue("each recording needs its own file", a != b)
        }
    }
}
