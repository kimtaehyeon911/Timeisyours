package com.taehyeon.timeapp.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.taehyeon.timeapp.AppContainer
import com.taehyeon.timeapp.domain.LedgerEntry
import com.taehyeon.timeapp.ui.theme.TC
import com.taehyeon.timeapp.util.TimeKit
import kotlin.math.max

private const val FREE_RETENTION_DAYS = 90L

/** 시간 통장 — 잔액(0에서 멈춤) · 오늘 입출금 · 일자 그룹 거래내역 · 무료 열람 90일 */
@Composable
fun BankScreen(container: AppContainer, onBack: () -> Unit) {
    val todayKey = remember { TimeKit.todayKey() }
    val entries by container.ledgerRepository.entries.collectAsState(initial = emptyList())
    val balance by container.ledgerRepository.balanceMinutes.collectAsState(initial = 0)
    val todayDep by container.ledgerRepository.dayDeposits(todayKey).collectAsState(initial = 0)
    val todayWd by container.ledgerRepository.dayWithdrawals(todayKey).collectAsState(initial = 0)

    val cutoff = System.currentTimeMillis() - FREE_RETENTION_DAYS * 24 * 60 * 60 * 1000
    val visible = entries.filter { it.createdAt >= cutoff }
    val grouped = visible.groupBy { it.dayKey }.toList().sortedByDescending { it.first }

    Column(
        Modifier
            .fillMaxSize()
            .background(TC.Bg)
            .statusBarsPadding(),
    ) {
        BackRow(onBack = onBack)

        LazyColumn(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
        ) {
            item {
                Column(
                    Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text("시간 통장 잔액", color = TC.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text(
                        TimeKit.formatMinutes(max(0, balance)),
                        color = TC.Text,
                        fontSize = 44.sp,
                        fontWeight = FontWeight.ExtraBold,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                        modifier = Modifier.padding(top = 8.dp, bottom = 4.dp),
                    )
                    Text("집중이 곧 저축입니다", color = TC.Muted, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                VSpace(20.dp)

                // 오늘 입금 / 오늘 출금 / 총 잔액
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(TC.Surface),
                ) {
                    DepCell("오늘 입금", "+${todayDep}분", TC.Accent, Modifier.weight(1f))
                    DepCell("오늘 출금", "${todayWd}분", if (todayWd < 0) TC.Danger else TC.Text, Modifier.weight(1f))
                    DepCell("총 잔액", TimeKit.formatMinutes(max(0, balance)), TC.Text, Modifier.weight(1f))
                }
                VSpace(8.dp)
                Text(
                    "무료 플랜은 최근 90일까지 보여드려요",
                    color = TC.Muted2,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(vertical = 8.dp),
                )
            }

            if (visible.isEmpty()) {
                item {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 46.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text("🏦", fontSize = 34.sp)
                        Text(
                            "아직 기록이 없어요.\n첫 집중이 첫 입금이 됩니다.",
                            color = TC.Muted,
                            fontSize = 14.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 22.sp,
                            modifier = Modifier.padding(top = 12.dp),
                        )
                    }
                }
            }

            grouped.forEach { (dayKey, list) ->
                item(key = "h-$dayKey") {
                    Text(
                        TimeKit.dayHeader(dayKey),
                        color = TC.Muted,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
                    )
                }
                items(list, key = { it.id }) { e -> TxRow(e) }
            }

            item { VSpace(40.dp) }
        }
    }
}

@Composable
private fun DepCell(label: String, value: String, valueColor: androidx.compose.ui.graphics.Color, modifier: Modifier) {
    Column(
        modifier.padding(vertical = 18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, color = TC.Muted, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
        Text(
            value,
            color = valueColor,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(top = 6.dp),
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
}

@Composable
private fun TxRow(e: LedgerEntry) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(TC.Surface2),
            contentAlignment = Alignment.Center,
        ) {
            Text(if (e.minutes >= 0) "🔥" else "📵", fontSize = 17.sp)
        }
        Column(Modifier.padding(start = 13.dp)) {
            Text(e.label, color = TC.Text, fontSize = 14.5.sp, fontWeight = FontWeight.Bold)
            Text(
                TimeKit.timeOfDay(e.createdAt),
                color = TC.Muted,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        Spacer(Modifier.weight(1f))
        Text(
            (if (e.minutes >= 0) "+${e.minutes}분" else "${e.minutes}분"),
            color = if (e.minutes >= 0) TC.Accent else TC.Danger,
            fontSize = 15.sp,
            fontWeight = FontWeight.ExtraBold,
            style = TextStyle(fontFeatureSettings = "tnum"),
        )
    }
    LineDivider()
}
