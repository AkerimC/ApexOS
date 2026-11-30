package com.krm.apexos.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

private data class TutorialStep(
    val icon: ImageVector,
    val accent: Color,
    val title: String,
    val subtitle: String,
    val bullets: List<String>
)

private val TUTORIAL_STEPS = listOf(
    TutorialStep(
        icon = Icons.Default.Star,
        accent = Color(0xFF3B82F6),
        title = "ApexOS'a Hoş Geldin",
        subtitle = "Spor, Esnek Takvim, Odak (DND) & YDS",
        bullets = listOf(
            "Tamamen çevrimdışı çalışır; internet gerektirmez ve tüm veriler sadece telefonunda tutulur.",
            "Başlangıçta hiçbir sabit ders veya spor programı yüklü değildir — her şeyi kendi düzenine göre birkaç dokunuşla kurabilirsin."
        )
    ),
    TutorialStep(
        icon = Icons.Default.DateRange,
        accent = Color(0xFF10B981),
        title = "1. Esnek Takvim & Rutin",
        subtitle = "Günlük • Haftalık • Aylık Planlama",
        bullets = listOf(
            "Katı dakika alarmları yerine '+ Ekle' butonuyla esnek zaman pencereleri (Tek Gün veya Her Hafta tekrarlı) oluştur.",
            "Antrenman pencerelerini doğrudan istediğin spor gününe bağla; su, protein ve kreatin takibini tek dokunuşla işaretle."
        )
    ),
    TutorialStep(
        icon = Icons.Default.PlayArrow,
        accent = Color(0xFFEF4444),
        title = "2. 1.049+ Hareket, Anatomi & Özel GIF",
        subtitle = "Gerçek Animasyonlar + Etkileşimli Kas Modeli",
        bullets = listOf(
            "'Spor → Günler' ile kendi günlerini (Örn. Push/Pull/Legs veya Tam Vücut) yarat.",
            "'Kütüphane' ile 1.049+ hareket arasından Türkçe/İngilizce veya kas/ekipman filtresiyle arama yap ve gününe ekle.",
            "'Özel GIF Ekle' ile telefondan veya URL'den kendi GIF'ini yükleyip ön/arka vücut haritası üzerinden çalışan kasları seç."
        )
    ),
    TutorialStep(
        icon = Icons.Default.Lock,
        accent = Color(0xFFF59E0B),
        title = "3. Odak Kalkanı & Gerçek DND",
        subtitle = "Tek Tıkla Rahatsız Etme Modu",
        bullets = listOf(
            "Çalışma veya ders sırasında sayacı başlatınca Android sistem DND (Rahatsız Etme) modunu otomatik etkinleştirir.",
            "Süre dolduğunda veya durdurduğunda telefonun sesi otomatik olarak normale döner; istersen ders/spor alarmları da kurabilirsin."
        )
    ),
    TutorialStep(
        icon = Icons.Default.Info,
        accent = Color(0xFF8B5CF6),
        title = "4. YDS Çalışma & Çevrimdışı Yedek",
        subtitle = "SM-2 Kartlar • 60 Okuma Parçası • JSON Yedek",
        bullets = listOf(
            "SM-2 aralıklı tekrar kelime kartları ve 60 çevrimdışı İngilizce akademik okuma parçasıyla pratik yap.",
            "'Plan' sekmesinden kendi haftalık çalışma hedeflerini ekle; verilerini JSON olarak dışa/içe aktar. Bu rehbere istediğin zaman üstteki 'Rehber' butonundan ulaşabilirsin."
        )
    )
)

@Composable
fun OnboardingTutorialDialog(
    onFinish: () -> Unit
) {
    var stepIdx by remember { mutableIntStateOf(0) }
    val step = TUTORIAL_STEPS[stepIdx]

    Dialog(
        onDismissRequest = onFinish,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp)
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = step.accent.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = "Hızlı Rehber • ${stepIdx + 1} / ${TUTORIAL_STEPS.size}",
                            style = MaterialTheme.typography.labelMedium,
                            color = step.accent,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onFinish) { Text("Atla") }
                        IconButton(onClick = onFinish) {
                            Icon(Icons.Default.Close, contentDescription = "Kapat")
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = step.accent.copy(alpha = 0.18f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = step.icon,
                                contentDescription = null,
                                tint = step.accent,
                                modifier = Modifier.size(26.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(step.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                        Text(step.subtitle, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        step.bullets.forEach { bullet ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("•", color = step.accent, fontWeight = FontWeight.Bold)
                                Text(bullet, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }

                // Progress dots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TUTORIAL_STEPS.indices.forEach { i ->
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 4.dp)
                                .size(if (i == stepIdx) 10.dp else 7.dp)
                                .background(
                                    color = if (i == stepIdx) step.accent else MaterialTheme.colorScheme.outlineVariant,
                                    shape = CircleShape
                                )
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (stepIdx > 0) {
                        OutlinedButton(
                            onClick = { stepIdx -= 1 },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("← Geri")
                        }
                    }
                    Button(
                        onClick = {
                            if (stepIdx < TUTORIAL_STEPS.lastIndex) {
                                stepIdx += 1
                            } else {
                                onFinish()
                            }
                        },
                        modifier = Modifier.weight(1.4f)
                    ) {
                        Text(if (stepIdx < TUTORIAL_STEPS.lastIndex) "İleri →" else "Başla!")
                    }
                }
            }
        }
    }
}
