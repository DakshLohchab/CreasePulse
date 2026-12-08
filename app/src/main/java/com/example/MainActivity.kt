package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ai.configureAppCheck
import com.example.data.local.LocalSessionAndGullyRepository
import com.example.data.repository.CricketRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOut
import com.example.ui.screens.LeagueHubScreen
import com.example.ui.screens.MatchScoringScreen
import com.example.ui.theme.CreasePulseTheme
import com.example.ui.viewmodel.LeagueViewModel
import com.example.ui.viewmodel.MatchScoringViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_LEAGUE_HUB = "league_hub"
private const val ROUTE_MATCH_SCORING = "match_scoring/{leagueId}/{matchId}"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            CreasePulseApp()
        }
    }
}

@Composable
fun CreasePulseApp() {
    val context = LocalContext.current
    val localRepo = remember(context) { LocalSessionAndGullyRepository.getInstance(context) }
    val themeMode by localRepo.themeMode.collectAsStateWithLifecycle()

    CreasePulseTheme(themeMode = themeMode) {
        val authFlow = remember { Firebase.auth.authStateFlow() }
        val googleUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
        val otpProfile by localRepo.activeOtpSession.collectAsStateWithLifecycle()

        val isGoogleSignedIn = googleUser != null
        val activeUid = googleUser?.uid ?: otpProfile?.uid

        if (activeUid == null) {
            AuthScreen(onAuthSuccess = {})
        } else {
            val displayName = otpProfile?.fullName?.takeIf { it.isNotBlank() }
                ?: googleUser?.displayName?.takeIf { it.isNotBlank() }
                ?: googleUser?.email?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Cricket Scorer"

            key(activeUid, isGoogleSignedIn) {
                AuthenticatedNavHost(
                    localRepository = localRepo,
                    isGoogleSignedIn = isGoogleSignedIn,
                    currentUserId = activeUid,
                    currentUserDisplayName = displayName
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedNavHost(
    localRepository: LocalSessionAndGullyRepository,
    isGoogleSignedIn: Boolean,
    currentUserId: String,
    currentUserDisplayName: String
) {
    val navController = rememberNavController()
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val scope = rememberCoroutineScope()

    NavHost(
        navController = navController,
        startDestination = ROUTE_LEAGUE_HUB
    ) {
        composable(ROUTE_LEAGUE_HUB) {
            val leagueViewModel: LeagueViewModel? = if (isGoogleSignedIn) {
                viewModel(
                    key = "league_vm_$currentUserId",
                    factory = viewModelFactory {
                        initializer {
                            val app = this[APPLICATION_KEY]
                                ?: throw IllegalStateException("Application unavailable")
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            LeagueViewModel(
                                repository = CricketRepository(db),
                                currentUserId = currentUserId,
                                currentUserDisplayName = currentUserDisplayName
                            )
                        }
                    }
                )
            } else {
                null
            }

            LeagueHubScreen(
                viewModel = leagueViewModel,
                localRepository = localRepository,
                isGoogleSignedIn = isGoogleSignedIn,
                currentUserId = currentUserId,
                currentUserDisplayName = currentUserDisplayName,
                onOpenMatch = { leagueId, matchId ->
                    navController.navigate("match_scoring/$leagueId/$matchId") {
                        launchSingleTop = true
                    }
                },
                onSignOut = {
                    localRepository.signOutOtpSession()
                    if (isGoogleSignedIn) {
                        signOut(credentialManager = credentialManager, scope = scope)
                    }
                }
            )
        }

        composable(
            route = ROUTE_MATCH_SCORING,
            arguments = listOf(
                navArgument("leagueId") { type = NavType.StringType },
                navArgument("matchId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val leagueId = backStackEntry.arguments?.getString("leagueId") ?: return@composable
            val matchId = backStackEntry.arguments?.getString("matchId") ?: return@composable

            val matchViewModel: MatchScoringViewModel = viewModel(
                key = "match_vm_${currentUserId}_${leagueId}_${matchId}",
                factory = viewModelFactory {
                    initializer {
                        val app = this[APPLICATION_KEY]
                            ?: throw IllegalStateException("Application unavailable")
                        val isGullyMatch = leagueId == LocalSessionAndGullyRepository.GULLY_LOCAL_LEAGUE_ID
                        val cloudRepo = if (!isGullyMatch && isGoogleSignedIn) {
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val db = FirebaseFirestore.getInstance(databaseId)
                            CricketRepository(db)
                        } else {
                            null
                        }
                        MatchScoringViewModel(
                            repository = cloudRepo,
                            localRepository = localRepository,
                            leagueId = leagueId,
                            matchId = matchId,
                            currentUserId = currentUserId,
                            currentUserDisplayName = currentUserDisplayName
                        )
                    }
                }
            )

            MatchScoringScreen(
                viewModel = matchViewModel,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
