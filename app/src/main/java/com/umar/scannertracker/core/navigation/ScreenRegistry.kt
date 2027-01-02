package com.umar.scannertracker.core.navigation

import cafe.adriel.voyager.core.registry.screenModule
import com.umar.scannertracker.feature.auth.presentation.LoginScreen
import com.umar.scannertracker.feature.dashboard.presentation.DashboardScreen
import com.umar.scannertracker.feature.password_reset.presentation.ChangePasswordScreen
import com.umar.scannertracker.feature.scanner_setup.presentation.ScannerSetupScreen

val screenModule = screenModule {
    register<ScreenFactory.Login> {
        LoginScreen()
    }

    register<ScreenFactory.Setup> {
        ScannerSetupScreen()
    }

    register<ScreenFactory.Dashboard> {
        DashboardScreen()
    }

    register<ScreenFactory.ChangePassword> { provider ->
        ChangePasswordScreen(
            isFirstLogin = provider.isFirstLogin,
            username = provider.username
        )
    }
}
