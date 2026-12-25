package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.firebase.signOutUser
import com.example.ui.navigation.AlFajrMainShell
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.PendingApprovalScreen
import com.example.ui.theme.AidDeliveryTheme
import com.example.ui.viewmodel.AidViewModel
import com.example.ui.viewmodel.AuthGateState

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                AidDeliveryTheme {
                    val context = LocalContext.current
                    val scope = rememberCoroutineScope()
                    val credentialManager = remember(context) { CredentialManager.create(context) }
                    val aidViewModel: AidViewModel = viewModel()
                    val gateState by aidViewModel.authGateState.collectAsStateWithLifecycle()

                    Surface(
                        modifier = Modifier.fillMaxSize(),
                        color = MaterialTheme.colorScheme.background
                    ) {
                        when (val state = gateState) {
                            AuthGateState.Loading -> {
                                Box(
                                    modifier = Modifier.fillMaxSize(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        CircularProgressIndicator()
                                        Spacer(Modifier.height(14.dp))
                                        Text(
                                            text = "جارٍ التحقق من الصلاحيات...",
                                            style = MaterialTheme.typography.bodyLarge
                                        )
                                    }
                                }
                            }

                            AuthGateState.SignedOut -> {
                                AuthScreen(onAuthSuccess = aidViewModel::syncCurrentAuthUser)
                            }

                            is AuthGateState.Error -> {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(24.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Text(
                                            text = "تعذر إكمال التحقق من الحساب",
                                            style = MaterialTheme.typography.titleMedium,
                                            textAlign = TextAlign.Center
                                        )
                                        Text(
                                            text = state.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.error,
                                            textAlign = TextAlign.Center
                                        )
                                        Button(onClick = aidViewModel::refreshAuthRole) {
                                            Text("إعادة المحاولة")
                                        }
                                        OutlinedButton(
                                            onClick = {
                                                signOutUser(credentialManager = credentialManager, scope = scope)
                                            }
                                        ) {
                                            Text("تسجيل الخروج")
                                        }
                                    }
                                }
                            }

                            is AuthGateState.Pending -> {
                                PendingApprovalScreen(
                                    user = state.user,
                                    onRefresh = aidViewModel::refreshAuthRole,
                                    onSignOut = {
                                        signOutUser(credentialManager = credentialManager, scope = scope)
                                    }
                                )
                            }

                            is AuthGateState.Approved -> {
                                key(state.user.uid) {
                                    AlFajrMainShell(
                                        viewModel = aidViewModel,
                                        currentUser = state.user,
                                        onSignOut = {
                                            signOutUser(credentialManager = credentialManager, scope = scope)
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
