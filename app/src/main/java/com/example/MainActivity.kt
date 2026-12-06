package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.MovieCreation
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.screens.CameraScreen
import com.example.ui.screens.GalleryScreen
import com.example.ui.screens.KiAttacksScreen
import com.example.ui.screens.TransformationsScreen
import com.example.ui.screens.VideoStudioScreen
import com.example.ui.theme.DeepVoid
import com.example.ui.theme.DragonCamTheme
import com.example.ui.theme.ElevatedPanel
import com.example.ui.theme.KiGold
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SaiyanOrange
import com.example.viewmodel.DragonCamViewModel
import java.io.File

private enum class DragonSection(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    CAMERA("camera", "Camera", Icons.Rounded.CameraAlt, Icons.Outlined.CameraAlt),
    TRANSFORM("transforms", "Forms", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    KI_ATTACKS("ki_attacks", "Ki Blast", Icons.Rounded.Bolt, Icons.Outlined.Bolt),
    STUDIO("studio", "Studio", Icons.Rounded.MovieCreation, Icons.Outlined.MovieCreation),
    GALLERY("gallery", "Gallery", Icons.Rounded.PhotoLibrary, Icons.Outlined.PhotoLibrary),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            DragonCamTheme {
                DragonCamApp()
            }
        }
    }
}

@Composable
fun DragonCamApp(
    viewModel: DragonCamViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 700.dp

        if (useRail) {
            Row(modifier = Modifier.fillMaxSize()) {
                NavigationRail(
                    containerColor = ObsidianSurface,
                    contentColor = Color.White,
                ) {
                    DragonSection.entries.forEach { section ->
                        val selected = currentDestination?.hierarchy?.any { it.route == section.route } == true
                        NavigationRailItem(
                            selected = selected,
                            onClick = { navigateTo(section.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) section.selectedIcon else section.unselectedIcon,
                                    contentDescription = section.label,
                                )
                            },
                            label = { Text(section.label) },
                            colors = NavigationRailItemDefaults.colors(
                                selectedIconColor = DeepVoid,
                                selectedTextColor = KiGold,
                                indicatorColor = SaiyanOrange,
                                unselectedIconColor = Color.White.copy(alpha = 0.65f),
                                unselectedTextColor = Color.White.copy(alpha = 0.65f),
                            ),
                            modifier = Modifier.testTag("nav_${section.route}"),
                        )
                    }
                }
                DragonNavHost(
                    navController = navController,
                    viewModel = viewModel,
                    onNavigate = ::navigateTo,
                    modifier = Modifier.weight(1f),
                )
            }
        } else {
            Scaffold(
                containerColor = DeepVoid,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    NavigationBar(
                        containerColor = ObsidianSurface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        DragonSection.entries.forEach { section ->
                            val selected = currentDestination?.hierarchy?.any { it.route == section.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(section.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) section.selectedIcon else section.unselectedIcon,
                                        contentDescription = section.label,
                                    )
                                },
                                label = { Text(section.label, maxLines = 1) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = DeepVoid,
                                    selectedTextColor = KiGold,
                                    indicatorColor = SaiyanOrange,
                                    unselectedIconColor = Color.White.copy(alpha = 0.65f),
                                    unselectedTextColor = Color.White.copy(alpha = 0.65f),
                                ),
                                modifier = Modifier.testTag("nav_${section.route}"),
                            )
                        }
                    }
                },
            ) { innerPadding ->
                DragonNavHost(
                    navController = navController,
                    viewModel = viewModel,
                    onNavigate = ::navigateTo,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                )
            }
        }
    }
}

@Composable
private fun DragonNavHost(
    navController: androidx.navigation.NavHostController,
    viewModel: DragonCamViewModel,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    NavHost(
        navController = navController,
        startDestination = DragonSection.CAMERA.route,
        modifier = modifier,
    ) {
        composable(DragonSection.CAMERA.route) {
            CameraScreen(viewModel = viewModel)
        }
        composable(DragonSection.TRANSFORM.route) {
            TransformationsScreen(
                viewModel = viewModel,
                onOpenCamera = { onNavigate(DragonSection.CAMERA.route) },
            )
        }
        composable(DragonSection.KI_ATTACKS.route) {
            KiAttacksScreen(
                viewModel = viewModel,
                onOpenCamera = { onNavigate(DragonSection.CAMERA.route) },
            )
        }
        composable(DragonSection.STUDIO.route) {
            VideoStudioScreen(
                viewModel = viewModel,
                onOpenGallery = { onNavigate(DragonSection.GALLERY.route) },
            )
        }
        composable(DragonSection.GALLERY.route) {
            GalleryScreen(
                viewModel = viewModel,
                onOpenCamera = { onNavigate(DragonSection.CAMERA.route) },
                onEditInStudio = { item ->
                    viewModel.loadVideoIntoStudio(
                        uri = Uri.fromFile(File(item.filePath)),
                        title = item.title,
                        transformationId = item.transformationId,
                    )
                    onNavigate(DragonSection.STUDIO.route)
                },
            )
        }
    }
}
