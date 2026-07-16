package com.taehyeon.timeapp.ui

import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.taehyeon.timeapp.AppContainer
import com.taehyeon.timeapp.domain.BlockedApp
import com.taehyeon.timeapp.domain.Profile
import com.taehyeon.timeapp.service.BlockMonitorService
import com.taehyeon.timeapp.ui.theme.TC
import com.taehyeon.timeapp.util.PermissionKit
import com.taehyeon.timeapp.util.UsageKit
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 화면 복귀 시마다 증가하는 tick — 설정 앱에서 권한 켜고 돌아왔을 때 상태 갱신용 */
@Composable
fun rememberResumeTick(): Int {
    val owner = LocalLifecycleOwner.current
    var tick by remember { mutableIntStateOf(0) }
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) tick++
        }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    return tick
}

/** 권한 3종 카드 (온보딩·차단축 공용) */
@Composable
fun PermissionSection(resumeTick: Int) {
    val context = LocalContext.current
    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val notifOk = remember(resumeTick) {
        NotificationManagerCompat.from(context).areNotificationsEnabled()
    }
    val usageOk = remember(resumeTick) { PermissionKit.hasUsageAccess(context) }
    val overlayOk = remember(resumeTick) { PermissionKit.canDrawOverlays(context) }

    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(TC.Surface)
            .padding(horizontal = 18.dp, vertical = 8.dp),
    ) {
        PermissionRow(
            title = "알림",
            desc = "잠금화면 타이머 카드 · 세션 완료 알림",
            granted = notifOk,
        ) {
            if (Build.VERSION.SDK_INT >= 33) {
                notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        LineDivider()
        PermissionRow(
            title = "사용 정보 접근",
            desc = "차단 앱 실행 감지 · 사용시간 차감 (기기 안에서만 처리)",
            granted = usageOk,
        ) {
            runCatching { context.startActivity(PermissionKit.usageAccessSettingsIntent()) }
        }
        LineDivider()
        PermissionRow(
            title = "다른 앱 위에 표시",
            desc = "차단된 앱을 열면 차단 화면을 띄워요",
            granted = overlayOk,
        ) {
            runCatching { context.startActivity(PermissionKit.overlaySettingsIntent(context)) }
        }
    }
}

@Composable
private fun PermissionRow(title: String, desc: String, granted: Boolean, onRequest: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = TC.Text, fontSize = 15.sp, fontWeight = FontWeight.Bold)
            Text(
                desc,
                color = TC.Muted,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                modifier = Modifier.padding(top = 3.dp, end = 8.dp),
            )
        }
        if (granted) {
            Text("허용됨 ✓", color = TC.Rest, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        } else {
            Box(
                Modifier
                    .clip(RoundedCornerShape(11.dp))
                    .background(TC.AccentSoft)
                    .clickable { onRequest() }
                    .padding(horizontal = 14.dp, vertical = 9.dp),
            ) {
                Text("허용하기", color = TC.Accent, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

/** 차단 축 — 스위치 · 권한 · 차단 앱 그룹 · 오늘 차감 현황 */
@Composable
fun BlockScreen(
    container: AppContainer,
    onBack: () -> Unit,
    onPickApps: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val resumeTick = rememberResumeTick()

    val profile by container.profileRepository.profile.collectAsState(initial = Profile())
    val apps by container.blockRepository.blockedApps.collectAsState(initial = emptyList())

    val usageOk = remember(resumeTick) { PermissionKit.hasUsageAccess(context) }
    val overlayOk = remember(resumeTick) { PermissionKit.canDrawOverlays(context) }
    val permsOk = usageOk && overlayOk

    var todayBlockedMin by remember { mutableLongStateOf(0L) }
    LaunchedEffect(resumeTick, apps) {
        todayBlockedMin = if (usageOk) {
            UsageKit.todayForegroundMinutes(context, apps.map { it.packageName }.toSet())
        } else 0L
    }

    var hint by remember { mutableStateOf<String?>(null) }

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
                "차단",
                color = TC.Text,
                fontSize = 27.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
            )
            Text(
                "당신의 의지 문제가 아니에요. 계속 보게 만드는 설계 앞에 벽을 하나 세울 뿐 — 차단은 계속 무료입니다.",
                color = TC.Muted,
                fontSize = 14.sp,
                lineHeight = 21.sp,
            )

            VSpace(22.dp)

            // 차단 스위치
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(TC.Surface)
                    .border(1.dp, TC.Line, RoundedCornerShape(20.dp))
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(Modifier.weight(1f)) {
                    Text("차단 스위치", color = TC.Text, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        when {
                            profile.blockEnabled -> "감시 중 — 차단 앱을 열면 막아드려요"
                            apps.isEmpty() -> "먼저 차단할 앱을 골라주세요"
                            !permsOk -> "아래 권한을 허용하면 켤 수 있어요"
                            else -> "꺼짐"
                        },
                        color = TC.Muted,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                Switch(
                    checked = profile.blockEnabled,
                    onCheckedChange = { checked ->
                        if (checked && (apps.isEmpty() || !permsOk)) {
                            hint = if (apps.isEmpty()) "차단할 앱을 먼저 선택해주세요"
                            else "사용 정보 접근 · 오버레이 권한이 필요해요"
                            return@Switch
                        }
                        hint = null
                        scope.launch {
                            container.profileRepository.setBlockEnabled(checked)
                            if (checked) BlockMonitorService.ensureRunning(context)
                            else BlockMonitorService.stop(context)
                        }
                    },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = TC.Accent,
                        checkedThumbColor = androidx.compose.ui.graphics.Color.White,
                        uncheckedTrackColor = TC.Surface3,
                        uncheckedThumbColor = TC.Muted,
                        uncheckedBorderColor = TC.Line2,
                    ),
                )
            }

            hint?.let {
                Text(
                    it,
                    color = TC.Danger,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }

            if (todayBlockedMin > 0) {
                VSpace(10.dp)
                Text(
                    "오늘 차단 앱 사용 ${todayBlockedMin}분 — 시간 통장에서 차감됩니다",
                    color = TC.Danger,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }

            VSpace(18.dp)

            // 차단 앱 그룹 선택
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(TC.Surface)
                    .border(1.dp, TC.Line, RoundedCornerShape(20.dp))
                    .clickable { onPickApps() }
                    .padding(horizontal = 18.dp, vertical = 18.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("📱", fontSize = 22.sp)
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 14.dp),
                ) {
                    Text("차단할 앱 선택", color = TC.Text, fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold)
                    Text(
                        if (apps.isEmpty()) "SNS·영상 앱을 골라주세요" else "${apps.size}개 선택됨",
                        color = TC.Muted,
                        fontSize = 12.5.sp,
                        modifier = Modifier.padding(top = 3.dp),
                    )
                }
                Text("›", color = TC.Muted2, fontSize = 22.sp)
            }

            // 선택된 앱 목록
            if (apps.isNotEmpty()) {
                VSpace(14.dp)
                Column(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(TC.Surface)
                        .padding(horizontal = 18.dp, vertical = 4.dp),
                ) {
                    apps.forEachIndexed { i, app ->
                        AppRow(app)
                        if (i < apps.lastIndex) LineDivider()
                    }
                }
            }

            VSpace(22.dp)
            Text("권한", color = TC.Muted, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            VSpace(10.dp)
            PermissionSection(resumeTick)

            VSpace(16.dp)
            Text(
                "알아두기 · 제조사 배터리 최적화가 감시를 잠시 멈출 수 있어요. 감지에는 1~2초가 걸릴 수 있어요.",
                color = TC.Muted2,
                fontSize = 11.5.sp,
                lineHeight = 17.sp,
            )
            VSpace(40.dp)
        }
    }
}

@Composable
private fun AppRow(app: BlockedApp) {
    val context = LocalContext.current
    val icon = remember(app.packageName) {
        runCatching {
            context.packageManager.getApplicationIcon(app.packageName)
                .toBitmap(96, 96).asImageBitmap()
        }.getOrNull()
    }
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(34.dp).clip(RoundedCornerShape(9.dp)))
        } else {
            Box(
                Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(TC.Surface2),
            )
        }
        Text(
            app.label,
            color = TC.Text,
            fontSize = 14.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(start = 12.dp),
        )
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(7.dp).clip(CircleShape).background(TC.Danger))
    }
}

/** 차단할 앱 고르기 — <queries> MAIN/LAUNCHER 열거 (QUERY_ALL_PACKAGES 미사용, D2) */
@Composable
fun AppPickerScreen(container: AppContainer, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val launcherApps = remember {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val infos = if (Build.VERSION.SDK_INT >= 33) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }
        infos.asSequence()
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != context.packageName }
            .distinctBy { it.first }
            .sortedBy { it.second.lowercase() }
            .toList()
    }

    val selected = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(Unit) {
        val current = container.blockRepository.blockedApps.first()
        current.forEach { selected[it.packageName] = it.label }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(TC.Bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        BackRow(label = "차단", onBack = onBack)
        Text(
            "차단할 앱",
            color = TC.Text,
            fontSize = 27.sp,
            fontWeight = FontWeight.ExtraBold,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        Text(
            "체크한 앱을 열면 차단 화면이 뜨고, 사용한 시간은 통장에서 차감돼요.",
            color = TC.Muted,
            fontSize = 13.5.sp,
            lineHeight = 20.sp,
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 6.dp),
        )

        LazyColumn(
            Modifier
                .weight(1f)
                .padding(horizontal = 24.dp),
        ) {
            items(launcherApps, key = { it.first }) { (pkg, label) ->
                val checked = selected.containsKey(pkg)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            if (checked) selected.remove(pkg) else selected[pkg] = label
                        }
                        .padding(vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val icon = remember(pkg) {
                        runCatching {
                            context.packageManager.getApplicationIcon(pkg)
                                .toBitmap(96, 96).asImageBitmap()
                        }.getOrNull()
                    }
                    if (icon != null) {
                        Image(bitmap = icon, contentDescription = null, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)))
                    } else {
                        Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(TC.Surface2))
                    }
                    Text(
                        label,
                        color = TC.Text,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 13.dp, end = 8.dp),
                    )
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { on ->
                            if (on) selected[pkg] = label else selected.remove(pkg)
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = TC.Accent,
                            uncheckedColor = TC.Muted2,
                            checkmarkColor = androidx.compose.ui.graphics.Color.White,
                        ),
                    )
                }
            }
            item { VSpace(12.dp) }
        }

        Box(Modifier.padding(horizontal = 24.dp, vertical = 14.dp)) {
            Cta(text = "저장 (${selected.size}개)") {
                scope.launch {
                    container.blockRepository.setBlockedApps(
                        selected.map { BlockedApp(it.key, it.value) }.sortedBy { it.label },
                    )
                    if (selected.isEmpty()) {
                        container.profileRepository.setBlockEnabled(false)
                        BlockMonitorService.stop(context)
                    }
                    onBack()
                }
            }
        }
    }
}
