package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.HydrogenAiService
import com.example.ai.configureAppCheck
import com.example.data.local.DevDatabase
import com.example.data.local.DevRepository
import com.example.data.local.UserPreferencesStore
import com.example.ui.DevAppRoot
import com.example.ui.theme.DevTheme
import com.example.viewmodel.ChatViewModel
import com.example.viewmodel.StitchViewModel
import com.example.viewmodel.ThemeViewModel

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        val database = DevDatabase.getInstance(applicationContext)
        val repository = DevRepository(
            chatDao = database.chatDao(),
            customThemeDao = database.customThemeDao(),
            stitchBlueprintDao = database.stitchBlueprintDao(),
            preferencesStore = UserPreferencesStore(applicationContext)
        )
        val aiService = HydrogenAiService()

        val factory = DevViewModelFactory(repository, aiService)
        val chatViewModel = ViewModelProvider(this, factory)[ChatViewModel::class.java]
        val stitchViewModel = ViewModelProvider(this, factory)[StitchViewModel::class.java]
        val themeViewModel = ViewModelProvider(this, factory)[ThemeViewModel::class.java]

        setContent {
            val activeTheme by themeViewModel.activeTheme.collectAsStateWithLifecycle()
            val themeMode by themeViewModel.themeMode.collectAsStateWithLifecycle()
            val uiDensity by themeViewModel.uiDensity.collectAsStateWithLifecycle()
            val fontScale by themeViewModel.fontScale.collectAsStateWithLifecycle()

            DevTheme(
                themeSpec = activeTheme,
                themeMode = themeMode,
                uiDensity = uiDensity,
                fontScale = fontScale
            ) {
                DevAppRoot(
                    chatViewModel = chatViewModel,
                    stitchViewModel = stitchViewModel,
                    themeViewModel = themeViewModel
                )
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
