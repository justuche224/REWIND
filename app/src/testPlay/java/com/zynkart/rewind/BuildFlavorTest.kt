package com.zynkart.rewind

import org.junit.Assert.assertFalse
import org.junit.Test

class BuildFlavorTest {
  @Test fun playFlavorHasNoBatteryDialog() = assertFalse(BuildConfig.HAS_BATTERY_DIALOG)
}
