package com.smartlearn.app

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class StartViewModel(private val store: OnboardingStore) : ViewModel() {
    /** null while the saved setting is still loading */
    val nextRoute = store.seen.map { if (it) "login" else "onboarding" }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun finishOnboarding() { viewModelScope.launch { store.markSeen() } }
}
