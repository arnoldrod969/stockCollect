package com.jdcosmetics.stockcollect.ui.composants

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.jdcosmetics.stockcollect.domain.scanner.AntiRebondScan
import com.jdcosmetics.stockcollect.ui.scan.AnalyseurCodeBarres
import com.jdcosmetics.stockcollect.ui.theme.StockCollectTheme
import java.util.concurrent.Executors

/**
 * Aperçu caméra qui lit les codes-barres (CameraX + ML Kit, [AnalyseurCodeBarres]).
 *
 * - Permission caméra demandée à la première apparition ; refusée, un message dit pourquoi et
 *   propose « Autoriser la caméra » ; refusée définitivement, « Ouvrir les réglages ». La douchette
 *   et la recherche restent utilisables sans caméra. Relue à chaque retour au premier plan.
 * - Le même code est ignoré pendant `Constants.SCAN_DEBOUNCE_MS` ([AntiRebondScan]) : la caméra
 *   le relit à chaque image tant qu'il reste visible. Un code différent passe tout de suite.
 * - La caméra n'est liée que si [actif] est vrai et la destination au moins `STARTED` (CameraX suit
 *   le cycle de vie de la destination). Inactive (feuille ouverte, dialogue…), elle est **libérée**,
 *   le client ML Kit fermé, et l'aperçu dit « Caméra en pause ».
 * - Lampe proposée si l'appareil en a une.
 *
 * La taille est celle du [modifier] (par exemple `fillMaxWidth().height(160.dp)`), coins arrondis
 * `shapes.medium`.
 *
 * @param onCode valeur brute de chaque code accepté, sur le thread principal.
 */
@Composable
fun ApercuCamera(onCode: (String) -> Unit, actif: Boolean, modifier: Modifier = Modifier) {
    val cadre = modifier.clip(MaterialTheme.shapes.medium)
    if (LocalInspectionMode.current) {
        Box(cadre.background(Color(0xFF2A2C31)), contentAlignment = Alignment.Center) {
            Text("Aperçu caméra", color = Color.White, style = MaterialTheme.typography.labelLarge)
        }
        return
    }
    val contexte = LocalContext.current
    if (!contexte.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)) {
        MessageCamera(
            cadre,
            icone = Icons.Filled.Warning,
            message = "Cet appareil n'a pas de caméra. Scannez avec la douchette ou cherchez l'article.",
        )
        return
    }
    val activite = remember(contexte) { contexte.trouverActivite() }
    var autorisee by remember { mutableStateOf(permissionCameraAccordee(contexte)) }
    var dejaDemandee by rememberSaveable { mutableStateOf(false) }
    var refusDefinitif by rememberSaveable { mutableStateOf(false) }

    val lanceur = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { accordee ->
        autorisee = accordee
        dejaDemandee = true
        // Sans justification à montrer après un refus, le système ne redemandera plus.
        refusDefinitif = !accordee && activite != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(activite, Manifest.permission.CAMERA)
    }

    // Retour des réglages Android : la permission a pu être accordée entre-temps.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        autorisee = permissionCameraAccordee(contexte)
        if (autorisee) refusDefinitif = false
    }

    LaunchedEffect(actif, autorisee, dejaDemandee) {
        if (actif && !autorisee && !dejaDemandee) lanceur.launch(Manifest.permission.CAMERA)
    }

    when {
        autorisee -> FluxCamera(onCode = onCode, actif = actif, modifier = cadre)
        refusDefinitif -> MessageCamera(
            cadre,
            icone = Icons.Filled.Lock,
            message = "La caméra a été refusée. Activez-la dans les réglages Android de l'app pour " +
                "scanner avec la tablette ; la douchette et la recherche restent utilisables.",
            libelleAction = "Ouvrir les réglages",
            onAction = { contexte.ouvrirReglagesApp() },
        )
        else -> MessageCamera(
            cadre,
            icone = Icons.Filled.Lock,
            message = "Autorisez la caméra pour scanner avec la tablette. La douchette et la " +
                "recherche restent utilisables sans.",
            libelleAction = "Autoriser la caméra",
            onAction = { lanceur.launch(Manifest.permission.CAMERA) },
        )
    }
}

@Composable
private fun FluxCamera(onCode: (String) -> Unit, actif: Boolean, modifier: Modifier) {
    val contexte = LocalContext.current
    val cycleDeVie = LocalLifecycleOwner.current
    val onCodeCourant by rememberUpdatedState(onCode)
    val antiRebond = remember { AntiRebondScan() }
    val vue = remember {
        PreviewView(contexte).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            // COMPATIBLE (TextureView) : se clippe aux coins arrondis et suit les animations de
            // navigation, ce que SurfaceView ne fait pas.
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var lampe by remember { mutableStateOf(false) }

    DisposableEffect(cycleDeVie, actif) {
        if (!actif) return@DisposableEffect onDispose { }
        val analyseur = AnalyseurCodeBarres { code ->
            if (antiRebond.accepter(code, SystemClock.elapsedRealtime())) onCodeCourant(code)
        }
        val executeur = Executors.newSingleThreadExecutor()
        val apercu = Preview.Builder().build().also { it.setSurfaceProvider(vue.surfaceProvider) }
        val analyse = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
            .also { it.setAnalyzer(executeur, analyseur) }
        val futur = ProcessCameraProvider.getInstance(contexte)
        var fournisseur: ProcessCameraProvider? = null
        var libere = false
        futur.addListener({
            if (libere) return@addListener
            runCatching {
                val f = futur.get()
                fournisseur = f
                camera = f.bindToLifecycle(cycleDeVie, CameraSelector.DEFAULT_BACK_CAMERA, apercu, analyse)
            }
        }, ContextCompat.getMainExecutor(contexte))

        onDispose {
            libere = true
            runCatching { fournisseur?.unbind(apercu, analyse) }
            camera = null
            lampe = false
            analyse.clearAnalyzer()
            analyseur.fermer()
            executeur.shutdown()
        }
    }

    Box(modifier.background(Color.Black)) {
        AndroidView(factory = { vue }, modifier = Modifier.fillMaxSize())
        val voile = MaterialTheme.colorScheme.scrim.copy(alpha = 0.7f)
        Text(
            text = if (actif) "Visez le code-barres" else "Caméra en pause",
            color = Color.White,
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(8.dp)
                .background(voile, MaterialTheme.shapes.small)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        val cameraLiee = camera
        if (actif && cameraLiee != null && cameraLiee.cameraInfo.hasFlashUnit()) {
            IconToggleButton(
                checked = lampe,
                onCheckedChange = { allumee ->
                    lampe = allumee
                    cameraLiee.cameraControl.enableTorch(allumee)
                },
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .background(voile, CircleShape),
            ) {
                Icon(
                    imageVector = if (lampe) IconesStockCollect.LampeAllumee else IconesStockCollect.LampeEteinte,
                    contentDescription = if (lampe) "Éteindre la lampe" else "Allumer la lampe",
                    tint = Color.White,
                )
            }
        }
    }
}

/** Remplace l'aperçu quand la caméra n'est pas utilisable : pourquoi, et quoi faire. */
@Composable
private fun MessageCamera(
    modifier: Modifier,
    icone: ImageVector,
    message: String,
    libelleAction: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = modifier) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp),
        ) {
            Icon(icone, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(32.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 420.dp),
            )
            if (libelleAction != null && onAction != null) {
                Button(onClick = onAction) { Text(libelleAction) }
            }
        }
    }
}

private fun permissionCameraAccordee(contexte: Context): Boolean =
    ContextCompat.checkSelfPermission(contexte, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

private tailrec fun Context.trouverActivite(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.trouverActivite()
    else -> null
}

private fun Context.ouvrirReglagesApp() {
    val intention = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { startActivity(intention) }
}

@ApercusClairSombre
@Composable
private fun ApercuApercuCamera() {
    StockCollectTheme {
        Surface {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(16.dp)) {
                ApercuCamera(onCode = {}, actif = true, modifier = Modifier.fillMaxWidth().height(140.dp))
                MessageCamera(
                    Modifier.fillMaxWidth().height(180.dp).clip(MaterialTheme.shapes.medium),
                    icone = Icons.Filled.Lock,
                    message = "Autorisez la caméra pour scanner avec la tablette. La douchette et la recherche restent utilisables sans.",
                    libelleAction = "Autoriser la caméra",
                    onAction = {},
                )
            }
        }
    }
}

