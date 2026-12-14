package com.rinaldi.wrathful.core.model

/** Warna aksen yang bisa dipilih pengguna. [key] disimpan di DataStore — jangan diubah. */
enum class Accent(val key: String) {
    Graphite("graphite"),
    Blue("blue"),
    Burgundy("burgundy"),
    Green("green"),
    Orange("orange"),
    Pink("pink"),
    Purple("purple"),
    Teal("teal");

    companion object {
        val Default = Graphite
        fun fromKey(key: String?): Accent = entries.firstOrNull { it.key == key } ?: Default
    }
}

/** Mode tema. Gelap adalah default (app dirancang dark-first). */
enum class ThemeMode(val key: String) {
    Dark("dark"),
    Light("light"),
    System("system");

    companion object {
        val Default = Dark
        fun fromKey(key: String?): ThemeMode = entries.firstOrNull { it.key == key } ?: Default
    }
}
