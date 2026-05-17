package com.keqing.sillytavernmobile

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.keqing.sillytavernmobile.data.ChatRepository
import com.keqing.sillytavernmobile.ui.screens.ChatScreen
import com.keqing.sillytavernmobile.ui.screens.SettingsScreen
import com.keqing.sillytavernmobile.ui.theme.SillyTavernMobileTheme
import com.keqing.sillytavernmobile.viewmodel.ChatViewModel
import com.keqing.sillytavernmobile.viewmodel.ChatViewModelFactory

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        val repository = ChatRepository(applicationContext)
        val factory = ChatViewModelFactory(repository)
        
        setContent {
            SillyTavernMobileTheme {
                val navController = rememberNavController()
                val viewModel: ChatViewModel = viewModel(factory = factory)
                
                NavHost(navController = navController, startDestination = "chat") {
                    composable("chat") {
                        val messages by viewModel.messages.collectAsState()
                        val isLoading by viewModel.isLoading.collectAsState()
                        val character by viewModel.currentCharacter.collectAsState()
                        ChatScreen(
                            messages = messages,
                            isLoading = isLoading,
                            character = character,
                            onSendMessage = { viewModel.sendMessage(it) },
                            onClearChat = { viewModel.clearChat() },
                            onImportCharacter = { uri -> viewModel.importCharacter(applicationContext, uri) },
                            onNavigateToSettings = { navController.navigate("settings") }
                        )
                    }
                    composable("settings") {
                        val settings by viewModel.settings.collectAsState()
                        SettingsScreen(
                            settings = settings,
                            onSave = { viewModel.updateSettings(it) },
                            onBack = { navController.popBackStack() }
                        )
                    }
                }
            }
        }
    }
}
