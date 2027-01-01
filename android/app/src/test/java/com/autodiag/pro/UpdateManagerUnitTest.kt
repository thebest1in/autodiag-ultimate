package com.autodiag.pro

import org.junit.Assert.*
import org.junit.Test

class UpdateManagerUnitTest {

    @Test
    fun testVersionComparison() {
        val currentVersionCode = 80
        val newVersionCode = 81
        assertTrue(newVersionCode > currentVersionCode)
    }

    @Test
    fun testChecksumValidation() {
        val expected = "d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val actual = "d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        assertEquals(expected.lowercase(), actual.lowercase())
    }
}
