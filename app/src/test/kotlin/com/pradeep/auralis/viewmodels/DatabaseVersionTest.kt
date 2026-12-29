package com.pradeep.auralis.viewmodels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DatabaseVersionTest {
    @Test
    fun `the version is read from the header of a database`() {
        val file = ByteArray(4096)
        "SQLite format 3\u0000".toByteArray().copyInto(file)
        file[62] = 1
        file[63] = 4

        assertEquals(260, databaseVersionOf(file.inputStream()))
    }

    @Test
    fun `other files have no version`() {
        assertNull(databaseVersionOf(ByteArray(0).inputStream()))
        assertNull(databaseVersionOf(ByteArray(4096).inputStream()))
    }
}
