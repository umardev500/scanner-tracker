package com.umar.scannertracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import cafe.adriel.voyager.core.registry.ScreenRegistry
import com.umar.scannertracker.core.navigation.RootNavigator
import com.umar.scannertracker.core.navigation.screenModule
import com.umar.scannertracker.ui.theme.ScannerTrackerTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ScreenRegistry(
            screenModule
        )
        enableEdgeToEdge()
        setContent {
            ScannerTrackerTheme {
                RootNavigator()
            }
        }
    }
}
