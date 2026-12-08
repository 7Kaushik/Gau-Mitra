package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.MedicalServices
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.ui.graphics.vector.ImageVector
import kotlinx.serialization.Serializable

@Serializable
sealed interface AppRoute {
    @Serializable data object Dashboard : AppRoute
    @Serializable data object Cows : AppRoute
    @Serializable data class CowDetail(val cowId: String) : AppRoute
    @Serializable data object Milk : AppRoute
    @Serializable data object Vaccination : AppRoute
    @Serializable data object Health : AppRoute
    @Serializable data object Breeding : AppRoute
    @Serializable data object Calving : AppRoute
    @Serializable data object Feed : AppRoute
    @Serializable data object Expenses : AppRoute
    @Serializable data object Reports : AppRoute
    @Serializable data object QrScanner : AppRoute
    @Serializable data object Settings : AppRoute
}

enum class SidebarModule(
    val title: String,
    val icon: ImageVector,
    val route: AppRoute
) {
    DASHBOARD("Dashboard", Icons.Default.Dashboard, AppRoute.Dashboard),
    COWS("Cow Profiles", Icons.Default.Pets, AppRoute.Cows),
    MILK("Milk Management", Icons.Default.WaterDrop, AppRoute.Milk),
    VACCINATION("Vaccination", Icons.Default.Vaccines, AppRoute.Vaccination),
    HEALTH("Health Records", Icons.Default.MedicalServices, AppRoute.Health),
    BREEDING("Breeding", Icons.Default.Favorite, AppRoute.Breeding),
    CALVING("Calving Records", Icons.Default.ChildCare, AppRoute.Calving),
    FEED("Feed Management", Icons.Default.Grass, AppRoute.Feed),
    EXPENSES("Expenses", Icons.Default.AccountBalanceWallet, AppRoute.Expenses),
    REPORTS("Reports", Icons.Default.Assessment, AppRoute.Reports),
    QR_SCANNER("QR Scanner", Icons.Default.QrCodeScanner, AppRoute.QrScanner),
    SETTINGS("Settings", Icons.Default.Settings, AppRoute.Settings)
}
