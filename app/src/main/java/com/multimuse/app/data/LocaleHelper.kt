package com.multimuse.app.data

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

/**
 * Terapkan bahasa antarmuka tersimpan ("id" | "en") ke sebuah Context.
 *
 * Dipakai di attachBaseContext() tiap Activity supaya locale berlaku
 * sebelum layout dibuat — tanpa ini, string resource tetap memakai
 * bahasa default sistem walau pengaturan bahasa sudah diganti.
 * Ganti bahasa di Pengaturan memicu Activity.recreate(), sehingga
 * attachBaseContext terpanggil lagi dengan bahasa yang baru.
 */
object LocaleHelper {

    /** Bungkus context dengan locale dari bahasa tersimpan di DataStore. */
    fun wrapContext(context: Context): Context =
        wrapContext(context, context.readSavedLanguage())

    fun wrapContext(context: Context, language: String): Context {
        val locale = Locale.forLanguageTag(if (language == "en") "en" else "id")
        Locale.setDefault(locale)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        return context.createConfigurationContext(config)
    }
}
