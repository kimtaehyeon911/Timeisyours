package com.taehyeon.timeapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.taehyeon.timeapp.AppContainer
import com.taehyeon.timeapp.ui.theme.TC

object Routes {
    const val ONBOARDING = "onboarding"
    const val HOME = "home"
    const val FOCUS_SETUP = "focus_setup"
    const val FOCUS = "focus"
    const val BANK = "bank"
    const val BLOCK = "block"
    const val APP_PICKER = "app_picker"
}

@Composable
fun TimesNavHost(container: AppContainer, startOnboarded: Boolean) {
    val nav: NavHostController = rememberNavController()
    Box(Modifier.fillMaxSize().background(TC.Bg)) {
        NavHost(
            navController = nav,
            startDestination = if (startOnboarded) Routes.HOME else Routes.ONBOARDING,
        ) {
            composable(Routes.ONBOARDING) {
                OnboardingScreen(container) {
                    nav.navigate(Routes.HOME) {
                        popUpTo(Routes.ONBOARDING) { inclusive = true }
                    }
                }
            }
            composable(Routes.HOME) {
                HomeScreen(
                    container = container,
                    onStartFocus = { nav.navigate(Routes.FOCUS_SETUP) },
                    onOpenFocus = { nav.navigate(Routes.FOCUS) },
                    onOpenBank = { nav.navigate(Routes.BANK) },
                    onOpenBlock = { nav.navigate(Routes.BLOCK) },
                )
            }
            composable(Routes.FOCUS_SETUP) {
                FocusSetupScreen(
                    container = container,
                    onBack = { nav.popBackStack() },
                    onStarted = {
                        nav.navigate(Routes.FOCUS) {
                            popUpTo(Routes.HOME)
                        }
                    },
                )
            }
            composable(Routes.FOCUS) {
                FocusScreen(container = container, onExit = {
                    nav.popBackStack(Routes.HOME, inclusive = false)
                })
            }
            composable(Routes.BANK) {
                BankScreen(container = container, onBack = { nav.popBackStack() })
            }
            composable(Routes.BLOCK) {
                BlockScreen(
                    container = container,
                    onBack = { nav.popBackStack() },
                    onPickApps = { nav.navigate(Routes.APP_PICKER) },
                )
            }
            composable(Routes.APP_PICKER) {
                AppPickerScreen(container = container, onBack = { nav.popBackStack() })
            }
        }
    }
}

// ---------------- 공용 소품 ----------------

/** "← 홈" 스타일 뒤로가기 행 (Toss식 허브 — 하단 탭바 없음) */
@Composable
fun BackRow(label: String = "홈", onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "←  $label",
            color = TC.Text,
            fontSize = 17.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable { onBack() }
                .padding(horizontal = 12.dp, vertical = 8.dp),
        )
    }
}

/** 프로토타입 .cta — 오렌지 주 버튼 */
@Composable
fun Cta(
    text: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    color: Color = TC.Accent,
    height: Dp = 54.dp,
    onClick: () -> Unit,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(RoundedCornerShape(16.dp))
            .background(if (enabled) color else TC.Surface3)
            .clickable(enabled = enabled) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (enabled) Color.White else TC.Muted2,
            fontSize = 15.5.sp,
            fontWeight = FontWeight.Bold,
        )
    }
}

/** 프로토타입 .cta.ghost — 뉴트럴 보조 버튼 */
@Composable
fun GhostCta(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(54.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(TC.Surface2)
            .clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = text, color = TC.Text, fontSize = 15.5.sp, fontWeight = FontWeight.Bold)
    }
}

/** 선택 칩 (활동·시간·목표) */
@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(13.dp))
            .background(if (selected) TC.AccentSoft else TC.Surface2)
            .clickable { onClick() }
            .padding(horizontal = 16.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = if (selected) TC.Accent else TC.Text2,
            fontSize = 14.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        )
    }
}

/** 진행 바 (goalbar) */
@Composable
fun GoalBar(fraction: Float, modifier: Modifier = Modifier, color: Color = TC.Accent) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(TC.Surface2),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(6.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color),
        )
    }
}

/** 행 사이 구분선 색 참고용 spacer */
@Composable
fun LineDivider() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(TC.Line),
    )
}

@Composable
fun VSpace(h: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.height(h))

@Composable
fun RowSpace(w: Dp) = androidx.compose.foundation.layout.Spacer(Modifier.padding(horizontal = w / 2))

val Arrangement12 = Arrangement.spacedBy(12.dp)
