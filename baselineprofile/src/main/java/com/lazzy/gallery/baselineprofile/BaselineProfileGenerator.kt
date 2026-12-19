package com.lazzy.gallery.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

@RunWith(JUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    @Test
    fun startup() = baselineProfileRule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = true
    ) {
        grantMediaPermissions(device)
        startActivityAndWait()
        device.wait(Until.findObject(By.res("library_grid")), 10_000)
        device.waitForIdle()
    }

    @Test
    fun scrolling() = baselineProfileRule.collect(
        packageName = TARGET_PACKAGE,
        includeInStartupProfile = false
    ) {
        grantMediaPermissions(device)
        startActivityAndWait()

        val grid = device.wait(Until.findObject(By.res("library_grid")), 10_000)
        if (grid != null) {
            grid.setGestureMargin(device.displayWidth / 12)
            val x = (device.displayWidth / 2).toFloat()
            val fromY = (device.displayHeight * 0.82f).toFloat()
            val toY = (device.displayHeight * 0.18f).toFloat()

            // Cover initial grid fill + fast scroll paths.
            repeat(8) {
                device.swipe(x.toInt(), fromY.toInt(), x.toInt(), toY.toInt(), 8)
                Thread.sleep(120)
            }
            device.waitForIdle()
        }
    }

    private fun grantMediaPermissions(device: UiDevice) {
        device.executeShellCommand("pm grant $TARGET_PACKAGE android.permission.READ_MEDIA_IMAGES")
        device.executeShellCommand("pm grant $TARGET_PACKAGE android.permission.READ_MEDIA_VIDEO")
        device.executeShellCommand("pm grant $TARGET_PACKAGE android.permission.READ_EXTERNAL_STORAGE")
    }

    private companion object {
        const val TARGET_PACKAGE = "com.example.gallery"
    }
}
