package com.tmp.fileadmin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import com.tmp.fileadmin.core.shizuku.ShizukuStatus
import com.tmp.fileadmin.ui.onboarding.ShizukuOnboardingScreen
import com.tmp.fileadmin.ui.pager.MainPagerScreen
import com.tmp.fileadmin.ui.theme.TmpFileManagerTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            TmpFileManagerTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    TmpFileManagerRoot()
                }
            }
        }
    }
}

@Composable
fun TmpFileManagerRoot() {
    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext
            as TmpFileManagerApp
    val status by app.shizukuStateManager.status.collectAsState()

    when (status) {
        ShizukuStatus.READY -> MainPagerScreen()
        else -> ShizukuOnboardingScreen(
            onRefresh = { app.shizukuStateManager.refreshStatus() }
        )
    }
}