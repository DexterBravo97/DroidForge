package com.droidforge

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidforge.decoder.ApkDecodeOptions

private val DecodeGreen = Color(0xFF69E59A)
private val DecodeMuted = Color(0xFFB2C0B7)
private val DecodeSurface = Color(0xFF1B241F)

@Composable
fun DecompileOptionsDialog(
    initialOptions: ApkDecodeOptions,
    onDismiss: () -> Unit,
    onConfirm: (ApkDecodeOptions) -> Unit
) {
    var resources by remember { mutableStateOf(initialOptions.decompileResources) }
    var classesDex by remember { mutableStateOf(initialOptions.decompileClassesDex) }
    var allDex by remember { mutableStateOf(initialOptions.decompileAllDex) }
    var noMedia by remember { mutableStateOf(initialOptions.createNoMedia) }
    var additionalXml by remember { mutableStateOf(initialOptions.decodeAdditionalXml) }
    var useBuiltInFramework by remember { mutableStateOf(initialOptions.useBuiltInFramework) }
    var additionalMenu by remember { mutableStateOf(false) }
    var frameworkMenu by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DecodeSurface,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text("APK DECOMPILATION", color = Color.White, fontWeight = FontWeight.Bold)
                Text("Choose what DroidForge should process", color = DecodeMuted, fontSize = 11.sp)
            }
        },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                DecodeCheckRow("Decompile resources", "Decode AndroidManifest.xml and res/*.xml", resources) { resources = it }
                DecodeCheckRow("Decompile classes*.dex", "Disassemble root classes.dex and classes2.dex…", classesDex) { classesDex = it }
                DecodeCheckRow("Decompile all *.dex", "Also include DEX files in nested folders and assets", allDex) { allDex = it }
                DecodeCheckRow("Create the .nomedia file", "Keep extracted media out of gallery indexing", noMedia) { noMedia = it }

                Spacer(Modifier.height(8.dp))
                Divider(color = Color(0xFF35443A))
                Text("FRAMEWORK", color = DecodeMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Box {
                    OutlinedButton(onClick = { frameworkMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (useBuiltInFramework) "Built-in DroidForge decoder" else "None · preserve compiled XML",
                            color = DecodeGreen,
                            modifier = Modifier.weight(1f)
                        )
                        Text("▾", color = DecodeGreen)
                    }
                    DropdownMenu(expanded = frameworkMenu, onDismissRequest = { frameworkMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Built-in DroidForge decoder") },
                            onClick = { useBuiltInFramework = true; frameworkMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("None · preserve compiled XML") },
                            onClick = { useBuiltInFramework = false; frameworkMenu = false }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("ADDITIONAL RESOURCES", color = DecodeMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Box {
                    OutlinedButton(onClick = { additionalMenu = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            if (additionalXml) "Decode all XML files in APK" else "Standard Android resources",
                            color = DecodeGreen,
                            modifier = Modifier.weight(1f)
                        )
                        Text("▾", color = DecodeGreen)
                    }
                    DropdownMenu(expanded = additionalMenu, onDismissRequest = { additionalMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("Standard Android resources") },
                            onClick = { additionalXml = false; additionalMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("All XML files in APK") },
                            onClick = { additionalXml = true; additionalMenu = false }
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))
                Text("OUTPUT DIRECTORY", color = DecodeMuted, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                Text("Main project directory · Private app storage", color = Color.White, fontSize = 12.sp)
                Text(
                    "The original APK and original compiled XML are preserved in the private project backup. DEX processing runs in the background.",
                    color = DecodeMuted,
                    fontSize = 10.sp,
                    lineHeight = 15.sp
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        ApkDecodeOptions(
                            decompileResources = resources,
                            decompileClassesDex = classesDex,
                            decompileAllDex = allDex,
                            createNoMedia = noMedia,
                            decodeAdditionalXml = additionalXml,
                            useBuiltInFramework = useBuiltInFramework
                        )
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = DecodeGreen, contentColor = Color(0xFF062012))
            ) { Text("DECOMPILE", fontWeight = FontWeight.Bold) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("CANCEL", color = DecodeGreen) }
        }
    )
}

@Composable
private fun DecodeCheckRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        Modifier.fillMaxWidth().padding(vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(checked = checked, onCheckedChange = onCheckedChange)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
            Text(title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(description, color = DecodeMuted, fontSize = 9.sp, lineHeight = 12.sp)
        }
    }
}
