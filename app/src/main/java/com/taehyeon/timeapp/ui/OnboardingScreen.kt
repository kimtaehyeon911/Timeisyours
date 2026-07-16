package com.taehyeon.timeapp.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taehyeon.timeapp.AppContainer
import com.taehyeon.timeapp.ui.theme.TC
import com.taehyeon.timeapp.util.TimeKit
import kotlinx.coroutines.launch

/**
 * 축약 온보딩 (MVP): 가치 제안 → 이름 → 하루 목표 → 권한 → 점화.
 * 19단계 전체 플로우는 Phase 1 후속 빌드에서 프로토타입 그대로 이식한다.
 * ★ 이름은 쉼표 프로필 닉네임으로 연동된다(스펙).
 */
@Composable
fun OnboardingScreen(container: AppContainer, onDone: () -> Unit) {
    val scope = rememberCoroutineScope()
    val resumeTick = rememberResumeTick()

    var step by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf("") }
    var goalMin by remember { mutableIntStateOf(120) }
    val lastStep = 3

    fun finish() {
        scope.launch {
            container.profileRepository.setName(name.trim().ifBlank { "시간 여행자" })
            container.profileRepository.setGoalMinutes(goalMin)
            container.profileRepository.setOnboardingDone(true)
            onDone()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(TC.Bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // ── 상단: 뒤로 + 진행 트랙 + 전체 건너뛰기 ──
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                "←",
                color = if (step > 0) TC.Text else TC.Bg,
                fontSize = 20.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable(enabled = step > 0) { step-- }
                    .padding(horizontal = 10.dp, vertical = 4.dp),
            )
            Spacer(Modifier.width(8.dp))
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(lastStep + 1) { i ->
                    Box(
                        Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(if (i <= step) TC.Accent else TC.Surface3),
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Text(
                "전체 건너뛰기 ›",
                color = TC.Muted2,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { finish() }
                    .padding(6.dp),
            )
        }

        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp),
        ) {
            when (step) {
                // ── 0. 가치 제안 ──
                0 -> Column(
                    Modifier.fillMaxWidth().padding(top = 60.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Bonfire(modifier = Modifier.size(180.dp))
                    Row {
                        Text("Time", color = TC.Text, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                        Text(".", color = TC.Accent, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
                    }
                    Text(
                        "TIME IS YOURS",
                        color = TC.Accent,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp,
                        modifier = Modifier.padding(top = 10.dp),
                    )
                    Text(
                        "당신이 약한 게 아니에요.\n계속 보게 만드는 설계였을 뿐.",
                        color = TC.Text2,
                        fontSize = 16.sp,
                        lineHeight = 25.sp,
                        textAlign = TextAlign.Center,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(top = 28.dp),
                    )
                    Text(
                        "이제 시간을 자산처럼 모아봐요.\n집중하면 쌓이고, 뺏기면 차감됩니다.",
                        color = TC.Muted,
                        fontSize = 14.sp,
                        lineHeight = 22.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }

                // ── 1. 이름 ──
                1 -> Column(Modifier.fillMaxWidth().padding(top = 40.dp)) {
                    Text("뭐라고 부를까요?", color = TC.Text, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "쉼표 프로필의 닉네임으로도 쓰여요.",
                        color = TC.Muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    VSpace(26.dp)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(12) },
                        placeholder = { Text("이름 또는 닉네임", color = TC.Muted2) },
                        singleLine = true,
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

                // ── 2. 하루 목표 ──
                2 -> Column(Modifier.fillMaxWidth().padding(top = 40.dp)) {
                    Text(
                        "하루에 얼마나\n되찾아볼까요?",
                        color = TC.Text,
                        fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold,
                        lineHeight = 36.sp,
                    )
                    Text(
                        "부담 없이 시작해요. 나중에 바꿀 수 있어요.",
                        color = TC.Muted,
                        fontSize = 14.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    VSpace(26.dp)
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        listOf(30, 60, 120, 180).forEach { m ->
                            val sel = goalMin == m
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(if (sel) TC.AccentSoft else TC.Surface)
                                    .clickable { goalMin = m }
                                    .padding(horizontal = 18.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    TimeKit.formatMinutes(m),
                                    color = if (sel) TC.Accent else TC.Text,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                                Spacer(Modifier.weight(1f))
                                if (sel) Text("✓", color = TC.Accent, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                // ── 3. 권한 ──
                else -> Column(Modifier.fillMaxWidth().padding(top = 40.dp)) {
                    Text("마지막 준비", color = TC.Text, fontSize = 27.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        "차단과 잠금화면 타이머에 필요해요.\n모든 처리는 기기 안에서만 — 밖으로 나가지 않아요.",
                        color = TC.Muted,
                        fontSize = 14.sp,
                        lineHeight = 21.sp,
                        modifier = Modifier.padding(top = 6.dp),
                    )
                    VSpace(22.dp)
                    PermissionSection(resumeTick)
                    VSpace(12.dp)
                    Text(
                        "지금 건너뛰고 나중에 차단 화면에서 켤 수도 있어요.",
                        color = TC.Muted2,
                        fontSize = 12.5.sp,
                    )
                }
            }
            VSpace(30.dp)
        }

        // ── 하단 CTA ──
        Box(Modifier.padding(horizontal = 24.dp, vertical = 14.dp)) {
            when (step) {
                0 -> Cta(text = "시작하기") { step = 1 }
                1 -> Cta(text = "다음") { step = 2 }
                2 -> Cta(text = "다음") { step = 3 }
                else -> Cta(text = "불 붙이기 🔥") { finish() }
            }
        }
    }
}
