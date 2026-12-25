package com.jhsoft.avataragent.ui

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhsoft.avataragent.R
import com.jhsoft.avataragent.agent.AvatarCatalog
import com.jhsoft.avataragent.agent.AvatarCharacter
import com.jhsoft.avataragent.agent.CompanionMode

@Composable
fun SetupWizardScreen(
    initialCharacter: AvatarCharacter,
    initialMode: CompanionMode,
    initialApiKey: String,
    onComplete: (AvatarCharacter, CompanionMode, String, String) -> Unit
) {
    val context = LocalContext.current
    var step by remember { mutableIntStateOf(1) }
    var selectedCharacter by remember { mutableStateOf(initialCharacter) }
    var selectedMode by remember { mutableStateOf(initialMode) }
    var apiKey by remember { mutableStateOf(initialApiKey) }
    var languageTag by remember { mutableStateOf("bn-BD") }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050811))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(
                painter = painterResource(id = R.drawable.splash_character),
                contentDescription = "Jemi",
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .border(2.dp, Color(0xFF38BDF8), CircleShape)
            )
            Column {
                Text("Jemi Setup ($step/3)", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                Text("আপনার ৩ডি পারসোনাল এআই কম্প্যানিয়ন সেটআপ করুন", color = Color(0xFF94A3B8), fontSize = 12.sp)
            }
        }

        LinearProgressIndicator(progress = { step / 3f }, modifier = Modifier.fillMaxWidth())

        when (step) {
            1 -> {
                Text("১. ক্যারেক্টার ও কথা বলার মোড বেছে নিন", color = Color.White, fontWeight = FontWeight.SemiBold)
                // Setup only offers MAIN + SECOND; EXPERIMENTAL characters are
                // downloaded later from Settings > Character.
                AvatarCatalog.characters
                    .filter { it.category != com.jhsoft.avataragent.agent.CharacterCategory.EXPERIMENTAL }
                    .forEach { charItem ->
                    val isSelected = charItem.id == selectedCharacter.id
                    Card(
                        onClick = { selectedCharacter = charItem },
                        colors = CardDefaults.cardColors(containerColor = if (isSelected) Color(0xFF0284C7) else Color(0xFF1E293B)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text("${charItem.displayName} (${charItem.format.name})", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(charItem.roleTitle, color = Color(0xFFCBD5E1), fontSize = 12.sp)
                        }
                    }
                }
                Text("পারসোনালিটি মোড:", color = Color.White, fontWeight = FontWeight.SemiBold)
                CompanionMode.entries.forEach { mode ->
                    FilterChip(
                        selected = mode == selectedMode,
                        onClick = { selectedMode = mode },
                        label = { Text(mode.labelBn) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
            2 -> {
                Text("২. Gemini API Key ও ভাষা সেট করুন", color = Color.White, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it },
                    label = { Text("Gemini API Key (পরে Settings থেকেও দিতে পারবেন)") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = languageTag == "bn-BD",
                        onClick = { languageTag = "bn-BD" },
                        label = { Text("বাংলা (Primary)") }
                    )
                    FilterChip(
                        selected = languageTag == "en-US",
                        onClick = { languageTag = "en-US" },
                        label = { Text("English") }
                    )
                }
            }
            3 -> {
                Text("৩. পাওয়ার এজেন্ট পারমিশন দিন", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("ভয়েস, ক্যামেরা, কন্ট্যাক্টস ও ফ্লোটিং অবতারের জন্য নিচের পারমিশনগুলো দিন:", color = Color(0xFF94A3B8), fontSize = 12.sp)

                Button(
                    onClick = {
                        permLauncher.launch(
                            arrayOf(
                                Manifest.permission.RECORD_AUDIO,
                                Manifest.permission.CAMERA,
                                Manifest.permission.READ_CONTACTS
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Mic, Camera & Contacts পারমিশন দিন")
                }

                OutlinedButton(
                    onClick = {
                        context.startActivity(
                            Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Floating Avatar Overlay পারমিশন") }

                OutlinedButton(
                    onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Notification Access (মেসেজ পড়ার জন্য)") }

                OutlinedButton(
                    onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Accessibility (স্ক্রিন অটোমেশনের জন্য)") }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            if (step > 1) {
                OutlinedButton(onClick = { step-- }, modifier = Modifier.weight(1f)) {
                    Text("Back")
                }
            }
            Button(
                onClick = {
                    if (step < 3) step++
                    else onComplete(selectedCharacter, selectedMode, apiKey.trim(), languageTag)
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (step < 3) "Next" else "Start Jemi")
            }
        }
    }
}
