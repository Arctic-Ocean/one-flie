package com.personal.timetable

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.personal.timetable.data.AppSettings
import com.personal.timetable.data.PlanLevel
import com.personal.timetable.ui.CarryoverDialog
import com.personal.timetable.ui.MainViewModel
import com.personal.timetable.ui.editor.EditorScreen
import com.personal.timetable.ui.plan.AddGoal
import com.personal.timetable.ui.plan.MonthScreen
import com.personal.timetable.ui.plan.PlanViewModel
import com.personal.timetable.ui.plan.StatsScreen
import com.personal.timetable.ui.plan.WeekScreen
import com.personal.timetable.ui.plan.YearScreen
import com.personal.timetable.ui.settings.SettingsScreen
import com.personal.timetable.ui.theme.AppTheme
import com.personal.timetable.ui.theme.TimetableTheme
import com.personal.timetable.ui.today.TodayScreen
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val settingsFlow = (application as TimetableApp).container.settings.settings
        setContent {
            val settings by settingsFlow.collectAsStateWithLifecycle(initialValue = AppSettings())
            TimetableTheme(mode = settings.theme) {
                AskNotificationPermission()
                AppNavigation()
                CarryoverPrompt()
            }
        }
    }
}

private const val NO_DATE = Long.MIN_VALUE

private const val NO_PARENT = 0L

@Composable
private fun AppNavigation() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "main") {
        composable("main") {
            MainScreen(
                onAdd = { date -> nav.navigate("editor?date=${date.toEpochDay()}") },
                onOpen = { id -> nav.navigate("editor?id=$id") },
                onAddGoal = { level, due, parent ->
                    nav.navigate("editor?date=${due.toEpochDay()}&goal=${level.name}&parent=${parent ?: NO_PARENT}")
                },
                onSettings = { nav.navigate("settings") },
            )
        }
        composable("settings") {
            SettingsScreen(onBack = { nav.popBackStack() })
        }
        composable(
            route = "editor?id={id}&date={date}&goal={goal}&parent={parent}",
            arguments = listOf(
                navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                navArgument("date") { type = NavType.LongType; defaultValue = NO_DATE },
                navArgument("goal") { type = NavType.StringType; defaultValue = "" },
                navArgument("parent") { type = NavType.LongType; defaultValue = NO_PARENT },
            ),
        ) { entry ->
            val args = entry.arguments
            val id = args?.getLong("id") ?: 0L
            val date = args?.getLong("date") ?: NO_DATE
            val goal = args?.getString("goal").orEmpty()
            val parent = args?.getLong("parent") ?: NO_PARENT
            EditorScreen(
                todoId = id,
                initialDate = if (date == NO_DATE) LocalDate.now() else LocalDate.ofEpochDay(date),
                onDone = { nav.popBackStack() },
                goalLevel = PlanLevel.entries.firstOrNull { it.name == goal },
                parentId = parent.takeIf { it != NO_PARENT },
            )
        }
    }
}

/** 어제 못 끝낸 일 물어보기 — 앱이 화면에 나올 때마다 확인합니다. */
@Composable
private fun CarryoverPrompt() {
    val vm: MainViewModel = viewModel(factory = MainViewModel.Factory)
    val pending by vm.pending.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { vm.check() }
    if (pending.isNotEmpty()) {
        CarryoverDialog(items = pending, onApply = vm::apply, onLater = vm::later)
    }
}

private enum class Tab(val label: String, val icon: ImageVector) {
    DAY("하루", Icons.Outlined.Home),
    WEEK("주간", Icons.AutoMirrored.Outlined.List),
    MONTH("월간", Icons.Outlined.DateRange),
    YEAR("연간", Icons.Outlined.Star),
    STATS("기록", Icons.Outlined.CheckCircle),
}

@Composable
private fun MainScreen(
    onAdd: (LocalDate) -> Unit,
    onOpen: (Long) -> Unit,
    onAddGoal: AddGoal,
    onSettings: () -> Unit,
) {
    val c = AppTheme.colors
    val planVm: PlanViewModel = viewModel(factory = PlanViewModel.Factory)
    var tab by rememberSaveable { mutableStateOf(Tab.DAY) }
    Scaffold(
        containerColor = c.bg,
        bottomBar = {
            NavigationBar(containerColor = c.surface, tonalElevation = 0.dp) {
                Tab.entries.forEach { t ->
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(t.icon, contentDescription = null) },
                        label = { Text(t.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = c.accent,
                            selectedTextColor = c.accent,
                            indicatorColor = c.surface2,
                            unselectedIconColor = c.text3,
                            unselectedTextColor = c.text3,
                        ),
                    )
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            when (tab) {
                Tab.DAY -> TodayScreen(onAdd = onAdd, onOpen = onOpen, onSettings = onSettings)
                Tab.WEEK -> WeekScreen(planVm, onOpen = onOpen, onAddGoal = onAddGoal)
                Tab.MONTH -> MonthScreen(planVm, onOpen = onOpen, onAddGoal = onAddGoal)
                Tab.YEAR -> YearScreen(planVm, onOpen = onOpen, onAddGoal = onAddGoal)
                Tab.STATS -> StatsScreen(planVm, onSettings = onSettings)
            }
        }
    }
}

@Composable
private fun AskNotificationPermission() {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        if (!granted) launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
}
