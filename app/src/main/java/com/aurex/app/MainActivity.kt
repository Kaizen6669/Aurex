package com.aurex.app

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.lifecycleScope
import com.aurex.app.apk.ApkInspectionRepository
import com.aurex.app.apk.ApkSelectionResult
import com.aurex.patcher.compat.CompatibilityRejection
import com.aurex.patcher.compat.CompatibilityResult
import kotlinx.coroutines.launch

private val AurexColors = darkColorScheme(
    primary = Color(0xFF9B8CFF),
    secondary = Color(0xFFB9AEFF),
    background = Color(0xFF101014),
    surface = Color(0xFF19191F),
    onPrimary = Color(0xFF171323),
    onBackground = Color(0xFFF4F1FF),
    onSurface = Color(0xFFF4F1FF)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repository = ApkInspectionRepository(applicationContext)
        setContent {
            MaterialTheme(colorScheme = AurexColors) {
                AurexHome(
                    onInspect = { uri, onResult ->
                        lifecycleScope.launch {
                            onResult(null)
                            onResult(repository.inspect(uri))
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun AurexHome(
    onInspect: (Uri, (ApkSelectionResult?) -> Unit) -> Unit,
) {
    var inspection by remember { mutableStateOf<ApkSelectionResult?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            isLoading = true
            onInspect(uri) { result ->
                if (result != null) {
                    inspection = result
                    isLoading = false
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = "AUREX",
                color = MaterialTheme.colorScheme.primary,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 5.sp
            )
            Text(
                text = "Your Playback.\nYour Rules.",
                modifier = Modifier.padding(top = 14.dp),
                color = MaterialTheme.colorScheme.onBackground,
                fontSize = 32.sp,
                lineHeight = 38.sp,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = "Select an APK to inspect its structure and package version before any patching is attempted.",
                modifier = Modifier.padding(top = 14.dp, bottom = 20.dp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f),
                fontSize = 14.sp,
                lineHeight = 21.sp
            )
            Button(
                onClick = {
                    inspection = null
                    launcher.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream"))
                },
                enabled = !isLoading,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Select APK")
            }

            if (isLoading) {
                Spacer(Modifier.height(20.dp))
                CircularProgressIndicator()
                Text("Inspecting APK…", modifier = Modifier.padding(top = 10.dp))
            }

            inspection?.let { result ->
                Spacer(Modifier.height(20.dp))
                when (result) {
                    is ApkSelectionResult.Failed -> {
                        ResultCard(title = "Inspection failed", body = result.message)
                    }
                    is ApkSelectionResult.Inspected -> {
                        val metadata = result.metadata
                        ResultCard(
                            title = "APK inspected",
                            body = buildString {
                                appendLine("Package: ${metadata.packageName}")
                                appendLine("Version: ${metadata.versionName} (${metadata.versionCode})")
                                appendLine("Min SDK: ${metadata.minSdkVersion ?: "Unknown"}")
                                appendLine("Target SDK: ${metadata.targetSdkVersion ?: "Unknown"}")
                                append("Archive entries: ${result.archiveEntryCount}")
                            }
                        )
                        Spacer(Modifier.height(12.dp))
                        when (val compatibility = result.compatibility) {
                            is CompatibilityResult.Supported -> {
                                ResultCard(
                                    title = "Compatibility approved",
                                    body = "This exact YouTube build is on the configured allowlist."
                                )
                            }
                            is CompatibilityResult.Rejected -> {
                                val message = when (compatibility.reason) {
                                    CompatibilityRejection.WRONG_PACKAGE ->
                                        "This is not the official YouTube package."
                                    CompatibilityRejection.INVALID_VERSION_METADATA ->
                                        "The APK has incomplete version metadata."
                                    CompatibilityRejection.UNSUPPORTED_VERSION ->
                                        "This YouTube version has not been approved or tested by Aurex."
                                }
                                ResultCard(title = "Not supported yet", body = message)
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            Text(
                text = "Aurex currently performs read-only inspection. APK patching, ad blocking, and installation are not implemented.",
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.58f),
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

@Composable
private fun ResultCard(title: String, body: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary)
            Text(
                body,
                modifier = Modifier.padding(top = 8.dp),
                color = MaterialTheme.colorScheme.onSurface,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
    }
}
