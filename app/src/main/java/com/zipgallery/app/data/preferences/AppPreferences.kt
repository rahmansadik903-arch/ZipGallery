package com.zipgallery.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zipgallery.app.data.model.AppLanguage
import com.zipgallery.app.data.model.SectionSortOrder
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "zip_gallery_prefs")

class AppPreferences(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val SECTION_SORT = stringPreferencesKey("section_sort")
        val DOWNLOADS_TREE_URI = stringPreferencesKey("downloads_tree_uri")
    }

    val languageFlow: Flow<AppLanguage> = context.dataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.LANGUAGE])
    }

    val sectionSortFlow: Flow<SectionSortOrder> = context.dataStore.data.map { prefs ->
        SectionSortOrder.fromName(prefs[Keys.SECTION_SORT])
    }

    val downloadsTreeUriFlow: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[Keys.DOWNLOADS_TREE_URI]
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setSectionSort(sortOrder: SectionSortOrder) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SECTION_SORT] = sortOrder.name
        }
    }

    suspend fun setDownloadsTreeUri(uriString: String?) {
        context.dataStore.edit { prefs ->
            if (uriString == null) {
                prefs.remove(Keys.DOWNLOADS_TREE_URI)
            } else {
                prefs[Keys.DOWNLOADS_TREE_URI] = uriString
            }
        }
    }
}
