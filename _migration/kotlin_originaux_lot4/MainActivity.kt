package com.campusconnect.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.livedata.observeAsState
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.campusconnect.app.ui.AuthScreen
import com.campusconnect.app.ui.AuthViewModel
import com.campusconnect.app.ui.MainScaffold
import com.campusconnect.app.ui.PendingNavigation
import com.campusconnect.app.ui.theme.CampusConnectTheme

class MainActivity : ComponentActivity() {
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    /** Notification de message : l'extra « conversationId » (data FCM) ouvre la conversation (après connexion). */
    private fun handleIntent(intent: Intent?) {
        intent?.getStringExtra("conversationId")?.takeIf { it.isNotBlank() }?.let {
            PendingNavigation.conversationId.value = it
            intent.removeExtra("conversationId")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIntent(intent)
        setContent {
            CampusConnectTheme {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    AppRoot()
                }
            }
        }
    }
}

@Composable
fun AppRoot() {
    val authVm: AuthViewModel = viewModel()
    val context = LocalContext.current

    // Android 13+ : la permission d'afficher des notifications se demande à l'exécution
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* accepté ou refusé : l'app fonctionne dans les deux cas */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val uid = authVm.uid.observeAsState().value
    if (uid != null) {
        MainScaffold(authVm)
    } else {
        AuthScreen(authVm)
    }
}
