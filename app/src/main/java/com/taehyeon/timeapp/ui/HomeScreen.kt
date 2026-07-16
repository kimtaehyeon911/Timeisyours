package com.taehyeon.timeapp.ui

import android.app.Activity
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taehyeon.timeapp.AppContainer
import com.taehyeon.timeapp.BuildConfig
import com.taehyeon.timeapp.domain.ActivityEmoji
import com.taehyeon.timeapp.domain.Profile
import com.taehyeon.timeapp.domain.SessionPhase
import com.taehyeon.timeapp.service.FocusTimerService
import com.taehyeon.timeapp.ui.theme.TC
import com.taehyeon.timeapp.util.TimeKit
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    container: AppContainer,
    onStartFocus: () -> Unit,
    onOpenFocus: () -> Unit,
    onOpenBank: () -> Unit,
    onOpenBlock: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val todayKey = remember { TimeKit.todayKey() }

    val session by container.sessionManager.state.collectAsState()
    val profile by container.profileRepository.profile.collectAsState(initial = Profile())
    val today by container.ledgerRepository.dayDeposits(todayKey).collectAsState(initial = 0)
    val balance by container.ledgerRepository.balanceMinutes.collectAsState(initial = 0)

    var streak by remember { mutableIntStateOf(0) }
    LaunchedEffect(today) { streak = TimeKit.streak(container.ledgerRepository.depositDayKeys()) }

    var clock by remember { mutableStateOf("--:--") }
    LaunchedEffect(Unit) {
        val fmt = DateTimeFormatter.ofPattern("HH:mm")
        while (true) {
            clock = LocalTime.now().format(fmt)
            delay(1_000)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(TC.Bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 40.dp),
    ) {
        // ── topbar ──
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Row {
                    Text("Time", color = TC.Text, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                    Text(".", color = TC.Accent, fontSize = 19.sp, fontWeight = FontWeight.ExtraBold)
                }
                Text(
                    "TIME IS YOURS",
                    color = TC.Muted,
                    fontSize = 10.5.sp,
                    fontWeight = FontWeight.Medium,
                    letterSpacing = 1.6.sp,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(TC.Accent),
            )
            Spacer(Modifier.width(7.dp))
            Text(
                clock,
                color = TC.Muted,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
            )
        }

        // ── 세션 진행 중 배너 ──
        if (session.phase == SessionPhase.FOCUS || session.phase == SessionPhase.REST) {
            val focus = session.phase == SessionPhase.FOCUS
            Row(
                modifier = Modifier
                    .padding(horizontal = 24.dp, vertical = 6.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (focus) TC.AccentSoft else TC.RestSoft)
                    .clickable { onOpenFocus() }
                    .padding(horizontal = 16.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (focus) "🔥 집중 세션 진행 중" else "🌿 휴식 진행 중",
                    color = if (focus) TC.Accent else TC.Rest,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                Text("이어보기 ›", color = TC.Text2, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        // ── hero: 모닥불 ──
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Bonfire(modifier = Modifier.size(210.dp), resting = session.phase == SessionPhase.REST)

            Text("오늘 확보한 시간", color = TC.Muted, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
            Text(
                TimeKit.formatMinutes(today),
                color = TC.Accent,
                fontSize = 46.sp,
                fontWeight = FontWeight.ExtraBold,
                style = TextStyle(fontFeatureSettings = "tnum"),
                modifier = Modifier.padding(top = 6.dp),
            )

            val goal = max(1, profile.goalMinutes)
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(top = 16.dp, bottom = 10.dp),
            ) {
                Text("오늘 목표 ", color = TC.Text2, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    TimeKit.formatMinutes(goal),
                    color = TC.Text,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${(today * 100 / goal).coerceAtMost(100)}%",
                    color = TC.Muted,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            GoalBar(fraction = today.toFloat() / goal)

            VSpace(22.dp)
            Cta(text = "🔥  집중 시작", onClick = onStartFocus)

            if (streak > 0) {
                Text(
                    "연속 ${streak}일째 불을 지키는 중",
                    color = TC.Muted,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 14.dp),
                )
            }
        }

        // ── 2×2 허브 타일 ──
        Column(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 26.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile(
                    emoji = "🛡️", title = "차단",
                    desc = if (profile.blockEnabled) "감시 중 · 열면 차감" else "꺼짐 · 탭해서 설정",
                    modifier = Modifier.weight(1f), onClick = onOpenBlock,
                )
                HubTile(
                    emoji = "🏦", title = "시간 은행",
                    desc = "잔액 ${TimeKit.formatMinutes(max(0, balance))}",
                    modifier = Modifier.weight(1f), onClick = onOpenBank,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                HubTile(
                    emoji = ",", title = "쉼표", desc = "다음 빌드에서 열려요",
                    modifier = Modifier.weight(1f), enabled = false, commaStyle = true,
                )
                HubTile(
                    emoji = "🕰️", title = "Pro Challenge", desc = "다음 빌드에서 열려요",
                    modifier = Modifier.weight(1f), enabled = false,
                )
            }
        }

        // ── 데모 컨트롤 (개발 빌드 전용 — Release 제외) ──
        if (BuildConfig.DEBUG) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
            ) {
                Text("데모 컨트롤 (DEBUG)", color = TC.Muted2, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                VSpace(8.dp)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DebugChip("+25분 입금") {
                        scope.launch {
                            container.ledgerRepository.deposit(
                                25, ActivityEmoji.depositLabel("집중"), "demo",
                            )
                        }
                    }
                    DebugChip("10초 세션") {
                        FocusTimerService.start(context, "집중", 25, debugFocusSec = 10)
                        onOpenFocus()
                    }
                    DebugChip("초기화") {
                        scope.launch {
                            container.resetAll()
                            (context as? Activity)?.recreate()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HubTile(
    emoji: String,
    title: String,
    desc: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    commaStyle: Boolean = false,
    onClick: () -> Unit = {},
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(TC.Surface)
            .border(1.dp, TC.Line, RoundedCornerShape(20.dp))
            .clickable(enabled = enabled) { onClick() }
            .padding(start = 16.dp, top = 18.dp, end = 16.dp, bottom = 16.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.45f },
    ) {
        Text(
            emoji,
            fontSize = if (commaStyle) 30.sp else 24.sp,
            color = if (commaStyle) TC.Accent else TC.Text,
            fontWeight = if (commaStyle) FontWeight.ExtraBold else FontWeight.Normal,
        )
        VSpace(9.dp)
        Text(title, color = TC.Text, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold)
        VSpace(4.dp)
        Text(desc, color = TC.Muted, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, lineHeight = 16.sp)
    }
}

@Composable
private fun DebugChip(text: String, onClick: () -> Unit) {
    Box(
        Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(TC.Surface2)
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Text(text, color = TC.Text2, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}

/**
 * 모닥불 — 느린 ease-in-out만 사용(스프링·바운스 금지, 디자인 원칙).
 * 휴식 중에는 세이지 그린 톤으로.
 */
@Composable
fun Bonfire(modifier: Modifier = Modifier, resting: Boolean = false) {
    val transition = rememberInfiniteTransition(label = "bonfire")
    val flick by transition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "flick",
    )
    val glow by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(2000), RepeatMode.Reverse),
        label = "glow",
    )

    val outer = if (resting) TC.Rest else TC.Accent
    val mid = if (resting) TC.Rest.copy(alpha = 0.75f) else TC.FlameYellow
    val core = TC.FlameWhite

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cx = w / 2f
        val baseY = h * 0.74f

        // glow
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(outer.copy(alpha = 0.26f * glow), outer.copy(alpha = 0f)),
                center = Offset(cx, baseY - h * 0.18f),
                radius = w * 0.42f,
            ),
            radius = w * 0.42f,
            center = Offset(cx, baseY - h * 0.18f),
        )

        fun flamePath(halfW: Float, height: Float): Path {
            val top = baseY - height
            return Path().apply {
                moveTo(cx, top)
                cubicTo(cx - halfW * 0.55f, top + height * 0.35f, cx - halfW, top + height * 0.55f, cx - halfW, top + height * 0.75f)
                cubicTo(cx - halfW, top + height * 0.97f, cx - halfW * 0.5f, baseY, cx, baseY)
                cubicTo(cx + halfW * 0.5f, baseY, cx + halfW, top + height * 0.97f, cx + halfW, top + height * 0.75f)
                cubicTo(cx + halfW, top + height * 0.55f, cx + halfW * 0.55f, top + height * 0.35f, cx, top)
                close()
            }
        }

        // 불꽃 3겹 (flick으로 세로 스케일 — 피벗은 불꽃 밑동)
        scale(scaleX = 1f, scaleY = flick, pivot = Offset(cx, baseY)) {
            drawPath(flamePath(w * 0.155f, h * 0.42f), color = outer)
            drawPath(flamePath(w * 0.095f, h * 0.27f), color = mid)
            drawPath(flamePath(w * 0.05f, h * 0.15f), color = core)
        }

        // 장작
        drawRoundRect(
            color = androidx.compose.ui.graphics.Color(0xFF3A3A42),
            topLeft = Offset(cx - w * 0.14f, baseY + 2.dp.toPx()),
            size = androidx.compose.ui.geometry.Size(w * 0.28f, 7.dp.toPx()),
            cornerRadius = androidx.compose.ui.geometry.CornerRadius(6.dp.toPx()),
        )
    }
}
