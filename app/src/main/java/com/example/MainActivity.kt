package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.HydrogenAiService
import com.example.ai.configureAppCheck
import com.example.data.cloud.CloudSyncRepository
import com.example.data.local.DevDatabase
import com.example.data.local.DevRepository
import com.example.data.local.UserPreferencesStore
import com.example.ui.DevAppRoot
import com.example.ui.auth.GoogleSignInHelper
import com.example.ui.startup.AppStartupScreen
import com.example.ui.theme.DevTheme
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.StitchViewModel
import com.example.viewmodel.ThemeViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val cloudSync = CloudSyncRepository(applicationContext)
        val database = DevDatabase.getInstance(applicationContext)
        val repository = DevRepository(
            chatDao = database.chatDao(),
            customThemeDao = database.customThemeDao(),
            stitchBlueprintDao = database.stitchBlueprintDao(),
            preferencesStore = UserPreferencesStore(applicationContext),
            cloudSync = cloudSync
        )
        val aiService = HydrogenAiService()

        setContent {
            val scope = rememberCoroutineScope()
            val currentUser by cloudSync.authStateFlow.collectAsStateWithLifecycle(
                initialValue = Firebase.auth.currentUser
            )
            var showStartup by rememberSaveable { mutableStateOf(true) }

            val scopeKey = currentUser?.uid ?: "local_guest"
            key(scopeKey) {
                val factory = remember(scopeKey) { DevViewModelFactory(repository, aiService) }
                val chatViewModel: ChatViewModel = viewModel(key = "chat_$scopeKey", factory = factory)
                val stitchViewModel: StitchViewModel = viewModel(key = "stitch_$scopeKey", factory = factory)
                val themeViewModel: ThemeViewModel = viewModel(key = "theme_$scopeKey", factory = factory)

                LaunchedEffect(currentUser?.uid) {
                    currentUser?.let { signedInUser ->
                        repository.syncFromCloud(signedInUser)
                    }
                }

                val activeTheme by themeViewModel.activeTheme.collectAsStateWithLifecycle()
                val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
                val uiDensity by themeViewModel.uiDensity.collectAsStateWithLifecycle()
                val fontScale by themeViewModel.fontScale.collectAsStateWithLifecycle()
                val isChatInitialized by chatViewModel.isInitialized.collectAsStateWithLifecycle()

                DevTheme(
                    themeSpec = activeTheme,
                    themeMode = themeMode,
                    uiDensity = uiDensity,
                    fontScale = fontScale
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        DevAppRoot(
                            chatViewModel = chatViewModel,
                            stitchViewModel = stitchViewModel,
                            themeViewModel = themeViewModel,
                            isSignedIn = currentUser != null,
                            userDisplayName = currentUser?.displayName,
                            userEmail = currentUser?.email,
                            onSignOut = {
                                scope.launch {
                                    chatViewModel.stopGeneration(savePartial = false)
                                    repository.clearLocalUserCache()
                                    GoogleSignInHelper.signOut(this@MainActivity)
                                }
                            }
                        )
                        AnimatedVisibility(
                            visible = showStartup,
                            enter = fadeIn(tween(120)),
                            exit = fadeOut(tween(280))
                        ) {
                            AppStartupScreen(
                                isAppReady = isChatInitialized,
                                onFinished = { showStartup = false }
                            )
                        }
                    }
                }
            }
        }
    }
}

private class DevViewModelFactory(
    private val repository: DevRepository,
    private val aiService: HydrogenAiService
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T = when {
        modelClass.isAssignableFrom(ChatViewModel::class.java) -> ChatViewModel(repository, aiService) as T
        modelClass.isAssignableFrom(StitchViewModel::class.java) -> StitchViewModel(repository, aiService) as T
        modelClass.isAssignableFrom(ThemeViewModel::class.java) -> ThemeViewModel(repository, aiService) as T
        else -> throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
    }
}
