package com.granulyx.fm

import android.app.Activity
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.graphics.Color as AndroidColor
import android.provider.Settings
import androidx.activity.compose.*
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.OnBackPressedDispatcherOwner
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.Alignment
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import androidx.lifecycle.Lifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import androidx.navigation.navigation
import androidx.navigation.NavBackStackEntry
import com.granulyx.fm.data.ThemePreference
import com.granulyx.fm.guide.*
import com.granulyx.fm.ui.*

private data class MainDestination(val route: String, val title: String, val icon: ImageVector)
private val destinations = listOf(MainDestination("home", "Home", Icons.Default.Home), MainDestination("capture", "Capture", Icons.Default.Add), MainDestination("history", "History", Icons.Default.DateRange), MainDestination("settings", "Settings", Icons.Default.Settings))

/** Selection is immediate; the normal selectable indication supplies press feedback. */
@Composable private fun MainNavigationItem(item: MainDestination, selected: Boolean, enabled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(modifier.heightIn(min = 64.dp).selectable(selected, enabled = enabled, role = Role.Tab, onClick = onClick)
        .testTag("nav${item.title}").padding(horizontal = 4.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Box(Modifier.size(64.dp, 32.dp).background(if (selected) colors.secondaryContainer else androidx.compose.ui.graphics.Color.Transparent, RoundedCornerShape(20.dp)), contentAlignment = Alignment.Center) {
            Icon(item.icon, null, tint = if (selected) colors.onSecondaryContainer else colors.onSurfaceVariant)
        }
        Text(item.title, style = MaterialTheme.typography.labelLarge, color = if (selected) colors.onSurface else colors.onSurfaceVariant,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center, maxLines = 2)
    }
}
private fun mainSection(route: String?) = when {
    route?.startsWith("capture") == true -> "capture"
    route?.startsWith("history") == true -> "history"
    route?.startsWith("settings") == true -> "settings"
    else -> "home"
}
private fun immediateTransition(from: String?, to: String?, reduced: Boolean): Boolean =
    reduced || mainSection(from) != mainSection(to) ||
        listOf(from, to).any { it in setOf("capture/camera", "capture/analysis", "settings/reference") }

@Composable private fun DestinationScreen(current: NavBackStackEntry?, destination: NavBackStackEntry, reduced: Boolean, state: AppState, content: @Composable (AppState) -> Unit) {
    val active = current == null || current.id == destination.id
    val savedContent = rememberSaveableStateHolder()
    // Removing an immediate outgoing subtree must save its state *as a provider*,
    // before NavHost later disposes its entry. Otherwise search/tab/scroll unregister
    // before the outer provider captures them.
    if (!active && immediateTransition(destination.destination.route, current?.destination?.route, reduced)) return
    val staticTab = destination.destination.route in setOf("home","capture/setup","history/list","settings")
    // Immediate tabs have no outgoing frame to retain. Only fading details need
    // a snapshot, avoiding another state write after every static-screen draw.
    val displayed = if (staticTab) state else {
        val snapshot = remember(destination.id) { mutableStateOf(state) }
        SideEffect { if (active) snapshot.value = state }
        if (active) state else snapshot.value
    }
    savedContent.SaveableStateProvider("screen") {
        // Let RenderNode cache normal drawing; forcing full-viewport offscreen
        // textures adds allocations whenever an immediate tab is replaced.
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) { content(displayed) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun AppNavigation(vm: GranulyxViewModel, guide: GuideViewModel, screenTour: ScreenTourViewModel) {
    val cleaner: StorageCleanerViewModel = androidx.lifecycle.viewmodel.compose.viewModel(factory = remember(vm) { StorageCleanerViewModel.factory(vm) })
    val cleanerState by cleaner.state.collectAsStateWithLifecycle()
    // Navigation owns the displayed route. Mirroring it in the ViewModel is useful
    // to workflows/tests, but must not trigger a second full-screen composition.
    val state by vm.presentation.collectAsStateWithLifecycle()
    val guideState by guide.state.collectAsStateWithLifecycle()
    // Stable holders keep the graph builder independent of screen observations,
    // progress updates and command acknowledgements. Only visible content reads them.
    val latestState = rememberUpdatedState(state)
    val latestGuideState = rememberUpdatedState(guideState)
    val tourState by screenTour.state.collectAsStateWithLifecycle()
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateAsState()
    // The shell owns Back policy (guide steps, camera setup, analysis stop).
    // Isolate NavHost's unconditional predictive-pop callback from the real
    // dispatcher; navigation transitions still run for shell-requested pops.
    val hostBackOwner = remember(lifecycleOwner) { object : OnBackPressedDispatcherOwner {
        override val lifecycle = lifecycleOwner.lifecycle
        override val onBackPressedDispatcher = OnBackPressedDispatcher()
    } }
    val anchors = remember { TourAnchorRegistry() }
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route ?: "home"
    val latestEntry = rememberUpdatedState(entry)
    val context = LocalContext.current
    val view = LocalView.current
    val focus = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val keyboardVisible = WindowInsets.ime.getBottom(LocalDensity.current) > 0
    fun dismissKeyboard() { if(keyboardVisible) { focus.clearFocus(); keyboard?.hide() } }
    val dark = when (state.appearance.theme) { ThemePreference.SYSTEM -> isSystemInDarkTheme(); ThemePreference.LIGHT -> false; ThemePreference.DARK -> true }
    var systemNoMotion by remember(context) { mutableStateOf(Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f) }
    DisposableEffect(context) {
        val resolver = context.contentResolver
        val observer = object : ContentObserver(Handler(Looper.getMainLooper())) {
            override fun onChange(selfChange: Boolean) {
                systemNoMotion = Settings.Global.getFloat(resolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
            }
        }
        resolver.registerContentObserver(Settings.Global.getUriFor(Settings.Global.ANIMATOR_DURATION_SCALE), false, observer)
        onDispose { resolver.unregisterContentObserver(observer) }
    }
    val reduced = state.appearance.reduceMotion || systemNoMotion
    val latestReduced = rememberUpdatedState(reduced)
    var stopDialog by rememberSaveable { mutableStateOf(false) }
    var exportSheet by rememberSaveable { mutableStateOf(false) }
    var exportId by rememberSaveable { mutableStateOf<String?>(null) }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) { vm.export(it, "csv", exportId) }
    val json = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { vm.export(it, "json", exportId) }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { vm.export(it, "pdf", exportId) }
    val zip = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { vm.export(it, "zip", exportId) }
    val tray = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { screenTour.resumeExternal(); vm.exportTray(it) }

    fun mainRoute(target: String) {
        if (mainSection(nav.currentDestination?.route) == target) return
        dismissKeyboard()
        nav.navigate(if (target == "settings") "settingsFlow" else target) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            // Home already remains on the stack. Restoring its saved-state alias
            // can otherwise restore the flow just popped above it.
            restoreState = target != "home"
        }
    }
    fun selectMainRoute(target: String) {
        if (mainSection(nav.currentDestination?.route) == target) return
        vm.mainTabSelected()
        mainRoute(target)
    }
    fun back() {
        if(route == "settings/cleaner" && cleanerState.confirmation) cleaner.cancelReview()
        else if(route == "settings/cleaner" && cleanerState.working) cleaner.stop()
        else if (route == "capture/analysis" && state.busy) stopDialog = true
        else if (route == "settings/reference") { vm.cancelReference(); nav.popBackStack() }
        else if (route == "capture/camera") { if (state.busy) vm.cancel(); nav.popBackStack("capture/setup", false) }
        else if (!nav.popBackStack()) mainRoute("home")
    }
    val command = state.pendingNavigation
    LaunchedEffect(command?.id) {
        if (command == null) return@LaunchedEffect
        dismissKeyboard()
        try {
        when (command.screen) {
            Screen.HOME -> mainRoute("home")
            Screen.SETUP -> { mainRoute("capture"); nav.popBackStack("capture/setup", false) }
            Screen.HISTORY -> mainRoute("history")
            Screen.SETTINGS -> { mainRoute("settings"); nav.popBackStack("settings", false) }
            Screen.CAPTURE -> { mainRoute("capture"); nav.navigate("capture/camera") { launchSingleTop = true } }
            Screen.REGION -> { mainRoute("capture"); nav.navigate("capture/region") { popUpTo("capture/setup"); launchSingleTop = true } }
            Screen.ANALYSIS -> {
                mainRoute("capture")
                nav.navigate("capture/analysis") { popUpTo("capture/setup"); launchSingleTop = true }
            }
            Screen.RESULTS -> {
                val target = command.reportId?.let { "history/report/$it" } ?: "capture/result"
                if (command.reportId == null) {
                    mainRoute("capture")
                    if (nav.currentDestination?.route != target) {
                        nav.navigate(target) { popUpTo("capture/setup"); launchSingleTop = true }
                    }
                } else {
                    mainRoute("history")
                    nav.navigate(target) { launchSingleTop = true }
                }
            }
            Screen.COMPARE -> {
                mainRoute("history")
                nav.navigate("history/compare") { launchSingleTop = true }
            }
            Screen.LIBRARY, Screen.LAB, Screen.REPEAT, Screen.VERSIONS -> {
                mainRoute("history")
                nav.navigate("history/${command.screen.name.lowercase()}") { launchSingleTop = true }
            }
            Screen.CLEANER -> { mainRoute("settings"); nav.navigate("settings/cleaner") { launchSingleTop = true } }
            Screen.TRAY, Screen.REFERENCE -> {
                mainRoute("settings")
                nav.navigate(if(command.screen == Screen.TRAY) "settings/tray" else "settings/reference") { launchSingleTop = true }
            }
        }
        } finally { vm.acknowledgeNavigation(command.id) }
    }
    LaunchedEffect(route, entry?.arguments?.getString("reportId")) {
        val screen = when (route) { "home" -> Screen.HOME; "capture/setup" -> Screen.SETUP; "capture/camera" -> Screen.CAPTURE; "capture/region" -> Screen.REGION; "capture/analysis" -> Screen.ANALYSIS; "capture/result", "history/report/{reportId}" -> Screen.RESULTS; "history/list" -> Screen.HISTORY; "history/compare" -> Screen.COMPARE; "history/library" -> Screen.LIBRARY; "history/lab" -> Screen.LAB; "history/repeat" -> Screen.REPEAT; "history/versions" -> Screen.VERSIONS; "settings/cleaner" -> Screen.CLEANER; "settings/tray" -> Screen.TRAY; "settings/reference" -> Screen.REFERENCE; else -> Screen.SETTINGS }
        val id = entry?.arguments?.getString("reportId")
        vm.screenShown(screen, id)
        if (id != null && state.detailReport?.id != id) vm.loadDetail(id)
    }
    LaunchedEffect(route, entry?.id, state.analysis, tourState.phase) {
        if (entry != null) screenTour.routeShown(route, state.analysis is com.granulyx.fm.model.AnalysisState.Processing || state.analysis == com.granulyx.fm.model.AnalysisState.Checking || state.analysis == com.granulyx.fm.model.AnalysisState.Capturing)
    }
    val coachVisible = tourState.phase != null && !tourState.externalPaused && lifecycleState.isAtLeast(Lifecycle.State.RESUMED) && guideState.page == GuidePage.CLOSED && !exportSheet && !stopDialog && state.replacementDestination == null
    val environment = ScreenTourEnvironment(tourState, screenTour, anchors, coachVisible, reduced)
    PremiumTheme(dark, reduced, state.appearance.reduceTransparency) {
        CompositionLocalProvider(LocalScreenTour provides environment, LocalQuickReferenceGuide provides (state.captureProtocol == com.granulyx.fm.model.CaptureProtocol.QUICK_REFERENCE)) {
        DisposableEffect(dark, view) {
            (context as? Activity)?.window?.let { window ->
                window.statusBarColor = if (dark) AndroidColor.rgb(18,19,16) else AndroidColor.rgb(244,247,139)
                window.navigationBarColor = window.statusBarColor
                WindowCompat.getInsetsController(window, view).apply { isAppearanceLightStatusBars = !dark; isAppearanceLightNavigationBars = !dark }
            }
            onDispose { }
        }
        val focused = route == "capture/camera" || route == "settings/reference" || (route == "capture/analysis" && state.busy)
        val selected = if (route.startsWith("capture")) "capture" else if (route.startsWith("history")) "history" else if(route.startsWith("settings")) "settings" else route
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val wide = maxWidth >= 600.dp
            val largeLabels = LocalDensity.current.fontScale > 1.5f
            val railWidth = (88 * LocalDensity.current.fontScale).dp.coerceIn(88.dp,176.dp)
            val keyboardHeight = with(LocalDensity.current) { WindowInsets.ime.getBottom(this).toDp() }
            val compactGuide = environment.open && (maxHeight - keyboardHeight < 400.dp || (wide && maxHeight < 600.dp))
            Scaffold(containerColor = MaterialTheme.colorScheme.background,
                topBar = { if (!compactGuide) TopAppBar(modifier = Modifier.tourBackground(environment), title = { Text(if(route == "settings/reference") "Reference photo" else if (focused) "${if (route.endsWith("camera")) "Capture" else "Analysis"} · ${state.sampleId}" else "Granulyx FM", style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
                    navigationIcon = { if (route.contains('/') && route !in listOf("capture/setup","history/list")) IconButton(onClick = ::back, enabled = !environment.open && !cleanerState.working, modifier = Modifier.testTag("navigateBack")) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") } }) },
                bottomBar = { if (!wide && !focused && !compactGuide) NavigationBar(modifier = Modifier.tourBackground(environment), containerColor = if (state.appearance.reduceTransparency) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.primaryContainer.copy(alpha = .85f)) {
                    if(largeLabels) Column(Modifier.fillMaxWidth()) {
                        destinations.chunked(2).forEach { pair -> Row(Modifier.fillMaxWidth()) { pair.forEach { item -> MainNavigationItem(item, selected == item.route, !environment.open && !cleanerState.working, Modifier.weight(1f)) { selectMainRoute(item.route) } } } }
                    } else destinations.forEach { item -> MainNavigationItem(item, selected == item.route, !environment.open && !cleanerState.working, Modifier.weight(1f)) { selectMainRoute(item.route) } }
                } }) { padding ->
                Row(Modifier.fillMaxSize().padding(padding).consumeWindowInsets(padding).imePadding()) {
                    if (wide && !focused && !compactGuide) NavigationRail(modifier = Modifier.tourBackground(environment), containerColor = MaterialTheme.colorScheme.surface) {
                        Column(Modifier.width(railWidth).verticalScroll(rememberScrollState())) { destinations.forEach { item -> MainNavigationItem(item, selected == item.route, !environment.open && !cleanerState.working, Modifier.fillMaxWidth()) { selectMainRoute(item.route) } } }
                    }
                    Column(Modifier.weight(1f).fillMaxHeight()) {
                        state.message?.let { message ->
                            Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = Modifier.fillMaxWidth().testTag("appMessage")) {
                                val textScroll = rememberScrollState()
                                if (largeLabels) Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                                    Text(message, Modifier.fillMaxWidth().heightIn(max = 88.dp).verticalScroll(textScroll))
                                    TextButton(vm::clearMessage, enabled = !environment.open && !cleanerState.working, modifier = Modifier.align(Alignment.End).heightIn(min = 48.dp)) { Text("Dismiss") }
                                } else Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(message, Modifier.weight(1f).heightIn(max = 96.dp).verticalScroll(textScroll))
                                    TextButton(vm::clearMessage, enabled = !environment.open && !cleanerState.working, modifier = Modifier.heightIn(min = 48.dp)) { Text("Dismiss") }
                                }
                            }
                        }
                        AdaptiveGuideLayout(coachVisible, Modifier.weight(1f).fillMaxWidth(), screen = {
                            Box(Modifier.fillMaxSize().onGloballyPositioned { coordinates ->
                                anchors.viewport = Rect(coordinates.positionInWindow(), Size(coordinates.size.width.toFloat(), coordinates.size.height.toFloat()))
                            }) {
                        CompositionLocalProvider(LocalOnBackPressedDispatcherOwner provides hostBackOwner) {
                        NavHost(nav, startDestination = "home", modifier = Modifier.fillMaxSize(),
                            enterTransition = { if (immediateTransition(initialState.destination.route, targetState.destination.route, reduced)) EnterTransition.None else fadeIn(tween(130, delayMillis = 90)) },
                            exitTransition = { if (immediateTransition(initialState.destination.route, targetState.destination.route, reduced)) ExitTransition.None else fadeOut(tween(90)) },
                            popEnterTransition = { if (immediateTransition(initialState.destination.route, targetState.destination.route, reduced)) EnterTransition.None else fadeIn(tween(130, delayMillis = 90)) }, popExitTransition = { if (immediateTransition(initialState.destination.route, targetState.destination.route, reduced)) ExitTransition.None else fadeOut(tween(90)) }) {
                            composable("home") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> DashboardScreen(screenState, vm, latestGuideState.value, guide) } }
                            navigation(startDestination = "capture/setup", route = "capture") {
                                composable("capture/setup") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> CaptureSetupScreen(screenState, vm) } }
                                composable("capture/camera") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> CaptureScreen(screenState, vm) } }
                                composable("capture/region") { destination -> DestinationScreen(latestEntry.value,destination,latestReduced.value,latestState.value) { screenState -> QuickRegionScreen(screenState,vm) } }
                                composable("capture/analysis") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> ProcessingScreen(screenState, vm) } }
                                composable("capture/result") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> PremiumResultsScreen(screenState.result, screenState.saved, screenState.busy, vm, { exportId = screenState.result?.id; exportSheet = true }) } }
                            }
                            navigation(startDestination = "history/list", route = "history") {
                                composable("history/list") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> PremiumHistoryScreen(screenState, vm) } }
                                composable("history/report/{reportId}") { reportEntry -> DestinationScreen(latestEntry.value, reportEntry, latestReduced.value, latestState.value) { screenState -> PremiumResultsScreen(screenState.detailReport?.takeIf { it.id == reportEntry.arguments?.getString("reportId") }, true, false, vm, { exportId = reportEntry.arguments?.getString("reportId"); exportSheet = true }) } }
                                composable("history/compare") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> PremiumComparisonScreen(screenState) } }
                                composable("history/library") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> LibraryScreen(screenState,vm) } }
                                composable("history/lab") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> LaboratoryScreen(screenState,vm) } }
                                composable("history/repeat") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> RepeatabilityScreen(screenState,vm) } }
                                composable("history/versions") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> VersionsScreen(screenState,vm) } }
                            }
                            navigation(startDestination = "settings", route = "settingsFlow") {
                            composable("settings") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> PremiumSettingsScreen(screenState, vm, guide::openHelp) { screenTour.pauseExternal(); tray.launch("granulyx-${if(screenState.captureProtocol == com.granulyx.fm.model.CaptureProtocol.QUICK_REFERENCE) "quick-reference" else "tray"}-${screenState.captureProfile.background.name.lowercase()}-v1.pdf") } } }
                            composable("settings/cleaner") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> StorageCleanerScreen(cleaner) } }
                            composable("settings/tray") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> TrayWizardScreen(screenState,vm) } }
                            composable("settings/reference") { destination -> DestinationScreen(latestEntry.value, destination, latestReduced.value, latestState.value) { screenState -> CaptureScreen(screenState,vm,referenceMode = true) } }
                            }
                        }
                        }
                                if (coachVisible) ScreenTourShield(Modifier.matchParentSize())
                            }
                        }, coach = { ScreenTourCoach(Modifier.fillMaxSize()) })
                    }
                }
            }
        }
        if (stopDialog) AlertDialog(onDismissRequest = { stopDialog = false }, title = { Text("Stop analysis?") }, text = { Text("No result will be accepted or saved.") }, confirmButton = { TextButton({ stopDialog = false; vm.cancel() }) { Text("Stop analysis") } }, dismissButton = { TextButton({ stopDialog = false }) { Text("Keep running") } })
        if (state.replacementDestination != null) AlertDialog(onDismissRequest = vm::keepDraft, title = { Text("Keep this result?") }, text = { Text("Save your unsaved analysis before starting a new specimen, or discard it.") }, confirmButton = { TextButton({ vm.save(replaceAfterSave = true) }, enabled = !state.busy, modifier = Modifier.testTag("draftSave")) { Text("Save") } }, dismissButton = { Row { TextButton(vm::discardDraft, enabled = !state.busy, modifier = Modifier.testTag("draftDiscard")) { Text("Discard") }; TextButton(vm::keepDraft, enabled = !state.busy) { Text("Cancel") } } })
        if (exportSheet) ModalBottomSheet(onDismissRequest = { exportSheet = false }) {
            Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Export saved report", style = MaterialTheme.typography.titleLarge)
                listOf("CSV" to "Sieve table", "PDF" to "Readable report", "JSON" to "Complete provenance", "ZIP" to "Report and photographs").forEach { (format, description) ->
                    OutlinedButton(onClick = { exportSheet = false; val name = "granulyx-$exportId.${format.lowercase()}"; when (format) { "CSV" -> csv.launch(name); "PDF" -> pdf.launch(name); "JSON" -> json.launch(name); else -> zip.launch(name) } }, Modifier.fillMaxWidth().heightIn(min = 48.dp)) { Text("$format · $description") }
                }
            }
        }
        // Register after NavHost's own callback so guide Back never pops its
        // underlying destination, and processing Back uses the stop dialog.
        val appBackEnabled = route != "home" && guideState.page == GuidePage.CLOSED && tourState.phase == null && !exportSheet && !stopDialog && state.replacementDestination == null
        PredictiveBackHandler(coachVisible || appBackEnabled || (tourState.phase != null && guideState.page == GuidePage.CLOSED)) { events ->
            events.collect { }
            if (coachVisible) screenTour.back() else if (tourState.phase == null) back()
        }
        GuideModal(guideState, guide)
        }
    }
}
