package com.gl2027.antigvty01.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gl2027.antigvty01.data.model.BusinessSettings
import com.gl2027.antigvty01.data.model.DocLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "gl2027_settings")

class SettingsStore(private val context: Context) {
    private object Keys {
        val SHOP_NAME = stringPreferencesKey("shop_name")
        val OWNER_NAME = stringPreferencesKey("owner_name")
        val SHOP_PHONE = stringPreferencesKey("shop_phone")
        val SHOP_ADDRESS = stringPreferencesKey("shop_address")
        val DEFAULT_OCR_LANG = stringPreferencesKey("default_ocr_lang")
        val REMINDER_LANG = stringPreferencesKey("reminder_lang")
        val BOND_TOP_MARGIN = floatPreferencesKey("bond_top_margin")
        val EOD_ENABLED = booleanPreferencesKey("eod_enabled")
        val EOD_HOUR = intPreferencesKey("eod_hour")
        val EOD_MINUTE = intPreferencesKey("eod_minute")
    }

    val settings: Flow<BusinessSettings> = context.dataStore.data.map { prefs ->
        BusinessSettings(
            shopName = prefs[Keys.SHOP_NAME] ?: "GL 2027 Bond & Notary Multiservice",
            ownerName = prefs[Keys.OWNER_NAME] ?: "",
            shopPhone = prefs[Keys.SHOP_PHONE] ?: "",
            shopAddress = prefs[Keys.SHOP_ADDRESS] ?: "",
            defaultOcrLanguage = runCatching {
                DocLanguage.valueOf(prefs[Keys.DEFAULT_OCR_LANG] ?: DocLanguage.ENGLISH.name)
            }.getOrDefault(DocLanguage.ENGLISH),
            reminderLanguage = runCatching {
                DocLanguage.valueOf(prefs[Keys.REMINDER_LANG] ?: DocLanguage.MARATHI.name)
            }.getOrDefault(DocLanguage.MARATHI),
            bondTopMarginInches = prefs[Keys.BOND_TOP_MARGIN] ?: 2.8f,
            eodReminderEnabled = prefs[Keys.EOD_ENABLED] ?: true,
            eodReminderHour = prefs[Keys.EOD_HOUR] ?: 19,
            eodReminderMinute = prefs[Keys.EOD_MINUTE] ?: 0
        )
    }

    suspend fun update(settings: BusinessSettings) {
        context.dataStore.edit { prefs ->
            prefs[Keys.SHOP_NAME] = settings.shopName
            prefs[Keys.OWNER_NAME] = settings.ownerName
            prefs[Keys.SHOP_PHONE] = settings.shopPhone
            prefs[Keys.SHOP_ADDRESS] = settings.shopAddress
            prefs[Keys.DEFAULT_OCR_LANG] = settings.defaultOcrLanguage.name
            prefs[Keys.REMINDER_LANG] = settings.reminderLanguage.name
            prefs[Keys.BOND_TOP_MARGIN] = settings.bondTopMarginInches
            prefs[Keys.EOD_ENABLED] = settings.eodReminderEnabled
            prefs[Keys.EOD_HOUR] = settings.eodReminderHour
            prefs[Keys.EOD_MINUTE] = settings.eodReminderMinute
        }
    }
}
