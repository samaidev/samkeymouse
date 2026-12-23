package com.keymote.remote.transport

import android.content.Context
import android.content.ContextWrapper
import android.content.res.Configuration
import android.os.LocaleList
import java.util.Locale

/**
 * 运行时按用户选择覆盖界面语言。
 * 取值：system = 跟随系统；zh = 简体中文；en = English。
 */
object LocaleHelper {

    fun localeFor(lang: String): Locale = when (lang) {
        "zh" -> Locale("zh", "CN")
        "en" -> Locale("en")
        else -> Locale.getDefault()
    }

    fun wrap(context: Context, lang: String): ContextWrapper {
        val locale = localeFor(lang)
        val config = Configuration(context.resources.configuration)
        config.setLocale(locale)
        config.setLocales(LocaleList(locale))
        val ctx = context.createConfigurationContext(config)
        return ContextWrapper(ctx)
    }

    /** 当前上下文配置语言是否与用户选择一致（system 时跟随系统默认）。 */
    fun matches(context: Context, lang: String): Boolean {
        val expected = localeFor(lang)
        val current = context.resources.configuration.locale
        return expected.language.equals(current.language, ignoreCase = true)
    }

    fun tag(lang: String): String = lang
}
