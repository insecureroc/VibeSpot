package com.vibespot.music.ui.screens

import android.webkit.WebStorage
import android.webkit.WebView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vibespot.music.BuildConfig
import com.vibespot.music.player.VibeSpotViewModel
import com.vibespot.music.ui.theme.SpotifyBlack
import com.vibespot.music.ui.theme.SpotifyCard
import com.vibespot.music.ui.theme.SpotifyCardElevated
import com.vibespot.music.ui.theme.SpotifyGreen
import com.vibespot.music.ui.theme.SpotifyTextPrimary
import com.vibespot.music.ui.theme.SpotifyTextSecondary

@Composable
fun SettingsScreen(
    vm: VibeSpotViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val autoplay by vm.autoplayEnabled.collectAsState()
    val enableAudius by vm.enableAudius.collectAsState()
    val enableArchive by vm.enableArchive.collectAsState()
    val enableItunes by vm.enableItunes.collectAsState()
    val lampaUrl by vm.lampaUrl.collectAsState()
    val updateStatus by vm.updateStatusMessage.collectAsState()
    val availableUpdate by vm.availableUpdate.collectAsState()

    var urlDraft by remember(lampaUrl) { mutableStateOf(lampaUrl) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotifyBlack)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = SpotifyTextPrimary)
            }
            Text(
                text = "Настройки",
                color = SpotifyTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 140.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Playback
            item {
                SettingsCard(title = "Воспроизведение (Spotify)") {
                    SettingSwitchRow(
                        title = "Autoplay (бесконечный поток)",
                        subtitle = "Автоматически включать похожие треки, когда очередь заканчивается",
                        checked = autoplay,
                        onCheckedChange = { vm.setAutoplayEnabled(it) }
                    )
                }
            }

            // Silent multi-source music search
            item {
                SettingsCard(title = "Источники музыки (тихий авто-перебор)") {
                    SettingSwitchRow(
                        title = "Audius (320 kbps)",
                        subtitle = "Основной открытый каталог полных треков",
                        checked = enableAudius,
                        onCheckedChange = { vm.setSearchSource(audius = it) }
                    )
                    Spacer(Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "Internet Archive Audio",
                        subtitle = "Тихий резерв #1, если в Audius мало совпадений",
                        checked = enableArchive,
                        onCheckedChange = { vm.setSearchSource(archive = it) }
                    )
                    Spacer(Modifier.height(8.dp))
                    SettingSwitchRow(
                        title = "iTunes Catalog Fallback",
                        subtitle = "Тихий резерв #2 (превью + HD обложки)",
                        checked = enableItunes,
                        onCheckedChange = { vm.setSearchSource(itunes = it) }
                    )
                }
            }

            // Lampa Movies settings
            item {
                SettingsCard(title = "Вкладка Кино (Lampa)") {
                    Text(
                        text = "Адрес встроенной Lampa (свои плагины добавляй прямо внутри Lampa → Настройки → Расширения):",
                        color = SpotifyTextSecondary,
                        fontSize = 12.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(
                        value = urlDraft,
                        onValueChange = { urlDraft = it },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = SpotifyCardElevated,
                            unfocusedContainerColor = SpotifyCardElevated,
                            focusedBorderColor = SpotifyGreen,
                            unfocusedBorderColor = Color.Transparent,
                            focusedTextColor = SpotifyTextPrimary,
                            unfocusedTextColor = SpotifyTextPrimary
                        ),
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { vm.setLampaUrl(urlDraft) },
                            colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text("Сохранить URL", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        }
                        Button(
                            onClick = {
                                runCatching {
                                    WebStorage.getInstance().deleteAllData()
                                    WebView(context).clearCache(true)
                                }
                                vm.showToast("Кэш Lampa очищен")
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SpotifyCardElevated, contentColor = SpotifyTextPrimary),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text("Очистить кэш", fontSize = 13.sp)
                        }
                    }
                }
            }

            // Data management
            item {
                SettingsCard(title = "Память и FX") {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { vm.clearRecents() },
                            colors = ButtonDefaults.buttonColors(containerColor = SpotifyCardElevated, contentColor = SpotifyTextPrimary),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Icon(Icons.Default.DeleteSweep, contentDescription = null, tint = SpotifyGreen)
                            Spacer(Modifier.width(6.dp))
                            Text("Очистить историю", fontSize = 12.sp)
                        }
                        Button(
                            onClick = { vm.clearAllFx() },
                            colors = ButtonDefaults.buttonColors(containerColor = SpotifyCardElevated, contentColor = SpotifyTextPrimary),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text("Сбросить FX", fontSize = 12.sp)
                        }
                    }
                }
            }

            // Updates & About
            item {
                SettingsCard(title = "Обновления и о приложении") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.SystemUpdate, contentDescription = null, tint = SpotifyGreen)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "VibeSpot v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                                color = SpotifyTextPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                            Text(
                                text = updateStatus ?: "Репозиторий: ${BuildConfig.GITHUB_OWNER}/${BuildConfig.GITHUB_REPO}",
                                color = SpotifyTextSecondary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = { vm.checkForUpdates(silent = false) },
                            colors = ButtonDefaults.buttonColors(containerColor = SpotifyCardElevated, contentColor = SpotifyTextPrimary),
                            shape = RoundedCornerShape(20.dp)
                        ) {
                            Text("Проверить сейчас", fontSize = 13.sp)
                        }
                        if (availableUpdate != null) {
                            Button(
                                onClick = { vm.startUpdateDownloadAndInstall() },
                                colors = ButtonDefaults.buttonColors(containerColor = SpotifyGreen, contentColor = Color.Black),
                                shape = RoundedCornerShape(20.dp)
                            ) {
                                Text("Обновить до ${availableUpdate!!.tagName}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(SpotifyCard)
            .padding(16.dp)
    ) {
        Text(
            text = title,
            color = SpotifyGreen,
            fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(10.dp))
        content()
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, color = SpotifyTextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(subtitle, color = SpotifyTextSecondary, fontSize = 12.sp)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = Color.Black, checkedTrackColor = SpotifyGreen)
        )
    }
}
