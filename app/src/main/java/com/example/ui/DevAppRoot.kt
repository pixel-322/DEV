package com.example.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.DashboardCustomize
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.ui.auth.GoogleSignInHelper
import com.example.ui.auth.GoogleSignInResult
import com.example.ui.chat.ChatScreen
import com.example.ui.library.ChatLibraryScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.stitch.StitchStudioScreen
import com.example.ui.theme.LocalDevThemeExtras
import com.example.ui.theme.dev25DStage
import com.example.ui.themes.ThemeStudioScreen
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.StitchViewModel
import com.example.viewmodel.ThemeViewModel
import kotlinx.coroutines.launch

enum class DevDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    CHAT(R.string.nav_chat, Icons.Filled.ChatBubble, Icons.Outlined.ChatBubbleOutline),
    LIBRARY(R.string.nav_library, Icons.Filled.LibraryBooks, Icons.Outlined.LibraryBooks),
    STITCH(R.string.nav_stitch, Icons.Filled.DashboardCustomize, Icons.Outlined.DashboardCustomize),
    THEMES(R.string.nav_themes, Icons.Filled.Palette, Icons.Outlined.Palette),
    SETTINGS(R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

@Composable
fun DevAppRoot(
    chatViewModel: ChatViewModel,
    stitchViewModel: StitchViewModel,
    themeViewModel: ThemeViewModel,
    isSignedIn: Boolean,
    userDisplayName: String?,
    userEmail: String?,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val extras = LocalDevThemeExtras.current

    val activeTheme by themeViewModel.activeTheme.collectAsStateWithLifecycle()

    var currentDestination by rememberSaveable { mutableStateOf(DevDestination.CHAT) }
    var showAboutFounderDialog by remember { mutableStateOf(false) }
    var isSigningIn by remember { mutableStateOf(false) }

    BackHandler(enabled = currentDestination != DevDestination.CHAT) {
        currentDestination = DevDestination.CHAT
    }

    val copyToClipboard: (String) -> Unit = { text ->
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        clipboard?.setPrimaryClip(ClipData.newPlainText("Dev AI Copy", text))
        scope.launch { snackbarHostState.showSnackbar("Copied to clipboard") }
    }

    val showMessage: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    val handleOptionalSignIn: () -> Unit = {
        if (!isSigningIn) {
            scope.launch {
                isSigningIn = true
                when (val result = GoogleSignInHelper.signInInteractive(context)) {
                    is GoogleSignInResult.Success -> showMessage("Cloud sync enabled")
                    GoogleSignInResult.Cancelled -> Unit
                    is GoogleSignInResult.Error -> showMessage(result.message)
                }
                isSigningIn = false
            }
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .dev25DStage()
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(snackbarHostState) }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = extras.surfaceDrawer,
                        header = {
                            IconButton(
                                onClick = { showAboutFounderDialog = true },
                                modifier = Modifier.padding(top = 8.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.dev_elephant_emblem),
                                    contentDescription = "About Dev AI",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .border(1.dp, extras.borderHairline, RoundedCornerShape(9.dp))
                                )
                            }
                        },
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        Spacer(modifier = Modifier.height(8.dp))
                        DevDestination.entries.forEach { destination ->
                            val selected = destination == currentDestination
                            val label = stringResource(destination.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = destination },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag("nav_${destination.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Crossfade(
                        targetState = currentDestination,
                        animationSpec = tween(160),
                        label = "dev_destination_fade",
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 860.dp)
                    ) { destination ->
                        when (destination) {
                            DevDestination.CHAT -> {
                                ChatScreen(
                                    chatViewModel = chatViewModel,
                                    isSignedIn = isSignedIn,
                                    isSigningIn = isSigningIn,
                                    userDisplayName = userDisplayName,
                                    userEmail = userEmail,
                                    onSignInWithGoogle = handleOptionalSignIn,
                                    onSignOut = onSignOut,
                                    onNavigateDestination = { currentDestination = it },
                                    onOpenAboutFounder = { showAboutFounderDialog = true },
                                    onCopyText = copyToClipboard,
                                    onShowMessage = showMessage
                                )
                            }
                            DevDestination.LIBRARY -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    if (!useRail) {
                                        SubScreenBackBar(
                                            title = stringResource(R.string.library_title),
                                            onBack = { currentDestination = DevDestination.CHAT }
                                        )
                                    }
                                    ChatLibraryScreen(
                                        chatViewModel = chatViewModel,
                                        onOpenSearchResult = { result ->
                                            chatViewModel.openSearchResult(result)
                                            currentDestination = DevDestination.CHAT
                                        },
                                        onStartNewChat = {
                                            chatViewModel.startNewSession()
                                            currentDestination = DevDestination.CHAT
                                        },
                                        onShowMessage = showMessage,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            DevDestination.STITCH -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    if (!useRail) {
                                        SubScreenBackBar(
                                            title = "Stitch UI Studio",
                                            onBack = { currentDestination = DevDestination.CHAT }
                                        )
                                    }
                                    StitchStudioScreen(
                                        stitchViewModel = stitchViewModel,
                                        activeTheme = activeTheme,
                                        onApplyBlueprintPalette = { title, accentHex, surfaceHex ->
                                            themeViewModel.applyAccentFromStitchBlueprint(title, accentHex, surfaceHex)
                                            showMessage("Applied $title palette")
                                        },
                                        onCopyText = copyToClipboard,
                                        onShowMessage = showMessage,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            DevDestination.THEMES -> {
                                Column(modifier = Modifier.fillMaxSize()) {
                                    if (!useRail) {
                                        SubScreenBackBar(
                                            title = "Live Theme Studio",
                                            onBack = { currentDestination = DevDestination.CHAT }
                                        )
                                    }
                                    ThemeStudioScreen(
                                        themeViewModel = themeViewModel,
                                        onCopyText = copyToClipboard,
                                        onShowMessage = showMessage,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                            DevDestination.SETTINGS -> {
                                SettingsScreen(
                                    chatViewModel = chatViewModel,
                                    themeViewModel = themeViewModel,
                                    isSignedIn = isSignedIn,
                                    isSigningIn = isSigningIn,
                                    userDisplayName = userDisplayName,
                                    userEmail = userEmail,
                                    onBack = { currentDestination = DevDestination.CHAT },
                                    onOpenThemeStudio = { currentDestination = DevDestination.THEMES },
                                    onSignInWithGoogle = handleOptionalSignIn,
                                    onSignOut = onSignOut,
                                    onShowMessage = showMessage
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAboutFounderDialog) {
        AlertDialog(
            onDismissRequest = { showAboutFounderDialog = false },
            title = {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.dev_elephant_emblem),
                        contentDescription = "Dev AI",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .border(1.dp, extras.borderHairline, RoundedCornerShape(10.dp))
                    )
                    Column {
                        Text("Dev AI", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = stringResource(R.string.founder_label),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Precision Gemini AI workspace with voice dictation, chat history export, Google Search grounding, Stitch UI Studio, and Live Theme customization.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(1.dp, extras.borderHairline)
                    ) {
                        Text(
                            text = "Founder: Mr. R Mahaddev\nTheme: Dev AI Obsidian",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showAboutFounderDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun SubScreenBackBar(
    title: String,
    onBack: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("subscreen_back_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = "Back to chat",
                tint = MaterialTheme.colorScheme.onBackground
            )
        }
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}
