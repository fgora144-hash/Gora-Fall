package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesomeMosaic
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.DiasporaAiService
import com.example.data.MarketplaceRepository
import com.example.data.SocialAndDatingRepository
import com.example.ui.screens.AdminDashboardScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.MarketplaceScreen
import com.example.ui.screens.MonStyleScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.RencontresScreen
import com.example.ui.screens.SellerPortalScreen
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SoftSilver
import com.example.ui.viewmodel.DiasporaMainViewModel
import com.example.ui.viewmodel.SocialAndDatingViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class DiasporaDestination(val label: String, val icon: ImageVector) {
    BOUTIQUE("Boutique", Icons.Filled.ShoppingBag),
    STYLE("Mon Style", Icons.Filled.AutoAwesomeMosaic),
    VENDEUR("Vendeur", Icons.Filled.Storefront),
    RENCONTRES("Rencontres", Icons.Filled.Favorite),
    ADMIN("Admin", Icons.Filled.AdminPanelSettings),
    PROFIL("Compte", Icons.Filled.Person)
}

@Composable
fun AppContent() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = Firebase.auth.currentUser })
    } else {
        key(user.uid) {
            AuthenticatedDiasporaShell(
                currentUserId = user.uid,
                displayName = user.displayName ?: "Membre Diaspora Lux",
                email = user.email ?: "",
                emailVerified = user.isEmailVerified
            )
        }
    }
}

@Composable
private fun AuthenticatedDiasporaShell(
    currentUserId: String,
    displayName: String,
    email: String,
    emailVerified: Boolean
) {
    val mainVm: DiasporaMainViewModel = viewModel(
        key = "main_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                DiasporaMainViewModel(
                    repo = MarketplaceRepository(db),
                    aiService = DiasporaAiService(),
                    currentUserId = currentUserId,
                    currentUserName = displayName,
                    currentUserEmail = email,
                    isEmailVerified = emailVerified
                )
            }
        }
    )

    val socialVm: SocialAndDatingViewModel = viewModel(
        key = "social_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                SocialAndDatingViewModel(
                    repo = SocialAndDatingRepository(db),
                    aiService = DiasporaAiService(),
                    currentUserId = currentUserId,
                    currentUserName = displayName
                )
            }
        }
    )

    val isAdmin by mainVm.isAdmin.collectAsStateWithLifecycle()
    val mainMessage by mainVm.actionMessage.collectAsStateWithLifecycle()
    val socialMessage by socialVm.statusMessage.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(mainMessage) {
        mainMessage?.let {
            snackbarHostState.showSnackbar(it)
            mainVm.clearMessage()
        }
    }
    LaunchedEffect(socialMessage) {
        socialMessage?.let {
            snackbarHostState.showSnackbar(it)
            socialVm.clearMessage()
        }
    }

    val destinations = remember(isAdmin) {
        if (isAdmin) {
            DiasporaDestination.entries
        } else {
            DiasporaDestination.entries.filter { it != DiasporaDestination.ADMIN }
        }
    }

    var currentTab by rememberSaveable { mutableStateOf(DiasporaDestination.BOUTIQUE) }
    if (!isAdmin && currentTab == DiasporaDestination.ADMIN) {
        currentTab = DiasporaDestination.BOUTIQUE
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        val useRail = maxWidth >= 700.dp

        Scaffold(
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        destinations.forEach { dest ->
                            NavigationBarItem(
                                selected = currentTab == dest,
                                onClick = { currentTab = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianBlack,
                                    selectedTextColor = ChampagneGold,
                                    indicatorColor = ChampagneGold,
                                    unselectedIconColor = SoftSilver,
                                    unselectedTextColor = SoftSilver
                                ),
                                modifier = Modifier.testTag("nav_${dest.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = ObsidianSurface) {
                        destinations.forEach { dest ->
                            NavigationRailItem(
                                selected = currentTab == dest,
                                onClick = { currentTab = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ObsidianBlack,
                                    selectedTextColor = ChampagneGold,
                                    indicatorColor = ChampagneGold,
                                    unselectedIconColor = SoftSilver,
                                    unselectedTextColor = SoftSilver
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Box(modifier = Modifier.widthIn(max = 920.dp).fillMaxSize()) {
                        when (currentTab) {
                            DiasporaDestination.BOUTIQUE -> MarketplaceScreen(
                                viewModel = mainVm,
                                onOpenSellerTab = { currentTab = DiasporaDestination.VENDEUR },
                                onOpenAdminTab = {
                                    if (isAdmin) currentTab = DiasporaDestination.ADMIN
                                }
                            )
                            DiasporaDestination.STYLE -> MonStyleScreen(socialVm = socialVm, mainVm = mainVm)
                            DiasporaDestination.VENDEUR -> SellerPortalScreen(viewModel = mainVm)
                            DiasporaDestination.RENCONTRES -> RencontresScreen(socialVm = socialVm, mainVm = mainVm)
                            DiasporaDestination.ADMIN -> AdminDashboardScreen(mainVm = mainVm, socialVm = socialVm)
                            DiasporaDestination.PROFIL -> ProfileSettingsScreen(viewModel = mainVm)
                        }
                    }
                }
            }
        }
    }
}
