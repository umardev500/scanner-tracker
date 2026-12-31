package com.umar.scannertracker.feature.dashboard.presentation

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.ContextCompat
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.unit.dp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import cafe.adriel.voyager.hilt.getScreenModel
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.umar.scannertracker.core.di.ScreenDependencies
import dagger.hilt.android.EntryPointAccessors
import com.umar.scannertracker.feature.auth.presentation.LoginScreen
import com.umar.scannertracker.feature.profile.presentation.ProfileScreen
import com.umar.scannertracker.feature.scanner_setup.presentation.ScannerSetupScreen

class DashboardScreen(
    private val username: String = "",
    private val initialLookupError: String? = null
) : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        var showSessionExpiredDialog by rememberSaveable { mutableStateOf(false) }
        val dependencies = remember(context) {
            EntryPointAccessors.fromApplication(context.applicationContext, ScreenDependencies::class.java)
        }
        val scannerStore = dependencies.scannerSetupStore()
        val authUser = dependencies.authUserStore().get()
        val screenModel = getScreenModel<DashboardScreenModel, DashboardScreenModel.Factory> { factory ->
            factory.create(
                scannerInfo = scannerStore.get(),
                initialLookupError = initialLookupError,
                androidId = dependencies.deviceInfo().androidId
            )
        }
        val uiState by screenModel.uiState.collectAsState()
        var hasCameraPermission by remember {
            mutableStateOf(
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            )
        }
        val cameraPermissionLauncher = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            hasCameraPermission = granted
            if (!granted) {
                screenModel.onCameraPermissionDenied()
            }
        }

        val photoRequiredAction = uiState.photoRequiredAction
        LaunchedEffect(photoRequiredAction) {
            if (photoRequiredAction != null) {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                hasCameraPermission = granted
                if (!granted) {
                    cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                }
            }
        }

        LaunchedEffect(screenModel) {
            screenModel.refreshScannerInfo(scannerStore.get())
        }

        LaunchedEffect(screenModel, navigator) {
            screenModel.effects.collect { effect ->
                when (effect) {
                    DashboardEffect.SessionExpired -> {
                        showSessionExpiredDialog = true
                    }
                }
            }
        }

        val scannerInfo = uiState.scannerInfo
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshing,
            onRefresh = screenModel::refresh
        ) {
            if (scannerInfo == null) {
                UnregisteredDeviceContent(
                    username = username,
                    lookupError = uiState.lookupError,
                    refreshError = uiState.refreshError,
                    canSetUpDevice = authUser?.permissions?.contains(SETUP_SCANNER_PERMISSION) == true,
                    onSetUpDeviceClick = { navigator.push(ScannerSetupScreen(username)) },
                    onLogoutClick = {
                        scope.launch {
                            runCatching { dependencies.loginRepository().logout() }
                            scannerStore.clear()
                            navigator.replaceAll(LoginScreen())
                        }
                    }
                )
            } else {
                DashboardContent(
                    username = username,
                    scannerInfo = scannerInfo,
                    processingAction = uiState.processingAction,
                    refreshError = uiState.refreshError,
                    actionError = uiState.actionError,
                    onProfileClick = { navigator.push(ProfileScreen()) },
                    onCheckoutClick = screenModel::requestCheckout,
                    onReturnClick = screenModel::requestReturn
                )
            }
        }

        uiState.pendingAction?.let { action ->
            val isCheckout = action == ScannerAction.CheckOut
            AlertDialog(
                modifier = Modifier.padding(horizontal = 24.dp),
                onDismissRequest = screenModel::dismissAction,
                title = {
                    Text(if (isCheckout) "Confirm checkout" else "Confirm return")
                },
                text = {
                    Text(
                        if (isCheckout) {
                            "Check out ${scannerInfo?.name.orEmpty()}?"
                        } else {
                            "Confirm that you have returned ${scannerInfo?.name.orEmpty()}."
                        }
                    )
                },
                confirmButton = {
                    TextButton(onClick = screenModel::confirmAction) {
                        Text(if (isCheckout) "Check out" else "Return scanner")
                    }
                },
                dismissButton = {
                    TextButton(onClick = screenModel::dismissAction) {
                        Text("Cancel")
                    }
                }
            )
        }

        if (photoRequiredAction != null && hasCameraPermission) {
            ScannerPhotoCaptureDialog(
                action = photoRequiredAction,
                onPhotoConfirmed = { pngBytes ->
                    screenModel.submitPhotoAction(photoRequiredAction, pngBytes)
                },
                onTimestampRequested = screenModel::trustedCaptureTimestamp,
                onDismiss = screenModel::cancelPhotoAction
            )
        }

        if (showSessionExpiredDialog) {
            AlertDialog(
                modifier = Modifier.padding(horizontal = 24.dp),
                onDismissRequest = {
                    showSessionExpiredDialog = false
                    dependencies.accessTokenStore().clear()
                    dependencies.authUserStore().clear()
                    scannerStore.clear()
                    navigator.replaceAll(LoginScreen())
                },
                title = { Text("Session expired") },
                text = { Text("Your session has expired. Please sign in again.") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showSessionExpiredDialog = false
                            dependencies.accessTokenStore().clear()
                            dependencies.authUserStore().clear()
                            scannerStore.clear()
                            navigator.replaceAll(LoginScreen())
                        }
                    ) {
                        Text("OK")
                    }
                }
            )
        }
    }

    private companion object {
        const val SETUP_SCANNER_PERMISSION = "scanners.create"
    }
}
