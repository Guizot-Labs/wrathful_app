package com.rinaldi.wrathful.data.db

import androidx.room.TypeConverter
import com.rinaldi.wrathful.core.model.AssetCategory
import com.rinaldi.wrathful.core.model.BillFrequency
import com.rinaldi.wrathful.core.model.CardTheme
import com.rinaldi.wrathful.core.model.CardTxnType
import com.rinaldi.wrathful.core.model.CardType
import com.rinaldi.wrathful.core.model.EntryType
import com.rinaldi.wrathful.core.model.PrepaymentEffect
import com.rinaldi.wrathful.core.model.keyedOf
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate

/**
 * Tanggal disimpan sebagai epoch-day (tanpa zona waktu — tanggal kalender pengguna),
 * waktu sebagai epoch-millis UTC, enum sebagai key stabil (bukan ordinal/nama Kotlin).
 */
class Converters {
    @TypeConverter fun localDateToLong(value: LocalDate?): Long? = value?.toEpochDay()
    @TypeConverter fun longToLocalDate(value: Long?): LocalDate? = value?.let(LocalDate::ofEpochDay)

    @TypeConverter fun instantToLong(value: Instant?): Long? = value?.toEpochMilli()
    @TypeConverter fun longToInstant(value: Long?): Instant? = value?.let(Instant::ofEpochMilli)

    @TypeConverter fun stringListToJson(value: List<String>): String = Json.encodeToString(value)
    @TypeConverter fun jsonToStringList(value: String): List<String> =
        runCatching { Json.decodeFromString<List<String>>(value) }.getOrDefault(emptyList())

    @TypeConverter fun cardTypeToKey(v: CardType): String = v.key
    @TypeConverter fun keyToCardType(k: String): CardType = keyedOf(k, CardType.Credit)

    @TypeConverter fun cardThemeToKey(v: CardTheme): String = v.key
    @TypeConverter fun keyToCardTheme(k: String): CardTheme = keyedOf(k, CardTheme.Graphite)

    @TypeConverter fun cardTxnTypeToKey(v: CardTxnType): String = v.key
    @TypeConverter fun keyToCardTxnType(k: String): CardTxnType = keyedOf(k, CardTxnType.Purchase)

    @TypeConverter fun entryTypeToKey(v: EntryType): String = v.key
    @TypeConverter fun keyToEntryType(k: String): EntryType = keyedOf(k, EntryType.Expense)

    @TypeConverter fun assetCategoryToKey(v: AssetCategory): String = v.key
    @TypeConverter fun keyToAssetCategory(k: String): AssetCategory = keyedOf(k, AssetCategory.Other)

    @TypeConverter fun billFrequencyToKey(v: BillFrequency): String = v.key
    @TypeConverter fun keyToBillFrequency(k: String): BillFrequency = keyedOf(k, BillFrequency.Monthly)

    @TypeConverter fun prepaymentEffectToKey(v: PrepaymentEffect): String = v.key
    @TypeConverter fun keyToPrepaymentEffect(k: String): PrepaymentEffect = keyedOf(k, PrepaymentEffect.ShortenTenor)
}
