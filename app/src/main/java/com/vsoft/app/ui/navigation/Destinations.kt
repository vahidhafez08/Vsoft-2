package com.vsoft.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.ui.graphics.vector.ImageVector
import com.vsoft.app.util.AppLocale

enum class Destination(val route: String, val icon: ImageVector) {
    Home("home", Icons.Filled.Home),
    Finance("finance", Icons.Filled.AccountBalanceWallet),
    Tasks("tasks", Icons.Filled.TaskAlt),
    Reports("reports", Icons.Filled.BarChart),
    More("more", Icons.Filled.Apps);

    val label: String
        get() = if (AppLocale.isFa) {
            when (this) {
                Home -> "خانه"
                Finance -> "مالی"
                Tasks -> "کارها"
                Reports -> "گزارش‌ها"
                More -> "بیشتر"
            }
        } else {
            when (this) {
                Home -> "Home"
                Finance -> "Finance"
                Tasks -> "Tasks"
                Reports -> "Reports"
                More -> "More"
            }
        }
}
