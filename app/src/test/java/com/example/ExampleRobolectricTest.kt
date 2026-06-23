package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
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
    assertEquals("Password Vault", appName)
  }

  @Test
  fun `evaluate password strength correctly`() {
    val emptyResult = calculatePasswordStrength("")
    assertEquals("Empty", emptyResult.label)
    assertEquals(0, emptyResult.score)

    val weakResult = calculatePasswordStrength("12345")
    assertEquals("Weak", weakResult.label)
    assertEquals(1, weakResult.score)

    val mediumResult = calculatePasswordStrength("Abcd1234")
    assertEquals("Medium", mediumResult.label)
    assertEquals(2, mediumResult.score)

    val strongResult = calculatePasswordStrength("Abcd12345!")
    assertEquals("Strong", strongResult.label)
    assertEquals(3, strongResult.score)

    val veryStrongResult = calculatePasswordStrength("Abcd1234!@#%Strong")
    assertEquals("Very Strong", veryStrongResult.label)
    assertEquals(4, veryStrongResult.score)
  }
}
