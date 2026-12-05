package dev.dhev.nines.benchmark

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Assert.assertNotNull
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

        device.wait(Until.findObject(By.text("Skip")), TIMEOUT)?.click()

        val addHabit = device.wait(Until.findObject(By.desc("Add habit")), TIMEOUT)
        assertNotNull("The habit list never appeared", addHabit)
        addHabit.click()

        val name = device.wait(Until.findObject(By.clazz("android.widget.EditText")), TIMEOUT)
        assertNotNull("The add-habit sheet never appeared", name)
        name.text = HABIT
        // The confirm button sits at the end of the sheet's scrolling column, below the fold.
        val confirm = device.findObject(By.scrollable(true))?.scrollUntil(Direction.DOWN, Until.findObject(By.text("Add habit")))
        assertNotNull("The add-habit button never came into view", confirm)
        confirm!!.click()

        val row = device.wait(Until.findObject(By.textContains(HABIT)), TIMEOUT)
        assertNotNull("The new habit is not in the list", row)
        row.click()
        assertTrue(
            "The detail screen never appeared",
            device.wait(Until.hasObject(By.text("Mark today done")), TIMEOUT),
        )

        device.pressBack()
        assertTrue("Back did not return to the list", device.wait(Until.hasObject(By.desc("Add habit")), TIMEOUT))
        assertTrue("The app is no longer running", device.executeShellCommand("pidof $PACKAGE").isNotBlank())
    }

    private companion object {
        const val PACKAGE = "dev.dhev.nines"
        const val HABIT = "Smoke habit"
        const val TIMEOUT = 10_000L
    }
}
