package com.zynkart.rewind

import org.junit.Assert.assertTrue
import org.junit.Test

class BuildFlavorTest {
  @Test fun directFlavorHasBatteryDialog() = assertTrue(BuildConfig.HAS_BATTERY_DIALOG)
}
