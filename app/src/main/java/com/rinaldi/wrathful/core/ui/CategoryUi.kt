package com.rinaldi.wrathful.core.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Label
import androidx.compose.material.icons.automirrored.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.CardGiftcard
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.ChildCare
import androidx.compose.material.icons.outlined.Computer
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.FamilyRestroom
import androidx.compose.material.icons.outlined.FitnessCenter
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.LocalGroceryStore
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.LocalLaundryService
import androidx.compose.material.icons.outlined.Medication
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.SportsSoccer
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Subscriptions
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material.icons.outlined.WorkOutline
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.rinaldi.wrathful.core.designsystem.theme.CategoryPalette
import com.rinaldi.wrathful.core.model.Categories
import com.rinaldi.wrathful.core.model.CategoryInfo

/** Ikon yang bisa dipilih untuk kategori. Key disimpan di database — jangan mengganti key lama. */
object CategoryIcons {
    val all: List<Pair<String, ImageVector>> = listOf(
        "restaurant" to Icons.Outlined.Restaurant,
        "cafe" to Icons.Outlined.LocalCafe,
        "grocery" to Icons.Outlined.LocalGroceryStore,
        "shopping_bag" to Icons.Outlined.ShoppingBag,
        "clothes" to Icons.Outlined.Checkroom,
        "train" to Icons.Outlined.Train,
        "car" to Icons.Outlined.DirectionsCar,
        "fuel" to Icons.Outlined.LocalGasStation,
        "flight" to Icons.Outlined.Flight,
        "home" to Icons.Outlined.Home,
        "bolt" to Icons.Outlined.Bolt,
        "wifi" to Icons.Outlined.Wifi,
        "phone" to Icons.Outlined.PhoneAndroid,
        "subscriptions" to Icons.Outlined.Subscriptions,
        "movie" to Icons.Outlined.Movie,
        "music" to Icons.Outlined.MusicNote,
        "games" to Icons.Outlined.SportsEsports,
        "sports" to Icons.Outlined.SportsSoccer,
        "fitness" to Icons.Outlined.FitnessCenter,
        "hospital" to Icons.Outlined.LocalHospital,
        "medication" to Icons.Outlined.Medication,
        "beauty" to Icons.Outlined.Spa,
        "school" to Icons.Outlined.School,
        "family" to Icons.Outlined.FamilyRestroom,
        "baby" to Icons.Outlined.ChildCare,
        "pets" to Icons.Outlined.Pets,
        "laundry" to Icons.Outlined.LocalLaundryService,
        "repair" to Icons.Outlined.Build,
        "computer" to Icons.Outlined.Computer,
        "gift" to Icons.Outlined.CardGiftcard,
        "celebration" to Icons.Outlined.Cake,
        "charity" to Icons.Outlined.VolunteerActivism,
        "work" to Icons.Outlined.WorkOutline,
        "star" to Icons.Outlined.Star,
        "trending_up" to Icons.AutoMirrored.Outlined.TrendingUp,
        "savings" to Icons.Outlined.Savings,
        "payments" to Icons.Outlined.Payments,
        "label" to Icons.AutoMirrored.Outlined.Label,
        "more" to Icons.Outlined.MoreHoriz,
    )
    private val byKey = all.toMap()
    operator fun get(key: String): ImageVector = byKey[key] ?: Icons.AutoMirrored.Outlined.Label
}

/** Warna kategori dari palet Wrathful. Key disimpan di database. */
object CategoryColors {
    val all: List<Pair<String, Color>> = listOf(
        "rose" to CategoryPalette.rose,
        "orange" to CategoryPalette.orange,
        "amber" to CategoryPalette.amber,
        "green" to CategoryPalette.green,
        "teal" to CategoryPalette.teal,
        "blue" to CategoryPalette.blue,
        "purple" to CategoryPalette.purple,
        "slate" to CategoryPalette.slate,
    )
    private val byKey = all.toMap()
    operator fun get(key: String): Color = byKey[key] ?: CategoryPalette.slate
}

/** Kategori terkini (bawaan + buatan pengguna), disediakan oleh shell. */
val LocalCategories = staticCompositionLocalOf { Categories.Default }

val CategoryInfo.iconVector: ImageVector get() = CategoryIcons[icon]
val CategoryInfo.tint: Color get() = CategoryColors[color]

/** Nama tampilan: nama dari pengguna, atau nama bawaan sesuai bahasa. */
@Composable
@ReadOnlyComposable
fun CategoryInfo.label(): String = name ?: builtin?.let { stringResource(it.label) } ?: key

/** Info kategori untuk key yang tersimpan di data. */
@Composable
@ReadOnlyComposable
fun categoryOf(key: String?): CategoryInfo = LocalCategories.current[key]
