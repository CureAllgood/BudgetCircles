package com.budgetcircles.app

import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.layout.WindowInfoTracker
import androidx.window.layout.WindowLayoutInfo
import com.budgetcircles.app.data.BudgetRepository
import com.budgetcircles.app.data.JsonFileBudgetDataStore
import com.budgetcircles.app.ui.BudgetCirclesApp
import com.budgetcircles.app.ui.BudgetViewModel
import com.budgetcircles.app.ui.theme.BudgetCirclesTheme
import kotlinx.coroutines.flow.Flow
import java.io.File

class MainActivity : ComponentActivity() {

    private val repository by lazy {
        BudgetRepository(
            dataStore = JsonFileBudgetDataStore(
                file = File(filesDir, "budget_circles_data.json")
            )
        )
    }

    private val viewModel: BudgetViewModel by viewModels {
        BudgetViewModel.Factory(repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        val windowLayoutInfoFlow: Flow<WindowLayoutInfo> =
            WindowInfoTracker.getOrCreate(this).windowLayoutInfo(this)

        setContent {
            val windowLayoutInfo by windowLayoutInfoFlow.collectAsStateWithLifecycle(initialValue = null)
            BudgetCirclesTheme {
                BudgetCirclesApp(
                    viewModel = viewModel,
                    windowLayoutInfo = windowLayoutInfo
                )
            }
        }
    }
}
