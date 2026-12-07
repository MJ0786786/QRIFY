package com.qrify.app.data

import android.app.Application
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private val Application.preferenceStore by preferencesDataStore(name = "qrify_preferences")

data class AppPreferences(val theme: String = "system", val language: String = "en")

class QrifyViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = QrRepository(QrifyDatabase.get(application).recordDao())
    val records: StateFlow<List<QrRecord>> = repository.records.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val favourites: StateFlow<List<QrRecord>> = repository.favourites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val preferences: StateFlow<AppPreferences> = application.preferenceStore.data
        .map { AppPreferences(it[THEME] ?: "system", it[LANGUAGE] ?: "en") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppPreferences())

    fun save(title: String, content: String, kind: String, format: String) = viewModelScope.launch {
        repository.save(title, content, kind, format)
    }
    fun toggleFavourite(record: QrRecord) = viewModelScope.launch { repository.favourite(record.id, !record.favourite) }
    fun delete(id: Long) = viewModelScope.launch { repository.delete(id) }
    fun clearHistory() = viewModelScope.launch { repository.clear() }
    fun setTheme(theme: String) = viewModelScope.launch { getApplication<Application>().preferenceStore.edit { it[THEME] = theme } }
    fun setLanguage(language: String) = viewModelScope.launch { getApplication<Application>().preferenceStore.edit { it[LANGUAGE] = language } }

    companion object {
        private val THEME = stringPreferencesKey("theme")
        private val LANGUAGE = stringPreferencesKey("language")
    }
}
