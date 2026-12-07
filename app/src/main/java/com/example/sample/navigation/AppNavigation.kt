package com.example.sample.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Password
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import com.example.sample.common.VaultSnackbarHost
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import com.example.sample.common.AppMessages
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import com.example.sample.dashboard.DashboardScreen
import com.example.sample.family.memberProfile.FamilyMemberProfileScreen
import com.example.sample.family.membersListingScreen.FamilyScreen
import com.example.sample.password.passwordDetail.PasswordDetailScreen
import com.example.sample.password.passwordInputEntry.PasswordFormScreen
import com.example.sample.password.passwordListingScreen.PasswordScreen
import com.example.sample.storage.documentDetailScreen.DocumentDetailScreen
import com.example.sample.storage.DocumentViewerScreen
import com.example.sample.settings.ChangePinScreen
import com.example.sample.settings.PrivacyScreen
import com.example.sample.settings.SettingsScreen
import com.example.sample.settings.TermsScreen
import com.example.sample.settings.UnlockScreen
import com.example.sample.storage.documentsListingScreen.AddDocumentScreen
import com.example.sample.storage.documentsListingScreen.StorageScreen

@Composable
fun AppNavigation(
    modifier: Modifier = Modifier,
) {
    val backStack = rememberNavBackStack(Destinations.Storage)
    val currentDestination = backStack.last() as Destinations

    fun popBack() {
        if (backStack.size <= 1) return
        val current = backStack.last() as Destinations
        if (current.showBottomBar) {
            while (backStack.size > 1) backStack.removeLastOrNull()
        } else {
            backStack.removeLastOrNull()
        }
    }
    val topBarState = rememberTopBarState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        AppMessages.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    Scaffold(
        snackbarHost = { VaultSnackbarHost(snackbarHostState) },
        modifier = Modifier.fillMaxSize(),
        topBar = {
            AppTopBar(
                currentDestination = currentDestination,
                topBarState = topBarState,
                onOpenSettings = { backStack.add(Destinations.Settings) },
                onBack = { popBack() }
            )
        },
        bottomBar = {
            if (currentDestination.showBottomBar) {
                BottomBar(
                    currentDestination = currentDestination,
                    onDestinationSelected = { destination ->
                        if (currentDestination != destination) {
                            backStack.add(destination)
                        }
                    }
                )
            }
        },
    ) { innerPadding ->

        CompositionLocalProvider(
            LocalBackStack provides backStack,
            LocalTopBarState provides topBarState,
        ) {
            NavDisplay(
                backStack = backStack,
                modifier = modifier.padding(innerPadding),
                onBack = { popBack() },
                transitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
                popTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
                predictivePopTransitionSpec = { EnterTransition.None togetherWith ExitTransition.None },
                entryProvider = entryProvider {

//                    entry<Destinations.Dashboard> {
//                        CompositionLocalProvider(LocalCurrentDestination provides Destinations.Dashboard) {
//                            DashboardScreen()
//                        }
//                    }

                    entry<Destinations.Password> {
                        CompositionLocalProvider(LocalCurrentDestination provides Destinations.Password) {
                            PasswordScreen()
                        }
                    }

                    entry<Destinations.Storage> {
                        CompositionLocalProvider(LocalCurrentDestination provides Destinations.Storage) {
                            StorageScreen()
                        }
                    }

                    entry<Destinations.Family> {
                        CompositionLocalProvider(LocalCurrentDestination provides Destinations.Family) {
                            FamilyScreen()
                        }
                    }

                    entry<Destinations.FamilyMemberProfile> { dest ->
                        CompositionLocalProvider(LocalCurrentDestination provides dest) {
                            FamilyMemberProfileScreen(memberId = dest.memberId)
                        }
                    }

                    entry<Destinations.AddDocument> { dest ->
                        CompositionLocalProvider(LocalCurrentDestination provides dest) {
                            AddDocumentScreen(familyMemberId = dest.familyMemberId)
                        }
                    }

                    entry<Destinations.DocumentDetailScreen> { document ->
                        CompositionLocalProvider(LocalCurrentDestination provides document) {
                            DocumentDetailScreen(id = document.id)
                        }
                    }

                    entry<Destinations.DocumentViewer> { document ->
                        CompositionLocalProvider(LocalCurrentDestination provides document) {
                            DocumentViewerScreen(id = document.id)
                        }
                    }

                    // ── Password sub-screens ──────────────────────────────────
                    entry<Destinations.PasswordForm> { dest ->
                        CompositionLocalProvider(LocalCurrentDestination provides dest) {
                            PasswordFormScreen(passwordId = dest.passwordId)
                        }
                    }

                    entry<Destinations.PasswordDetail> { dest ->
                        CompositionLocalProvider(LocalCurrentDestination provides dest) {
                            PasswordDetailScreen(passwordId = dest.passwordId)
                        }
                    }

                    entry<Destinations.Settings> {
                        CompositionLocalProvider(LocalCurrentDestination provides Destinations.Settings) {
                            SettingsScreen()
                        }
                    }
                    entry<Destinations.Unlock> {
                        CompositionLocalProvider(LocalCurrentDestination provides Destinations.Unlock) {
                            UnlockScreen()
                        }
                    }
                    entry<Destinations.ChangePin> {
                        CompositionLocalProvider(LocalCurrentDestination provides Destinations.ChangePin) {
                            ChangePinScreen()
                        }
                    }
                    entry<Destinations.Terms> {
                        CompositionLocalProvider(LocalCurrentDestination provides Destinations.Terms) {
                            TermsScreen()
                        }
                    }
                    entry<Destinations.Privacy> {
                        CompositionLocalProvider(LocalCurrentDestination provides Destinations.Privacy) {
                            PrivacyScreen()
                        }
                    }
                },
            )
        }
    }
}

@Composable
fun BottomBar(
    currentDestination: Destinations,
    onDestinationSelected: (Destinations) -> Unit,
) {
    val items = listOf(
//        BottomNavItem(Destinations.Dashboard, "Dashboard", Icons.Default.Home),
        BottomNavItem(Destinations.Storage, "Storage", Icons.Default.Storage),
        BottomNavItem(Destinations.Password, "Password", Icons.Default.Password),
        BottomNavItem(Destinations.Family, "Family", Icons.Default.FamilyRestroom),
    )

    NavigationBar {
        items.forEach { item ->
            NavigationBarItem(
                selected = currentDestination == item.destination,
                onClick = { onDestinationSelected(item.destination) },
                icon = {
                    Image(imageVector = item.icon, contentDescription = item.label)
                },
                label = { Text(item.label) },
            )
        }
    }
}

data class BottomNavItem(
    val destination: Destinations,
    val label: String,
    val icon: ImageVector,
)
