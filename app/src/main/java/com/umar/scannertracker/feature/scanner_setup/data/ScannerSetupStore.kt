package com.umar.scannertracker.feature.scanner_setup.data

import android.content.Context
import com.umar.scannertracker.feature.scanner_setup.model.ScannerModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Keeps the last known scanner locally for quick dashboard restoration. */
@Singleton
class ScannerSetupStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val preferences = context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    fun save(scanner: ScannerModel) {
        preferences.edit()
            .putInt(KEY_ID, scanner.id)
            .putString(KEY_ASSET_TAG, scanner.assetTag)
            .putString(KEY_NAME, scanner.name)
            .putString(KEY_MODEL, scanner.model)
            .putString(KEY_SERIAL_NUMBER, scanner.serialNumber)
            .putString(KEY_STATUS, scanner.status)
            .apply()
    }

    fun clear() {
        preferences.edit().clear().apply()
    }

    fun get(): ScannerModel? {
        if (!preferences.contains(KEY_ID)) return null

        return ScannerModel(
            id = preferences.getInt(KEY_ID, 0),
            assetTag = preferences.getString(KEY_ASSET_TAG, "").orEmpty(),
            name = preferences.getString(KEY_NAME, "").orEmpty(),
            model = preferences.getString(KEY_MODEL, "").orEmpty(),
            serialNumber = preferences.getString(KEY_SERIAL_NUMBER, "").orEmpty(),
            status = preferences.getString(KEY_STATUS, "available").orEmpty()
        )
    }

    private companion object {
        const val PREFERENCES_NAME = "scanner_setup"
        const val KEY_ID = "id"
        const val KEY_ASSET_TAG = "asset_tag"
        const val KEY_NAME = "name"
        const val KEY_MODEL = "model"
        const val KEY_SERIAL_NUMBER = "serial_number"
        const val KEY_STATUS = "status"
    }
}
