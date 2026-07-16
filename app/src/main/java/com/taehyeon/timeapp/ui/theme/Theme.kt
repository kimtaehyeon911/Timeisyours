package com.taehyeon.timeapp.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.taehyeon.timeapp.R

/**
 * 디자인 토큰 — 프로토타입 HTML :root 그대로 이식 (변경 금지).
 * 원칙: 95% 뉴트럴 + 5% 오렌지. 다크 전용(라이트 모드 없음).
 */
object TC {
    val Bg = Color(0xFF161618)
    val Surface = Color(0xFF1F1F22)
    val Surface2 = Color(0xFF27272B)
    val Surface3 = Color(0xFF313136)

    val Accent = Color(0xFFF37022)       // 집중·CTA·입금·핵심 강조 전용
    val AccentPress = Color(0xFFD85D16)
    val AccentSoft = Color(0x24F37022)   // accent 14%

    val Rest = Color(0xFF4CB782)         // 휴식(세이지 그린)
    val RestSoft = Color(0x244CB782)

    val Text = Color(0xFFF5F5F7)
    val Text2 = Color(0xFFC2C2C8)
    val Muted = Color(0xFF86868D)
    val Muted2 = Color(0xFF5D5D64)

    val Line = Color(0x0FFFFFFF)         // white 6%
    val Line2 = Color(0x1FFFFFFF)        // white 12%
    val Danger = Color(0xFFFF8073)       // 출금 표시

    // 불꽃 등급 (목표시간 100/250/400/500h 경계)
    val FlameRed = Color(0xFFC1271A)
    val FlameOrange = Accent
    val FlameYellow = Color(0xFFFFC24B)
    val FlameWhite = Color(0xFFFFF4D6)
    val FlameBlue = Color(0xFFBCD2FF)
}

val Pretendard = FontFamily(
    Font(R.font.pretendard_regular, FontWeight.Normal),
    Font(R.font.pretendard_medium, FontWeight.Medium),
    Font(R.font.pretendard_semibold, FontWeight.SemiBold),
    Font(R.font.pretendard_bold, FontWeight.Bold),
    Font(R.font.pretendard_extrabold, FontWeight.ExtraBold),
)

private val Scheme = darkColorScheme(
    primary = TC.Accent,
    onPrimary = Color.White,
    background = TC.Bg,
    onBackground = TC.Text,
    surface = TC.Surface,
    onSurface = TC.Text,
    surfaceVariant = TC.Surface2,
    onSurfaceVariant = TC.Text2,
    secondary = TC.Rest,
    onSecondary = Color.White,
    error = TC.Danger,
    outline = TC.Line2,
)

private fun typography(): Typography {
    val base = Typography()
    fun t(style: androidx.compose.ui.text.TextStyle) = style.copy(fontFamily = Pretendard)
    return Typography(
        displayLarge = t(base.displayLarge),
        displayMedium = t(base.displayMedium),
        displaySmall = t(base.displaySmall),
        headlineLarge = t(base.headlineLarge),
        headlineMedium = t(base.headlineMedium),
        headlineSmall = t(base.headlineSmall),
        titleLarge = t(base.titleLarge),
        titleMedium = t(base.titleMedium),
        titleSmall = t(base.titleSmall),
        bodyLarge = t(base.bodyLarge),
        bodyMedium = t(base.bodyMedium),
        bodySmall = t(base.bodySmall),
        labelLarge = t(base.labelLarge),
        labelMedium = t(base.labelMedium),
        labelSmall = t(base.labelSmall),
    )
}

@Composable
fun TimesTheme(content: @Composable () -> Unit) {
    // 다크 전용 — 시스템 라이트 모드여도 다크 스킴 고정
    MaterialTheme(
        colorScheme = Scheme,
        typography = typography(),
        content = content,
    )
}
