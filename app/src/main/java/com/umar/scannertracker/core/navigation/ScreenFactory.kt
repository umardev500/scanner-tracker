package com.umar.scannertracker.core.navigation

import cafe.adriel.voyager.core.registry.ScreenProvider

sealed class ScreenFactory : ScreenProvider {
    data object Login : ScreenFactory()

    data object Setup : ScreenFactory()

    data object Dashboard : ScreenFactory()

}
