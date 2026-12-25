package com.jhsoft.avataragent.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.jhsoft.avataragent.agent.AvatarCatalog
import com.jhsoft.avataragent.agent.AvatarCharacter
import com.jhsoft.avataragent.agent.ModelPackManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private fun formatMb(bytes: Long): String = "%.1f MB".format(bytes / 1_048_576.0)

/**
 * First-run gate: the base APK ships only Juanita. Every other character is
 * downloaded once here (resumable, verified), then the regular setup wizard
 * continues. After this the app works fully offline.
 */
@Composable
fun ModelPacksScreen(
    packManager: ModelPackManager,
    onComplete: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }
    var doneIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var progress by remember { mutableStateOf<Map<String, Float>>(emptyMap()) }
    var errorText by remember { mutableStateOf<String?>(null) }

    // Setup phase: only the SECOND character (Neela) is downloaded here.
    val packCharacters = AvatarCatalog.characters.filter { it.category == com.jhsoft.avataragent.agent.CharacterCategory.SECOND }
    val missing = packCharacters.filter { it.id !in doneIds && !packManager.isDownloaded(it) }
    val missingBytes = missing.sumOf { it.pack?.sizeBytes ?: 0L }
    val allDone = missing.isEmpty() && !downloading

    fun startDownload() {
        if (downloading) return
        downloading = true
        errorText = null
        scope.launch(Dispatchers.IO) {
            var failed: AvatarCharacter? = null
            for (character in packCharacters) {
                if (packManager.isDownloaded(character)) {
                    withContext(Dispatchers.Main) { doneIds = doneIds + character.id }
                    continue
                }
                val ok = packManager.download(character) { p ->
                    progress = progress + (character.id to p)
                }
                withContext(Dispatchers.Main) {
                    if (ok) {
                        doneIds = doneIds + character.id
                        progress = progress - character.id
                    }
                }
                if (!ok) { failed = character; break }
            }
            withContext(Dispatchers.Main) {
                downloading = false
                if (failed != null) {
                    errorText = "${failed.displayName} download হয়নি — ইন্টারনেট চেক করে আবার চেষ্টা করুন।"
                } else {
                    onComplete()
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050811))
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0284C7)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.Download, contentDescription = null, tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Column {
                Text("Jemi Character Packs", style = MaterialTheme.typography.titleLarge, color = Color.White, fontWeight = FontWeight.Bold)
                Text("প্রথমবারের জন্য ক্যারেক্টার মডেলগুলো ডাউনলোড হচ্ছে", color = Color(0xFF94A3B8), fontSize = 12.sp)
            }
        }

        Text(
            "Jemi (মূল ক্যারেক্টার) অ্যাপের ভেতরেই আছে। এখন শুধু Neela-র pack download হচ্ছে — " +
                "বাকি Experimental ক্যারেক্টারগুলো পরে Settings থেকে নেওয়া যাবে। একবার download হলে ইন্টারনেট ছাড়াই চলবে। Wi-Fi ব্যবহার করা ভালো।",
            color = Color(0xFFCBD5E1),
            fontSize = 13.sp
        )

        // Bundled main character (already inside the APK)
        val mainCharacter = AvatarCatalog.characters.first()
        Card(
            colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(mainCharacter.displayName, fontWeight = FontWeight.Bold, color = Color.White)
                    Text("মূল ক্যারেক্টার • অ্যাপের ভেতরেই আছে", style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                }
                Icon(Icons.Default.CheckCircle, contentDescription = "Included", tint = Color(0xFF4ADE80))
            }
        }

        packCharacters.forEach { character: AvatarCharacter ->
            val isDone = character.id in doneIds || packManager.isDownloaded(character)
            val p = progress[character.id]
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(character.displayName, fontWeight = FontWeight.Bold, color = Color.White)
                            Text(character.roleTitle, style = MaterialTheme.typography.bodySmall, color = Color(0xFF94A3B8))
                        }
                        if (isDone) {
                            Icon(Icons.Default.CheckCircle, contentDescription = "Downloaded", tint = Color(0xFF4ADE80))
                            Text(" ${formatMb(character.pack?.sizeBytes ?: 0L)}", color = Color(0xFF94A3B8), fontSize = 12.sp)
                        } else {
                            Text(formatMb(character.pack?.sizeBytes ?: 0L), color = Color(0xFF94A3B8), fontSize = 12.sp)
                        }
                    }
                    if (!isDone && p != null) {
                        LinearProgressIndicator(
                            progress = { p },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = Color(0xFF38BDF8),
                            trackColor = Color(0xFF334155)
                        )
                        Text("%.0f%%".format(p * 100), color = Color(0xFF94A3B8), fontSize = 11.sp)
                    }
                }
            }
        }

        if (errorText != null) {
            Text(errorText!!, color = Color(0xFFF87171), fontSize = 13.sp)
        }

        Button(
            onClick = { if (allDone) onComplete() else startDownload() },
            enabled = !downloading,
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7))
        ) {
            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                when {
                    downloading -> "Download হচ্ছে…"
                    allDone -> "সেটআপে যান"
                    errorText != null -> "আবার চেষ্টা করুন"
                    else -> "সব Pack Download করুন (${formatMb(missingBytes)})"
                },
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Text(
            "Jemi আগে থেকেই অ্যাপে আছে। Neela download শেষ হলেই সেটআপে যাওয়া যাবে।",
            color = Color(0xFF64748B),
            fontSize = 11.sp
        )
    }
}
