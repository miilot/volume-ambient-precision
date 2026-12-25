package com.example.smartambientvolume.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartambientvolume.service.AmbientMode
import com.example.smartambientvolume.service.AmbientUiState
import com.example.smartambientvolume.service.ContentMode

private val background = Color(0xFF0B0D10)
private val card = Color(0xFF151A20)
private val accent = Color(0xFF67E0B5)
private val scheme = darkColorScheme(
    primary = accent,
    background = background,
    surface = card,
    onBackground = Color(0xFFF3F6FA),
    onSurface = Color(0xFFF3F6FA)
)

@Composable
fun VolumeAmbientScreen(
    state: AmbientUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onAmbientMode: (AmbientMode) -> Unit,
    onContentMode: (ContentMode) -> Unit
) {
    MaterialTheme(colorScheme = scheme) {
        Surface(modifier = Modifier.fillMaxSize(), color = background) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            "VOLUME AMBIENT",
                            color = Color.White,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text("ควบคุมระดับเสียงสื่อที่ออกลำโพง", color = Color(0xFF9AA6B8))
                    }
                }
                item {
                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = card)
                    ) {
                        Column(
                            Modifier.padding(20.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Text(
                                state.status,
                                color = if (state.isRunning) accent else Color(0xFFB7C0CC),
                                fontWeight = FontWeight.SemiBold
                            )
                            Row(
                                Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Metric(
                                    "เสียงรอบข้าง",
                                    state.ambientDbFs?.let { String.format("%.1f dBFS", it) } ?: "—"
                                )
                                Metric(
                                    "เสียงสื่อ",
                                    "${state.currentVolume} / ${state.maxVolume}"
                                )
                            }
                            Text(
                                if (state.isPlaybackActive) "ตรวจพบการเล่นเสียง" else "ยังไม่มีเสียงสื่อเล่น",
                                color = Color(0xFF9AA6B8)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                Button(onClick = onStart, enabled = !state.isRunning, modifier = Modifier.weight(1f)) {
                                    Text("เริ่ม")
                                }
                                OutlinedButton(onClick = onStop, enabled = state.isRunning, modifier = Modifier.weight(1f)) {
                                    Text("หยุด")
                                }
                            }
                        }
                    }
                }
                item { SectionTitle("โหมดปรับเสียง") }
                items(AmbientMode.entries) { mode ->
                    FilterChip(
                        selected = state.ambientMode == mode,
                        onClick = { onAmbientMode(mode) },
                        label = { Text(mode.title) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item { SectionTitle("ประเภทเสียง") }
                items(ContentMode.entries) { mode ->
                    FilterChip(
                        selected = state.contentMode == mode,
                        onClick = { onContentMode(mode) },
                        label = { Text(mode.title) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF222A33))
                    ) {
                        Text(
                            "หมายเหตุ: ไมโครโฟนรายงาน dBFS โดยประมาณ ไม่ใช่ dBA ที่ผ่านการสอบเทียบ โหมดปลอดภัยเป็นเพียงเพดานระดับเสียงสื่อ ไม่ใช่การรับรองมาตรฐาน WHO แอปปรับได้เฉพาะ STREAM_MUSIC และหยุดเมื่อพบหูฟังภายนอก",
                            modifier = Modifier.padding(16.dp),
                            color = Color(0xFFCAD2DC),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

@Composable
private fun Metric(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(label, color = Color(0xFF9AA6B8), style = MaterialTheme.typography.labelMedium)
        Text(value, fontFamily = FontFamily.Monospace, fontSize = 23.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
}
