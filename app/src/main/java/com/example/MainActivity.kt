package com.example

import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.engine.player.PlayerSkin
import com.example.ui.BlockWildViewModel
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.CreateWorldScreen
import com.example.ui.screens.GamePlayScreen
import com.example.ui.screens.MainMenuScreen
import com.example.ui.screens.MyWorldsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.BlockWildTheme

private object Routes {
    const val MAIN_MENU = "main_menu"
    const val CREATE_WORLD = "create_world"
    const val MY_WORLDS = "my_worlds"
    const val SETTINGS = "settings"
    const val ABOUT = "about"
    const val PLAY = "play"
}

interface GameplayControllerListener {
    fun onGamepadKeyEvent(event: KeyEvent): Boolean
    fun onGamepadMotionEvent(event: MotionEvent): Boolean
}

class MainActivity : ComponentActivity() {
    private var activeGameplayListener: GameplayControllerListener? = null

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (activeGameplayListener?.onGamepadKeyEvent(event) == true) {
            return true
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchGenericMotionEvent(ev: MotionEvent): Boolean {
        if (activeGameplayListener?.onGamepadMotionEvent(ev) == true) {
            return true
        }
        return super.dispatchGenericMotionEvent(ev)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Immersive sticky bars for uninterrupted landscape 3D gameplay
        WindowCompat.getInsetsController(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }

        setContent {
            BlockWildTheme {
                val vm: BlockWildViewModel = viewModel()
                val worlds by vm.worlds.collectAsStateWithLifecycle()
                val settings by vm.settings.collectAsStateWithLifecycle()
                val activeEngine by vm.activeEngine.collectAsStateWithLifecycle()
                val saveBannerVisible by vm.saveBannerVisible.collectAsStateWithLifecycle()

                val navController = rememberNavController()

                NavHost(
                    navController = navController,
                    startDestination = Routes.MAIN_MENU
                ) {
                    composable(Routes.MAIN_MENU) {
                        MainMenuScreen(
                            latestWorld = worlds.firstOrNull(),
                            worldCount = worlds.size,
                            selectedSkin = PlayerSkin.fromId(settings.selectedSkinId),
                            onSelectSkin = { skin ->
                                vm.updateSettings { it.copy(selectedSkinId = skin.id) }
                            },
                            onContinueLatest = { worldId ->
                                vm.launchWorld(worldId) {
                                    navController.navigate(Routes.PLAY) {
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onCreateWorld = { navController.navigate(Routes.CREATE_WORLD) },
                            onMyWorlds = { navController.navigate(Routes.MY_WORLDS) },
                            onSettings = { navController.navigate(Routes.SETTINGS) },
                            onAbout = { navController.navigate(Routes.ABOUT) }
                        )
                    }

                    composable(Routes.CREATE_WORLD) {
                        CreateWorldScreen(
                            onBack = { navController.popBackStack() },
                            onCreateWorld = { name, seed, mode, difficulty ->
                                vm.createAndLaunchWorld(name, seed, mode, difficulty) {
                                    navController.navigate(Routes.PLAY) {
                                        popUpTo(Routes.MAIN_MENU)
                                        launchSingleTop = true
                                    }
                                }
                            }
                        )
                    }

                    composable(Routes.MY_WORLDS) {
                        MyWorldsScreen(
                            worlds = worlds,
                            onBack = { navController.popBackStack() },
                            onCreateWorld = { navController.navigate(Routes.CREATE_WORLD) },
                            onPlayWorld = { worldId ->
                                vm.launchWorld(worldId) {
                                    navController.navigate(Routes.PLAY) {
                                        popUpTo(Routes.MAIN_MENU)
                                        launchSingleTop = true
                                    }
                                }
                            },
                            onRenameWorld = { id, newName -> vm.renameWorld(id, newName) },
                            onDeleteWorld = { id -> vm.deleteWorld(id) }
                        )
                    }

                    composable(Routes.SETTINGS) {
                        SettingsScreen(
                            settings = settings,
                            onApplyPreset = { preset -> vm.applyGraphicsPreset(preset) },
                            onUpdateSettings = { transform -> vm.updateSettings(transform) },
                            onBack = { navController.popBackStack() }
                        )
                    }

                    composable(Routes.ABOUT) {
                        AboutScreen(onBack = { navController.popBackStack() })
                    }

                    composable(Routes.PLAY) {
                        val engine = activeEngine
                        if (engine != null) {
                            GamePlayScreen(
                                engine = engine,
                                settings = settings,
                                saveBannerVisible = saveBannerVisible,
                                onSaveWorld = { vm.saveActiveWorld(showBanner = true) },
                                onApplyPreset = { preset -> vm.applyGraphicsPreset(preset) },
                                onUpdateSettings = { transform -> vm.updateSettings(transform) },
                                onRegisterControllerListener = { listener -> activeGameplayListener = listener },
                                onExitToMenu = {
                                    activeGameplayListener = null
                                    vm.exitActiveWorld {
                                        navController.popBackStack(Routes.MAIN_MENU, inclusive = false)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
