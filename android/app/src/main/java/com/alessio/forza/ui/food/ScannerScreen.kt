package com.alessio.forza.ui.food

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.repo.EAN_RE
import com.alessio.forza.data.repo.LookupResult
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.ErrorBanner
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.InfoBanner
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.MetaText
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.theme.CardShape
import com.alessio.forza.ui.theme.ControlShape
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import android.content.pm.PackageManager
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage

sealed interface ScanState {
    data object Scanning : ScanState
    data class Looking(val ean: String) : ScanState
    data class NotFound(val ean: String) : ScanState
    data class Unavailable(val ean: String) : ScanState
    data object Found : ScanState
}

class ScannerViewModel(private val c: AppContainer) : ViewModel() {
    val state = MutableStateFlow<ScanState>(ScanState.Scanning)

    fun lookup(ean: String) {
        // the camera sees the same code many times per second: one lookup at a time
        if (!EAN_RE.matches(ean) || state.value is ScanState.Looking) return
        state.value = ScanState.Looking(ean)
        viewModelScope.launch {
            state.value = when (val r = c.foods.lookupBarcode(ean)) {
                is LookupResult.Found -> { c.selectedFood.value = r.food; ScanState.Found }
                LookupResult.NotFound -> ScanState.NotFound(ean)
                LookupResult.Unavailable -> ScanState.Unavailable(ean)
            }
        }
    }
    fun reset() { state.value = ScanState.Scanning }
}

@Composable
fun ScannerScreen(nav: NavHostController, date: String, meal: String) {
    val vm = forzaViewModel { ScannerViewModel(it) }
    val state by vm.state.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var denied by rememberSaveable { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        denied = !ok
    }
    LaunchedEffect(Unit) { if (!granted) launcher.launch(Manifest.permission.CAMERA) }
    LaunchedEffect(state) {
        if (state is ScanState.Found) {
            vm.reset()
            // the scanner leaves the back stack: "back" from the portion goes to the search
            nav.navigate(Routes.portion(date, meal)) { popUpTo(Routes.scan(date, meal)) { inclusive = true } }
        }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ForzaTopBar(stringResource(R.string.scan_title), onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            val desc = stringResource(R.string.scan_viewfinder_desc)
            Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(CardShape)
                .border(2.dp, MaterialTheme.colorScheme.outline, CardShape)
                .semantics { contentDescription = desc },
            contentAlignment = Alignment.Center) {
                when {
                    granted && state is ScanState.Scanning -> CameraBarcode(onCode = vm::lookup)
                    granted -> LoadingBox()
                    else -> Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(stringResource(R.string.scan_permission_body), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(stringResource(R.string.scan_permission_cta), { launcher.launch(Manifest.permission.CAMERA) })
                    }
                }
                if (granted && state is ScanState.Scanning) {
                    // the band where the code goes: ML Kit reads the whole frame, the band only guides the hand
                    Box(Modifier.fillMaxWidth(0.8f).height(120.dp).border(3.dp, MaterialTheme.colorScheme.primary, ControlShape))
                }
            }
            Spacer(Modifier.height(12.dp))
            when (val s = state) {
                is ScanState.Looking -> InfoBanner(stringResource(R.string.scan_looking, s.ean))
                is ScanState.NotFound -> {
                    ErrorBanner(stringResource(R.string.scan_not_found, s.ean))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(stringResource(R.string.food_custom_new), { nav.navigate(Routes.customFood(date, meal, s.ean)) },
                            modifier = Modifier.weight(1f))
                        SecondaryButton(stringResource(R.string.scan_again), vm::reset, modifier = Modifier.weight(1f))
                    }
                }
                is ScanState.Unavailable -> {
                    ErrorBanner(stringResource(R.string.scan_unavailable))
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(stringResource(R.string.action_retry), { vm.reset(); vm.lookup(s.ean) }, modifier = Modifier.weight(1f))
                        SecondaryButton(stringResource(R.string.food_custom_new), { nav.navigate(Routes.customFood(date, meal, s.ean)) },
                            modifier = Modifier.weight(1f))
                    }
                }
                else -> Text(stringResource(R.string.scan_hint), style = MaterialTheme.typography.bodyMedium,
                    color = LocalForzaColors.current.muted)
            }
            if (denied) {
                Spacer(Modifier.height(8.dp))
                Text(stringResource(R.string.scan_permission_denied), style = MaterialTheme.typography.bodySmall,
                    color = LocalForzaColors.current.muted)
            }
            Spacer(Modifier.height(16.dp))
            ManualCode(onSubmit = { vm.reset(); vm.lookup(it) })
            MetaText(stringResource(R.string.off_attribution), Modifier.padding(vertical = 16.dp))
        }
    }
}

// For a code the camera can't read (damaged, or no camera at all, yes)
@Composable
private fun ManualCode(onSubmit: (String) -> Unit) {
    var code by rememberSaveable { mutableStateOf("") }
    val ok = EAN_RE.matches(code)
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(code, { v -> if(v.all { it.isDigit() } && v.length <= 14) code = v },
            label = { Text(stringResource(R.string.scan_manual)) }, singleLine = true, shape = ControlShape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        PrimaryButton(stringResource(R.string.action_search), { onSubmit(code) }, enabled = ok)
    }
}

// CameraX preview + ML Kit. The model is inside the APK: it works without updated Play Services
@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraBarcode(onCode: (String) -> Unit) {
    val ctx = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val previewView = remember { PreviewView(ctx).apply { scaleType = PreviewView.ScaleType.FILL_CENTER } }
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torch by remember { mutableStateOf(false) }
    DisposableEffect(owner) {
        val executor = Executors.newSingleThreadExecutor()
        // only food barcodes: fewer formats, faster and fewer false readings
        val scanner = BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_EAN_13, Barcode.FORMAT_EAN_8, Barcode.FORMAT_UPC_A, Barcode.FORMAT_UPC_E)
                .build(),
        )
        val fired = AtomicBoolean(false)
        val future = ProcessCameraProvider.getInstance(ctx)
        future.addListener({
            val provider = future.get()
            val preview = Preview.Builder().build().also { it.surfaceProvider = previewView.surfaceProvider }
            // KEEP_ONLY_LATEST: if ML Kit is slow the old frames are dropped, the preview doesn't lag
            val analysis = ImageAnalysis.Builder().setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST).build()
            analysis.setAnalyzer(executor) { proxy ->
                val media = proxy.image
                if (media == null || fired.get()) { proxy.close(); return@setAnalyzer }
                val img = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
                scanner.process(img)
                    .addOnSuccessListener { codes ->
                        val code = codes.firstNotNullOfOrNull { b -> b.rawValue?.takeIf { EAN_RE.matches(it) } }
                        if (code != null && fired.compareAndSet(false, true)) {
                            ContextCompat.getMainExecutor(ctx).execute { onCode(code) }
                        }
                    }
                    // every frame must be closed, or CameraX stops sending new ones
                    .addOnCompleteListener { proxy.close() }
            }
            try {
                provider.unbindAll()
                camera = provider.bindToLifecycle(owner, CameraSelector.DEFAULT_BACK_CAMERA, preview, analysis)
            } catch (_: Exception) {
                camera = null
            }
        }, ContextCompat.getMainExecutor(ctx))
        onDispose {
            if (future.isDone) runCatching { future.get().unbindAll() }
            scanner.close()
            executor.shutdown()
        }
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView({ previewView }, Modifier.fillMaxSize())
        if (camera?.cameraInfo?.hasFlashUnit() == true) {
            SecondaryButton(stringResource(if (torch) R.string.scan_torch_off else R.string.scan_torch_on),
                { torch = !torch; camera?.cameraControl?.enableTorch(torch) },
                icon = ForzaIcons.Bolt, modifier = Modifier.align(Alignment.BottomCenter).padding(12.dp))
        }
    }
}