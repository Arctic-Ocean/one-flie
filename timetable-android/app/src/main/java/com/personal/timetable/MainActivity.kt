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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.personal.timetable.ui.editor.EditorScreen
import com.personal.timetable.ui.theme.AppTheme
import com.personal.timetable.ui.theme.TimetableTheme
import com.personal.timetable.ui.today.TodayScreen
import java.time.LocalDate

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            TimetableTheme {
                AskNotificationPermission()
                AppNavigation()
            }
        }
    }
}

private const val NO_DATE = Long.MIN_VALUE

@Composable
private fun AppNavigation() {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = "main") {
        composable("main") {
            MainScreen(
                onAdd = { date -> nav.navigate("editor?date=${date.toEpochDay()}") },
                onOpen = { id -> nav.navigate("editor?id=$id") },
            )
        }
        composable(
            route = "editor?id={id}&date={date}",
            arguments = listOf(
                navArgument("id") { type = NavType.LongType; defaultValue = 0L },
                navArgument("date") { type = NavType.LongType; defaultValue = NO_DATE },
            ),
        ) { entry ->
            val id = entry.arguments?.getLong("id") ?: 0L
            val date = entry.arguments?.getLong("date") ?: NO_DATE
            EditorScreen(
                todoId = id,
                initialDate = if (date == NO_DATE) LocalDate.now() else LocalDate.ofEpochDay(date),
                onDone = { nav.popBackStack() },
            )
        }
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
private fun MainScreen(onAdd: (LocalDate) -> Unit, onOpen: (Long) -> Unit) {
    val c = AppTheme.colors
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
                Tab.DAY -> TodayScreen(onAdd = onAdd, onOpen = onOpen)
                else -> ComingSoon(tab.label)
            }
        }
    }
}

@Composable
private fun ComingSoon(label: String) {
    val c = AppTheme.colors
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("$label 계획", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = c.text)
        Text(
            "2차 버전에서 추가할 화면이에요.",
            fontSize = 14.sp,
            color = c.text2,
            modifier = Modifier.padding(top = 8.dp),
        )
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
