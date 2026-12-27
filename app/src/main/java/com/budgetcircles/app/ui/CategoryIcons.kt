package com.budgetcircles.app.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalCafe
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Star
import androidx.compose.ui.graphics.vector.ImageVector

data class CategoryIconOption(
    val key: String,
    val label: String,
    val icon: ImageVector
)

object CategoryIcons {
    val all: List<CategoryIconOption> = listOf(
        CategoryIconOption("groceries", "Groceries", Icons.Rounded.ShoppingCart),
        CategoryIconOption("dining", "Dining", Icons.Rounded.Restaurant),
        CategoryIconOption("coffee", "Coffee", Icons.Rounded.LocalCafe),
        CategoryIconOption("transit", "Transit", Icons.Rounded.DirectionsCar),
        CategoryIconOption("shopping", "Shopping", Icons.Rounded.ShoppingBag),
        CategoryIconOption("travel", "Travel", Icons.Rounded.Flight),
        CategoryIconOption("savings", "Savings", Icons.Rounded.Savings),
        CategoryIconOption("bank", "Reserve", Icons.Rounded.AccountBalance),
        CategoryIconOption("home", "Home", Icons.Rounded.Home),
        CategoryIconOption("bills", "Bills", Icons.Rounded.Bolt),
        CategoryIconOption("entertainment", "Fun", Icons.Rounded.Movie),
        CategoryIconOption("tech", "Tech", Icons.Rounded.Devices),
        CategoryIconOption("health", "Health", Icons.Rounded.Favorite),
        CategoryIconOption("fitness", "Fitness", Icons.Rounded.FitnessCenter),
        CategoryIconOption("gift", "Gifts", Icons.Rounded.CardGiftcard),
        CategoryIconOption("pets", "Pets", Icons.Rounded.Pets),
        CategoryIconOption("education", "School", Icons.Rounded.School),
        CategoryIconOption("star", "Goal", Icons.Rounded.Star)
    )

    private val byKey: Map<String, ImageVector> = all.associate { it.key to it.icon }

    fun iconFor(key: String): ImageVector = byKey[key] ?: Icons.Rounded.Star
}
