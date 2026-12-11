package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.cloud.GoogleAuthHelper
import com.example.data.model.UserRole
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.GoogleSignInGateScreen
import com.example.ui.screens.MemberPortalScreen
import com.example.ui.screens.StaffPortalScreen
import com.example.ui.theme.ChauhanFitnessTheme
import com.example.ui.viewmodel.AuthSessionState
import com.example.ui.viewmodel.AuthViewModel
import com.example.ui.viewmodel.MemberPortalViewModel
import com.example.ui.viewmodel.StaffPortalViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as ChauhanFitnessApp

        setContent {
            ChauhanFitnessTheme {
                ArenaRootRouter(app = app)
            }
        }
    }
}

@Composable
private fun ArenaRootRouter(app: ChauhanFitnessApp) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val authFlow = remember { GoogleAuthHelper.authStateFlow() }
    val firebaseUser by authFlow.collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var isCheckingAutoSignIn by remember { mutableStateOf(Firebase.auth.currentUser == null) }
    var isGoogleSigningIn by remember { mutableStateOf(false) }
    var googleAuthError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser != null) {
            isCheckingAutoSignIn = false
        } else {
            GoogleAuthHelper.attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isCheckingAutoSignIn = false
                    googleAuthError = null
                },
                onUnauthenticated = {
                    isCheckingAutoSignIn = false
                },
                scope = scope
            )
        }
    }

    val currentUser = firebaseUser
    if (currentUser == null) {
        if (isCheckingAutoSignIn) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        } else {
            GoogleSignInGateScreen(
                isSigningIn = isGoogleSigningIn,
                errorMessage = googleAuthError,
                onGoogleSignInClick = {
                    isGoogleSigningIn = true
                    googleAuthError = null
                    GoogleAuthHelper.onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isGoogleSigningIn = false
                            googleAuthError = null
                        },
                        onAuthError = { msg ->
                            isGoogleSigningIn = false
                            googleAuthError = msg
                        },
                        onAuthCancelled = {
                            isGoogleSigningIn = false
                        },
                        scope = scope
                    )
                }
            )
        }
        return
    }

    key(currentUser.uid) {
        LaunchedEffect(currentUser.uid) {
            app.cloudSyncManager.startSyncForUser(currentUser)
        }

        val disconnectGoogleAccount: () -> Unit = {
            GoogleAuthHelper.signOutGoogle(
                credentialManager = credentialManager,
                scope = scope,
                beforeFirebaseSignOut = {
                    app.cloudSyncManager.stopSync()
                    app.sessionManager.clearSession()
                }
            )
        }

        val authViewModel: AuthViewModel = viewModel(
            key = "auth_${currentUser.uid}",
            factory = AuthViewModel.Factory(app.repository, app.sessionManager)
        )
        val sessionState by authViewModel.sessionState.collectAsStateWithLifecycle()

        when (val state = sessionState) {
            AuthSessionState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }

            AuthSessionState.Unauthenticated -> {
                AuthScreen(
                    viewModel = authViewModel,
                    firebaseUser = currentUser,
                    onDisconnectGoogle = disconnectGoogleAccount
                )
            }

            is AuthSessionState.Authenticated -> {
                val session = state.session
                key(session.accountId) {
                    when (session.role) {
                        UserRole.OWNER, UserRole.MANAGER -> {
                            val staffVm: StaffPortalViewModel = viewModel(
                                key = "staff_${currentUser.uid}_${session.accountId}",
                                factory = StaffPortalViewModel.Factory(app.repository, session)
                            )
                            StaffPortalScreen(
                                viewModel = staffVm,
                                onSignOut = { authViewModel.signOut() }
                            )
                        }

                        UserRole.MEMBER -> {
                            val memberId = session.memberId ?: session.accountId
                            val memberVm: MemberPortalViewModel = viewModel(
                                key = "member_${currentUser.uid}_$memberId",
                                factory = MemberPortalViewModel.Factory(app.repository, session, memberId)
                            )
                            MemberPortalScreen(
                                viewModel = memberVm,
                                onSignOut = { authViewModel.signOut() }
                            )
                        }
                    }
                }
            }
        }
    }
}
