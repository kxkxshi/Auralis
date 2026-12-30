/*
 * Auralis - by Pradeep A V A
 * Modified in December 2026, based on:
 * Velune - by Nikhil
 * Nikhil
 * Licensed Under GPL-3.0
 */



package com.pradeep.auralis

import android.Manifest
import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.ForegroundServiceStartNotAllowedException
import android.content.ComponentName
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastAny
import androidx.compose.ui.util.fastForEach
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.window.core.layout.WindowSizeClass
import coil3.imageLoader
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import com.pradeep.auralis.constants.AppBarHeight
import com.pradeep.auralis.constants.AppLanguageKey
import com.pradeep.auralis.constants.AuroraMovesKey
import com.pradeep.auralis.constants.CustomThemeColorKey
import com.pradeep.auralis.constants.DarkModeKey
import com.pradeep.auralis.constants.DefaultOpenTabKey
import com.pradeep.auralis.constants.DisableScreenshotKey
import com.pradeep.auralis.constants.DockMargin
import com.pradeep.auralis.constants.DynamicThemeKey
import com.pradeep.auralis.constants.IsUserNameAskedKey
import com.pradeep.auralis.constants.LiquidGlassKey
import com.pradeep.auralis.constants.MiniPlayerBottomSpacing
import com.pradeep.auralis.constants.MiniPlayerHeight
import com.pradeep.auralis.constants.NavigationBarAnimationSpec
import com.pradeep.auralis.constants.NavigationBarHeight
import com.pradeep.auralis.constants.PauseSearchHistoryKey
import com.pradeep.auralis.constants.PureBlackKey
import com.pradeep.auralis.constants.SYSTEM_DEFAULT
import com.pradeep.auralis.constants.SearchSource
import com.pradeep.auralis.constants.SlimNavBarHeight
import com.pradeep.auralis.constants.SlimNavBarKey
import com.pradeep.auralis.constants.StopMusicOnTaskClearKey
import com.pradeep.auralis.constants.UseNewMiniPlayerDesignKey
import com.pradeep.auralis.constants.UseSystemFontKey
import com.pradeep.auralis.constants.UserNameKey
import com.pradeep.auralis.db.MusicDatabase
import com.pradeep.auralis.db.entities.SearchHistory
import com.pradeep.auralis.extensions.toMediaItem
import com.pradeep.auralis.innertube.YouTube
import com.pradeep.auralis.innertube.models.SongItem
import com.pradeep.auralis.playback.DownloadUtil
import com.pradeep.auralis.playback.MusicService
import com.pradeep.auralis.playback.MusicService.MusicBinder
import com.pradeep.auralis.playback.PlayerConnection
import com.pradeep.auralis.playback.queues.ListQueue
import com.pradeep.auralis.together.TogetherOnlineLink
import com.pradeep.auralis.ui.component.AnnouncementDialog
import com.pradeep.auralis.ui.component.AuroraLights
import com.pradeep.auralis.ui.component.BottomSheetMenu
import com.pradeep.auralis.ui.component.BottomSheetPage
import com.pradeep.auralis.ui.component.COLLAPSED_ANCHOR
import com.pradeep.auralis.ui.component.DISMISSED_ANCHOR
import com.pradeep.auralis.ui.component.EXPANDED_ANCHOR
import com.pradeep.auralis.ui.component.FrostedWhileCovered
import com.pradeep.auralis.ui.component.IconButton
import com.pradeep.auralis.ui.component.LastTouch
import com.pradeep.auralis.ui.component.LiquidNavigationBar
import com.pradeep.auralis.ui.component.LocalBottomSheetPageState
import com.pradeep.auralis.ui.component.LocalGlassBackdrop
import com.pradeep.auralis.ui.component.LocalLiquidGlassEnabled
import com.pradeep.auralis.ui.component.LocalMenuState
import com.pradeep.auralis.ui.component.LocalSnowCover
import com.pradeep.auralis.ui.component.MainTabsHost
import com.pradeep.auralis.ui.component.SeasonalEffect
import com.pradeep.auralis.ui.component.SeasonalEffectType
import com.pradeep.auralis.ui.component.SnowCover
import com.pradeep.auralis.ui.component.TabBadge
import com.pradeep.auralis.ui.component.TopSearch
import com.pradeep.auralis.ui.component.UpdateDialog
import com.pradeep.auralis.ui.component.ambientBackground
import com.pradeep.auralis.ui.component.liquidGlass
import com.pradeep.auralis.ui.component.recordBackdrop
import com.pradeep.auralis.ui.component.rememberBottomSheetState
import com.pradeep.auralis.ui.component.rememberGlassBackdrop
import com.pradeep.auralis.ui.component.rememberMainTabsState
import com.pradeep.auralis.ui.component.rememberSeasonalEffect
import com.pradeep.auralis.ui.component.rememberSeasonalTheme
import com.pradeep.auralis.ui.component.shimmer.ShimmerTheme
import com.pradeep.auralis.ui.component.snowPile
import com.pradeep.auralis.ui.component.supportsGlassBlur
import com.pradeep.auralis.ui.menu.YouTubeSongMenu
import com.pradeep.auralis.ui.player.BottomSheetPlayer
import com.pradeep.auralis.ui.screens.MainTabScreen
import com.pradeep.auralis.ui.screens.NameQuestionScreen
import com.pradeep.auralis.ui.screens.NavTransitions
import com.pradeep.auralis.ui.screens.Screens
import com.pradeep.auralis.ui.screens.navigateToTab
import com.pradeep.auralis.ui.screens.navigationBuilder
import com.pradeep.auralis.ui.screens.search.LocalSearchScreen
import com.pradeep.auralis.ui.screens.search.OnlineSearchScreen
import com.pradeep.auralis.ui.screens.settings.DarkMode
import com.pradeep.auralis.ui.screens.settings.NavigationTab
import com.pradeep.auralis.ui.theme.AuralisLook
import com.pradeep.auralis.ui.theme.AuralisTheme
import com.pradeep.auralis.ui.theme.ColorSaver
import com.pradeep.auralis.ui.theme.DefaultThemeColor
import com.pradeep.auralis.ui.theme.extractThemeColor
import com.pradeep.auralis.ui.theme.palette
import com.pradeep.auralis.ui.utils.appBarScrollBehavior
import com.pradeep.auralis.ui.utils.backToMain
import com.pradeep.auralis.ui.utils.resetHeightOffset
import com.pradeep.auralis.utils.CrashReports
import com.pradeep.auralis.utils.PreferenceStore
import com.pradeep.auralis.utils.RemoteFeature
import com.pradeep.auralis.utils.RemoteSettings
import com.pradeep.auralis.utils.SyncUtils
import com.pradeep.auralis.utils.UiQuiet
import com.pradeep.auralis.utils.UsageStats
import com.pradeep.auralis.utils.dataStore
import com.pradeep.auralis.utils.get
import com.pradeep.auralis.utils.rememberEnumPreference
import com.pradeep.auralis.utils.rememberPreference
import com.pradeep.auralis.utils.reportException
import com.pradeep.auralis.utils.setAppLocale
import com.pradeep.auralis.utils.togetherDisplayName
import com.pradeep.auralis.viewmodels.HomeViewModel
import com.valentinilk.shimmer.LocalShimmerTheme
import dagger.hilt.android.AndroidEntryPoint
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Suppress("DEPRECATION", "ASSIGNED_BUT_NEVER_ACCESSED_VARIABLE")
@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    @Inject
    lateinit var database: MusicDatabase

    @Inject
    lateinit var downloadUtil: DownloadUtil

    @Inject
    lateinit var syncUtils: SyncUtils

    /** The newest link sent to the app, until the UI has opened it. */
    private var pendingIntent by mutableStateOf<Intent?>(null)
    private var pendingDeepLinkSong: PendingDeepLinkSong? = null
    private var pendingTogetherJoinLink: String? = null

    private var playerConnection by mutableStateOf<PlayerConnection?>(null)
    private var isMusicServiceBound = false

    private val serviceConnection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName?,
                service: IBinder?,
            ) {
                isMusicServiceBound = true
                if (service is MusicBinder) {
                    playerConnection =
                        PlayerConnection(this@MainActivity, service, database, lifecycleScope)
                    playPendingDeepLinkSongIfReady()
                    joinPendingTogetherIfReady()
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                isMusicServiceBound = false
                playerConnection?.dispose()
                playerConnection = null
            }
        }

    private data class PendingDeepLinkSong(
        val mediaItem: MediaItem,
    )

    private fun playPendingDeepLinkSongIfReady() {
        val pending = pendingDeepLinkSong ?: return
        val connection = playerConnection ?: return
        pendingDeepLinkSong = null
        connection.playQueue(ListQueue(items = listOf(pending.mediaItem)))
    }

    private fun joinPendingTogetherIfReady() {
        val pending = pendingTogetherJoinLink ?: return
        val connection = playerConnection ?: return
        pendingTogetherJoinLink = null
        lifecycleScope.launch(Dispatchers.IO) {
            val displayName =
                runCatching { dataStore.data.first() }.getOrNull().togetherDisplayName(this@MainActivity)
            withContext(Dispatchers.Main) {
                val code = TogetherOnlineLink.decode(pending)
                if (code != null) {
                    connection.service.joinTogetherOnline(code, displayName)
                } else {
                    connection.service.joinTogether(pending, displayName)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        startMusicServiceSafely()
        isMusicServiceBound =
            bindService(
                Intent(this, MusicService::class.java),
                serviceConnection,
                BIND_AUTO_CREATE
            )
        playPendingDeepLinkSongIfReady()
        RemoteSettings.refresh(applicationContext)
        CrashReports.send(applicationContext)
    }

    private fun safeUnbindMusicService() {
        if (!isMusicServiceBound) return
        try {
            unbindService(serviceConnection)
        } catch (e: IllegalArgumentException) {
        } catch (e: Exception) {
            reportException(e)
        } finally {
            isMusicServiceBound = false
        }
    }

    private fun isAppInForeground(): Boolean {
        val activityManager = getSystemService(ACTIVITY_SERVICE) as ActivityManager
        val appProcesses = activityManager.runningAppProcesses ?: return false
        val packageName = packageName
        return appProcesses.any { processInfo ->
            processInfo.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND &&
                    processInfo.processName == packageName
        }
    }

    private fun startMusicServiceSafely() {
        val startIntent = Intent(this, MusicService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                if (isAppInForeground()) {
                    startService(startIntent)
                }
            } catch (e: ForegroundServiceStartNotAllowedException) {
                reportException(e)
            } catch (e: IllegalStateException) {
                reportException(e)
            } catch (e: SecurityException) {
                reportException(e)
            } catch (e: Exception) {
                reportException(e)
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                startService(startIntent)
            } catch (e: IllegalStateException) {
                reportException(e)
            } catch (e: SecurityException) {
                reportException(e)
            } catch (e: Exception) {
                reportException(e)
            }
        } else {
            try {
                startService(startIntent)
            } catch (e: Exception) {
                reportException(e)
            }
        }
    }

    override fun onStop() {
        safeUnbindMusicService()
        super.onStop()
    }

    override fun onDestroy() {
        super.onDestroy()
        val shouldStopOnTaskClear =
            if (!isFinishing) {
                false
            } else {
                dataStore.get(StopMusicOnTaskClearKey, false)
            }

        if (shouldStopOnTaskClear) {
            safeUnbindMusicService()
            stopService(Intent(this, MusicService::class.java))
            playerConnection = null
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntent = intent
    }

    @SuppressLint("UnusedMaterial3ScaffoldPaddingParameter")
    @OptIn(ExperimentalMaterial3Api::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingIntent = intent
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LTR
        WindowCompat.setDecorFitsSystemWindows(window, false)
        preferHighestRefreshRate()

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val initialLocale = PreferenceStore.get(AppLanguageKey)
                ?.takeUnless { it == SYSTEM_DEFAULT }
                ?.let { Locale.forLanguageTag(it) }
                ?: Locale.getDefault()
            setAppLocale(this, initialLocale)

            lifecycleScope.launch(Dispatchers.IO) {
                runCatching {
                    dataStore.data.first()[AppLanguageKey]
                }.onSuccess { lang ->
                    val targetLocale = lang
                        ?.takeUnless { it == SYSTEM_DEFAULT }
                        ?.let { Locale.forLanguageTag(it) }
                        ?: Locale.getDefault()
                    if (targetLocale != initialLocale) {
                        withContext(Dispatchers.Main) {
                            setAppLocale(this@MainActivity, targetLocale)
                            recreate()
                        }
                    }
                }
            }
        }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                while (true) {
                    UsageStats.checkIn(applicationContext)
                    delay(60_000L)
                }
            }
        }

        lifecycleScope.launch(Dispatchers.IO) {
            dataStore.data
                .map { it[DisableScreenshotKey] ?: false }
                .distinctUntilChanged()
                .collectLatest {
                    withContext(Dispatchers.Main) {
                        if (it) {
                            window.setFlags(
                                WindowManager.LayoutParams.FLAG_SECURE,
                                WindowManager.LayoutParams.FLAG_SECURE,
                            )
                        } else {
                            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                        }
                    }
                }
        }

        setContent {
            val notificationPermissionLauncher =
                rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { isGranted ->
                    if (isGranted) {
                        playerConnection?.service?.refreshPlaybackNotification()
                    }
                }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            // Use remembered instances so the same state object is used everywhere
            // (previously retrieving the composition local directly created different
            // instances in different composition scopes which caused the update
            // bottom sheet to not appear and overlay interactions to be blocked).
            val bottomSheetPageState = remember { com.pradeep.auralis.ui.component.BottomSheetPageState() }
            val menuState = remember { com.pradeep.auralis.ui.component.MenuState() }
            LocalUriHandler.current

            val enableDynamicTheme by rememberPreference(DynamicThemeKey, defaultValue = false)
            val customThemeColorValue by rememberPreference(CustomThemeColorKey, defaultValue = "default")
            val darkTheme by rememberEnumPreference(DarkModeKey, defaultValue = DarkMode.ON)
            val useSystemFont by rememberPreference(UseSystemFontKey, defaultValue = false)
            val isSystemInDarkTheme = isSystemInDarkTheme()
            val useDarkTheme =
                remember(darkTheme, isSystemInDarkTheme) {
                    if (darkTheme == DarkMode.AUTO) isSystemInDarkTheme else darkTheme == DarkMode.ON
                }
            LaunchedEffect(useDarkTheme) {
                setSystemBarAppearance(useDarkTheme)
            }
            val pureBlackEnabled by rememberPreference(PureBlackKey, defaultValue = false)
            val pureBlack = pureBlackEnabled && useDarkTheme

            val customLook = remember(customThemeColorValue) { AuralisLook.find(customThemeColorValue) }
            val isAurora = customLook == AuralisLook.Aurora && !enableDynamicTheme && useDarkTheme
            val auroraMoves by rememberPreference(AuroraMovesKey, defaultValue = true)
            val customThemeSeedPalette = remember(customThemeColorValue) {
                if (customLook != null || customThemeColorValue.startsWith("#")) {
                    null
                } else if (customThemeColorValue.startsWith("seedPalette:")) {
                    com.pradeep.auralis.ui.theme.ThemeSeedPaletteCodec.decodeFromPreference(customThemeColorValue)
                } else {
                    com.pradeep.auralis.ui.screens.settings.ThemePalettes
                        .findById(customThemeColorValue)
                        ?.let {
                            com.pradeep.auralis.ui.theme.ThemeSeedPalette(
                                primary = it.primary,
                                secondary = it.secondary,
                                tertiary = it.tertiary,
                                neutral = it.neutral,
                            )
                        }
                }
            }

            val customThemeColor = remember(customThemeColorValue, customThemeSeedPalette) {
                if (customThemeColorValue.startsWith("#")) {
                    try {
                        val colorString = customThemeColorValue.removePrefix("#")
                        Color(android.graphics.Color.parseColor("#$colorString"))
                    } catch (e: Exception) {
                        DefaultThemeColor
                    }
                } else {
                    customLook?.base ?: customThemeSeedPalette?.primary ?: DefaultThemeColor
                }
            }

            var themeColor by rememberSaveable(stateSaver = ColorSaver) {
                mutableStateOf(DefaultThemeColor)
            }

            LaunchedEffect(playerConnection, enableDynamicTheme, isSystemInDarkTheme, customThemeColor) {
                val playerConnection = playerConnection
                if (!enableDynamicTheme || playerConnection == null) {
                    themeColor = if (!enableDynamicTheme) customThemeColor else DefaultThemeColor
                    return@LaunchedEffect
                }
                playerConnection.service.currentMediaMetadata.collectLatest { song ->
                    if (song != null) {
                        withContext(Dispatchers.Default) {
                            try {
                                val result = imageLoader.execute(
                                    ImageRequest
                                        .Builder(this@MainActivity)
                                        .data(song.thumbnailUrl)
                                        .allowHardware(false)
                                        .build(),
                                )
                                val extractedColor = result.image?.toBitmap()?.extractThemeColor()
                                withContext(Dispatchers.Main) {
                                    themeColor = extractedColor ?: DefaultThemeColor
                                }
                            } catch (e: Exception) {
                                withContext(Dispatchers.Main) {
                                    themeColor = DefaultThemeColor
                                }
                            }
                        }
                    } else {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            themeColor = DefaultThemeColor
                        } else {
                            themeColor = customThemeColor
                        }
                    }
                }
            }

            val seasonalTheme = rememberSeasonalTheme()
            val seasonalEffect = rememberSeasonalEffect(seasonalTheme)
            val snowCover = remember(seasonalEffect) {
                if (seasonalEffect == SeasonalEffectType.Snow) SnowCover() else null
            }
            val seasonalPalette = remember(seasonalTheme) { seasonalTheme?.palette() }
            val showsAurora = isAurora && seasonalPalette == null

            AuralisTheme(
                darkTheme = useDarkTheme,
                pureBlack = pureBlack,
                themeColor = themeColor,
                look = customLook.takeIf { !enableDynamicTheme },
                seedPalette = if (!enableDynamicTheme) customThemeSeedPalette else null,
                seasonalPalette = seasonalPalette,
                useSystemFont = useSystemFont,
            ) {
                BoxWithConstraints(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .background(
                                if (pureBlack) Color.Black else MaterialTheme.colorScheme.background
                            )
                ) {
                    val focusManager = LocalFocusManager.current
                    val density = LocalDensity.current
                    val windowsInsets = WindowInsets.systemBars
                    val bottomInset = with(density) { windowsInsets.getBottom(density).toDp() }
                    WindowInsets.systemBars.asPaddingValues().calculateBottomPadding()

                    val useRail = currentWindowAdaptiveInfo().windowSizeClass
                        .isWidthAtLeastBreakpoint(WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND)

                    val navController = rememberNavController()
                    val homeViewModel: HomeViewModel = hiltViewModel()
                    val navBackStackEntry by navController.currentBackStackEntryAsState()
                    val (_) = rememberSaveable { mutableStateOf("home") }
                    val currentRoute = navBackStackEntry?.destination?.route
                    val isYearInMusicScreen = currentRoute == "year_in_music"

                    val navigationItems = remember { Screens.MainScreens }
                    val mainTabs = rememberMainTabsState(Screens.MainScreens.map { it.route })
                    val prefersGlass by rememberPreference(LiquidGlassKey, defaultValue = true)
                    val remoteConfig by RemoteSettings.config.collectAsState()
                    val glassEnabled = prefersGlass && remoteConfig.isOn(RemoteFeature.LiquidGlass)
                    val glassBackdrop = rememberGlassBackdrop()
                    var isNameAsked by rememberPreference(IsUserNameAskedKey, defaultValue = false)
                    var userName by rememberPreference(UserNameKey, defaultValue = "")
                    // Web pages draw through their own surface, so they aren't recorded for the glass.
                    val isWebScreen = currentRoute == "login"
                    val (slimNav) = rememberPreference(SlimNavBarKey, defaultValue = false)
                    val (useNewMiniPlayerDesign) = rememberPreference(UseNewMiniPlayerDesignKey, defaultValue = true)
                    val defaultOpenTab by rememberEnumPreference(DefaultOpenTabKey, NavigationTab.HOME)
                    val pauseSearchHistory by rememberPreference(PauseSearchHistoryKey, defaultValue = false)
                    val tabOpenedFromShortcut =
                        remember {
                            when (intent?.action) {
                                ACTION_LIBRARY -> NavigationTab.LIBRARY
                                else -> null
                            }
                        }


                    val chat = playerConnection?.service?.togetherChat?.state?.collectAsState()
                    val isChatOn by remember { RemoteSettings.isOnFlow(RemoteFeature.TogetherChat) }
                        .collectAsState(initial = true)
                    val unreadMessages = chat?.value?.unread?.takeIf { isChatOn } ?: 0
                    val tabBadges = remember(unreadMessages) { mapOf(Screens.Together.route to unreadMessages) }

                    val topLevelScreens =
                        listOf(
                            Screens.Home.route,
                            Screens.Together.route,
                            Screens.Stats.route,
                            Screens.History.route,
                            Screens.Library.route,
                        )

                    val (query, onQueryChange) =
                        rememberSaveable(stateSaver = TextFieldValue.Saver) {
                            mutableStateOf(TextFieldValue())
                        }

                    var active by rememberSaveable {
                        mutableStateOf(false)
                    }

                    // Every search starts online, because the library search has no suggestions
                    var searchSource by rememberSaveable { mutableStateOf(SearchSource.ONLINE) }

                    val onActiveChange: (Boolean) -> Unit = { newActive ->
                        active = newActive
                        if (!newActive) {
                            searchSource = SearchSource.ONLINE
                            focusManager.clearFocus()
                            if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) {
                                onQueryChange(TextFieldValue())
                            }
                        }
                    }

                    val searchBarFocusRequester = remember { FocusRequester() }

                    val onSearch: (String) -> Unit = {
                        if (it.isNotEmpty()) {
                            onActiveChange(false)
                            navController.navigate("search/${URLEncoder.encode(it, "UTF-8")}")
                            if (!pauseSearchHistory) {
                                database.query {
                                    insert(SearchHistory(query = it))
                                }
                            }
                        }
                    }

                    var openSearchImmediately: Boolean by remember {
                        mutableStateOf(intent?.action == ACTION_SEARCH)
                    }

                    val shouldShowSearchBar =
                        remember(active, navBackStackEntry) {
                            active ||
                                    navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } ||
                                    navBackStackEntry?.destination?.route?.startsWith("search/") == true
                        }

                    val shouldShowNavigationBar =
                        remember(navBackStackEntry, active) {
                            navBackStackEntry?.destination?.route == null ||
                                    navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } &&
                                    !active
                        }

                    fun getBottomNavPadding(): Dp {
                        return if (shouldShowNavigationBar && !useRail) {
                            if (slimNav) SlimNavBarHeight else NavigationBarHeight
                        } else {
                            0.dp
                        }
                    }

                    val floatingBarsBottomPadding = 8.dp
                    val navVisibleHeight = if (slimNav) SlimNavBarHeight else NavigationBarHeight

                    val bottomNavigationBarHeight by animateDpAsState(
                        targetValue = if (shouldShowNavigationBar && !useRail) navVisibleHeight else 0.dp,
                        animationSpec = NavigationBarAnimationSpec,
                        label = "",
                    )

                    val playerBottomSheetState =
                        rememberBottomSheetState(
                            dismissedBound = 0.dp,
                            collapsedBound =
                                bottomInset +
                                        (if (shouldShowNavigationBar && !useRail) floatingBarsBottomPadding else 0.dp) +
                                        getBottomNavPadding() +
                                        (if (useNewMiniPlayerDesign) MiniPlayerBottomSpacing else 0.dp) +
                                        MiniPlayerHeight,
                            expandedBound = maxHeight,
                        )

                    var yearInMusicSavedPlayerAnchor by rememberSaveable { mutableIntStateOf(-1) }

                    LaunchedEffect(isYearInMusicScreen) {
                        val controller = WindowCompat.getInsetsController(window, window.decorView)
                        if (isYearInMusicScreen) {
                            controller.systemBarsBehavior =
                                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
                            controller.hide(WindowInsetsCompat.Type.statusBars())
                        } else {
                            controller.show(WindowInsetsCompat.Type.statusBars())
                        }
                    }

                    LaunchedEffect(isYearInMusicScreen, playerConnection) {
                        val player = playerConnection?.player ?: return@LaunchedEffect

                        if (isYearInMusicScreen) {
                            if (yearInMusicSavedPlayerAnchor == -1) {
                                yearInMusicSavedPlayerAnchor =
                                    when {
                                        playerBottomSheetState.isExpanded -> EXPANDED_ANCHOR
                                        playerBottomSheetState.isCollapsed -> COLLAPSED_ANCHOR
                                        playerBottomSheetState.isDismissed -> DISMISSED_ANCHOR
                                        else -> COLLAPSED_ANCHOR
                                    }
                            }

                            if (!playerBottomSheetState.isDismissed) {
                                playerBottomSheetState.dismiss()
                            }
                        } else if (yearInMusicSavedPlayerAnchor != -1) {
                            val anchorToRestore = yearInMusicSavedPlayerAnchor
                            yearInMusicSavedPlayerAnchor = -1

                            if (player.currentMediaItem == null) {
                                playerBottomSheetState.dismiss()
                            } else {
                                when (anchorToRestore) {
                                    EXPANDED_ANCHOR -> playerBottomSheetState.expandSoft()
                                    COLLAPSED_ANCHOR -> playerBottomSheetState.collapseSoft()
                                    DISMISSED_ANCHOR -> playerBottomSheetState.dismiss()
                                    else -> playerBottomSheetState.collapseSoft()
                                }
                            }
                        }
                    }

                    val playerAwareWindowInsets =
                        remember(
                            useRail,
                            bottomInset,
                            shouldShowNavigationBar,
                            playerBottomSheetState.isDismissed,
                        ) {
                            var bottom = bottomInset
                            if (shouldShowNavigationBar && !useRail) bottom += getBottomNavPadding()
                            if (!playerBottomSheetState.isDismissed) bottom += MiniPlayerHeight
                            windowsInsets
                                .only((if(useRail) {
                                    WindowInsetsSides.Right
                                } else WindowInsetsSides.Horizontal) + WindowInsetsSides.Top)
                                .add(WindowInsets(top = AppBarHeight, bottom = bottom))
                        }

                    // The tabs keep their padding when another screen covers them, so they needn't be laid out again.
                    val tabWindowInsets =
                        remember(useRail, bottomInset, slimNav, playerBottomSheetState.isDismissed) {
                            var bottom = bottomInset
                            if (!useRail) bottom += navVisibleHeight
                            if (!playerBottomSheetState.isDismissed) bottom += MiniPlayerHeight
                            windowsInsets
                                .only((if (useRail) WindowInsetsSides.Right else WindowInsetsSides.Horizontal) + WindowInsetsSides.Top)
                                .add(WindowInsets(top = AppBarHeight, bottom = bottom))
                        }

                    appBarScrollBehavior(
                        canScroll = {
                            navBackStackEntry?.destination?.route?.startsWith("search/") == false &&
                                    (playerBottomSheetState.isCollapsed || playerBottomSheetState.isDismissed)
                        }
                    )

                    val searchBarScrollBehavior =
                        appBarScrollBehavior(
                            canScroll = {
                                navBackStackEntry?.destination?.route?.startsWith("search/") == false &&
                                        (playerBottomSheetState.isCollapsed || playerBottomSheetState.isDismissed)
                            },
                        )
                    val topAppBarScrollBehavior =
                        appBarScrollBehavior(
                            canScroll = {
                                navBackStackEntry?.destination?.route?.startsWith("search/") == false &&
                                        (playerBottomSheetState.isCollapsed || playerBottomSheetState.isDismissed)
                            },
                        )

                    var previousRoute by rememberSaveable { mutableStateOf<String?>(null) }

                    LaunchedEffect(navBackStackEntry) {
                        val currentRoute = navBackStackEntry?.destination?.route
                        val wasOnNonTopLevelScreen = previousRoute != null &&
                                previousRoute !in topLevelScreens &&
                                previousRoute?.startsWith("search/") != true
                        val isReturningToHomeOrLibrary = currentRoute == Screens.Home.route ||
                                currentRoute == Screens.Library.route

                        if (wasOnNonTopLevelScreen && isReturningToHomeOrLibrary) {
                            searchBarScrollBehavior.state.resetHeightOffset()
                            topAppBarScrollBehavior.state.resetHeightOffset()
                        }

                        previousRoute = currentRoute

                        if (navBackStackEntry?.destination?.route?.startsWith("search/") == true) {
                            val searchQuery =
                                withContext(Dispatchers.IO) {
                                    if (navBackStackEntry
                                            ?.arguments
                                            ?.getString(
                                                "query",
                                            )!!
                                            .contains(
                                                "%",
                                            )
                                    ) {
                                        navBackStackEntry?.arguments?.getString(
                                            "query",
                                        )!!
                                    } else {
                                        URLDecoder.decode(
                                            navBackStackEntry?.arguments?.getString("query")!!,
                                            "UTF-8"
                                        )
                                    }
                                }
                            onQueryChange(
                                TextFieldValue(
                                    searchQuery,
                                    TextRange(searchQuery.length)
                                )
                            )
                        } else if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } || navBackStackEntry?.destination?.route in topLevelScreens) {
                            onQueryChange(TextFieldValue())
                            searchBarScrollBehavior.state.resetHeightOffset()
                            topAppBarScrollBehavior.state.resetHeightOffset()
                        }
                    }
                    LaunchedEffect(active) {
                        if (active) {
                            searchBarScrollBehavior.state.resetHeightOffset()
                            topAppBarScrollBehavior.state.resetHeightOffset()
                            searchBarFocusRequester.requestFocus()
                        }
                    }

                    // The sheet state is recreated when its bounds change, which can happen while
                    // the effect below waits for the last session to be restored.
                    val currentPlayerBottomSheetState by rememberUpdatedState(playerBottomSheetState)

                    LaunchedEffect(playerConnection) {
                        val player = playerConnection?.player ?: return@LaunchedEffect
                        val connection = playerConnection ?: return@LaunchedEffect
                        connection.queueRestoreCompleted.first { it }
                        if (player.currentMediaItem == null) {
                            if (!currentPlayerBottomSheetState.isDismissed) {
                                currentPlayerBottomSheetState.dismiss()
                            }
                        } else {
                            if (!isYearInMusicScreen && currentPlayerBottomSheetState.isDismissed) {
                                currentPlayerBottomSheetState.collapseSoft()
                            }
                        }
                    }

                    DisposableEffect(playerConnection, playerBottomSheetState) {
                        val player =
                            playerConnection?.player ?: return@DisposableEffect onDispose { }
                        // The last song can be back before anyone listens for it.
                        if (player.currentMediaItem != null && playerBottomSheetState.isDismissed && !isYearInMusicScreen) {
                            playerBottomSheetState.collapseSoft()
                        }
                        val listener =
                            object : Player.Listener {
                                override fun onMediaItemTransition(
                                    mediaItem: MediaItem?,
                                    reason: Int,
                                ) {
                                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED &&
                                        mediaItem != null &&
                                        playerBottomSheetState.isDismissed &&
                                        !isYearInMusicScreen
                                    ) {
                                        playerBottomSheetState.collapseSoft()
                                    }
                                }
                            }
                        player.addListener(listener)
                        onDispose {
                            player.removeListener(listener)
                        }
                    }

                    var shouldShowTopBar by rememberSaveable { mutableStateOf(false) }

                    LaunchedEffect(navBackStackEntry) {
                        shouldShowTopBar =
                            !active && navBackStackEntry?.destination?.route in topLevelScreens && navBackStackEntry?.destination?.route != "settings"
                    }

                    val coroutineScope = rememberCoroutineScope()
                    var sharedSong: SongItem? by remember {
                        mutableStateOf(null)
                    }

                    LaunchedEffect(pendingIntent) {
                        val link = pendingIntent ?: return@LaunchedEffect
                        pendingIntent = null
                        handleDeepLinkIntent(link, navController)
                    }

                    remember(navBackStackEntry) {
                        when (navBackStackEntry?.destination?.route) {
                            Screens.Home.route -> R.string.home
                            Screens.Search.route -> R.string.search
                            Screens.Library.route -> R.string.filter_library
                            else -> null
                        }
                    }

                    CompositionLocalProvider(
                        LocalDatabase provides database,
                        LocalContentColor provides if (pureBlack) Color.White else contentColorFor(MaterialTheme.colorScheme.surface),
                        LocalPlayerConnection provides playerConnection,
                        LocalPlayerAwareWindowInsets provides playerAwareWindowInsets,
                        LocalDownloadUtil provides downloadUtil,
                        LocalShimmerTheme provides ShimmerTheme,
                        LocalSyncUtils provides syncUtils,
                        LocalBottomSheetPageState provides bottomSheetPageState,
                        LocalMenuState provides menuState,
                        LocalLiquidGlassEnabled provides glassEnabled,
                        LocalSnowCover provides snowCover,
                    ) {
                        if (isNameAsked) {
                            AnnouncementDialog()
                            UpdateDialog()
                        }

                        FrostedWhileCovered(
                            overlayVisible = { menuState.isVisible || bottomSheetPageState.isVisible }
                        ) {
                            Row {
                                AnimatedVisibility(useRail && shouldShowNavigationBar) {
                                    NavigationRail(
                                        containerColor = if(pureBlack) Color.Black else MaterialTheme.colorScheme.surfaceContainer,
                                        contentColor = if(pureBlack) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                        header = { Spacer(Modifier.height(24.dp)) }
                                    ) {
                                        navigationItems.fastForEach { screen ->
                                            val isSelected =
                                                navBackStackEntry?.destination?.hierarchy?.any { it.route == screen.route } == true

                                            NavigationRailItem(
                                                selected = isSelected,
                                                icon = {
                                                    BadgedBox(badge = { TabBadge(tabBadges[screen.route]) }) {
                                                        Icon(
                                                            painter = painterResource(
                                                                id = if (isSelected) screen.iconIdActive else screen.iconIdInactive
                                                            ),
                                                            contentDescription = stringResource(screen.titleId),
                                                        )
                                                    }
                                                },
                                                label = {
                                                    if (!slimNav) {
                                                        Text(
                                                            text = stringResource(screen.titleId),
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }

                                                },
                                                onClick = {
                                                    val wasPlayerActive = playerBottomSheetState.isExpanded

                                                    if(wasPlayerActive) {
                                                        playerBottomSheetState.collapse(spring())
                                                    }

                                                    if (isSelected) {
                                                        if(wasPlayerActive) return@NavigationRailItem

                                                        navController.currentBackStackEntry?.savedStateHandle?.set("scrollToTop", true)
                                                        coroutineScope.launch {
                                                            searchBarScrollBehavior.state.resetHeightOffset()
                                                        }
                                                    } else {
                                                        navController.navigate(screen.route) {
                                                            popUpTo(navController.graph.startDestinationId) {
                                                                saveState = true
                                                            }
                                                            launchSingleTop = true
                                                            restoreState = true
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    }
                                }

                                Scaffold(
                                    containerColor = Color.Transparent,
                                    contentColor = LocalContentColor.current,
                                    topBar = {
                                        CompositionLocalProvider(LocalGlassBackdrop provides glassBackdrop) {
                                            if (shouldShowTopBar) {
                                                val isTransparentTopBarScreen = navBackStackEntry?.destination?.route in listOf(
                                                    Screens.Home.route,
                                                    Screens.Together.route,
                                                    Screens.Library.route,
                                                    Screens.History.route,
                                                    Screens.Stats.route
                                                )

                                                val shouldShowBlurBackground = remember(navBackStackEntry) {
                                                    isTransparentTopBarScreen
                                                }

                                                val scrimColor = if (pureBlack) Color.Black else MaterialTheme.colorScheme.background
                                                val currentScrollBehavior = if (isTransparentTopBarScreen) searchBarScrollBehavior else topAppBarScrollBehavior

                                                Box(
                                                    modifier = Modifier.offset {
                                                        IntOffset(
                                                            x = 0,
                                                            y = currentScrollBehavior.state.heightOffset.toInt()
                                                        )
                                                    }
                                                ) {
                                                    // Gradient shadow background
                                                    if (shouldShowBlurBackground) {
                                                        Box(
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(AppBarHeight + with(LocalDensity.current) {
                                                                    WindowInsets.systemBars.getTop(LocalDensity.current).toDp()
                                                                })
                                                                .background(
                                                                    Brush.verticalGradient(
                                                                        colors = listOf(
                                                                            scrimColor.copy(alpha = 0.9f),
                                                                            scrimColor.copy(alpha = 0.72f),
                                                                            scrimColor.copy(alpha = 0.36f),
                                                                            Color.Transparent
                                                                        )
                                                                    )
                                                                )
                                                        )
                                                    }

                                                    TopAppBar(
                                                        windowInsets = WindowInsets.safeDrawing.only((if(useRail) {
                                                            WindowInsetsSides.Right
                                                        } else WindowInsetsSides.Horizontal) + WindowInsetsSides.Top),
                                                        title = {
                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                // app icon
                                                                Image(
                                                                    painter = painterResource(id = R.drawable.auralis_favicon),
                                                                    contentDescription = "Auralis logo",
                                                                    modifier = Modifier
                                                                        .size(35.dp)
                                                                        .padding(end = 6.dp)
                                                                )

                                                                Text(
                                                                    text = stringResource(R.string.app_name),
                                                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                                                    maxLines = 1,
                                                                    overflow = TextOverflow.Ellipsis
                                                                )
                                                            }
                                                        },

                                                        actions = {
                                                            Row(
                                                                modifier = Modifier
                                                                    .padding(end = 8.dp)
                                                                    .snowPile()
                                                                    .liquidGlass(RoundedCornerShape(50))
                                                                    .padding(horizontal = 2.dp)
                                                            ) {
                                                                IconButton(onClick = { onActiveChange(true) }) {
                                                                    Icon(
                                                                        painter = painterResource(R.drawable.search),
                                                                        contentDescription = stringResource(R.string.search)
                                                                    )
                                                                }

                                                                IconButton(onClick = { navController.navigate("settings") }) {
                                                                    Icon(
                                                                        painter = painterResource(R.drawable.settings),
                                                                        contentDescription = "Settings",
                                                                        modifier = Modifier.size(24.dp)
                                                                    )
                                                                }
                                                            }
                                                        },
                                                        scrollBehavior = currentScrollBehavior,
                                                        colors = TopAppBarDefaults.topAppBarColors(
                                                            containerColor = if (isTransparentTopBarScreen) Color.Transparent else if (pureBlack) Color.Black else MaterialTheme.colorScheme.surface,
                                                            scrolledContainerColor = if (isTransparentTopBarScreen) Color.Transparent else if (pureBlack) Color.Black else MaterialTheme.colorScheme.surface,
                                                            titleContentColor = MaterialTheme.colorScheme.onSurface,
                                                            actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                    )
                                                }
                                            }
                                            AnimatedVisibility(
                                                visible = active || navBackStackEntry?.destination?.route?.startsWith("search/") == true,
                                                enter = fadeIn(animationSpec = tween(durationMillis = 300)),
                                                exit = fadeOut(animationSpec = tween(durationMillis = 200))
                                            ) {
                                                TopSearch(
                                                    query = query,
                                                    onQueryChange = onQueryChange,
                                                    onSearch = onSearch,
                                                    active = active,
                                                    onActiveChange = onActiveChange,
                                                    placeholder = {
                                                        Text(
                                                            text = stringResource(
                                                                when (searchSource) {
                                                                    SearchSource.LOCAL -> R.string.search_library
                                                                    SearchSource.ONLINE -> R.string.search_auralis
                                                                }
                                                            ),
                                                        )
                                                    },
                                                    leadingIcon = {
                                                        IconButton(
                                                            onClick = {
                                                                when {
                                                                    active -> onActiveChange(false)
                                                                    !navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } -> {
                                                                        navController.navigateUp()
                                                                    }

                                                                    else -> onActiveChange(true)
                                                                }
                                                            },
                                                            onLongClick = {
                                                                when {
                                                                    active -> {}
                                                                    !navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } -> {
                                                                        navController.backToMain()
                                                                    }
                                                                    else -> {}
                                                                }
                                                            },
                                                        ) {
                                                            Icon(
                                                                painterResource(
                                                                    if (active ||
                                                                        !navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }
                                                                    ) {
                                                                        R.drawable.arrow_back
                                                                    } else {
                                                                        R.drawable.search
                                                                    },
                                                                ),
                                                                contentDescription = if (active || !navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route }) "Back" else "Search",
                                                            )
                                                        }
                                                    },
                                                    trailingIcon = {
                                                        Row {
                                                            if (active) {
                                                                if (query.text.isNotEmpty()) {
                                                                    IconButton(
                                                                        onClick = {
                                                                            onQueryChange(
                                                                                TextFieldValue(
                                                                                    ""
                                                                                )
                                                                            )
                                                                        },
                                                                    ) {
                                                                        Icon(
                                                                            painter = painterResource(R.drawable.close),
                                                                            contentDescription = "Clear search",
                                                                        )
                                                                    }
                                                                }
                                                                IconButton(
                                                                    onClick = {
                                                                        searchSource =
                                                                            if (searchSource == SearchSource.ONLINE) SearchSource.LOCAL else SearchSource.ONLINE
                                                                    },
                                                                ) {
                                                                    Icon(
                                                                        painter = painterResource(
                                                                            when (searchSource) {
                                                                                SearchSource.LOCAL -> R.drawable.library_music
                                                                                SearchSource.ONLINE -> R.drawable.language
                                                                            },
                                                                        ),
                                                                        contentDescription = "Toggle search source",
                                                                    )
                                                                }
                                                            }
                                                        }
                                                    },
                                                    modifier =
                                                        Modifier
                                                            .focusRequester(searchBarFocusRequester)
                                                            .let { with(this@BoxWithConstraints) { it.align(Alignment.TopCenter) } },
                                                    focusRequester = searchBarFocusRequester,
                                                    pureBlack = pureBlack,
                                                ) {
                                                    Crossfade(
                                                        targetState = searchSource,
                                                        label = "",
                                                        modifier =
                                                            Modifier
                                                                .fillMaxSize()
                                                                .padding(bottom = if(!playerBottomSheetState.isDismissed) MiniPlayerHeight else 0.dp)
                                                                .navigationBarsPadding(),
                                                    ) { searchSource ->
                                                        when (searchSource) {
                                                            SearchSource.LOCAL ->
                                                                LocalSearchScreen(
                                                                    query = query.text,
                                                                    navController = navController,
                                                                    onDismiss = { onActiveChange(false) },
                                                                )

                                                            SearchSource.ONLINE ->
                                                                OnlineSearchScreen(
                                                                    query = query.text,
                                                                    onQueryChange = onQueryChange,
                                                                    navController = navController,
                                                                    onSearch = {
                                                                        navController.navigate(
                                                                            "search/${
                                                                                URLEncoder.encode(
                                                                                    it,
                                                                                    "UTF-8"
                                                                                )
                                                                            }"
                                                                        )
                                                                        if (!pauseSearchHistory) {
                                                                            database.query {
                                                                                insert(SearchHistory(query = it))
                                                                            }
                                                                        }
                                                                    },
                                                                    onDismiss = { onActiveChange(false) },
                                                                )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    },
                                    bottomBar = {
                                        CompositionLocalProvider(LocalGlassBackdrop provides glassBackdrop) {
                                            Box {
                                                BottomSheetPlayer(
                                                    state = playerBottomSheetState,
                                                    navController = navController,
                                                    pureBlack = pureBlack
                                                )

                                                if(useRail) return@Box

                                                val navSlideDistance =
                                                    bottomInset + floatingBarsBottomPadding + navVisibleHeight

                                                Box(
                                                    modifier =
                                                        Modifier
                                                            .align(Alignment.BottomCenter)
                                                            .height(navSlideDistance)
                                                            .layout { measurable, constraints ->
                                                                val placeable = measurable.measure(constraints)
                                                                layout(placeable.width, placeable.height) {
                                                                    // Out of the way early in the player's opening, so that its glass
                                                                    // isn't blurred again for the rest of it.
                                                                    val slide = (playerBottomSheetState.progress * 2.5f).coerceIn(0f, 1f)
                                                                    val hide = 1 - bottomNavigationBarHeight / navVisibleHeight
                                                                    val hidden = slide + hide
                                                                    if (hidden < 1f) {
                                                                        placeable.place(0, (navSlideDistance * hidden).roundToPx())
                                                                    }
                                                                }
                                                            },
                                                ) {
                                                    LiquidNavigationBar(
                                                        modifier = Modifier
                                                            .align(Alignment.BottomCenter)
                                                            .padding(
                                                                start = DockMargin,
                                                                end = DockMargin,
                                                                bottom = bottomInset + floatingBarsBottomPadding,
                                                            )
                                                            .fillMaxWidth()
                                                            .height(navVisibleHeight),
                                                        items = navigationItems,
                                                        currentRoute = currentRoute,
                                                        badges = tabBadges,
                                                        showLabels = !slimNav,
                                                        onTabSelected = { screen ->
                                                            val isSelected = navBackStackEntry?.destination?.hierarchy?.any { it.route == screen.route } == true

                                                            if (screen.route == Screens.Search.route) {
                                                                onActiveChange(true)
                                                            } else if (isSelected) {
                                                                navController.currentBackStackEntry?.savedStateHandle?.set("scrollToTop", true)
                                                                coroutineScope.launch {
                                                                    searchBarScrollBehavior.state.resetHeightOffset()
                                                                }
                                                            } else {
                                                                navController.navigate(screen.route) {
                                                                    popUpTo(navController.graph.startDestinationId) {
                                                                        saveState = true
                                                                    }
                                                                    launchSingleTop = true
                                                                    restoreState = true
                                                                }
                                                            }
                                                        }
                                                    )

                                                }
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    // Everything in here is what the floating glass bars refract.
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .then(
                                                if (glassEnabled && supportsGlassBlur && !isWebScreen) {
                                                    Modifier.recordBackdrop(glassBackdrop)
                                                } else {
                                                    Modifier
                                                }
                                            )
                                            .then(
                                                if (showsAurora) Modifier.background(MaterialTheme.colorScheme.background) else Modifier.ambientBackground(pureBlack)
                                            )
                                    ) {
                                        if (showsAurora) {
                                            AuroraLights(
                                                isMoving = auroraMoves && !playerBottomSheetState.isExpanded,
                                                isOnBlack = pureBlack,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }

                                        MainTabsHost(
                                            state = mainTabs,
                                            modifier =
                                                Modifier
                                                    .fillMaxSize()
                                                    .nestedScroll(searchBarScrollBehavior.nestedScrollConnection),
                                        ) { route ->
                                            CompositionLocalProvider(LocalPlayerAwareWindowInsets provides tabWindowInsets) {
                                                MainTabScreen(route, navController)
                                            }
                                        }

                                        NavHost(
                                            navController = navController,
                                            startDestination = when (tabOpenedFromShortcut ?: defaultOpenTab) {
                                                NavigationTab.HOME -> Screens.Home
                                                NavigationTab.LIBRARY -> Screens.Library
                                                else -> Screens.Home
                                            }.route,
                                            enterTransition = {
                                                NavTransitions.enter(direction = navDirection(isPop = false))
                                            },
                                            exitTransition = {
                                                NavTransitions.exit(direction = navDirection(isPop = false))
                                            },
                                            popEnterTransition = {
                                                NavTransitions.enter(direction = navDirection(isPop = true))
                                            },
                                            popExitTransition = {
                                                NavTransitions.exit(direction = navDirection(isPop = true))
                                            },
                                            modifier = Modifier.nestedScroll(
                                                if (navigationItems.fastAny { it.route == navBackStackEntry?.destination?.route } ||
                                                    navBackStackEntry?.destination?.route?.startsWith("search/") == true
                                                ) {
                                                    searchBarScrollBehavior.nestedScrollConnection
                                                } else {
                                                    topAppBarScrollBehavior.nestedScrollConnection
                                                }
                                            )
                                        ) {
                                            navigationBuilder(
                                                navController,
                                                topAppBarScrollBehavior,
                                                mainTabs,
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        BottomSheetMenu(
                            state = LocalMenuState.current,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )

                        BottomSheetPage(
                            state = LocalBottomSheetPageState.current,
                            modifier = Modifier.align(Alignment.BottomCenter)
                        )

                        sharedSong?.let { song ->
                            playerConnection?.let {
                                Dialog(
                                    onDismissRequest = { sharedSong = null },
                                    properties = DialogProperties(usePlatformDefaultWidth = false),
                                ) {
                                    Surface(
                                        modifier = Modifier.padding(24.dp),
                                        shape = RoundedCornerShape(16.dp),
                                        color = AlertDialogDefaults.containerColor,
                                        tonalElevation = AlertDialogDefaults.TonalElevation,
                                    ) {
                                        Column(
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                        ) {
                                            YouTubeSongMenu(
                                                song = song,
                                                navController = navController,
                                                onDismiss = { sharedSong = null },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LaunchedEffect(shouldShowSearchBar, openSearchImmediately) {
                        if (shouldShowSearchBar && openSearchImmediately) {
                            onActiveChange(true)
                            try {
                                delay(100)
                                searchBarFocusRequester.requestFocus()
                            } catch (_: Exception) {
                            }
                            openSearchImmediately = false
                        }
                    }

                    AnimatedVisibility(
                        visible = !isNameAsked,
                        enter = EnterTransition.None,
                        exit = fadeOut(tween(280)) + scaleOut(tween(320), targetScale = 1.04f),
                    ) {
                        NameQuestionScreen(
                            onDone = { name ->
                                if (name.isNotEmpty()) userName = name
                                isNameAsked = true
                            },
                        )
                    }

                    // Last, so that it is drawn over every screen, the player and the menus.
                    seasonalEffect?.let { SeasonalEffect(it, snowCover) }
                }
            }
        }
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        UiQuiet.onTouch(event)
        LastTouch.onTouch(event)
        return super.dispatchTouchEvent(event)
    }

    /** 1 when the new screen comes in from the right, -1 when it comes in from the left. */
    private fun AnimatedContentTransitionScope<NavBackStackEntry>.navDirection(isPop: Boolean): Int {
        val from = Screens.MainScreens.indexOfFirst { it.route == initialState.destination.route }
        val to = Screens.MainScreens.indexOfFirst { it.route == targetState.destination.route }
        return when {
            from >= 0 && to >= 0 -> if (to > from) 1 else -1
            isPop -> -1
            else -> 1
        }
    }

    private fun handleDeepLinkIntent(intent: Intent, navController: NavHostController) {
        val uri = intent.data ?: intent.extras?.getString(Intent.EXTRA_TEXT)?.toUri() ?: return
        val coroutineScope = lifecycleScope

        val authority = uri.authority?.lowercase()
        val isAppLink =
            uri.scheme.equals("auralis", ignoreCase = true) || uri.scheme.equals("velune", ignoreCase = true)
        val isOnlineJoin = isAppLink && authority == "join"
        if (isOnlineJoin || (isAppLink && authority == "together")) {
            // The Listen Together screen shows whether joining worked or needs the host's approval.
            if (isOnlineJoin) navController.navigateToTab(Screens.Together)
            pendingTogetherJoinLink = uri.toString()
            startMusicServiceSafely()
            joinPendingTogetherIfReady()
            return
        }

        when (val path = uri.pathSegments.firstOrNull()) {
            "playlist" -> uri.getQueryParameter("list")?.let { playlistId ->
                if (playlistId.startsWith("OLAK5uy_")) {
                    coroutineScope.launch {
                        YouTube.albumSongs(playlistId).onSuccess { songs ->
                            songs.firstOrNull()?.album?.id?.let { browseId ->
                                navController.navigate("album/$browseId")
                            }
                        }.onFailure { reportException(it) }
                    }
                } else {
                    navController.navigate("online_playlist/$playlistId")
                }
            }

            "browse" -> uri.lastPathSegment?.let { browseId ->
                navController.navigate("album/$browseId")
            }

            "channel", "c" -> uri.lastPathSegment?.let { artistId ->
                navController.navigate("artist/$artistId")
            }

            else -> {
                val videoId = when {
                    path == "watch" || (isAppLink && authority == "song") -> uri.getQueryParameter("v")
                    uri.host == "youtube" -> uri.pathSegments.firstOrNull()
                    else -> null
                }

                val playlistId = uri.getQueryParameter("list")

                videoId?.let { vid ->
                    coroutineScope.launch {
                        val result = withContext(Dispatchers.IO) {
                            YouTube.queue(listOf(vid), playlistId)
                        }

                        result.onSuccess { queued ->
                            val mediaItem =
                                queued.firstOrNull { it.id == vid }?.toMediaItem()
                                    ?: queued.firstOrNull()?.toMediaItem()
                                    ?: MediaItem
                                        .Builder()
                                        .setMediaId(vid)
                                        .setUri(vid)
                                        .setCustomCacheKey(vid)
                                        .build()
                            pendingDeepLinkSong =
                                PendingDeepLinkSong(
                                    mediaItem = mediaItem,
                                )
                            startMusicServiceSafely()
                            playPendingDeepLinkSongIfReady()
                        }.onFailure {
                            reportException(it)
                        }
                    }
                }
            }
        }
    }

    /** Some phones hold apps at 60 Hz unless they ask for more. Battery saver still wins. */
    private fun preferHighestRefreshRate() {
        val display =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                runCatching { display }.getOrNull()
            } else {
                @Suppress("DEPRECATION")
                windowManager.defaultDisplay
            } ?: return
        val current = display.mode
        val fastest =
            display.supportedModes
                .filter {
                    it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight
                }
                .maxByOrNull { it.refreshRate }
                ?: return
        window.attributes = window.attributes.apply { preferredDisplayModeId = fastest.modeId }
    }

    @SuppressLint("ObsoleteSdkInt")
    private fun setSystemBarAppearance(isDark: Boolean) {
        WindowCompat.getInsetsController(window, window.decorView.rootView).apply {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            window.statusBarColor =
                (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            window.navigationBarColor =
                (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
        }
    }

    companion object {
        const val ACTION_SEARCH = "com.pradeep.auralis.action.SEARCH"
        const val ACTION_LIBRARY = "com.pradeep.auralis.action.LIBRARY"
    }
}

val LocalDatabase = staticCompositionLocalOf<MusicDatabase> { error("No database provided") }
val LocalPlayerConnection =
    staticCompositionLocalOf<PlayerConnection?> { error("No PlayerConnection provided") }
val LocalPlayerAwareWindowInsets =
    compositionLocalOf<WindowInsets> { error("No WindowInsets provided") }
val LocalDownloadUtil = staticCompositionLocalOf<DownloadUtil> { error("No DownloadUtil provided") }
val LocalSyncUtils = staticCompositionLocalOf<SyncUtils> { error("No SyncUtils provided") }
