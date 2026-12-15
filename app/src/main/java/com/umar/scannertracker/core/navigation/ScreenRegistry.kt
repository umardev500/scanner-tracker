package com.umar.scannertracker.core.navigation

import cafe.adriel.voyager.core.registry.screenModule
import com.umar.scannertracker.feature.auth.presentation.LoginScreen

val screenModule = screenModule {
    register<ScreenFactory.Login> {
        LoginScreen()
    }
}