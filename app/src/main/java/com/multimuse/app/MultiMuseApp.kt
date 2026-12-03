package com.multimuse.app

import android.app.Application

/**
 * Application utama MultiMuse.
 *
 * PENTING: jangan pernah membuat WebView di sini (atau di proses utama).
 * WebView.setDataDirectorySuffix() harus dipanggil SEBELUM WebView pertama
 * dibuat di sebuah proses, dan itu dilakukan di AccountWebActivity.onCreate()
 * di dalam proses :webview_N milik akun tersebut.
 */
class MultiMuseApp : Application() {
    override fun onCreate() {
        super.onCreate()
    }
}
