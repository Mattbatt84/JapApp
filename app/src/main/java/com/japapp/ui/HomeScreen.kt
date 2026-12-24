package com.japapp.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.japapp.model.ConnectionUiState
import com.japapp.model.Language
import com.japapp.net.CostEstimator

@Composable
fun HomeScreen(
    connection: ConnectionUiState,
    primaryLanguage: Language,
    companionLanguage: Language,
    todayCostUsd: Double,
    lastConversationCostUsd: Double,
    onSelectPrimary: (Language) -> Unit,
    onSelectCompanion: (Language) -> Unit,
    onStartConversation: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenAbout: () -> Unit,
    onRefreshConnection: () -> Unit,
) {
    val isAussie = companionLanguage == Language.AUSSIE
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(if (isAussie) Color(0xFF1A1035) else Color(0xFF07162B))
    ) {
        ScenicBackground(Modifier.fillMaxSize(), aussie = isAussie)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(Color(0xE6122138))
                        .border(1.dp, Color(0x55FFFFFF), CircleShape)
                        .clickable(role = Role.Button, onClick = onOpenSettings),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Default.Settings,
                        contentDescription = "Settings",
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "JapApp",
                    color = Color.White,
                    fontSize = 52.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 0.5.sp,
                )
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LanguageFlag(primaryLanguage, Modifier.width(28.dp).height(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = primaryLanguage.nativeName,
                        color = if (primaryLanguage == Language.DUTCH) Color(0xFFFFD9B3) else Color(0xFFDCE9FF),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("↔", color = Color(0xFF9EC5FF), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(10.dp))
                    LanguageFlag(companionLanguage, Modifier.width(28.dp).height(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = companionLanguage.nativeName,
                        color = if (isAussie) Color(0xFFFFE08A) else Color(0xFFE7DBFF),
                        fontSize = 19.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isAussie) {
                        "G'day — live ${primaryLanguage.nativeName} ↔ Aussie interpreter"
                    } else {
                        "Live ${primaryLanguage.nativeName} ↔ ${companionLanguage.nativeName} interpreter"
                    },
                    color = Color.White.copy(alpha = 0.62f),
                    fontSize = 13.sp,
                    letterSpacing = 0.4.sp,
                )
                Spacer(Modifier.height(10.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x66000000))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(50))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompanionOption(
                            language = Language.ENGLISH,
                            selected = primaryLanguage == Language.ENGLISH,
                            onClick = { onSelectPrimary(Language.ENGLISH) },
                        )
                        CompanionOption(
                            language = Language.DUTCH,
                            selected = primaryLanguage == Language.DUTCH,
                            onClick = { onSelectPrimary(Language.DUTCH) },
                        )
                    }
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Color(0x66000000))
                            .border(1.dp, Color(0x33FFFFFF), RoundedCornerShape(50))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CompanionOption(
                            language = Language.JAPANESE,
                            selected = !isAussie,
                            onClick = { onSelectCompanion(Language.JAPANESE) },
                        )
                        CompanionOption(
                            language = Language.AUSSIE,
                            selected = isAussie,
                            onClick = { onSelectCompanion(Language.AUSSIE) },
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))
                StartMicButton(onClick = onStartConversation)
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Start Conversation",
                    color = Color.White,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.3.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (isAussie) {
                        "Tap once and have a yarn — G'day or ${primaryLanguage.nativeName} works"
                    } else {
                        "Tap once and speak naturally — either language works"
                    },
                    color = Color.White.copy(alpha = 0.7f),
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(8.dp))
            }

            ConnectionPill(
                connection = connection,
                onClick = onRefreshConnection,
                modifier = Modifier.fillMaxWidth(0.94f),
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                CostChip(
                    label = "Today",
                    value = CostEstimator.formatUsd(todayCostUsd),
                    modifier = Modifier.weight(1f),
                )
                CostChip(
                    label = "Last chat",
                    value = CostEstimator.formatUsd(lastConversationCostUsd),
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                GlassPillButton(
                    text = "Settings",
                    icon = Icons.Default.Settings,
                    onClick = onOpenSettings,
                    modifier = Modifier.weight(1f),
                )
                GlassPillButton(
                    text = "About",
                    icon = Icons.Default.Info,
                    onClick = onOpenAbout,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(10.dp))
        }
    }
}

@Composable
private fun CompanionOption(
    language: Language,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(50)
    Row(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) Color.White.copy(alpha = 0.93f) else Color.Transparent)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LanguageFlag(language, Modifier.width(24.dp).height(16.dp))
        Spacer(Modifier.width(7.dp))
        Text(
            text = language.nativeName,
            color = if (selected) Color(0xFF0B1B33) else Color.White.copy(alpha = 0.88f),
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

@Composable
private fun CostChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(50))
            .background(Color(0x59000000))
            .border(1.dp, Color(0x33FFFFFF), androidx.compose.foundation.shape.RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.72f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = value,
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun StartMicButton(onClick: () -> Unit) {
    val transition = rememberInfiniteTransition(label = "homeMic")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2100, easing = FastOutSlowInEasing), RepeatMode.Restart),
        label = "pulse",
    )
    Box(
        modifier = Modifier.size(154.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize()) {
            val inner = size.minDimension * 0.38f
            val outer = size.minDimension / 2f
            drawCircle(
                color = Color(0x38FFFFFF).copy(alpha = (1f - pulse) * 0.35f),
                radius = inner + (outer - inner) * pulse,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
            val second = (pulse + 0.5f) % 1f
            drawCircle(
                color = Color(0x30FFFFFF).copy(alpha = (1f - second) * 0.28f),
                radius = inner + (outer - inner) * second,
                center = center,
                style = Stroke(width = 2.dp.toPx()),
            )
        }
        Box(
            modifier = Modifier
                .size(118.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        colors = listOf(Color(0xFFFFFFFF), Color(0xFFE1EBFA))
                    )
                )
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = "Start Conversation" },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Mic,
                contentDescription = null,
                tint = Color(0xFF0B1B33),
                modifier = Modifier.size(50.dp),
            )
        }
    }
}
