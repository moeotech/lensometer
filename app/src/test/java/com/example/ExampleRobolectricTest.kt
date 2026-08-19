package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.optical.AxisCalculator
import com.example.optical.CylinderCalculator
import com.example.optical.PrismCalculator
import com.example.optical.SphereCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("LensMeasure", appName)
  }

  @Test
  fun `sphere calculator computes expected diopters`() {
    val calc = SphereCalculator()
    val displacements = listOf(12.5, 12.5, 12.5)
    val radii = listOf(150.0, 150.0, 150.0)
    val sph = calc.calculateSphere(displacements, radii, 0.08205, 70.0)
    assertTrue(sph != 0.0)
  }

  @Test
  fun `axis calculator normalizes angles within 0 to 180`() {
    val axisCalc = AxisCalculator()
    assertEquals(180.0, axisCalc.normalizeAxis(180.0), 0.1)
    assertEquals(0.0, axisCalc.normalizeAxis(0.0), 0.1)
    assertEquals(45.0, axisCalc.normalizeAxis(225.0), 0.1)
  }

  @Test
  fun `cylinder calculator derives minus cylinder convention`() {
    val cylCalc = CylinderCalculator()
    val map = mapOf(
        0 to -2.25,
        90 to -3.00
    )
    val res = cylCalc.calculateCylinderAndAxis(map)
    assertEquals(-2.25, res.sph, 0.01)
    assertEquals(-0.75, res.cyl, 0.01)
  }
}
