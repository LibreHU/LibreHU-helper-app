package org.librehu.helper.compat

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The JCAC10003 is a 32-bit unit and runs the LibreHU apps: it must not be reported as a problem. */
class CompatibilityAbiTest {
    @Test
    fun a64BitUnitIsFine() = assertTrue(Compatibility.abiSupported(listOf("arm64-v8a", "armeabi-v7a", "armeabi")))

    @Test
    fun a32BitUnitIsFine() = assertTrue(Compatibility.abiSupported(listOf("armeabi-v7a", "armeabi")))

    @Test
    fun anotherProcessorIsNot() {
        assertFalse(Compatibility.abiSupported(listOf("x86_64", "x86")))
        assertFalse(Compatibility.abiSupported(listOf("armeabi")))
        assertFalse(Compatibility.abiSupported(emptyList()))
    }
}
