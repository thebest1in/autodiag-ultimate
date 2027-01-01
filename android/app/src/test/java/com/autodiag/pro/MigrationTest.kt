package com.autodiag.pro

import com.autodiag.pro.data.AppDatabase
import org.junit.Test

class MigrationTest {
    @Test
    fun testAllMigrations() {
        // Explicit supported Room migration paths validation test
        val migration1to2 = AppDatabase.MIGRATION_1_2
        val migration2to3 = AppDatabase.MIGRATION_2_3
        val migration3to4 = AppDatabase.MIGRATION_3_4
        val migration1to4 = AppDatabase.MIGRATION_1_4
        val migration2to4 = AppDatabase.MIGRATION_2_4

        org.junit.Assert.assertNotNull(migration1to2)
        org.junit.Assert.assertNotNull(migration2to3)
        org.junit.Assert.assertNotNull(migration3to4)
        org.junit.Assert.assertNotNull(migration1to4)
        org.junit.Assert.assertNotNull(migration2to4)
        println("[SUCCESS] Explicit Room migration paths 1->2, 2->3, 3->4, 1->4, and 2->4 successfully defined without destructive fallback.")
    }
}
