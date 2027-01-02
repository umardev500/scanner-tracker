package com.umar.scannertracker.feature.profile.presentation

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.umar.scannertracker.R
import com.umar.scannertracker.core.di.ScreenDependencies
import dagger.hilt.android.EntryPointAccessors
import com.umar.scannertracker.feature.auth.data.SessionExpiredException
import com.umar.scannertracker.feature.auth.model.AuthUser
import com.umar.scannertracker.feature.auth.presentation.LoginScreen
import com.umar.scannertracker.feature.password_reset.presentation.ChangePasswordScreen
import com.umar.scannertracker.ui.icon.HeroIcons
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

class ProfileScreen : Screen {
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun Content() {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val haptics = LocalHapticFeedback.current
        val snackbarHostState = remember { SnackbarHostState() }
        val dependencies = remember(context) {
            EntryPointAccessors.fromApplication(context.applicationContext, ScreenDependencies::class.java)
        }
        val loginRepository = dependencies.loginRepository()
        val sessionManager = dependencies.sessionManager()
        val userStore = dependencies.authUserStore()
        val scannerStore = dependencies.scannerSetupStore()

        var authUser by remember { mutableStateOf(userStore.get()) }
        var isRefreshing by remember { mutableStateOf(false) }
        var refreshError by remember { mutableStateOf<String?>(null) }
        var showLogoutConfirmation by rememberSaveable { mutableStateOf(false) }
        var showScannerInUseDialog by rememberSaveable { mutableStateOf(false) }
        var showSessionExpiredDialog by rememberSaveable { mutableStateOf(false) }

        suspend fun refreshProfile() {
            if (isRefreshing) return
            isRefreshing = true
            refreshError = null
            try {
                val accessToken = sessionManager.accessToken()
                authUser = loginRepository.getCurrentUser(accessToken)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: SessionExpiredException) {
                showSessionExpiredDialog = true
            } catch (error: Exception) {
                Log.e(LOG_TAG, "Profile refresh failed: ${error.javaClass.simpleName}: ${error.message}", error)
                refreshError = error.message ?: "Couldn't refresh profile."
            } finally {
                isRefreshing = false
            }
        }

        fun copyValue(label: String, value: String) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            clipboard?.setPrimaryClip(ClipData.newPlainText(label, value))
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar("$label copied")
            }
        }

        fun launchIntent(intent: Intent, fallbackLabel: String, fallbackValue: String) {
            runCatching { context.startActivity(intent) }
                .onFailure { copyValue(fallbackLabel, fallbackValue) }
        }

        LaunchedEffect(Unit) {
            refreshProfile()
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
        ) {
            ProfileHeaderArt(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(290.dp)
            )

            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = Color.Transparent,
                            scrolledContainerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)
                        ),
                        title = {
                            Text(
                                text = "Profile",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        navigationIcon = {
                            Surface(
                                modifier = Modifier
                                    .padding(start = 12.dp)
                                    .size(40.dp),
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.86f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                )
                            ) {
                                IconButton(onClick = { navigator.pop() }) {
                                    Icon(
                                        imageVector = HeroIcons.ChevronLeft,
                                        contentDescription = "Go back",
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    )
                }
            ) { innerPadding ->
                PullToRefreshBox(
                    isRefreshing = isRefreshing,
                    onRefresh = { scope.launch { refreshProfile() } },
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 20.dp)
                            .padding(top = 8.dp, bottom = 24.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        refreshError?.let { message ->
                            RefreshErrorBanner(
                                message = message,
                                onRetryClick = { scope.launch { refreshProfile() } }
                            )
                        }

                        authUser?.let { user ->
                            ProfileHeroSection(user = user)
                            QuickStatsStrip(user = user)
                            AccountDetailsCard(
                                user = user,
                                onCopy = ::copyValue,
                                onEmailClick = { email ->
                                    launchIntent(
                                        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$email")),
                                        "Email",
                                        email
                                    )
                                },
                                onPhoneClick = { phone ->
                                    launchIntent(
                                        Intent(Intent.ACTION_DIAL, Uri.parse("tel:$phone")),
                                        "Phone",
                                        phone
                                    )
                                }
                            )
                            PermissionsCard(user = user)
                        }

                        SessionCard(
                            onChangePasswordClick = {
                                navigator.push(ChangePasswordScreen())
                            },
                            onLogoutClick = {
                                if (scannerStore.get()?.isInUse == true) {
                                    showScannerInUseDialog = true
                                } else {
                                    showLogoutConfirmation = true
                                }
                            }
                        )

                        Spacer(modifier = Modifier.height(6.dp))
                        CraftedByFooter()
                    }
                }
            }
        }

        if (showScannerInUseDialog) {
            AlertDialog(
                modifier = Modifier.padding(horizontal = 24.dp),
                onDismissRequest = { showScannerInUseDialog = false },
                title = { Text("Return the scanner first") },
                text = {
                    Text("This scanner is currently checked out. Return it from the dashboard before logging out.")
                },
                confirmButton = {
                    TextButton(onClick = { showScannerInUseDialog = false }) {
                        Text("OK")
                    }
                }
            )
        }

        if (showLogoutConfirmation) {
            AlertDialog(
                modifier = Modifier.padding(horizontal = 24.dp),
                onDismissRequest = { showLogoutConfirmation = false },
                title = { Text("Log out?") },
                text = { Text("Are you sure you want to log out of Scanner Tracker?") },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showLogoutConfirmation = false
                            scope.launch {
                                runCatching { loginRepository.logout() }
                                scannerStore.clear()
                                navigator.replaceAll(LoginScreen())
                            }
                        }
                    ) {
                        Text("Log out", color = MaterialTheme.colorScheme.error)
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showLogoutConfirmation = false }) {
                        Text("Cancel")
                    }
                }
            )
        }

        if (showSessionExpiredDialog) {
            AlertDialog(
                modifier = Modifier.padding(horizontal = 24.dp),
                onDismissRequest = {
                    showSessionExpiredDialog = false
                    dependencies.accessTokenStore().clear()
                    userStore.clear()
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
                            userStore.clear()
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
        const val LOG_TAG = "ScannerTrackerApi"
    }
}

@Composable
private fun ProfileHeaderArt(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Canvas(modifier = modifier) {
        val topGlowCenter = Offset(size.width * 0.5f, size.height * 0.2f)
        val topGlowRadius = size.width * 0.72f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    primary.copy(alpha = 0.16f),
                    tertiary.copy(alpha = 0.08f),
                    Color.Transparent
                ),
                center = topGlowCenter,
                radius = topGlowRadius
            ),
            radius = topGlowRadius,
            center = topGlowCenter
        )

        listOf(72.dp.toPx(), 116.dp.toPx(), 162.dp.toPx()).forEachIndexed { index, radius ->
            drawCircle(
                color = primary.copy(alpha = 0.10f - index * 0.025f),
                radius = radius,
                center = Offset(size.width * 0.5f, size.height * 0.26f),
                style = Stroke(width = 1.dp.toPx())
            )
        }

        drawCircle(
            color = tertiary.copy(alpha = 0.24f),
            radius = 3.5.dp.toPx(),
            center = Offset(size.width * 0.18f, size.height * 0.22f)
        )
        drawCircle(
            color = primary.copy(alpha = 0.28f),
            radius = 2.5.dp.toPx(),
            center = Offset(size.width * 0.84f, size.height * 0.34f)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileHeroSection(user: AuthUser) {
    val displayName = user.name.ifBlank { user.username.ifBlank { "User" } }
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp, bottom = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Box(
                modifier = Modifier
                    .size(102.dp)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(primary, tertiary)
                        ),
                        shape = CircleShape
                    )
                    .padding(3.dp)
                    .background(MaterialTheme.colorScheme.background, CircleShape)
                    .padding(3.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.pp),
                    contentDescription = "$displayName profile picture",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }

            Box(
                modifier = Modifier
                    .padding(4.dp)
                    .size(20.dp)
                    .background(MaterialTheme.colorScheme.background, CircleShape)
                    .padding(3.dp)
                    .background(Color(0xFF22C55E), CircleShape)
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = displayName,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            val subtitle = buildList {
                if (user.jobTitle.isNotBlank()) add(user.jobTitle)
                if (user.username.isNotBlank()) add("@${user.username}")
            }.joinToString("  •  ")

            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (user.roles.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                user.roles.forEach { role ->
                    RoleBadge(name = role.name)
                }
            }
        }

        if (user.bio.isNotBlank()) {
            Text(
                text = user.bio,
                style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun QuickStatsStrip(user: AuthUser) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 14.dp, horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StatItem(
                value = "${user.roles.size}",
                label = if (user.roles.size == 1) "Role" else "Roles",
                modifier = Modifier.weight(1f)
            )
            VerticalDivider(
                modifier = Modifier.height(30.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
            )
            StatItem(
                value = "${user.permissions.size}",
                label = "Permissions",
                modifier = Modifier.weight(1f)
            )
            VerticalDivider(
                modifier = Modifier.height(30.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.75f)
            )
            StatItem(
                value = "#${user.id}",
                label = "Account ID",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun StatItem(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AccountDetailsCard(
    user: AuthUser,
    onCopy: (label: String, value: String) -> Unit,
    onEmailClick: (String) -> Unit,
    onPhoneClick: (String) -> Unit
) {
    val hasDetails = user.email.isNotBlank() || user.phone.isNotBlank() || user.username.isNotBlank()
    if (!hasDetails) return

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
    ) {
        Column(modifier = Modifier.padding(vertical = 8.dp)) {
            Text(
                text = "CONTACT & ACCOUNT",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.6.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
            )

            var needsDivider = false
            if (user.email.isNotBlank()) {
                ContactRow(
                    icon = HeroIcons.Envelope,
                    label = "Email",
                    value = user.email,
                    actionLabel = "Send email",
                    actionIcon = HeroIcons.PaperAirplane,
                    onClick = { onCopy("Email", user.email) },
                    onActionClick = { onEmailClick(user.email) }
                )
                needsDivider = true
            }

            if (user.phone.isNotBlank()) {
                if (needsDivider) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 68.dp, end = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                }
                ContactRow(
                    icon = PhoneIcon,
                    label = "Phone",
                    value = user.phone,
                    actionLabel = "Call number",
                    actionIcon = PhoneIcon,
                    onClick = { onCopy("Phone", user.phone) },
                    onActionClick = { onPhoneClick(user.phone) }
                )
                needsDivider = true
            }

            if (user.username.isNotBlank()) {
                if (needsDivider) {
                    HorizontalDivider(
                        modifier = Modifier.padding(start = 68.dp, end = 18.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    )
                }
                ContactRow(
                    icon = HeroIcons.User,
                    label = "Username",
                    value = "@${user.username}",
                    actionLabel = "Copy username",
                    actionIcon = CopyIcon,
                    onClick = { onCopy("Username", user.username) },
                    onActionClick = { onCopy("Username", user.username) }
                )
            }
        }
    }
}

@Composable
private fun ContactRow(
    icon: ImageVector,
    label: String,
    value: String,
    actionLabel: String,
    actionIcon: ImageVector,
    onClick: () -> Unit,
    onActionClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {}
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            modifier = Modifier.size(38.dp),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Tap to copy",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
        }

        Surface(
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
        ) {
            IconButton(onClick = onActionClick) {
                Icon(
                    imageVector = actionIcon,
                    contentDescription = actionLabel,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PermissionsCard(user: AuthUser) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "permissionsChevron"
    )
    val groupedPermissions = remember(user.permissions) {
        user.permissions
            .sorted()
            .groupBy { permission ->
                permission.substringBefore('.', missingDelimiterValue = "general")
            }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(
                        enabled = user.permissions.isNotEmpty(),
                        role = Role.Button
                    ) { expanded = !expanded }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = HeroIcons.ShieldCheck,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Access & permissions",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = when {
                            user.permissions.isEmpty() -> "No permissions assigned"
                            else -> "${user.permissions.size} permissions across ${groupedPermissions.size} areas"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (user.permissions.isNotEmpty()) {
                    Icon(
                        imageVector = HeroIcons.ChevronDown,
                        contentDescription = if (expanded) "Collapse permissions" else "Expand permissions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded && user.permissions.isNotEmpty(),
                enter = expandVertically(tween(220)) + fadeIn(tween(180)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(140))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))

                    groupedPermissions.forEach { (group, permissions) ->
                        Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = formatGroupName(group),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = "${permissions.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                permissions.forEach { permission ->
                                    PermissionChip(permission = permission)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoleBadge(name: String) {
    val display = name
        .replace('_', ' ')
        .replace('-', ' ')
        .replaceFirstChar { it.uppercase() }

    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.primaryContainer, CircleShape)
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                shape = CircleShape
            )
            .padding(horizontal = 12.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Icon(
            imageVector = HeroIcons.ShieldCheck,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = display,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onPrimaryContainer
        )
    }
}

@Composable
private fun PermissionChip(permission: String) {
    val actionLabel = permission
        .substringAfter('.', missingDelimiterValue = permission)
        .replace('_', ' ')
        .replaceFirstChar { it.uppercase() }
    val isDestructive = permission.contains("delete", ignoreCase = true)

    val backgroundColor = if (isDestructive) {
        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
    }
    val textColor = if (isDestructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Text(
        text = actionLabel,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = textColor,
        modifier = Modifier
            .background(backgroundColor, RoundedCornerShape(8.dp))
            .padding(horizontal = 9.dp, vertical = 5.dp)
    )
}

@Composable
private fun RefreshErrorBanner(
    message: String,
    onRetryClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = HeroIcons.ExclamationCircle,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onRetryClick) {
                Text(
                    text = "Retry",
                    color = MaterialTheme.colorScheme.onErrorContainer,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun SessionCard(
    onChangePasswordClick: () -> Unit,
    onLogoutClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f))
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    modifier = Modifier.size(40.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = HeroIcons.LockClosed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Security & Session",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Manage your account password or sign out.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            OutlinedButton(
                onClick = onChangePasswordClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.8f)
                )
            ) {
                Icon(
                    imageVector = HeroIcons.LockClosed,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Change Password",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }

            OutlinedButton(
                onClick = onLogoutClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.16f),
                    contentColor = MaterialTheme.colorScheme.error
                ),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.error.copy(alpha = 0.35f)
                )
            ) {
                Text(
                    text = "Log out",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun CraftedByFooter(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = buildAnnotatedString {
                append("Crafted by ")
                withStyle(
                    SpanStyle(
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                ) {
                    append("umar")
                }
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Text(
            text = "Software Engineer | Tech Enthusiast",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
            textAlign = TextAlign.Center
        )
    }
}

private fun formatGroupName(group: String): String = when (group.lowercase()) {
    "rbac" -> "RBAC"
    else -> group.replace('_', ' ').replaceFirstChar { it.uppercase() }
}

private val PhoneIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Phone",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Transparent),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(2.25f, 6.75f)
            curveTo(2.25f, 15.034f, 8.966f, 21.75f, 17.25f, 21.75f)
            horizontalLineTo(19.5f)
            curveTo(20.743f, 21.75f, 21.75f, 20.743f, 21.75f, 19.5f)
            verticalLineTo(18.128f)
            curveTo(21.75f, 17.612f, 21.399f, 17.162f, 20.898f, 17.037f)
            lineTo(16.475f, 15.931f)
            curveTo(16.035f, 15.821f, 15.573f, 15.986f, 15.302f, 16.348f)
            lineTo(14.332f, 17.641f)
            curveTo(14.049f, 18.018f, 13.564f, 18.181f, 13.122f, 18.019f)
            curveTo(11.491f, 17.42f, 10.01f, 16.471f, 8.769f, 15.231f)
            curveTo(7.529f, 13.99f, 6.58f, 12.509f, 5.981f, 10.878f)
            curveTo(5.819f, 10.436f, 5.982f, 9.951f, 6.359f, 9.668f)
            lineTo(7.652f, 8.698f)
            curveTo(8.014f, 8.427f, 8.179f, 7.965f, 8.069f, 7.525f)
            lineTo(6.963f, 3.102f)
            curveTo(6.838f, 2.601f, 6.388f, 2.25f, 5.872f, 2.25f)
            horizontalLineTo(4.5f)
            curveTo(3.257f, 2.25f, 2.25f, 3.257f, 2.25f, 4.5f)
            verticalLineTo(6.75f)
            close()
        }
    }.build()
}

private val CopyIcon: ImageVector by lazy {
    ImageVector.Builder(
        name = "Copy",
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Transparent),
            stroke = SolidColor(Color.Black),
            strokeLineWidth = 1.6f,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round
        ) {
            moveTo(9f, 9f)
            horizontalLineTo(18f)
            curveTo(19.105f, 9f, 20f, 9.895f, 20f, 11f)
            verticalLineTo(19f)
            curveTo(20f, 20.105f, 19.105f, 21f, 18f, 21f)
            horizontalLineTo(9f)
            curveTo(7.895f, 21f, 7f, 20.105f, 7f, 19f)
            verticalLineTo(11f)
            curveTo(7f, 9.895f, 7.895f, 9f, 9f, 9f)
            close()
            moveTo(15f, 9f)
            verticalLineTo(6f)
            curveTo(15f, 4.895f, 14.105f, 4f, 13f, 4f)
            horizontalLineTo(6f)
            curveTo(4.895f, 4f, 4f, 4.895f, 4f, 6f)
            verticalLineTo(14f)
            curveTo(4f, 15.105f, 4.895f, 16f, 6f, 16f)
            horizontalLineTo(7f)
        }
    }.build()
}
