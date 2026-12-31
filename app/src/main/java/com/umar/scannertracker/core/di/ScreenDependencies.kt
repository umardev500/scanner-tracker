package com.umar.scannertracker.core.di

import com.umar.scannertracker.core.device.DeviceInfo
import com.umar.scannertracker.core.security.AccessTokenStore
import com.umar.scannertracker.feature.auth.data.AuthUserStore
import com.umar.scannertracker.feature.auth.data.LoginRepository
import com.umar.scannertracker.feature.auth.data.SessionManager
import com.umar.scannertracker.feature.scanner_setup.data.ScannerSetupStore
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

/** Dependencies needed by Voyager Screen composables outside ScreenModel constructors. */
@EntryPoint
@InstallIn(SingletonComponent::class)
interface ScreenDependencies {
    fun deviceInfo(): DeviceInfo
    fun loginRepository(): LoginRepository
    fun sessionManager(): SessionManager
    fun authUserStore(): AuthUserStore
    fun accessTokenStore(): AccessTokenStore
    fun scannerSetupStore(): ScannerSetupStore
}
