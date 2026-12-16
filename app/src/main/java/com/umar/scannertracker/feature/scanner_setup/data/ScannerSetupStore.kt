package com.umar.scannertracker.feature.scanner_setup.data

import android.content.Context
import com.umar.scannertracker.feature.scanner_setup.model.ScannerModel

object ScannerSetupStore {
    private const val PREFERENCES_NAME = "scanner_setup"
    private const val KEY_ID = "id"
    private const val KEY_ASSET_TAG = "asset_tag"
    private const val KEY_NAME = "name"
    private const val KEY_MODEL = "model"
    private const val KEY_SERIAL_NUMBER = "serial_number"
    private const val KEY_STATUS = "status"

    fun save(context: Context, scanner: ScannerModel) {
        context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_ID, scanner.id)
            .putString(KEY_ASSET_TAG, scanner.assetTag)
            .putString(KEY_NAME, scanner.name)
            .putString(KEY_MODEL, scanner.model)
            .putString(KEY_SERIAL_NUMBER, scanner.serialNumber)
            .putString(KEY_STATUS, scanner.status)
            .apply()
    }

    fun clear(context: Context) {
        context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
    }

    fun get(context: Context): ScannerModel? {
        val preferences = context.applicationContext
            .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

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
}
