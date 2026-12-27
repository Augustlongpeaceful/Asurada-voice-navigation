package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.AltRoute
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.BroadcastDensity
import com.example.model.TrafficLightPhase
import com.example.model.TtsStatus
import com.example.model.VoiceCategory
import com.example.model.VoicePersona
import com.example.model.VoiceSettings
import com.example.tts.VoicePromptFormatter
import com.example.ui.components.EqualizerWaveform
import com.example.ui.theme.NavPrimaryBlue
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TabularNumericStyle

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceStudioScreen(
    settings: VoiceSettings,
    ttsStatus: TtsStatus,
    onSelectPersona: (VoicePersona) -> Unit,
    onSpeechRateChange: (Float) -> Unit,
    onSpeechPitchChange: (Float) -> Unit,
    onToggleTrafficLightVoice: (Boolean) -> Unit,
    onSelectWarnSeconds: (Int) -> Unit,
    onToggleGreenGo: (Boolean) -> Unit,
    onToggleLaneVoice: (Boolean) -> Unit,
    onToggleAdvancePreview: (Boolean) -> Unit,
    onSelectAdvanceDistance: (Int) -> Unit,
    onToggleCameraAlert: (Boolean) -> Unit,
    onToggleChime: (Boolean) -> Unit,
    onSelectBroadcastDensity: (BroadcastDensity) -> Unit = {},
    onSelectMinBroadcastInterval: (Int) -> Unit = {},
    onPreviewSpeech: (String, VoiceCategory) -> Unit,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    if (onBack != null) {
        BackHandler { onBack() }
    }

    // Interactive custom phrase builder state
    var builderLight by remember { mutableStateOf(TrafficLightPhase.RED) }
    var builderSeconds by remember { mutableIntStateOf(12) }
    var builderSide by remember { mutableStateOf("靠右侧") }
    var builderLanes by remember { mutableStateOf("第3、4车道") }
    var builderAction by remember { mutableStateOf("右转") }

    val composedPreview = remember(builderLight, builderSeconds, builderSide, builderLanes, builderAction) {
        VoicePromptFormatter.formatCustomPhrase(
            lightPhase = builderLight,
            seconds = builderSeconds,
            side = builderSide,
            lanes = builderLanes,
            action = builderAction,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.statusBars),
        contentAlignment = Alignment.TopCenter,
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (onBack != null) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("voice_studio_back_button"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "返回设置",
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "语音播报设置",
                            style = if (onBack != null) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.headlineMedium
                            },
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "播报风格、红绿灯/变道开关、语速音调与组合试听",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // TTS Engine Status Hero Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(Color(0xFF0A2558), Color(0xFF0D4E45))
                                )
                            )
                            .padding(18.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(44.dp)
                                            .clip(CircleShape)
                                            .background(Color.White.copy(alpha = 0.14f)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        if (ttsStatus.isSpeaking) {
                                            EqualizerWaveform(active = true, color = Color(0xFF22D3EE))
                                        } else {
                                            Icon(
                                                imageVector = Icons.Rounded.RecordVoiceOver,
                                                contentDescription = null,
                                                tint = Color(0xFF22D3EE),
                                                modifier = Modifier.size(24.dp),
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = if (ttsStatus.hasChineseVoice) {
                                                "中文语音引擎已就绪"
                                            } else if (ttsStatus.isReady) {
                                                "语音引擎就绪（建议安装中文语音包）"
                                            } else {
                                                "语音字幕演示模式"
                                            },
                                            style = MaterialTheme.typography.titleSmall,
                                            color = Color.White,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = "当前语音包：${settings.voicePack.label}（${settings.voicePack.badge}） · ${ttsStatus.engineName}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = Color.White.copy(alpha = 0.78f),
                                        )
                                    }
                                }
                            }

                            if (ttsStatus.currentSubtitle.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = Color.White.copy(alpha = 0.12f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = "“${ttsStatus.currentSubtitle}”",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFFE0F2FE),
                                        modifier = Modifier.padding(10.dp),
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(
                                    onClick = {
                                        onPreviewSpeech(
                                            "前方 Vredenburg 路口红灯还剩10秒，请靠右侧第3、4车道排队等待，绿灯亮后右转进入 Catharijnesingel。",
                                            VoiceCategory.TRAFFIC_LIGHT,
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color(0xFF22D3EE),
                                        contentColor = Color(0xFF062134),
                                    ),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.testTag("hero_voice_preview_button"),
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("试听完整组合播报", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }

            // Persona Selector
            item {
                SectionHeader(title = "播报风格", icon = Icons.Rounded.GraphicEq)
            }
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    VoicePersona.entries.forEach { persona ->
                        val selected = settings.persona == persona
                        Surface(
                            onClick = { onSelectPersona(persona) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(
                                if (selected) 2.dp else 1.dp,
                                if (selected) NavPrimaryBlue else MaterialTheme.colorScheme.outlineVariant,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("persona_card_${persona.name.lowercase()}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = persona.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (selected) NavPrimaryBlue else MaterialTheme.colorScheme.surfaceVariant,
                                    ) {
                                        Text(
                                            text = persona.badge,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = persona.description,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Broadcast Density & Minimum Interval
            item {
                SectionHeader(title = "播报密度与提醒间隔", icon = Icons.Rounded.NotificationsActive)
            }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            BroadcastDensity.entries.forEach { density ->
                                val selected = settings.broadcastDensity == density
                                Surface(
                                    onClick = { onSelectBroadcastDensity(density) },
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) NavPrimaryBlue else MaterialTheme.colorScheme.outlineVariant,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("density_card_${density.name.lowercase()}"),
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Column(
                                            modifier = Modifier.weight(1f),
                                            verticalArrangement = Arrangement.spacedBy(2.dp),
                                        ) {
                                            Text(
                                                text = density.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = density.subtitle,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = if (selected) NavPrimaryBlue else MaterialTheme.colorScheme.surface,
                                        ) {
                                            Text(
                                                text = "默认 ${density.defaultIntervalSec}秒",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "非紧急提醒最小间隔（当前 ${settings.minBroadcastIntervalSec} 秒）",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(5, 15, 30, 60).forEach { sec ->
                                    FilterChip(
                                        selected = settings.minBroadcastIntervalSec == sec,
                                        onClick = { onSelectMinBroadcastInterval(sec) },
                                        label = { Text("${sec}秒") },
                                        modifier = Modifier.testTag("interval_chip_${sec}s"),
                                    )
                                }
                            }
                            Text(
                                text = "提前变道、转弯与到达等关键安全提示不受间隔限制，确保准时播报。",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Enriched Voice Trigger Switches + Instant Preview
            item {
                SectionHeader(title = "增强播报开关与试听", icon = Icons.Rounded.NotificationsActive)
            }

            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        VoiceFeatureToggleRow(
                            icon = Icons.Rounded.Traffic,
                            iconTint = SignalRed,
                            title = "前方红绿灯提醒",
                            subtitle = "实景导航读取地图红绿灯位置并提示注意观察；模拟模式含倒计时",
                            checked = settings.enableTrafficLightVoice,
                            onCheckedChange = onToggleTrafficLightVoice,
                            previewText = "前方200米有红绿灯，请注意观察信号灯变化。",
                            previewCategory = VoiceCategory.TRAFFIC_LIGHT,
                            onPreview = onPreviewSpeech,
                            tag = "toggle_traffic_light_voice",
                        )
                        if (settings.enableTrafficLightVoice) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "倒计时提醒阈值：",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                listOf(5, 10, 15).forEach { sec ->
                                    FilterChip(
                                        selected = settings.trafficLightWarnSeconds == sec,
                                        onClick = { onSelectWarnSeconds(sec) },
                                        label = { Text("${sec}秒") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = SignalRed.copy(alpha = 0.16f),
                                        ),
                                    )
                                }
                            }
                        }

                        VoiceFeatureToggleRow(
                            icon = Icons.Rounded.Traffic,
                            iconTint = SignalGreen,
                            title = "红灯变绿起步提醒",
                            subtitle = "停车等待时绿灯亮起立即提示起步",
                            checked = settings.enableGreenGoAlert,
                            onCheckedChange = onToggleGreenGo,
                            previewText = "绿灯亮了，剩余20秒，请注意两侧来车，平稳起步通行。",
                            previewCategory = VoiceCategory.GREEN_GO,
                            onPreview = onPreviewSpeech,
                            tag = "toggle_green_go_voice",
                        )

                        VoiceFeatureToggleRow(
                            icon = Icons.AutoMirrored.Rounded.AltRoute,
                            iconTint = NavPrimaryBlue,
                            title = "精细变道（哪一侧第几车道）",
                            subtitle = "明确播报靠左侧/右侧及具体第几车道",
                            checked = settings.enableLaneGuidanceVoice,
                            onCheckedChange = onToggleLaneVoice,
                            previewText = "提前变道提醒：前方400米（约14秒后）左转，请提前变道至靠左侧第1、2车道行驶。",
                            previewCategory = VoiceCategory.LANE_CHANGE,
                            onPreview = onPreviewSpeech,
                            tag = "toggle_lane_voice",
                        )

                        VoiceFeatureToggleRow(
                            icon = Icons.Rounded.RecordVoiceOver,
                            iconTint = Color(0xFF06B6D4),
                            title = "提前 10 秒以上变道预播报",
                            subtitle = "按实时车速动态提前至少 12~14 秒提醒变道准备",
                            checked = settings.enableAdvancePreview,
                            onCheckedChange = onToggleAdvancePreview,
                            previewText = "提前变道提醒：前方500米（约15秒后）向右前方下高架，请提前变道至靠右侧第4、5车道行驶。",
                            previewCategory = VoiceCategory.TURN,
                            onPreview = onPreviewSpeech,
                            tag = "toggle_advance_preview",
                        )
                        if (settings.enableAdvancePreview) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = "保底提前距离：",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                listOf(400, 600, 900).forEach { dist ->
                                    FilterChip(
                                        selected = settings.advanceDistanceMeters == dist,
                                        onClick = { onSelectAdvanceDistance(dist) },
                                        label = { Text("${dist}m") },
                                    )
                                }
                            }
                        }

                        VoiceFeatureToggleRow(
                            icon = Icons.Rounded.Videocam,
                            iconTint = SignalAmber,
                            title = "电子眼与限速提醒",
                            subtitle = "播报闯红灯抓拍、压线拍照及区间测速",
                            checked = settings.enableCameraAlert,
                            onCheckedChange = onToggleCameraAlert,
                            previewText = "前方有违章及测速拍照，当前道路限速50公里，请注意控制车速。",
                            previewCategory = VoiceCategory.CAMERA,
                            onPreview = onPreviewSpeech,
                            tag = "toggle_camera_voice",
                        )

                        VoiceFeatureToggleRow(
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            iconTint = MaterialTheme.colorScheme.primary,
                            title = "关键播报前提示音",
                            subtitle = "在变道或红灯提醒前轻响一声提示音",
                            checked = settings.enableChimeTone,
                            onCheckedChange = onToggleChime,
                            previewText = "提示音已开启，重要变道与红灯倒计时前将轻响提醒。",
                            previewCategory = VoiceCategory.SYSTEM,
                            onPreview = onPreviewSpeech,
                            tag = "toggle_chime_tone",
                        )
                    }
                }
            }

            // Rate & Pitch Sliders
            item {
                SectionHeader(title = "语速与音调", icon = Icons.Rounded.Speed)
            }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("播报语速", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${String.format("%.2f", settings.speechRate)}x",
                                style = TabularNumericStyle.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = settings.speechRate,
                            onValueChange = onSpeechRateChange,
                            valueRange = 0.80f..1.35f,
                            modifier = Modifier.testTag("speech_rate_slider"),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text("声音音调", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${String.format("%.2f", settings.speechPitch)}x",
                                style = TabularNumericStyle.copy(fontSize = 14.sp),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Slider(
                            value = settings.speechPitch,
                            onValueChange = onSpeechPitchChange,
                            valueRange = 0.80f..1.25f,
                            modifier = Modifier.testTag("speech_pitch_slider"),
                        )
                    }
                }
            }

            // Interactive Custom Broadcast Composer
            item {
                SectionHeader(title = "自定义组合播报实验室", icon = Icons.Rounded.RecordVoiceOver)
            }
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "红绿灯状态",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TrafficLightPhase.entries.forEach { phase ->
                                FilterChip(
                                    selected = builderLight == phase,
                                    onClick = { builderLight = phase },
                                    label = { Text(phase.label) },
                                )
                            }
                        }

                        Text(
                            text = "剩余秒数：$builderSeconds 秒",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(5, 8, 12, 20, 35).forEach { s ->
                                FilterChip(
                                    selected = builderSeconds == s,
                                    onClick = { builderSeconds = s },
                                    label = { Text("${s}秒") },
                                )
                            }
                        }

                        Text(
                            text = "变道方向与车道",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("靠左侧", "保持中间", "靠右侧").forEach { side ->
                                FilterChip(
                                    selected = builderSide == side,
                                    onClick = { builderSide = side },
                                    label = { Text(side) },
                                )
                            }
                        }
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("第1车道", "第1、2车道", "第2、3车道", "第3、4车道", "第4、5车道").forEach { ln ->
                                FilterChip(
                                    selected = builderLanes == ln,
                                    onClick = { builderLanes = ln },
                                    label = { Text(ln) },
                                )
                            }
                        }

                        Text(
                            text = "前方动作",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("左转", "右转", "直行", "下高架", "掉头").forEach { act ->
                                FilterChip(
                                    selected = builderAction == act,
                                    onClick = { builderAction = act },
                                    label = { Text(act) },
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = composedPreview,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(12.dp),
                            )
                        }

                        Button(
                            onClick = { onPreviewSpeech(composedPreview, VoiceCategory.LANE_CHANGE) },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = NavPrimaryBlue),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("speak_custom_phrase_button"),
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("生成并语音播报", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun SectionHeader(title: String, icon: ImageVector) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.padding(top = 4.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground,
        )
    }
}

@Composable
private fun VoiceFeatureToggleRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    previewText: String,
    previewCategory: VoiceCategory,
    onPreview: (String, VoiceCategory) -> Unit,
    tag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(20.dp),
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "点击试听",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { onPreview(previewText, previewCategory) }
                    .padding(vertical = 4.dp, horizontal = 2.dp),
            )
        }

        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(tag),
        )
    }
}
