package dev.dhev.nines.benchmark

import android.content.Context
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Walks the shrunk, release-like build (benchmarkRelease) through its main flow from a fresh
 * install: skip onboarding, add a habit, open its detail screen and come back. R8 removing
 * something the app needs at runtime shows up here as a crash or a missing screen.
 */
@RunWith(AndroidJUnit4::class)
class ReleaseSmokeTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val device = UiDevice.getInstance(instrumentation)

    @Test
    fun addHabitOpenDetailAndReturn() {
        device.executeShellCommand("pm clear $PACKAGE")
        val launch =
            instrumentation.context.packageManager
                .getLaunchIntentForPackage(PACKAGE)!!
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
        instrumentation.context.startActivity(launch)

        val app = AppDriver(device)
        app.skipOnboarding()
        app.addHabit(HABIT)

        app.find(By.textContains(HABIT), "The new habit").click()
        assertTrue(
            "The detail screen never appeared",
            device.wait(Until.hasObject(By.text("Mark today done")), TIMEOUT),
        )

        device.pressBack()
        assertTrue("Back did not return to the list", device.wait(Until.hasObject(By.desc("Add habit")), TIMEOUT))
        assertTrue("The app is no longer running", device.executeShellCommand("pidof $PACKAGE").isNotBlank())
    }

    /** Glance builds the widget's tap handler by name and swallows the failure, so a tap would just do nothing. */
    @Test
    fun widgetTapHandlerSurvivesShrinking() {
        val app = instrumentation.context.createPackageContext(
            PACKAGE,
            Context.CONTEXT_INCLUDE_CODE or Context.CONTEXT_IGNORE_SECURITY,
        )
        app.classLoader.loadClass("$PACKAGE.widget.ToggleHabitCallback").getDeclaredConstructor().newInstance()
    }

    private companion object {
        const val HABIT = "Smoke habit"
        const val TIMEOUT = 10_000L
    }
}
