package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ui.StudioViewModel
import com.example.ui.StudioViewModelFactory
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val application = application as FillBlankApplication
                    val viewModel: StudioViewModel = viewModel(
                        factory = StudioViewModelFactory(application.repository)
                    )
                    
                    val navController = rememberNavController()

                    NavHost(navController = navController, startDestination = "home") {
                        composable("home") {
                            HomeScreen(
                                viewModel = viewModel,
                                onNavigateToStudio = { deckId -> 
                                    navController.navigate("studio/$deckId") 
                                }
                            )
                        }
                        composable("studio/{deckId}") { backStackEntry ->
                            var showExport by remember { mutableStateOf(false) }
                            var showImport by remember { mutableStateOf(false) }
                            
                            StudioScreen(
                                viewModel = viewModel,
                                onBack = { navController.popBackStack() },
                                onExportClick = { showExport = true },
                                onImportClick = { showImport = true },
                                showExportDialog = showExport,
                                showImportDialog = showImport,
                                onDismissExport = { showExport = false },
                                onDismissImport = { showImport = false }
                            )
                        }
                    }
                }
            }
        }
    }
}
