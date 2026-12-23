package dev.dhev.nines.benchmark

import android.content.Context
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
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
        hideKeyboard()
        // The confirm button sits at the end of the sheet's scrolling column, below the fold.
        val confirm = swipeUpUntil(By.text("Add habit"))
        assertNotNull("The add-habit button never came into view. On screen: ${onScreen()}", confirm)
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

    /** Glance builds the widget's tap handler by name and swallows the failure, so a tap would just do nothing. */
    @Test
    fun widgetTapHandlerSurvivesShrinking() {
        val app = instrumentation.context.createPackageContext(
            PACKAGE,
            Context.CONTEXT_INCLUDE_CODE or Context.CONTEXT_IGNORE_SECURITY,
        )
        app.classLoader.loadClass("$PACKAGE.widget.ToggleHabitCallback").getDeclaredConstructor().newInstance()
    }

    private fun hideKeyboard() {
        if (device.executeShellCommand("dumpsys input_method").contains("mInputShown=true")) device.pressBack()
        device.waitForIdle()
    }

    private fun swipeUpUntil(selector: BySelector): UiObject2? {
        val x = device.displayWidth / 2
        repeat(MAX_SWIPES) {
            device.findObject(selector)?.let { return it }
            device.swipe(x, device.displayHeight * 3 / 4, x, device.displayHeight / 3, SWIPE_STEPS)
            device.waitForIdle()
        }
        return device.findObject(selector)
    }

    private fun onScreen(): String = device
        .findObjects(By.pkg(PACKAGE))
        .mapNotNull { it.text ?: it.contentDescription }
        .filter { it.isNotBlank() }
        .joinToString(" | ")

    private companion object {
        const val PACKAGE = "dev.dhev.nines"
        const val HABIT = "Smoke habit"
        const val TIMEOUT = 10_000L
        const val MAX_SWIPES = 8
        const val SWIPE_STEPS = 20
    }
}
