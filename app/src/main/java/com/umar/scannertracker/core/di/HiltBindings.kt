package com.umar.scannertracker.core.di

import android.content.Context
import com.umar.scannertracker.core.device.DeviceInfo
import com.umar.scannertracker.core.device.DeviceInfoProvider
import com.umar.scannertracker.feature.auth.data.ApiLoginRepository
import com.umar.scannertracker.feature.auth.data.LoginRepository
import com.umar.scannertracker.feature.auth.presentation.LoginScreenModel
import com.umar.scannertracker.feature.dashboard.presentation.DashboardScreenModel
import cafe.adriel.voyager.hilt.ScreenModelFactory
import cafe.adriel.voyager.hilt.ScreenModelFactoryKey
import dagger.multibindings.IntoMap
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Provides shared app dependencies and Android-backed values. */
@Module
@InstallIn(SingletonComponent::class)
abstract class HiltBindings {
    @Binds
    @Singleton
    abstract fun bindLoginRepository(implementation: ApiLoginRepository): LoginRepository

    // Voyager resolves assisted factories from this Hilt map when getScreenModel is called.
    @Binds
    @IntoMap
    @ScreenModelFactoryKey(LoginScreenModel.Factory::class)
    abstract fun bindLoginScreenModelFactory(factory: LoginScreenModel.Factory): ScreenModelFactory

    @Binds
    @IntoMap
    @ScreenModelFactoryKey(DashboardScreenModel.Factory::class)
    abstract fun bindDashboardScreenModelFactory(factory: DashboardScreenModel.Factory): ScreenModelFactory

    companion object {
        @Provides
        @Singleton
        fun provideDeviceInfo(@ApplicationContext context: Context): DeviceInfo =
            DeviceInfoProvider.get(context)
    }
}
