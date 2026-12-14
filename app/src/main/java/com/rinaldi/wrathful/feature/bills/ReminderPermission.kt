package com.rinaldi.wrathful.feature.bills

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.rinaldi.wrathful.work.BillNotifications

/**
 * Mengaktifkan pengingat: di Android 13+ minta izin notifikasi dulu, dan hanya menyalakan
 * preferensi kalau izinnya diberikan. Mematikan tidak perlu izin.
 */
@Composable
fun rememberReminderToggle(onChange: (Boolean) -> Unit): (Boolean) -> Unit {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        onChange(granted)
    }
    return { enable ->
        when {
            !enable -> onChange(false)
            BillNotifications.canPost(context) -> onChange(true)
            Build.VERSION.SDK_INT >= 33 -> launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> onChange(false) // notifikasi dimatikan di pengaturan sistem
        }
    }
}
