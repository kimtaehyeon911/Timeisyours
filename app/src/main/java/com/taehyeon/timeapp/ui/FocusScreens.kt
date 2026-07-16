package com.taehyeon.timeapp.ui

import android.os.SystemClock
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taehyeon.timeapp.AppContainer
import com.taehyeon.timeapp.domain.ActivityEmoji
import com.taehyeon.timeapp.domain.RestRule
import com.taehyeon.timeapp.domain.SessionPhase
import com.taehyeon.timeapp.service.FocusTimerService
import com.taehyeon.timeapp.ui.theme.TC
import com.taehyeon.timeapp.util.TimeKit
import kotlinx.coroutines.delay

/** "무엇으로 시간을 버나요?" — 활동 선택 + 15/25/50분 (오름차순 고정) */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusSetupScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onStarted: () -> Unit,
) {
    val context = LocalContext.current
    var activity by remember { mutableStateOf("집중") }
    var custom by remember { mutableStateOf(false) }
    var customText by remember { mutableStateOf("") }
    var focusMin by remember { mutableIntStateOf(25) }

    Column(
        Modifier
            .fillMaxSize()
            .background(TC.Bg)
            .statusBarsPadding()
            .verticalScroll(rememberScrollState()),
    ) {
        BackRow(onBack = onBack)

        Column(Modifier.padding(horizontal = 24.dp)) {
            Text(
                "무엇으로 시간을 버나요?",
                color = TC.Text,
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
            )
            Text(
                "완료하면 그대로 시간 통장에 입금됩니다.",
                color = TC.Muted,
                fontSize = 14.sp,
                lineHeight = 21.sp,
            )

            VSpace(24.dp)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ActivityEmoji.defaults.forEach { a ->
                    Chip(
                        text = "${ActivityEmoji.emojiFor(a)} $a",
                        selected = !custom && activity == a,
                        onClick = { custom = false; activity = a },
                    )
                }
                Chip(text = "✏️ 직접 입력", selected = custom, onClick = { custom = true })
            }

            if (custom) {
                VSpace(12.dp)
                OutlinedTextField(
                    value = customText,
                    onValueChange = { customText = it.take(12) },
                    placeholder = { Text("예: 수영", color = TC.Muted2) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions.Default,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = TC.Text,
                        unfocusedTextColor = TC.Text,
                        focusedBorderColor = TC.Accent,
                        unfocusedBorderColor = TC.Line2,
                        cursorColor = TC.Accent,
                        focusedContainerColor = TC.Surface,
                        unfocusedContainerColor = TC.Surface,
                    ),
                    shape = RoundedCornerShape(13.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            VSpace(30.dp)
            Text("얼마나 집중할까요?", color = TC.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            VSpace(12.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RestRule.focusChoices.forEach { m ->
                    Chip(text = "${m}분", selected = focusMin == m, onClick = { focusMin = m })
                }
            }
            VSpace(10.dp)
            Text(
                "끝나면 휴식 ${RestRule.restFor(focusMin)}분이 자동으로 이어져요 🌿",
                color = TC.Muted,
                fontSize = 12.5.sp,
            )

            VSpace(34.dp)
            val finalActivity = if (custom) customText.trim().ifBlank { "집중" } else activity
            Cta(text = "🔥  ${focusMin}분 집중 시작") {
                FocusTimerService.start(context, finalActivity, focusMin)
                onStarted()
            }
            VSpace(30.dp)
        }
    }
}

/** 진행 중 세션 화면 — FOCUS(오렌지) / REST(영수증+초록) / DONE */
@Composable
fun FocusScreen(
    container: AppContainer,
    onExit: () -> Unit,
) {
    val context = LocalContext.current
    val session by container.sessionManager.state.collectAsState()

    // 1초 틱 (남은 시간 계산은 monotonic 기준)
    var nowElapsed by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    LaunchedEffect(session.phase) {
        while (true) {
            nowElapsed = SystemClock.elapsedRealtime()
            delay(500)
        }
    }
    val remainingMs = (session.endsAtElapsed - nowElapsed).coerceAtLeast(0)

    if (session.phase == SessionPhase.IDLE) {
        LaunchedEffect(Unit) { onExit() }
        return
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(TC.Bg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        when (session.phase) {
            SessionPhase.FOCUS -> {
                Spacer(Modifier.weight(1f))
                Bonfire(modifier = Modifier.size(190.dp))
                Text(
                    ActivityEmoji.depositLabel(session.activity),
                    color = TC.Text2,
                    fontSize = 14.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    TimeKit.mmss(remainingMs),
                    color = TC.Accent,
                    fontSize = 64.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                    modifier = Modifier.padding(top = 8.dp),
                )
                Text(
                    "화면을 잠가도 계속돼요 — 잠금화면 카드에서 확인하세요",
                    color = TC.Muted,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = 14.dp),
                )
                Spacer(Modifier.weight(1f))
                GhostCta(text = "포기하기 (입금 없음)") {
                    FocusTimerService.abort(context)
                    onExit()
                }
                VSpace(24.dp)
            }

            SessionPhase.REST -> {
                Spacer(Modifier.weight(1f))
                // ── 시간 영수증 (세션 완료 리추얼) ──
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(TC.Surface)
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        "TIME RECEIPT",
                        color = TC.Muted,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 3.sp,
                    )
                    Text(
                        "+${session.focusMin}분",
                        color = TC.Accent,
                        fontSize = 52.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    Text(
                        ActivityEmoji.depositLabel(session.activity),
                        color = TC.Text2,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    VSpace(18.dp)
                    LineDivider()
                    VSpace(18.dp)
                    Text("입금 완료 — 고생하셨어요", color = TC.Text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
                    Text(
                        "Time is Yours",
                        color = TC.Muted2,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.4.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                }

                VSpace(26.dp)
                Text("🌿 휴식", color = TC.Rest, fontSize = 15.sp, fontWeight = FontWeight.Bold)
                Text(
                    TimeKit.mmss(remainingMs),
                    color = TC.Rest,
                    fontSize = 44.sp,
                    fontWeight = FontWeight.ExtraBold,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
                Spacer(Modifier.weight(1f))
                GhostCta(text = "홈으로 (휴식은 계속돼요)") { onExit() }
                VSpace(24.dp)
            }

            SessionPhase.DONE -> {
                Spacer(Modifier.weight(1f))
                Text("🌿", fontSize = 44.sp)
                Text(
                    "휴식 끝 — 잘 쉬었어요",
                    color = TC.Text,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.padding(top = 14.dp),
                )
                Text(
                    "다음 세션도 함께해요",
                    color = TC.Muted,
                    fontSize = 13.5.sp,
                    modifier = Modifier.padding(top = 6.dp),
                )
                Spacer(Modifier.weight(1f))
                Cta(text = "홈으로") {
                    container.sessionManager.idle()
                    onExit()
                }
                VSpace(24.dp)
            }

            SessionPhase.IDLE -> Unit
        }
    }
}
