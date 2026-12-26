package com.gl2027.antigvty01

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gl2027.antigvty01.ui.navigation.AppRoute
import com.gl2027.antigvty01.ui.screens.doctools.DocToolsScreen
import com.gl2027.antigvty01.ui.screens.dues.BondDuesScreen
import com.gl2027.antigvty01.ui.screens.home.HomeScreen
import com.gl2027.antigvty01.ui.screens.khata.KhataRegisterScreen
import com.gl2027.antigvty01.ui.screens.printstudio.PrintStudioScreen
import com.gl2027.antigvty01.ui.theme.GL2027Theme
import com.gl2027.antigvty01.ui.theme.GLColors
import com.gl2027.antigvty01.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {
    private val vm: MainViewModel by viewModels()

    private val notifPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Permission result handled gracefully by ReminderScheduler */ }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }

        handleIncomingIntent(intent)

        setContent {
            GL2027Theme {
                val navController = rememberNavController()
                val snackbarHostState = remember { SnackbarHostState() }
                val navBackStack by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStack?.destination?.route ?: AppRoute.HOME.route
                val pendingDues by vm.pendingDues.collectAsStateWithLifecycle()
                val navTarget by vm.navTarget.collectAsStateWithLifecycle()

                LaunchedEffect(Unit) {
                    vm.messages.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                LaunchedEffect(navTarget) {
                    val target = navTarget ?: return@LaunchedEffect
                    navController.navigate(target) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                    vm.consumeNavTarget()
                }

                fun navigateTo(route: AppRoute) {
                    navController.navigate(route.route) {
                        popUpTo(navController.graph.startDestinationId) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        NavigationBar(
                            containerColor = Color.White,
                            tonalElevation = 4.dp
                        ) {
                            AppRoute.entries.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTo(tab) },
                                    icon = {
                                        if (tab == AppRoute.DUES && pendingDues.isNotEmpty()) {
                                            BadgedBox(
                                                badge = {
                                                    Badge(containerColor = GLColors.BrickRed, contentColor = Color.White) {
                                                        Text("${pendingDues.size}", fontSize = 9.sp)
                                                    }
                                                }
                                            ) {
                                                Icon(tab.icon, contentDescription = tab.label)
                                            }
                                        } else {
                                            Icon(tab.icon, contentDescription = tab.label)
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            fontSize = 11.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = GLColors.Navy,
                                        selectedTextColor = GLColors.Navy,
                                        indicatorColor = Color(0xFFDCE8F4),
                                        unselectedIconColor = GLColors.TextMuted,
                                        unselectedTextColor = GLColors.TextMuted
                                    )
                                )
                            }
                        }
                    }
                ) { paddingValues ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(paddingValues)
                    ) {
                        NavHost(navController = navController, startDestination = AppRoute.HOME.route) {
                            composable(AppRoute.HOME.route) {
                                HomeScreen(vm = vm, onNavigate = ::navigateTo)
                            }
                            composable(AppRoute.DOCS.route) {
                                DocToolsScreen(vm = vm)
                            }
                            composable(AppRoute.PRINT.route) {
                                PrintStudioScreen(vm = vm)
                            }
                            composable(AppRoute.DUES.route) {
                                BondDuesScreen(vm = vm)
                            }
                            composable(AppRoute.KHATA.route) {
                                KhataRegisterScreen(vm = vm)
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return

        // Handle notification tap routing
        intent.getStringExtra("open_tab")?.let { tab ->
            vm.requestNavigate(tab)
            intent.removeExtra("open_tab")
        }

        val action = intent.action ?: return
        val type = intent.type.orEmpty().lowercase()

        when (action) {
            Intent.ACTION_SEND -> {
                val streamUri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(Intent.EXTRA_STREAM)
                }
                if (streamUri != null) {
                    if (type.startsWith("image/")) {
                        vm.handleSharedImages(listOf(streamUri))
                    } else if (type.contains("pdf")) {
                        vm.handleSharedPdf(streamUri)
                    }
                }
            }
            Intent.ACTION_SEND_MULTIPLE -> {
                val uris: ArrayList<Uri>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableArrayListExtra(Intent.EXTRA_STREAM)
                }
                if (!uris.isNullOrEmpty() && type.startsWith("image/")) {
                    vm.handleSharedImages(uris)
                }
            }
        }
    }
}
