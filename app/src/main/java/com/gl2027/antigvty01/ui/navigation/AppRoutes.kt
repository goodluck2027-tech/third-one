package com.gl2027.antigvty01.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Print
import androidx.compose.ui.graphics.vector.ImageVector

enum class AppRoute(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Rounded.Home),
    DOCS("docs", "Word/OCR", Icons.Rounded.Description),
    PRINT("print", "Print", Icons.Rounded.Print),
    DUES("dues", "Dues", Icons.Rounded.NotificationsActive),
    KHATA("khata", "Khata", Icons.Rounded.AccountBalanceWallet)
}
