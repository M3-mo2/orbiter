package com.orbiter.feature.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * The reference's bottom bar order from `bottom_nav_menu.xml`:
 * Home, Search, Create, Me.
 */
enum class HomeTab(val title: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    SEARCH("Search", Icons.Default.Search),
    CREATE("Create", Icons.Default.Add),
    ME("Me", Icons.Default.Person),
}
