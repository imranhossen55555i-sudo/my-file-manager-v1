package com.example.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.FolderZip
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.domain.model.FileTypeFilter
import com.example.domain.model.ManagedFile
import com.example.ui.archive.ArchiveManagerScreen
import com.example.ui.archive.ArchiveViewModel
import com.example.ui.auth.AuthViewModel
import com.example.ui.auth.ForgotPasswordScreen
import com.example.ui.auth.LoginScreen
import com.example.ui.auth.RegistrationScreen
import com.example.ui.auth.SplashScreen
import com.example.ui.backup.BackupScreen
import com.example.ui.backup.BackupViewModel
import com.example.ui.files.FileBrowserScreen
import com.example.ui.files.FileManagerViewModel
import com.example.ui.files.HomeDashboardScreen
import com.example.ui.files.SearchScreen
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.MatrixBlack
import com.example.ui.theme.MatrixSurface
import com.example.ui.theme.NeonGreen
import com.example.ui.viewer.FileViewerScreen
import kotlinx.serialization.Serializable

@Serializable object RouteSplash
@Serializable object RouteLogin
@Serializable object RouteRegister
@Serializable object RouteForgotPassword
@Serializable object RouteMain
@Serializable object RouteBrowser
@Serializable object RouteSearch
@Serializable data class RouteArchive(val browseMode: Boolean = false)
@Serializable data class RouteViewer(val filePath: String)

private data class MainTabItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

@Composable
fun AppNavigation(
    authViewModel: AuthViewModel,
    fileManagerViewModel: FileManagerViewModel,
    archiveViewModel: ArchiveViewModel,
    backupViewModel: BackupViewModel,
    settingsViewModel: SettingsViewModel,
    navController: NavHostController = rememberNavController()
) {
    val openManagedFile: (ManagedFile) -> Unit = { file ->
        if (file.typeCategory == FileTypeFilter.ARCHIVE) {
            archiveViewModel.openArchiveForBrowsing(file.path)
            navController.navigate(RouteArchive(browseMode = true))
        } else {
            navController.navigate(RouteViewer(file.path))
        }
    }

    NavHost(
        navController = navController,
        startDestination = RouteSplash
    ) {
        composable<RouteSplash> {
            SplashScreen(
                viewModel = authViewModel,
                onNavigateLogin = {
                    navController.navigate(RouteLogin) {
                        popUpTo<RouteSplash> { inclusive = true }
                    }
                },
                onNavigateHome = {
                    navController.navigate(RouteMain) {
                        popUpTo<RouteSplash> { inclusive = true }
                    }
                }
            )
        }

        composable<RouteLogin> {
            LoginScreen(
                viewModel = authViewModel,
                onLoginSuccess = {
                    navController.navigate(RouteMain) {
                        popUpTo<RouteLogin> { inclusive = true }
                    }
                },
                onNavigateRegister = { navController.navigate(RouteRegister) },
                onNavigateForgotPassword = { navController.navigate(RouteForgotPassword) }
            )
        }

        composable<RouteRegister> {
            RegistrationScreen(
                viewModel = authViewModel,
                onRegistrationSuccess = { banner ->
                    authViewModel.setLoginBanner(banner)
                    navController.popBackStack()
                },
                onNavigateBackToLogin = { navController.popBackStack() }
            )
        }

        composable<RouteForgotPassword> {
            ForgotPasswordScreen(
                viewModel = authViewModel,
                onResetComplete = { navController.popBackStack() },
                onBack = { navController.popBackStack() }
            )
        }

        composable<RouteMain> {
            MainShellScreen(
                fileManagerViewModel = fileManagerViewModel,
                archiveViewModel = archiveViewModel,
                backupViewModel = backupViewModel,
                settingsViewModel = settingsViewModel,
                onOpenBrowser = { navController.navigate(RouteBrowser) },
                onOpenSearch = { navController.navigate(RouteSearch) },
                onLoggedOut = {
                    navController.navigate(RouteLogin) {
                        popUpTo<RouteMain> { inclusive = true }
                    }
                }
            )
        }

        composable<RouteBrowser> {
            FileBrowserScreen(
                viewModel = fileManagerViewModel,
                onBack = { navController.popBackStack() },
                onOpenFile = openManagedFile,
                onCreateArchiveFromPaths = { paths ->
                    archiveViewModel.setSourcePaths(paths)
                    navController.navigate(RouteArchive(browseMode = false))
                },
                onBackupPaths = { paths ->
                    backupViewModel.setStagedPaths(paths)
                    navController.popBackStack()
                }
            )
        }

        composable<RouteSearch> {
            SearchScreen(
                viewModel = fileManagerViewModel,
                onBack = { navController.popBackStack() },
                onOpenFile = openManagedFile,
                onCreateArchiveFromPaths = { paths ->
                    archiveViewModel.setSourcePaths(paths)
                    navController.navigate(RouteArchive(browseMode = false))
                },
                onBackupPaths = { paths ->
                    backupViewModel.setStagedPaths(paths)
                    navController.popBackStack()
                }
            )
        }

        composable<RouteArchive> { backStackEntry ->
            val route = backStackEntry.toRoute<RouteArchive>()
            ArchiveManagerScreen(
                archiveViewModel = archiveViewModel,
                fileManagerViewModel = fileManagerViewModel,
                initialModeBrowse = route.browseMode,
                onBack = { navController.popBackStack() }
            )
        }

        composable<RouteViewer> { backStackEntry ->
            val route = backStackEntry.toRoute<RouteViewer>()
            FileViewerScreen(
                filePath = route.filePath,
                onBack = { navController.popBackStack() }
            )
        }
    }
}

@Composable
private fun MainShellScreen(
    fileManagerViewModel: FileManagerViewModel,
    archiveViewModel: ArchiveViewModel,
    backupViewModel: BackupViewModel,
    settingsViewModel: SettingsViewModel,
    onOpenBrowser: () -> Unit,
    onOpenSearch: () -> Unit,
    onLoggedOut: () -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf(
        MainTabItem("Home", Icons.Filled.Home, Icons.Outlined.Home),
        MainTabItem("Archives", Icons.Filled.FolderZip, Icons.Outlined.FolderZip),
        MainTabItem("Backup", Icons.Filled.CloudUpload, Icons.Outlined.CloudUpload),
        MainTabItem("Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = MatrixSurface,
                    contentColor = NeonGreen
                ) {
                    tabs.forEachIndexed { idx, tab ->
                        val selected = selectedTab == idx
                        NavigationRailItem(
                            selected = selected,
                            onClick = { selectedTab = idx },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = MatrixBlack,
                                selectedTextColor = NeonGreen,
                                indicatorColor = NeonGreen,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        )
                    }
                }
                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    Scaffold(
                        containerColor = MatrixBlack.copy(alpha = 0f),
                        contentWindowInsets = WindowInsets.safeDrawing
                    ) { innerPadding ->
                        TabContent(
                            selectedTab = selectedTab,
                            contentPadding = innerPadding,
                            fileManagerViewModel = fileManagerViewModel,
                            archiveViewModel = archiveViewModel,
                            backupViewModel = backupViewModel,
                            settingsViewModel = settingsViewModel,
                            onOpenBrowser = onOpenBrowser,
                            onOpenSearch = onOpenSearch,
                            onSwitchTab = { selectedTab = it },
                            onLoggedOut = onLoggedOut
                        )
                    }
                }
            }
        } else {
            Scaffold(
                containerColor = MatrixBlack.copy(alpha = 0f),
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar(
                        containerColor = MatrixSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        tabs.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MatrixBlack,
                                    selectedTextColor = NeonGreen,
                                    indicatorColor = NeonGreen,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            ) { innerPadding ->
                TabContent(
                    selectedTab = selectedTab,
                    contentPadding = innerPadding,
                    fileManagerViewModel = fileManagerViewModel,
                    archiveViewModel = archiveViewModel,
                    backupViewModel = backupViewModel,
                    settingsViewModel = settingsViewModel,
                    onOpenBrowser = onOpenBrowser,
                    onOpenSearch = onOpenSearch,
                    onSwitchTab = { selectedTab = it },
                    onLoggedOut = onLoggedOut
                )
            }
        }
    }
}

@Composable
private fun TabContent(
    selectedTab: Int,
    contentPadding: androidx.compose.foundation.layout.PaddingValues,
    fileManagerViewModel: FileManagerViewModel,
    archiveViewModel: ArchiveViewModel,
    backupViewModel: BackupViewModel,
    settingsViewModel: SettingsViewModel,
    onOpenBrowser: () -> Unit,
    onOpenSearch: () -> Unit,
    onSwitchTab: (Int) -> Unit,
    onLoggedOut: () -> Unit
) {
    when (selectedTab) {
        0 -> HomeDashboardScreen(
            viewModel = fileManagerViewModel,
            onOpenCategory = { cat ->
                fileManagerViewModel.openCategory(cat)
                onOpenBrowser()
            },
            onOpenSafRoot = { uriStr, label ->
                fileManagerViewModel.openDirectoryPath(uriStr, label)
                onOpenBrowser()
            },
            onOpenSearch = onOpenSearch,
            onOpenArchiveCreator = { onSwitchTab(1) },
            onOpenBackup = { onSwitchTab(2) },
            contentPadding = contentPadding
        )
        1 -> ArchiveManagerScreen(
            archiveViewModel = archiveViewModel,
            fileManagerViewModel = fileManagerViewModel,
            initialModeBrowse = false,
            onBack = { onSwitchTab(0) }
        )
        2 -> BackupScreen(
            viewModel = backupViewModel,
            contentPadding = contentPadding
        )
        3 -> SettingsScreen(
            viewModel = settingsViewModel,
            onOpenBackupRestore = { onSwitchTab(2) },
            onLoggedOut = onLoggedOut,
            contentPadding = contentPadding
        )
    }
}
