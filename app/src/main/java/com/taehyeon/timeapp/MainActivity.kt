package com.taehyeon.timeapp

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.lifecycleScope
import com.taehyeon.timeapp.service.BlockMonitorService
import com.taehyeon.timeapp.ui.TimesNavHost
import com.taehyeon.timeapp.ui.theme.TimesTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = appContainer

        // 시작 목적지 결정 (신규 설치 = 완전한 0에서 시작)
        val onboarded = runBlocking { container.profileRepository.profile.first().onboardingDone }

        // 프로세스 킬로 끊긴 세션 복구 (완료된 집중은 입금)
        lifecycleScope.launch {
            val recovered = container.recoverSessionIfNeeded()
            if (recovered != null) {
                Toast.makeText(
                    this@MainActivity,
                    "지난 집중 세션 +${recovered}분이 입금됐어요",
                    Toast.LENGTH_LONG,
                ).show()
            }
        }

        setContent {
            TimesTheme {
                TimesNavHost(container = container, startOnboarded = onboarded)
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // OEM이 감시 서비스를 죽였을 수 있으므로 앱 재진입 시 재가동
        lifecycleScope.launch {
            val enabled = appContainer.profileRepository.profile.first().blockEnabled
            if (enabled && BlockMonitorService.canRun(this@MainActivity)) {
                BlockMonitorService.ensureRunning(this@MainActivity)
            }
        }
    }
}
