package dev.dhev.nines.benchmark

import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

const val PACKAGE = "dev.dhev.nines"

/** Drives the installed app through its UI. Every step fails with what was on screen instead of being skipped. */
class AppDriver(private val device: UiDevice) {
    fun find(selector: BySelector, what: String): UiObject2 = checkNotNull(device.wait(Until.findObject(selector), TIMEOUT)) {
        "$what never appeared. On screen: ${onScreen()}"
    }

    fun skipOnboarding() {
        device.wait(Until.findObject(By.text("Skip")), ONBOARDING_TIMEOUT)?.click()
        find(By.desc("Add habit"), "The habit list")
    }

    fun addHabit(name: String) {
        find(By.desc("Add habit"), "The add button").click()
        find(By.clazz("android.widget.EditText"), "The add-habit sheet").text = name
        hideKeyboard()
        // The confirm button sits at the end of the sheet's scrolling column, below the fold.
        swipeUpUntil(By.text("Add habit")).click()
        find(By.textContains(name), "The new habit")
    }

    fun back() {
        device.pressBack()
        device.waitForIdle()
    }

    fun swipeUp() = swipe(from = 3, to = 1)

    fun swipeDown() = swipe(from = 1, to = 3)

    private fun swipe(from: Int, to: Int) {
        val x = device.displayWidth / 2
        device.swipe(x, device.displayHeight * from / 4, x, device.displayHeight * to / 4, SWIPE_STEPS)
        device.waitForIdle()
    }

    private fun swipeUpUntil(selector: BySelector): UiObject2 {
        repeat(MAX_SWIPES) {
            device.findObject(selector)?.let { return it }
            swipeUp()
        }
        return checkNotNull(device.findObject(selector)) { "$selector never came into view. On screen: ${onScreen()}" }
    }

    private fun hideKeyboard() {
        if (device.executeShellCommand("dumpsys input_method").contains("mInputShown=true")) device.pressBack()
        device.waitForIdle()
    }

    private fun onScreen(): String = device
        .findObjects(By.pkg(PACKAGE))
        .mapNotNull { it.text ?: it.contentDescription }
        .filter { it.isNotBlank() }
        .joinToString(" | ")

    private companion object {
        const val TIMEOUT = 10_000L
        const val ONBOARDING_TIMEOUT = 4_000L
        const val MAX_SWIPES = 8
        const val SWIPE_STEPS = 20
    }
}
