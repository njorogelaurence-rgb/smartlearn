package com.smartlearn.app

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface OnboardingStore {
    val seen: Flow<Boolean>
    suspend fun markSeen()
}

private val Context.dataStore by preferencesDataStore("settings")
private val SEEN = booleanPreferencesKey("onboarding_seen")

class DataStoreOnboarding(private val context: Context) : OnboardingStore {
    override val seen = context.dataStore.data.map { it[SEEN] ?: false }
    override suspend fun markSeen() { context.dataStore.edit { it[SEEN] = true } }
}
