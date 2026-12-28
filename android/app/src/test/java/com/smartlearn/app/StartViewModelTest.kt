package com.smartlearn.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class StartViewModelTest {
    @Test fun routeChangesAfterOnboarding() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        val store = object : OnboardingStore {
            override val seen = MutableStateFlow(false)
            override suspend fun markSeen() { seen.value = true }
        }
        val vm = StartViewModel(store)
        assertEquals("onboarding", vm.nextRoute.value)
        vm.finishOnboarding()
        assertEquals("login", vm.nextRoute.value)
        Dispatchers.resetMain()
    }
}
