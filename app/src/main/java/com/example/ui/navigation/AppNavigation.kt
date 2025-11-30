package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.example.data.model.DocType
import com.example.ui.components.LockScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentDetailScreen
import com.example.ui.screens.DocumentsListScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ReceiptAnalyticsScreen
import com.example.ui.screens.ReceiptEditScreen
import com.example.ui.screens.ReceiptsScreen
import com.example.ui.screens.ScanAndImportScreen
import com.example.ui.screens.SearchScreen
import com.example.ui.screens.SettingsScreen
import com.example.viewmodel.VaultViewModel

enum class MainTab(val label: String, val selectedIcon: ImageVector, val unselectedIcon: ImageVector) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    DOCUMENTS("Documents", Icons.Filled.Description, Icons.Outlined.Description),
    RECEIPTS("Receipts", Icons.Filled.Receipt, Icons.Outlined.Receipt),
    SEARCH("Search", Icons.Filled.Search, Icons.Outlined.Search),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

sealed class SubScreen {
    data object None : SubScreen()
    data class ScanAndImport(val initialType: DocType? = null) : SubScreen()
    data class DocumentDetail(val docId: String) : SubScreen()
    data class ReceiptEdit(val docId: String) : SubScreen()
    data object ReceiptAnalytics : SubScreen()
}

@Composable
fun AppNavigation(viewModel: VaultViewModel) {
    val syncManager = viewModel.repository.syncManager
    val isLocked by viewModel.isLocked.collectAsState()

    var isOnboardingDone by remember { mutableStateOf(syncManager.isOnboardingDone) }
    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var currentSubScreen by remember { mutableStateOf<SubScreen>(SubScreen.None) }

    // 1. App Lock Gate (if enabled and locked)
    if (isLocked) {
        LockScreen(
            onPinEntered = { pin -> viewModel.verifyPin(pin) },
            onBiometricClick = { viewModel.unlockWithBiometric() }
        )
        return
    }

    // 2. Onboarding Gate (first launch)
    if (!isOnboardingDone) {
        OnboardingScreen(
            onComplete = { email, name, localOnly ->
                viewModel.saveSession(email, name, localOnly)
                isOnboardingDone = true
            }
        )
        return
    }

    // 3. Main Navigation & Subscreens
    val isSubScreenVisible = currentSubScreen !is SubScreen.None

    Scaffold(
        bottomBar = {
            if (!isSubScreenVisible) {
                NavigationBar(
                    modifier = Modifier.navigationBarsPadding(),
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    MainTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        NavigationBarItem(
                            selected = selected,
                            onClick = { currentTab = tab },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            when (val sub = currentSubScreen) {
                is SubScreen.ScanAndImport -> {
                    ScanAndImportScreen(
                        viewModel = viewModel,
                        initialDocType = sub.initialType,
                        onBack = { currentSubScreen = SubScreen.None },
                        onFinished = { docId ->
                            viewModel.selectDocument(docId)
                            currentSubScreen = SubScreen.DocumentDetail(docId)
                        }
                    )
                }
                is SubScreen.DocumentDetail -> {
                    DocumentDetailScreen(
                        viewModel = viewModel,
                        onBack = { currentSubScreen = SubScreen.None },
                        onNavigateToEditReceipt = { docId ->
                            currentSubScreen = SubScreen.ReceiptEdit(docId)
                        }
                    )
                }
                is SubScreen.ReceiptEdit -> {
                    ReceiptEditScreen(
                        viewModel = viewModel,
                        docId = sub.docId,
                        onBack = { currentSubScreen = SubScreen.DocumentDetail(sub.docId) }
                    )
                }
                is SubScreen.ReceiptAnalytics -> {
                    ReceiptAnalyticsScreen(
                        viewModel = viewModel,
                        onBack = { currentSubScreen = SubScreen.None }
                    )
                }
                is SubScreen.None -> {
                    when (currentTab) {
                        MainTab.HOME -> {
                            DashboardScreen(
                                viewModel = viewModel,
                                onNavigateToScan = { currentSubScreen = SubScreen.ScanAndImport() },
                                onNavigateToImport = { currentSubScreen = SubScreen.ScanAndImport() },
                                onNavigateToAddReceipt = { currentSubScreen = SubScreen.ScanAndImport(DocType.RECEIPT) },
                                onNavigateToSearch = { currentTab = MainTab.SEARCH },
                                onNavigateToDocDetail = { docId ->
                                    viewModel.selectDocument(docId)
                                    currentSubScreen = SubScreen.DocumentDetail(docId)
                                },
                                onSeeAllDocs = { currentTab = MainTab.DOCUMENTS }
                            )
                        }
                        MainTab.DOCUMENTS -> {
                            DocumentsListScreen(
                                viewModel = viewModel,
                                onBack = { currentTab = MainTab.HOME },
                                onNavigateToDocDetail = { docId ->
                                    viewModel.selectDocument(docId)
                                    currentSubScreen = SubScreen.DocumentDetail(docId)
                                }
                            )
                        }
                        MainTab.RECEIPTS -> {
                            ReceiptsScreen(
                                viewModel = viewModel,
                                onNavigateToAddReceipt = { currentSubScreen = SubScreen.ScanAndImport(DocType.RECEIPT) },
                                onNavigateToAnalytics = { currentSubScreen = SubScreen.ReceiptAnalytics },
                                onNavigateToDocDetail = { docId ->
                                    viewModel.selectDocument(docId)
                                    currentSubScreen = SubScreen.DocumentDetail(docId)
                                }
                            )
                        }
                        MainTab.SEARCH -> {
                            SearchScreen(
                                viewModel = viewModel,
                                onBack = { currentTab = MainTab.HOME },
                                onNavigateToDocDetail = { docId ->
                                    viewModel.selectDocument(docId)
                                    currentSubScreen = SubScreen.DocumentDetail(docId)
                                }
                            )
                        }
                        MainTab.SETTINGS -> {
                            SettingsScreen(
                                viewModel = viewModel,
                                onBack = { currentTab = MainTab.HOME }
                            )
                        }
                    }
                }
            }
        }
    }
}
