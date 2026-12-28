package com.smartlearn.app

import org.junit.Assert.*
import org.junit.Test

class ValidationTest {
    private val good = RegisterBody("Test Student", "a@b.com", "0700000000", "", "password1")
    @Test fun validation() {
        assertNull(validateRegistration(good, "password1"))
        assertNotNull(validateRegistration(good, "different"))
        assertNotNull(validateRegistration(good.copy(email = "bad"), "password1"))
    }
}
