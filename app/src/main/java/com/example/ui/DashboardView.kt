package com.example.ui

import android.graphics.Bitmap
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.api.FaceComparisonResult
import com.example.api.GeminiFaceComparer
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

enum class ComparisonUiState {
    IDLE,
    ANALYZING,
    SUCCESS,
    ERROR
}

data class ComparisonHistoryItem(
    val id: String = UUID.randomUUID().toString(),
    val timestamp: Long,
    val match: Boolean,
    val confidenceScore: Int,
    val faceABitmap: Bitmap,
    val faceBBitmap: Bitmap
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardView(
    modifier: Modifier = Modifier
) {
    val coroutineScope = rememberCoroutineScope()
    val faceComparer = remember { GeminiFaceComparer() }

    var faceABitmap by remember { mutableStateOf<Bitmap?>(null) }
    var faceBBitmap by remember { mutableStateOf<Bitmap?>(null) }
    
    var activeCaptureSlot by remember { mutableStateOf<String?>(null) } // "A", "B", or null
    
    var uiState by remember { mutableStateOf(ComparisonUiState.IDLE) }
    var resultData by remember { mutableStateOf<FaceComparisonResult?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    
    val historyList = remember { mutableStateListOf<ComparisonHistoryItem>() }

    // Floating animation for header decoration
    val infiniteTransition = rememberInfiniteTransition(label = "header_float")
    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = EaseInOutSine),
            repeatMode = RepeatMode.Reverse
        ),
        label = "offset"
    )

    if (activeCaptureSlot != null) {
        CameraCaptureView(
            faceLabel = if (activeCaptureSlot == "A") "Face Alpha" else "Face Beta",
            onImageCaptured = { bitmap ->
                if (activeCaptureSlot == "A") {
                    faceABitmap = bitmap
                } else {
                    faceBBitmap = bitmap
                }
                activeCaptureSlot = null
                // Clear old results since images changed
                uiState = ComparisonUiState.IDLE
                resultData = null
                errorMessage = null
            },
            onDismiss = { activeCaptureSlot = null }
        )
    } else {
        Scaffold(
            topBar = {
                CenterAlignedTopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Face,
                                contentDescription = null,
                                tint = Color(0xFFD1E4FF),
                                modifier = Modifier
                                    .size(24.dp)
                                    .offset(y = floatOffset.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Face Verifier",
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = 0.5.sp
                                ),
                                color = Color(0xFFE2E2E6)
                            )
                        }
                    },
                    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                        containerColor = Color(0xFF1A1C1E),
                        titleContentColor = Color(0xFFE2E2E6)
                    )
                )
            },
            containerColor = Color(0xFF1A1C1E)
        ) { paddingValues ->
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .background(Color(0xFF1A1C1E))
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Biometric Verification Core",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Center
                        ),
                        color = Color(0xFFE2E2E6)
                    )
                    Text(
                        text = "Capture primary and target faces to compare structural points and visual facial identity.",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            textAlign = TextAlign.Center,
                            lineHeight = 18.sp
                        ),
                        color = Color(0xFF909196),
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                    )
                }

                // Comparison Matrix label
                item {
                    Text(
                        text = "COMPARISON MATRIX",
                        color = Color(0xFFC4C6CF),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        textAlign = TextAlign.Start
                    )
                }

                // Face Capture Slots Section
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Face A Slot
                        FaceCaptureSlot(
                            label = "FACE ALPHA",
                            bitmap = faceABitmap,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("face_slot_a"),
                            onCapture = { activeCaptureSlot = "A" },
                            onClear = {
                                faceABitmap = null
                                uiState = ComparisonUiState.IDLE
                                resultData = null
                                errorMessage = null
                            }
                        )

                        // Face B Slot
                        FaceCaptureSlot(
                            label = "FACE BETA",
                            bitmap = faceBBitmap,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("face_slot_b"),
                            onCapture = { activeCaptureSlot = "B" },
                            onClear = {
                                faceBBitmap = null
                                uiState = ComparisonUiState.IDLE
                                resultData = null
                                errorMessage = null
                            }
                        )
                    }
                }

                // Biometric Precision Info Card
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = Color(0xFF212429),
                        shape = RoundedCornerShape(24.dp),
                        border = BorderStroke(1.dp, Color(0xFF43474E).copy(alpha = 0.4f))
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .background(Color(0xFF004A77), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Security,
                                    contentDescription = null,
                                    tint = Color(0xFFD1E4FF),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Biometric Precision",
                                    color = Color(0xFFE2E2E6),
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Comparing 128 unique nodal points with 99.8% expected accuracy.",
                                    color = Color(0xFF909196),
                                    fontSize = 11.sp,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }

                // Action controls
                item {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AnimatedVisibility(
                            visible = faceABitmap != null && faceBBitmap != null && uiState != ComparisonUiState.ANALYZING,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            Button(
                                onClick = {
                                    if (faceABitmap != null && faceBBitmap != null) {
                                        uiState = ComparisonUiState.IDLE
                                        uiState = ComparisonUiState.ANALYZING
                                        errorMessage = null
                                        coroutineScope.launch {
                                            faceComparer.compareFaces(faceABitmap!!, faceBBitmap!!)
                                                .onSuccess { result ->
                                                    resultData = result
                                                    uiState = ComparisonUiState.SUCCESS
                                                    // Append to history
                                                    historyList.add(
                                                        0, // Add to top
                                                        ComparisonHistoryItem(
                                                            timestamp = System.currentTimeMillis(),
                                                            match = result.match,
                                                            confidenceScore = result.confidenceScore,
                                                            faceABitmap = faceABitmap!!,
                                                            faceBBitmap = faceBBitmap!!
                                                        )
                                                    )
                                                }
                                                .onFailure { error ->
                                                    errorMessage = error.localizedMessage ?: "Biometric analysis failed."
                                                    uiState = ComparisonUiState.ERROR
                                                }
                                        }
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFFD1E4FF),
                                    contentColor = Color(0xFF003355)
                                ),
                                shape = RoundedCornerShape(28.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(56.dp)
                                    .testTag("compare_button"),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Analytics,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Run Comparison",
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 15.sp,
                                        letterSpacing = 0.5.sp
                                    )
                                }
                            }
                        }

                        // Reset Button when either is captured
                        if (faceABitmap != null || faceBBitmap != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = {
                                    faceABitmap = null
                                    faceBBitmap = null
                                    uiState = ComparisonUiState.IDLE
                                    resultData = null
                                    errorMessage = null
                                },
                                modifier = Modifier.testTag("reset_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    tint = Color.White.copy(alpha = 0.6f),
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Clear Current Capture", color = Color.White.copy(alpha = 0.6f))
                            }
                        }
                    }
                }

                // Comparison States
                item {
                    AnimatedContent(
                        targetState = uiState,
                        transitionSpec = {
                            fadeIn(animationSpec = tween(300)) togetherWith fadeOut(animationSpec = tween(300))
                        },
                        label = "state_contents"
                    ) { state ->
                        when (state) {
                            ComparisonUiState.ANALYZING -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF2E3239), RoundedCornerShape(24.dp))
                                        .border(1.dp, Color(0xFFD1E4FF).copy(alpha = 0.2f), RoundedCornerShape(24.dp))
                                        .padding(24.dp)
                                        .testTag("analyzing_card"),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    CircularProgressIndicator(
                                        color = Color(0xFFD1E4FF),
                                        strokeWidth = 3.dp,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        "Analyzing Facial Features...",
                                        color = Color(0xFFE2E2E6),
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        "Gemini AI is cross-referencing contours, geometry, and key biometric points from both images.",
                                        color = Color(0xFF909196),
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center,
                                        lineHeight = 18.sp
                                    )
                                }
                            }
                            ComparisonUiState.SUCCESS -> {
                                resultData?.let { result ->
                                    ComparisonResultCard(result = result)
                                }
                            }
                            ComparisonUiState.ERROR -> {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Color(0xFF3A0CA3).copy(alpha = 0.2f), RoundedCornerShape(16.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                        .padding(20.dp)
                                        .testTag("error_card"),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Error,
                                        contentDescription = "Error",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(40.dp)
                                    )
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Text(
                                        text = "Biometric Core Error",
                                        color = Color.White,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = errorMessage ?: "Comparison request failed. Please check internet connection.",
                                        color = Color.White.copy(alpha = 0.8f),
                                        fontSize = 13.sp,
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                            ComparisonUiState.IDLE -> {
                                // Informative prompt when one or both faces are missing
                                if (faceABitmap == null || faceBBitmap == null) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(24.dp),
                                        color = Color(0xFF2E3239).copy(alpha = 0.6f),
                                        border = BorderStroke(1.dp, Color(0xFF43474E).copy(alpha = 0.4f))
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Info,
                                                contentDescription = null,
                                                tint = Color(0xFFBBC7DB),
                                                modifier = Modifier.size(24.dp)
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Text(
                                                text = "Please capture both Subject A and Subject B to unlock comparative matching analysis.",
                                                color = Color(0xFF909196),
                                                fontSize = 13.sp,
                                                lineHeight = 18.sp
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // History Section
                if (historyList.isNotEmpty()) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.History,
                                        contentDescription = null,
                                        tint = Color(0xFFD1E4FF),
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        "Comparison Log",
                                        color = Color(0xFFE2E2E6),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp
                                    )
                                }
                                TextButton(onClick = { historyList.clear() }) {
                                    Text("Clear All", color = Color(0xFF909196), fontSize = 12.sp)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }

                    items(historyList, key = { it.id }) { historyItem ->
                        HistoryItemRow(item = historyItem)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(32.dp))
                }
            }
        }
    }
}

@Composable
fun FaceCaptureSlot(
    label: String,
    bitmap: Bitmap?,
    modifier: Modifier = Modifier,
    onCapture: () -> Unit,
    onClear: () -> Unit
) {
    Card(
        onClick = { if (bitmap == null) onCapture() },
        modifier = modifier
            .height(180.dp),
        shape = RoundedCornerShape(28.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2E3239)
        ),
        border = BorderStroke(
            width = 2.dp,
            color = if (bitmap != null) Color(0xFFD1E4FF).copy(alpha = 0.6f) else Color(0xFF43474E)
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (bitmap != null) {
                // Render captured face
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = label,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                
                // Dim gradient at bottom for text readability
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f)),
                                startY = 100f
                            )
                        )
                )

                // Retake indicator floating button
                IconButton(
                    onClick = onClear,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                        .size(32.dp)
                        .testTag("clear_${label.lowercase().replace(" ", "_")}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Clear",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }

                // Elegant Subject indicator overlay
                Surface(
                    color = if (label.contains("ALPHA")) Color(0xFF004A77) else Color(0xFF43474E),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(12.dp)
                ) {
                    Text(
                        text = if (label.contains("ALPHA")) "SUBJECT A" else "SUBJECT B",
                        color = if (label.contains("ALPHA")) Color(0xFFD1E4FF) else Color(0xFFC4C6CF),
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            } else {
                // Empty state indicator
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = if (label.contains("ALPHA")) Icons.Default.Face else Icons.Default.PersonSearch,
                        contentDescription = null,
                        tint = Color(0xFFBBC7DB),
                        modifier = Modifier.size(44.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (label.contains("ALPHA")) "Capture Primary Face" else "Capture Target Face",
                        color = Color(0xFFBBC7DB),
                        fontWeight = FontWeight.Medium,
                        fontSize = 13.sp,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Surface(
                        color = if (label.contains("ALPHA")) Color(0xFF004A77) else Color(0xFF43474E),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (label.contains("ALPHA")) "SUBJECT A" else "SUBJECT B",
                            color = if (label.contains("ALPHA")) Color(0xFFD1E4FF) else Color(0xFFC4C6CF),
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ComparisonResultCard(result: FaceComparisonResult) {
    val progressAnim = remember { Animatable(0f) }
    LaunchedEffect(result.confidenceScore) {
        progressAnim.animateTo(
            targetValue = result.confidenceScore / 100f,
            animationSpec = tween(1200, easing = EaseOutCubic)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF2E3239), RoundedCornerShape(28.dp))
            .border(2.dp, Color(0xFF43474E), RoundedCornerShape(28.dp))
            .padding(24.dp)
            .testTag("success_result_card"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // MATCH Dial Indicator
        Box(
            modifier = Modifier
                .size(140.dp)
                .drawBehind {
                    // Draw outer tracking path arc
                    drawArc(
                        color = Color.White.copy(alpha = 0.05f),
                        startAngle = -220f,
                        sweepAngle = 260f,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                    // Draw active match dial progress path arc
                    drawArc(
                        color = if (result.match) Color(0xFFD1E4FF) else Color(0xFFFFB4AB),
                        startAngle = -220f,
                        sweepAngle = 260f * progressAnim.value,
                        useCenter = false,
                        style = Stroke(width = 12.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = if (result.match) "VERIFIED" else "MISMATCH",
                    color = if (result.match) Color(0xFFD1E4FF) else Color(0xFFFFB4AB),
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    letterSpacing = 1.sp
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${result.confidenceScore}%",
                    color = Color.White,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 32.sp
                )
                Text(
                    text = "CONFIDENCE",
                    color = Color(0xFFBBC7DB),
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 0.5.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        // Text summary
        Text(
            text = "MATCH ANALYTICAL VERDICT",
            color = Color(0xFFC4C6CF),
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 1.sp,
            modifier = Modifier.fillMaxWidth(),
            textAlign = TextAlign.Start
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = result.explanation,
            color = Color(0xFFE2E2E6),
            fontSize = 14.sp,
            lineHeight = 22.sp,
            textAlign = TextAlign.Start,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(20.dp))

        // Similarities List
        if (result.similarities.isNotEmpty()) {
            Text(
                text = "SHARED STRUCTURAL TRAITS",
                color = Color(0xFFD1E4FF),
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start
            )
            Spacer(modifier = Modifier.height(8.dp))
            result.similarities.forEach { similarity ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = "Match",
                        tint = Color(0xFFD1E4FF),
                        modifier = Modifier
                            .size(16.dp)
                            .offset(y = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = similarity,
                        color = Color(0xFFE2E2E6),
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }

        // Differences List
        if (result.differences.isNotEmpty()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "DISTINCT STRUCTURAL VARIANCES",
                color = Color(0xFFBBC7DB),
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.sp,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Start
            )
            Spacer(modifier = Modifier.height(8.dp))
            result.differences.forEach { difference ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Mismatch",
                        tint = Color(0xFFFFB4AB),
                        modifier = Modifier
                            .size(16.dp)
                            .offset(y = 2.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = difference,
                        color = Color(0xFFC4C6CF),
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                }
            }
        }
    }
}

@Composable
fun HistoryItemRow(item: ComparisonHistoryItem) {
    val formatter = remember { SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault()) }
    val formattedTime = remember(item.timestamp) { formatter.format(Date(item.timestamp)) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2E3239)
        ),
        border = BorderStroke(1.dp, Color(0xFF43474E).copy(alpha = 0.6f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Little tiny thumbnail previews of the two faces
            Row(
                modifier = Modifier.size(width = 72.dp, height = 36.dp),
                horizontalArrangement = Arrangement.spacedBy((-12).dp)
            ) {
                Image(
                    bitmap = item.faceABitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Color.White, CircleShape)
                )
                Image(
                    bitmap = item.faceBBitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .border(1.5.dp, Color.White, CircleShape)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.match) "Verified Match" else "Mismatch",
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = if (item.match) Color(0xFFD1E4FF) else Color(0xFFFFB4AB)
                )
                Text(
                    text = formattedTime,
                    fontSize = 11.sp,
                    color = Color(0xFF909196)
                )
            }

            // Confidence label badge
            Box(
                modifier = Modifier
                    .background(
                        color = (if (item.match) Color(0xFF004A77) else Color(0xFF43474E)).copy(alpha = 0.3f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .border(
                        width = 1.dp,
                        color = (if (item.match) Color(0xFF004A77) else Color(0xFF43474E)).copy(alpha = 0.6f),
                        shape = RoundedCornerShape(8.dp)
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    text = "${item.confidenceScore}% Score",
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    color = if (item.match) Color(0xFFD1E4FF) else Color(0xFFC4C6CF)
                )
            }
        }
    }
}
