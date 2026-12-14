package com.rinaldi.wrathful

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/** WorkManager diinisialisasi di sini (bukan otomatis) agar Worker bisa memakai injeksi Hilt. */
@HiltAndroidApp
class WrathfulApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().setWorkerFactory(workerFactory).build()
}
