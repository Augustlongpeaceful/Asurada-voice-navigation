package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.model.DetectedLightState
import com.example.model.DetectedRoadSign
import com.example.model.LightDetectionResult
import com.example.model.NormalizedRect
import com.example.model.RoadSignKind
import com.example.model.VisionState
import com.example.model.VoiceCategory
import com.example.ui.theme.NavPrimaryBlue
import com.example.ui.theme.SignalAmber
import com.example.ui.theme.SignalGreen
import com.example.ui.theme.SignalRed
import com.example.ui.theme.TabularNumericStyle
import com.example.vision.RoadSignCorrector
import com.example.vision.TrafficVisionAnalyzer
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import java.util.concurrent.Executors

@Composable
fun VisionScreen(
    visionState: VisionState,
    onLightDetected: (LightDetectionResult) -> Unit,
    onSignsDetected: (List<DetectedRoadSign>, Long) -> Unit,
    onApplyCorrection: (DetectedRoadSign) -> Unit,
    onToggleAutoApply: (Boolean) -> Unit,
    onToggleCameraVoice: (Boolean) -> Unit,
    onClearCorrections: () -> Unit,
    onSpeakSign: (String, VoiceCategory) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
    }

    // Photo Picker for testing road sign deskewing & OCR without pointing at a live street
    var pickedOriginalBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pickedDeskewedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pickedSignResult by remember { mutableStateOf<DetectedRoadSign?>(null) }
    var photoScanHint by remember { mutableStateOf("") }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        photoScanHint = "正在识别并矫正路牌..."
        runCatching {
            val rawBitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, _, _ ->
                    decoder.isMutableRequired = true
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
            val softwareBmp = rawBitmap.copy(Bitmap.Config.ARGB_8888, false)
            pickedOriginalBitmap = softwareBmp

            val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            val input = InputImage.fromBitmap(softwareBmp, 0)
            client.process(input)
                .addOnSuccessListener { result ->
                    val found = mutableListOf<DetectedRoadSign>()
                    var primaryTilt = 0f
                    var primaryCorners: Array<android.graphics.Point>? = null

                    for (block in result.textBlocks) {
                        val tilt = RoadSignCorrector.computeTiltDegrees(block.cornerPoints)
                        val box = block.boundingBox
                        val normRect = if (box != null && softwareBmp.width > 0 && softwareBmp.height > 0) {
                            NormalizedRect(
                                (box.left.toFloat() / softwareBmp.width).coerceIn(0f, 1f),
                                (box.top.toFloat() / softwareBmp.height).coerceIn(0f, 1f),
                                (box.right.toFloat() / softwareBmp.width).coerceIn(0f, 1f),
                                (box.bottom.toFloat() / softwareBmp.height).coerceIn(0f, 1f),
                            )
                        } else null

                        val sign = RoadSignCorrector.classifyAndCorrect(
                            rawText = block.text,
                            tiltDegrees = tilt,
                            normalizedRect = normRect,
                        )
                        if (sign != null) {
                            found.add(sign)
                            if (primaryCorners == null) {
                                primaryTilt = tilt
                                primaryCorners = block.cornerPoints
                            }
                        }
                    }

                    val best = found.maxByOrNull { it.confidence }
                    if (best != null) {
                        pickedDeskewedBitmap = RoadSignCorrector.deskewBitmap(
                            source = softwareBmp,
                            tiltDegrees = primaryTilt,
                            cornerPoints = primaryCorners,
                        )
                        pickedSignResult = best
                        onSignsDetected(found, 0L)
                        photoScanHint = "已完成透视/倾斜矫正（${String.format("%+.1f°", primaryTilt)}）"
                    } else {
                        pickedDeskewedBitmap = softwareBmp
                        pickedSignResult = null
                        photoScanHint = "未识别到明显的限速或路名标牌文字，请尝试更清晰的路牌照片"
                    }
                }
                .addOnFailureListener {
                    photoScanHint = "图片识别失败，请重试"
                }
                .addOnCompleteListener {
                    client.close()
                }
        }.onFailure {
            photoScanHint = "无法读取该图片"
        }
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
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "摄像头识别与路牌矫正",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "仅识别红绿灯实时颜色（无倒计时）+ 路牌倾斜矫正与限速/路名纠偏",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Live CameraX Viewport + Real-Time Traffic Light & Sign Overlay
            item {
                if (hasCameraPermission) {
                    LiveCameraDetectionCard(
                        visionState = visionState,
                        onLightDetected = onLightDetected,
                        onSignsDetected = onSignsDetected,
                    )
                } else {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(NavPrimaryBlue.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CameraAlt,
                                    contentDescription = null,
                                    tint = NavPrimaryBlue,
                                    modifier = Modifier.size(28.dp),
                                )
                            }
                            Text(
                                text = "开启摄像头识别红绿灯与路牌",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = "完全在设备端本地实时运行（无需联网上传画面），识别到红/绿/黄灯状态立即语音提示，同时自动矫正倾斜路牌。",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Button(
                                onClick = { cameraPermissionLauncher.launch(Manifest.permission.CAMERA) },
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = NavPrimaryBlue),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("request_camera_permission_button"),
                            ) {
                                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("授权并启动实时识别", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // Traffic Light State Readout (NO Countdown!)
            item {
                TrafficLightColorStatusBar(lightResult = visionState.lightResult)
            }

            // Photo Picker Road Sign Perspective Correction Card (works without a live street)
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoFixHigh,
                                    contentDescription = null,
                                    tint = NavPrimaryBlue,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = "路牌透视矫正测试",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("pick_road_sign_photo_button"),
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("选路牌图", fontSize = 12.sp)
                            }
                        }

                        if (pickedOriginalBitmap != null && pickedDeskewedBitmap != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("原图（倾斜）", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Image(
                                        bitmap = pickedOriginalBitmap!!.asImageBitmap(),
                                        contentDescription = "原路牌图片",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(4f / 3f)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text("矫正后（正视）", style = MaterialTheme.typography.labelMedium, color = SignalGreen, fontWeight = FontWeight.Bold)
                                    Image(
                                        bitmap = pickedDeskewedBitmap!!.asImageBitmap(),
                                        contentDescription = "矫正后路牌图片",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(4f / 3f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .border(2.dp, SignalGreen, RoundedCornerShape(10.dp)),
                                    )
                                }
                            }
                        }

                        if (photoScanHint.isNotBlank()) {
                            Text(
                                text = photoScanHint,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        pickedSignResult?.let { sign ->
                            RoadSignCard(
                                sign = sign,
                                onApply = { onApplyCorrection(sign) },
                                onSpeak = {
                                    onSpeakSign("路牌矫正结果，${sign.correctedText}", VoiceCategory.CAMERA)
                                },
                            )
                        }
                    }
                }
            }

            // Applied Corrections Banner & Vision Switches
            item {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("红绿灯状态语音提醒", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "检测到红/绿/黄灯切换时直接语音播报（无秒数）",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = visionState.enableCameraVoiceAlerts,
                                onCheckedChange = onToggleCameraVoice,
                                modifier = Modifier.testTag("toggle_camera_voice_alerts"),
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("自动同步路牌矫正到地图 HUD", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "识别到限速/路名牌时自动修正右上角限速标志",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = visionState.autoApplyCorrection,
                                onCheckedChange = onToggleAutoApply,
                                modifier = Modifier.testTag("toggle_auto_apply_correction"),
                            )
                        }

                        if (visionState.appliedSpeedLimitKmh != null || visionState.appliedRoadName != null) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SignalGreen.copy(alpha = 0.14f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.CheckCircle,
                                            contentDescription = null,
                                            tint = SignalGreen,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = buildString {
                                                append("已应用矫正：")
                                                visionState.appliedSpeedLimitKmh?.let { append("限速 ${it} km/h ") }
                                                visionState.appliedRoadName?.let { append("路名 $it") }
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                    }
                                    IconButton(
                                        onClick = onClearCorrections,
                                        modifier = Modifier.testTag("clear_applied_corrections"),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = "清除矫正",
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Detected Road Signs List
            if (visionState.recentSigns.isNotEmpty()) {
                item {
                    Text(
                        text = "最近识别并矫正的路牌（${visionState.recentSigns.size}）",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
                items(visionState.recentSigns, key = { it.id }) { sign ->
                    RoadSignCard(
                        sign = sign,
                        onApply = { onApplyCorrection(sign) },
                        onSpeak = {
                            onSpeakSign("路牌识别，${sign.correctedText}", VoiceCategory.CAMERA)
                        },
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }
}

@Composable
private fun LiveCameraDetectionCard(
    visionState: VisionState,
    onLightDetected: (LightDetectionResult) -> Unit,
    onSignsDetected: (List<DetectedRoadSign>, Long) -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val previewView = remember {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val analyzer = remember {
        TrafficVisionAnalyzer(
            onLightDetected = onLightDetected,
            onSignsDetected = { signs -> onSignsDetected(signs, 0L) },
            onFrameTiming = {},
        )
    }

    DisposableEffect(lifecycleOwner) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        val listener = Runnable {
            runCatching {
                val cameraProvider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { it.setAnalyzer(executor, analyzer) }

                cameraProvider.unbindAll()
                cameraProvider.bindToLifecycle(
                    lifecycleOwner,
                    CameraSelector.DEFAULT_BACK_CAMERA,
                    preview,
                    analysis,
                )
            }
        }
        providerFuture.addListener(listener, ContextCompat.getMainExecutor(context))

        onDispose {
            runCatching { providerFuture.get().unbindAll() }
            analyzer.close()
            executor.shutdown()
        }
    }

    LaunchedEffect(Unit) {
        // Keeps preview attached smoothly
    }

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Black,
        shadowElevation = 6.dp,
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(4f / 3f),
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AndroidView(
                factory = { previewView },
                modifier = Modifier.fillMaxSize(),
            )

            // Real-time AR Detection Overlay Boxes
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Draw upper scan zone hint line (traffic light search region)
                drawLine(
                    color = Color.White.copy(alpha = 0.25f),
                    start = Offset(0f, h * 0.62f),
                    end = Offset(w, h * 0.62f),
                    strokeWidth = 1.dp.toPx(),
                )

                // Traffic light detection box
                val lr = visionState.lightResult
                lr.normalizedRegion?.let { box ->
                    val boxColor = when (lr.state) {
                        DetectedLightState.RED -> SignalRed
                        DetectedLightState.YELLOW -> SignalAmber
                        DetectedLightState.GREEN -> SignalGreen
                        DetectedLightState.UNKNOWN -> Color.Transparent
                    }
                    if (boxColor != Color.Transparent) {
                        drawRect(
                            color = boxColor,
                            topLeft = Offset(box.left * w, box.top * h),
                            size = Size(
                                (box.right - box.left) * w,
                                (box.bottom - box.top) * h,
                            ),
                            style = Stroke(width = 3.dp.toPx()),
                        )
                    }
                }

                // Active road sign OCR bounding boxes
                visionState.activeSigns.forEach { sign ->
                    sign.boundingBox?.let { box ->
                        val color = if (sign.kind == RoadSignKind.SPEED_LIMIT) SignalAmber else Color(0xFF22D3EE)
                        drawRect(
                            color = color,
                            topLeft = Offset(box.left * w, box.top * h),
                            size = Size(
                                (box.right - box.left) * w,
                                (box.bottom - box.top) * h,
                            ),
                            style = Stroke(width = 2.5.dp.toPx()),
                        )
                    }
                }
            }

            // Top-left live pill
            Surface(
                shape = RoundedCornerShape(100.dp),
                color = Color(0xCC0F172A),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(SignalGreen),
                    )
                    Text(
                        text = "实时端侧识别 · 上半区红绿灯",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun TrafficLightColorStatusBar(lightResult: LightDetectionResult) {
    val activeColor = when (lightResult.state) {
        DetectedLightState.RED -> SignalRed
        DetectedLightState.YELLOW -> SignalAmber
        DetectedLightState.GREEN -> SignalGreen
        DetectedLightState.UNKNOWN -> Color(0xFF64748B)
    }

    val hintText = when (lightResult.state) {
        DetectedLightState.RED -> "检测到红灯 · 请停车等待（无倒计时）"
        DetectedLightState.YELLOW -> "检测到黄灯 · 请减速注意"
        DetectedLightState.GREEN -> "检测到绿灯 · 可正常通行"
        DetectedLightState.UNKNOWN -> "暂未检测到明显信号灯（请对准路口上方）"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color(0xFF0F172A),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.5.dp, activeColor.copy(alpha = 0.6f), RoundedCornerShape(18.dp)),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(100.dp))
                    .background(Color(0xFF1E293B))
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                SignalDot(SignalRed, lightResult.state == DetectedLightState.RED)
                SignalDot(SignalAmber, lightResult.state == DetectedLightState.YELLOW)
                SignalDot(SignalGreen, lightResult.state == DetectedLightState.GREEN)
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = lightResult.state.label,
                    style = MaterialTheme.typography.titleSmall,
                    color = activeColor,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = hintText,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.8f),
                )
            }

            if (lightResult.state != DetectedLightState.UNKNOWN) {
                Text(
                    text = "${(lightResult.confidence * 100).toInt()}%",
                    style = TabularNumericStyle.copy(fontSize = 14.sp),
                    color = activeColor,
                )
            }
        }
    }
}

@Composable
private fun SignalDot(color: Color, active: Boolean) {
    Box(
        modifier = Modifier
            .size(14.dp)
            .clip(CircleShape)
            .background(if (active) color else color.copy(alpha = 0.18f)),
    )
}

@Composable
private fun RoadSignCard(
    sign: DetectedRoadSign,
    onApply: () -> Unit,
    onSpeak: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = if (sign.kind == RoadSignKind.SPEED_LIMIT) Icons.Rounded.Traffic else Icons.Rounded.AutoFixHigh,
                contentDescription = null,
                tint = if (sign.kind == RoadSignKind.SPEED_LIMIT) SignalRed else NavPrimaryBlue,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = sign.correctedText,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = NavPrimaryBlue.copy(alpha = 0.14f),
                    ) {
                        Text(
                            text = String.format("倾角 %+.1f°", sign.tiltAngleDegrees),
                            style = TabularNumericStyle.copy(fontSize = 10.sp),
                            color = NavPrimaryBlue,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        )
                    }
                }
                Text(
                    text = "原文：${sign.rawText} · ${sign.timestampText}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onSpeak) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = "播报路牌",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Button(
                onClick = onApply,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("apply_sign_${sign.id}"),
            ) {
                Text("应用", fontSize = 12.sp)
            }
        }
    }
}
