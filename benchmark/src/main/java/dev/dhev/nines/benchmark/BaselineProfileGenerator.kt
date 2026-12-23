package dev.dhev.nines.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test

/**
 * Walks every main screen so ART can compile it at install time (docs/adr/0006). Without the
 * profile, each screen stutters the first time it opens after an install or update.
 *
 * Run it with the "Baseline profile" workflow after changing screens, and commit the result.
 */
class BaselineProfileGenerator {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = PACKAGE, includeInStartupProfile = true) {
        val app = AppDriver(device)
        pressHome()
        startActivityAndWait()
        app.skipOnboarding()
        // The rule repeats this block on the same install, so the habits may already be there.
        if (!device.hasObject(By.textContains(FIRST))) listOf(FIRST, "Read", "Run", "Water", "Sleep").forEach(app::addHabit)

        app.find(By.desc("Mark $FIRST complete"), "The check-off button").click()
        app.find(By.desc("Mark $FIRST incomplete"), "The checked button").click()
        app.swipeUp()
        app.swipeDown()

        app.find(By.textContains(FIRST), "The habit row").click()
        app.find(By.text("Mark today done"), "The habit page")
        app.swipeUp()
        app.swipeDown()
        app.back()

        app.find(By.desc("Settings"), "The settings button").click()
        app.find(By.text("Appearance"), "Settings").click()
        app.find(By.text("Nines palettes"), "Appearance")
        app.back()
        app.find(By.text("Archived habits"), "Settings again")
        app.back()
        app.find(By.desc("Add habit"), "The habit list again")
    }

    private companion object {
        const val FIRST = "Meditate"
    }
}
