package com.measurekit.app.ui

import android.Manifest
import android.app.Application
import android.content.Intent
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.LocalActivityResultRegistryOwner
import androidx.activity.result.ActivityResultRegistry
import androidx.activity.result.ActivityResultRegistryOwner
import androidx.activity.result.contract.ActivityResultContract
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.core.app.ActivityOptionsCompat
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf

@RunWith(AndroidJUnit4::class)
class PermissionGateTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val rationale = "We need the camera to measure."

    /** Answers permission requests straight away; [answer] decides (and may grant) them. */
    private class FakeRegistry(val answer: (Array<String>) -> Map<String, Boolean>) : ActivityResultRegistry() {
        var launches = 0
        override fun <I, O> onLaunch(requestCode: Int, contract: ActivityResultContract<I, O>, input: I, options: ActivityOptionsCompat?) {
            launches++
            @Suppress("UNCHECKED_CAST")
            dispatchResult(requestCode, answer(input as Array<String>))
        }
    }

    private fun show(registry: ActivityResultRegistry? = null) {
        rule.setContent {
            val gate = @androidx.compose.runtime.Composable {
                PermissionGate(listOf(Manifest.permission.CAMERA), rationale) { Text("Secret content") }
            }
            if (registry == null) {
                gate()
            } else {
                val owner = object : ActivityResultRegistryOwner {
                    override val activityResultRegistry: ActivityResultRegistry = registry
                }
                CompositionLocalProvider(LocalActivityResultRegistryOwner provides owner) { gate() }
            }
        }
    }

    @Test fun showsRationaleWhenNotGranted() {
        show()
        rule.onNodeWithText(rationale).assertExists()
        rule.onNodeWithText("Grant permission").assertExists()
        rule.onNodeWithText("Secret content").assertDoesNotExist()
        rule.onNodeWithText("Open app settings").assertDoesNotExist()
    }

    @Test fun showsContentWhenAlreadyGranted() {
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        show()
        rule.onNodeWithText("Secret content").assertExists()
        rule.onNodeWithText("Grant permission").assertDoesNotExist()
    }

    @Test fun grantingFromTheDialogShowsContent() {
        val registry = FakeRegistry { perms ->
            shadowOf(app).grantPermissions(*perms)
            perms.associateWith { true }
        }
        show(registry)
        rule.onNodeWithText("Grant permission").performClick()
        assertEquals(1, registry.launches)
        rule.onNodeWithText("Secret content").assertExists()
    }

    @Test fun denyingShowsOpenSettingsWhichOpensAppDetails() {
        val registry = FakeRegistry { perms -> perms.associateWith { false } }
        show(registry)
        rule.onNodeWithText("Grant permission").performClick()
        rule.onNodeWithText("Secret content").assertDoesNotExist()
        rule.onNodeWithText("Open app settings").assertExists().performClick()
        val started: Intent? = shadowOf(rule.activity).nextStartedActivity
        assertNotNull(started)
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, started!!.action)
        assertEquals("package:${app.packageName}", started.dataString)
    }

    /**
     * BUG: after "Open app settings" the user grants the permission in system settings and comes
     * back, but the gate only checks the permission once (remember { isGranted() }) and after a
     * request result, never on resume, so the rationale stays until "Grant permission" is tapped again.
     */
    @Test fun permissionGrantedInSettingsIsPickedUpOnResume() {
        val registry = FakeRegistry { perms -> perms.associateWith { false } }
        show(registry)
        rule.onNodeWithText("Grant permission").performClick()
        rule.onNodeWithText("Open app settings").performClick()

        // User leaves for the settings app, grants the permission there and returns.
        rule.activityRule.scenario.moveToState(Lifecycle.State.CREATED)
        shadowOf(app).grantPermissions(Manifest.permission.CAMERA)
        rule.activityRule.scenario.moveToState(Lifecycle.State.RESUMED)
        rule.waitForIdle()

        rule.onNodeWithText("Secret content").assertExists()
    }
}
