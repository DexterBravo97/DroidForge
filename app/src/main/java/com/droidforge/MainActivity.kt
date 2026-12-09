package com.droidforge

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val ForgeGreen = Color(0xFF69E59A)
private val ForgeBackground = Color(0xFF101512)
private val ForgeSurface = Color(0xFF1B241F)
private val ForgeMuted = Color(0xFFB2C0B7)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = ForgeGreen,
                    onPrimary = Color(0xFF062012),
                    background = ForgeBackground,
                    surface = ForgeSurface,
                    onSurface = Color(0xFFEAF3ED),
                    secondary = ForgeMuted
                )
            ) {
                DroidForgeHome()
            }
        }
    }
}

@Composable
private fun DroidForgeHome() {
    val context = LocalContext.current
    var selectedApk by remember { mutableStateOf<Uri?>(null) }
    var selectedApkName by remember { mutableStateOf<String?>(null) }

    val apkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedApk = uri
            selectedApkName = queryDisplayName(context, uri) ?: uri.lastPathSegment ?: "Selected APK"
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = ForgeBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .background(ForgeGreen.copy(alpha = 0.13f), RoundedCornerShape(16.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Android, contentDescription = null, tint = ForgeGreen, modifier = Modifier.size(32.dp))
                }
                Column(modifier = Modifier.padding(start = 13.dp)) {
                    Text("DroidForge", fontSize = 27.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("ANDROID ENGINEERING TOOLKIT", fontSize = 10.sp, color = ForgeMuted, letterSpacing = 1.5.sp)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = ForgeSurface), shape = RoundedCornerShape(22.dp)) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("DECODE. EDIT. REBUILD.", color = ForgeGreen, fontSize = 12.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Text("Your Android APK workspace", color = Color.White, fontSize = 23.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Choose an APK to begin. Decoding, editing and rebuilding engines will be added in upcoming development stages.",
                        color = ForgeMuted,
                        fontSize = 14.sp,
                        lineHeight = 21.sp
                    )
                    Button(
                        onClick = { apkPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream")) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeGreen, contentColor = Color(0xFF062012))
                    ) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null)
                        Text("  Select APK file", fontWeight = FontWeight.Bold)
                    }
                    if (selectedApk != null) {
                        Text("Selected: ${selectedApkName ?: "APK file"}", color = ForgeGreen, fontSize = 12.sp)
                    }
                }
            }

            Text("WORKSPACE", color = ForgeMuted, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.4.sp)
            FeatureCard(Icons.Filled.Archive, "APK Decoder", "Decode APK resources and manifest", "Planned")
            FeatureCard(Icons.Filled.Code, "Code & Resource Editor", "Inspect XML, Smali and resource files", "Planned")
            FeatureCard(Icons.Filled.Construction, "APK Builder", "Rebuild and prepare modified APKs", "Planned")
            FeatureCard(Icons.Filled.Security, "APK Signer", "Sign and verify your output APK", "Planned")

            Card(colors = CardDefaults.cardColors(containerColor = ForgeSurface), shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Info, contentDescription = null, tint = ForgeGreen)
                        Text("  About the developer", color = Color.White, fontWeight = FontWeight.Bold)
                    }
                    Text("Sheheran Nazar", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text("Sri Lankan Android Developer", color = ForgeMuted, fontSize = 13.sp)
                    Text("Have an idea for an Android app? Get in touch.", color = ForgeMuted, fontSize = 13.sp)
                    OutlinedButton(
                        onClick = { openLink(context, "https://www.facebook.com/share/1EP5SnaXpD/") },
                        modifier = Modifier.fillMaxWidth()
                    ) { Text("Contact on Facebook") }
                    Button(
                        onClick = { openLink(context, "https://wa.me/94717071807") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = ForgeGreen, contentColor = Color(0xFF062012))
                    ) { Text("WhatsApp: +94 71 707 1807", fontWeight = FontWeight.Bold) }
                }
            }

            Divider(color = Color(0xFF2A382F))
            Text(
                "DroidForge 0.1.0 · Built by Sheheran Nazar",
                modifier = Modifier.fillMaxWidth(),
                color = ForgeMuted,
                fontSize = 11.sp,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun FeatureCard(icon: ImageVector, title: String, description: String, status: String) {
    Card(colors = CardDefaults.cardColors(containerColor = ForgeSurface), shape = RoundedCornerShape(16.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = ForgeGreen, modifier = Modifier.size(27.dp))
            Column(modifier = Modifier.weight(1f).padding(horizontal = 13.dp)) {
                Text(title, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                Text(description, color = ForgeMuted, fontSize = 12.sp)
            }
            Text(status, color = ForgeGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

private fun queryDisplayName(context: android.content.Context, uri: Uri): String? {
    return context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }
}

private fun openLink(context: android.content.Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    runCatching { context.startActivity(intent) }
}
