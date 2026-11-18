package com.campusconnect.app.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.campusconnect.app.data.EventEngine
import com.campusconnect.app.data.Permission
import com.campusconnect.app.data.Permissions
import com.campusconnect.app.data.Role
import com.campusconnect.app.data.ScanKind
import com.google.zxing.BarcodeFormat
import com.google.zxing.ResultPoint
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory
import kotlinx.coroutines.delay

/**
 * Pointage des présences (organisateur). Le scan continu permet d'enchaîner les étudiants sans quitter l'écran ;
 * chaque QR est envoyé au serveur, qui est le seul à décider (voir EventsViewModel.onScanned).
 */
@Composable
fun EventScannerScreen(vm: EventsViewModel, eventId: String, role: Role, onBack: () -> Unit) {
    val event = vm.events.firstOrNull { it.id == eventId }
    val now by rememberNow()
    // Affichage seulement : le serveur revérifie claim ADMIN + organisateur à chaque scan
    val allowed = Permissions.has(role, Permission.MANAGE_EVENTS) && event != null && EventEngine.isOrganizer(event, vm.uid)

    LaunchedEffect(eventId) { vm.startScanSession() }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.padding(8.dp)) { BackHeader(event?.title ?: "Pointage", onBack) }
        when {
            event == null -> Text("Événement introuvable.", Modifier.padding(16.dp))
            !allowed -> Text("Accès réservé à l'organisateur de cet événement.", Modifier.padding(16.dp))
            !EventEngine.isCheckInOpen(event, now) -> Text(
                "Le pointage n'est pas ouvert. Il ouvre le ${formatEventDate(EventEngine.checkInOpensAt(event))}.",
                Modifier.padding(16.dp)
            )
            else -> CameraPermissionGate { ScannerBody(vm, eventId) }
        }
    }
}

@Composable
private fun ScannerBody(vm: EventsViewModel, eventId: String) {
    val haptic = LocalHapticFeedback.current

    // Vibration + disparition du message après 5 s (la clé change à chaque retour, même identique)
    LaunchedEffect(vm.scanSeq) {
        if (vm.scanFeedback != null) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            delay(5_000)
            vm.dismissScanFeedback()
        }
    }

    Box(Modifier.fillMaxSize()) {
        QrCameraView(Modifier.fillMaxSize()) { vm.onScanned(eventId, it) }

        Surface(
            color = Color.Black.copy(alpha = 0.6f), contentColor = Color.White,
            shape = MaterialTheme.shapes.extraLarge,
            modifier = Modifier.align(Alignment.TopCenter).padding(12.dp)
        ) {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (vm.scanBusy) CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp, color = Color.White)
                Text("Présences validées : ${vm.scannedCount}")
            }
        }

        vm.scanFeedback?.let { f ->
            val background = when (f.kind) {
                ScanKind.SUCCESS -> SuccessGreen
                ScanKind.WARNING -> WarningOrange
                ScanKind.ERROR -> MaterialTheme.colorScheme.error
            }
            val icon = when (f.kind) {
                ScanKind.SUCCESS -> Icons.Default.CheckCircle
                ScanKind.WARNING -> Icons.Default.Warning
                ScanKind.ERROR -> Icons.Default.Error
            }
            Surface(
                color = background, contentColor = Color.White, shape = MaterialTheme.shapes.large,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(16.dp)
                    .fillMaxWidth()
                    .semantics { liveRegion = LiveRegionMode.Polite }   // lu par TalkBack
                    .clickable { vm.dismissScanFeedback() }
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(icon, contentDescription = null, modifier = Modifier.size(40.dp))
                    Column {
                        Text(f.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(f.detail)
                    }
                }
            }
        }
    }
}

/** Vue caméra ZXing en scan continu, liée au cycle de vie de l'écran. */
@Composable
private fun QrCameraView(modifier: Modifier, onResult: (String) -> Unit) {
    val lifecycleOwner = LocalLifecycleOwner.current
    val currentOnResult by rememberUpdatedState(onResult)
    val viewState = remember { mutableStateOf<DecoratedBarcodeView?>(null) }

    AndroidView(
        modifier = modifier,
        factory = { context ->
            DecoratedBarcodeView(context).apply {
                barcodeView.decoderFactory = DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE))
                setStatusText("Cadre le QR code de l'étudiant")
                decodeContinuous(object : BarcodeCallback {
                    override fun barcodeResult(result: BarcodeResult?) {
                        result?.text?.let { currentOnResult(it) }
                    }

                    override fun possibleResultPoints(resultPoints: MutableList<ResultPoint>?) {}
                })
                viewState.value = this
            }
        }
    )

    DisposableEffect(lifecycleOwner, viewState.value) {
        val view = viewState.value
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> view?.resume()
                Lifecycle.Event.ON_PAUSE -> view?.pause()
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) view?.resume()
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            view?.pause()
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Permission caméra : demande explicite, explication, et accès aux réglages si refus définitif.

private fun hasCameraPermission(context: Context) =
    ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun CameraPermissionGate(content: @Composable () -> Unit) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(hasCameraPermission(context)) }
    var asked by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        asked = true
    }

    // Retour des réglages système : on relit l'état de la permission
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) granted = hasCameraPermission(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (granted) {
        content()
    } else {
        val activity = context.findActivity()
        // Refusée et le système ne propose plus de redemander : seuls les réglages permettent de l'accorder
        val permanentlyDenied = asked && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        Column(
            Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text("Caméra nécessaire", style = MaterialTheme.typography.titleLarge)
            Text(
                if (permanentlyDenied) "L'accès à la caméra est refusé. Active-le dans les réglages de l'application pour scanner les QR codes."
                else "CampusConnect utilise la caméra uniquement pour scanner les QR codes de présence. Aucune image n'est enregistrée.",
                modifier = Modifier.padding(vertical = 12.dp)
            )
            if (permanentlyDenied) {
                Button(onClick = {
                    context.startActivity(
                        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                            .setData(Uri.fromParts("package", context.packageName, null))
                    )
                }) { Text("Ouvrir les réglages") }
            } else {
                Button(onClick = { launcher.launch(Manifest.permission.CAMERA) }) { Text("Autoriser la caméra") }
            }
        }
    }
}
