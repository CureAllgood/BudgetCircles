package com.budgetcircles.app

import android.content.Intent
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
import com.budgetcircles.app.widget.BudgetCirclesWidgetProvider
import kotlinx.coroutines.flow.Flow
import java.io.File

class MainActivity : ComponentActivity() {

    private val repository by lazy {
        BudgetRepository(
            dataStore = JsonFileBudgetDataStore(
                file = File(filesDir, "budget_circles_data.json")
            ),
            onDataPersisted = {
                BudgetCirclesWidgetProvider.requestUpdate(applicationContext)
            }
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

        handleWidgetIntent(intent)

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

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(EXTRA_OPEN_NUMPAD, false) == true) {
            viewModel.openNumpad()
            intent.removeExtra(EXTRA_OPEN_NUMPAD)
        }
    }

    companion object {
        const val EXTRA_OPEN_NUMPAD = "com.budgetcircles.app.OPEN_NUMPAD"
    }
}
