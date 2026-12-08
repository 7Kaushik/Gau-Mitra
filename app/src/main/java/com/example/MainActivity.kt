package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.windowsizeclass.ExperimentalMaterial3WindowSizeClassApi
import androidx.compose.material3.windowsizeclass.WindowWidthSizeClass
import androidx.compose.material3.windowsizeclass.calculateWindowSizeClass
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.auth.AuthScreen
import com.example.auth.authStateFlow
import com.example.auth.signOut
import com.example.data.model.UiState
import com.example.data.model.defaultVaccineSchedules
import com.example.data.remote.DairyRepository
import com.example.ui.components.AppRoute
import com.example.ui.components.GauMitraShell
import com.example.ui.components.SidebarModule
import com.example.ui.screens.BreedingScreen
import com.example.ui.screens.CalvingScreen
import com.example.ui.screens.CowDetailScreen
import com.example.ui.screens.CowListScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ExpensesScreen
import com.example.ui.screens.FarmSetupScreen
import com.example.ui.screens.FeedManagementScreen
import com.example.ui.screens.HealthRecordsScreen
import com.example.ui.screens.MilkManagementScreen
import com.example.ui.screens.NotificationCenterSheet
import com.example.ui.screens.QrScannerScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.VaccinationScreen
import com.example.ui.theme.GauMitraTheme
import com.example.ui.viewmodel.DairyViewModel
import com.example.ui.viewmodel.FarmSnapshotBundle
import com.example.ui.viewmodel.SnackbarMessage
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    @OptIn(ExperimentalMaterial3WindowSizeClassApi::class)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val windowSizeClass = calculateWindowSizeClass(this)
            GauMitraTheme {
                GauMitraRoot(widthSizeClass = windowSizeClass.widthSizeClass)
            }
        }
    }
}

@Composable
private fun GauMitraRoot(widthSizeClass: WindowWidthSizeClass) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            AuthenticatedFarmSession(
                user = user,
                widthSizeClass = widthSizeClass
            )
        }
    }
}

@Composable
private fun AuthenticatedFarmSession(
    user: FirebaseUser,
    widthSizeClass: WindowWidthSizeClass
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: DairyViewModel = viewModel(
        key = user.uid,
        factory = viewModelFactory {
            initializer {
                val repo = DairyRepository(context.applicationContext)
                DairyViewModel(
                    repository = repo,
                    currentUserId = user.uid,
                    userDisplayName = user.displayName ?: "Farmer",
                    userEmail = user.email ?: ""
                )
            }
        }
    )

    val farmState by viewModel.farmState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(
                message = msg.text,
                duration = if (msg is SnackbarMessage.Error) SnackbarDuration.Long else SnackbarDuration.Short
            )
        }
    }

    val performSignOut: () -> Unit = {
        signOut(credentialManager, scope)
    }

    when (val state = farmState) {
        UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "Loading your dairy farm workspace...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.widthIn(max = 460.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Unable to Connect to Farm Workspace",
                            style = MaterialTheme.typography.titleMedium,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center
                        )
                        OutlinedButton(
                            onClick = performSignOut,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Sign Out & Retry")
                        }
                    }
                }
            }
        }

        is UiState.Success -> {
            val bundle = state.data
            if (bundle.farm == null) {
                FarmSetupScreen(
                    initialFarmerName = user.displayName ?: "",
                    userEmail = user.email ?: "",
                    onCreateFarm = { farmName, farmerName, address, mobile, loadDemo ->
                        viewModel.saveFarmSettings(
                            existingFarmId = null,
                            farmName = farmName,
                            farmerName = farmerName,
                            address = address.ifBlank { null },
                            mobileNumber = mobile.ifBlank { null },
                            leadDays = listOf(7, 3, 1),
                            vaccineSchedules = defaultVaccineSchedules(),
                            loadDemoData = loadDemo
                        )
                    },
                    onSignOut = performSignOut
                )
            } else {
                AppNavigationShell(
                    widthSizeClass = widthSizeClass,
                    bundle = bundle,
                    userEmail = user.email ?: "",
                    viewModel = viewModel,
                    snackbarHostState = snackbarHostState,
                    onSignOut = performSignOut
                )
            }
        }
    }
}

@Composable
private fun AppNavigationShell(
    widthSizeClass: WindowWidthSizeClass,
    bundle: FarmSnapshotBundle,
    userEmail: String,
    viewModel: DairyViewModel,
    snackbarHostState: SnackbarHostState,
    onSignOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = backStackEntry?.destination
    val scope = rememberCoroutineScope()

    var showNotificationSheet by remember { mutableStateOf(false) }
    var openAddCowOnNavigate by remember { mutableStateOf(false) }
    var openAddMilkOnNavigate by remember { mutableStateOf(false) }
    var openAddExpenseOnNavigate by remember { mutableStateOf(false) }

    val farm = bundle.farm ?: return
    val isDetailScreen = currentDestination?.hasRoute<AppRoute.CowDetail>() == true
    val currentModule = when {
        currentDestination?.hasRoute<AppRoute.Cows>() == true || isDetailScreen -> SidebarModule.COWS
        currentDestination?.hasRoute<AppRoute.Milk>() == true -> SidebarModule.MILK
        currentDestination?.hasRoute<AppRoute.Vaccination>() == true -> SidebarModule.VACCINATION
        currentDestination?.hasRoute<AppRoute.Health>() == true -> SidebarModule.HEALTH
        currentDestination?.hasRoute<AppRoute.Breeding>() == true -> SidebarModule.BREEDING
        currentDestination?.hasRoute<AppRoute.Calving>() == true -> SidebarModule.CALVING
        currentDestination?.hasRoute<AppRoute.Feed>() == true -> SidebarModule.FEED
        currentDestination?.hasRoute<AppRoute.Expenses>() == true -> SidebarModule.EXPENSES
        currentDestination?.hasRoute<AppRoute.Reports>() == true -> SidebarModule.REPORTS
        currentDestination?.hasRoute<AppRoute.QrScanner>() == true -> SidebarModule.QR_SCANNER
        currentDestination?.hasRoute<AppRoute.Settings>() == true -> SidebarModule.SETTINGS
        else -> SidebarModule.DASHBOARD
    }

    val detailTitle = if (isDetailScreen) {
        val route = backStackEntry?.toRoute<AppRoute.CowDetail>()
        val cow = bundle.cows.firstOrNull { it.id == route?.cowId }
        if (cow != null) "${cow.cowCode} • ${cow.name}" else "Cow Profile"
    } else null

    val navigateToModule: (SidebarModule) -> Unit = { module ->
        navController.navigate(module.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    val openCowDetail: (String) -> Unit = { cowId ->
        navController.navigate(AppRoute.CowDetail(cowId)) {
            launchSingleTop = true
        }
    }

    val activeAlertCount = bundle.reminders.count { !it.isRead }
    val showLocalMessage: (String) -> Unit = { msg ->
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    GauMitraShell(
        widthSizeClass = widthSizeClass,
        currentModule = currentModule,
        isDetailScreen = isDetailScreen,
        detailTitle = detailTitle,
        farm = farm,
        alertCount = activeAlertCount,
        onNavigateModule = navigateToModule,
        onNavigateBack = { navController.popBackStack() },
        onOpenNotifications = { showNotificationSheet = true },
        onOpenQrScanner = { navigateToModule(SidebarModule.QR_SCANNER) },
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data ->
                Snackbar(
                    snackbarData = data,
                    shape = RoundedCornerShape(14.dp),
                    containerColor = MaterialTheme.colorScheme.inverseSurface,
                    contentColor = MaterialTheme.colorScheme.inverseOnSurface
                )
            }
        }
    ) { contentModifier ->
        NavHost(
            navController = navController,
            startDestination = AppRoute.Dashboard,
            modifier = contentModifier.fillMaxSize()
        ) {
            composable<AppRoute.Dashboard> {
                DashboardScreen(
                    bundle = bundle,
                    onNavigateModule = navigateToModule,
                    onOpenCowDetail = openCowDetail,
                    onQuickAddCow = {
                        openAddCowOnNavigate = true
                        navigateToModule(SidebarModule.COWS)
                    },
                    onQuickLogMilk = {
                        openAddMilkOnNavigate = true
                        navigateToModule(SidebarModule.MILK)
                    },
                    onQuickAddExpense = {
                        openAddExpenseOnNavigate = true
                        navigateToModule(SidebarModule.EXPENSES)
                    }
                )
            }

            composable<AppRoute.Cows> {
                CowListScreen(
                    farmId = farm.id,
                    userId = viewModel.currentUserId,
                    cows = bundle.cows,
                    nextAutoCode = viewModel.nextCowCode(bundle.cows),
                    openAddDialogInitially = openAddCowOnNavigate,
                    onConsumeInitialDialog = { openAddCowOnNavigate = false },
                    onOpenCowDetail = openCowDetail,
                    onSaveCow = { cow, isEdit, done -> viewModel.saveCow(cow, isEdit, done) },
                    onDeleteCow = { cow -> viewModel.deleteCow(cow) }
                )
            }

            composable<AppRoute.CowDetail> { entry ->
                val args = entry.toRoute<AppRoute.CowDetail>()
                var sensorRefreshKey by remember { mutableIntStateOf(0) }
                val sensorReadingsFlow = remember(args.cowId, farm.id, sensorRefreshKey) {
                    viewModel.observeSensorReadingsForCow(args.cowId, farm.id)
                }
                val sensorReadingsState by sensorReadingsFlow.collectAsStateWithLifecycle(
                    initialValue = UiState.Loading
                )
                CowDetailScreen(
                    cowId = args.cowId,
                    bundle = bundle,
                    sensorReadingsState = sensorReadingsState,
                    onRefreshSensorReadings = { sensorRefreshKey++ },
                    onBack = { navController.popBackStack() },
                    onSaveCow = { cow, isEdit, done -> viewModel.saveCow(cow, isEdit, done) },
                    onDeleteCow = { cow, done -> viewModel.deleteCow(cow, done) },
                    onShowMessage = showLocalMessage
                )
            }

            composable<AppRoute.Milk> {
                MilkManagementScreen(
                    farmId = farm.id,
                    userId = viewModel.currentUserId,
                    cows = bundle.cows,
                    records = bundle.milkRecords,
                    openAddDialogInitially = openAddMilkOnNavigate,
                    onConsumeInitialDialog = { openAddMilkOnNavigate = false },
                    onSaveRecord = { rec, isEdit, done -> viewModel.saveMilkRecord(rec, isEdit, done) },
                    onDeleteRecord = { id -> viewModel.deleteMilkRecord(id) },
                    onShowMessage = showLocalMessage
                )
            }

            composable<AppRoute.Vaccination> {
                VaccinationScreen(
                    farmId = farm.id,
                    userId = viewModel.currentUserId,
                    cows = bundle.cows,
                    vaccinations = bundle.vaccinations,
                    leadDays = farm.reminderLeadDays,
                    scheduleTemplates = farm.vaccineSchedules,
                    onSaveVaccination = { rec, isEdit, done -> viewModel.saveVaccination(rec, isEdit, done) },
                    onMarkCompleted = { id -> viewModel.completeVaccination(id) },
                    onDeleteVaccination = { id -> viewModel.deleteVaccination(id) }
                )
            }

            composable<AppRoute.Health> {
                HealthRecordsScreen(
                    farmId = farm.id,
                    userId = viewModel.currentUserId,
                    cows = bundle.cows,
                    records = bundle.healthRecords,
                    onSaveRecord = { rec, isEdit, done -> viewModel.saveHealthRecord(rec, isEdit, done) },
                    onDeleteRecord = { id -> viewModel.deleteHealthRecord(id) }
                )
            }

            composable<AppRoute.Breeding> {
                BreedingScreen(
                    farmId = farm.id,
                    userId = viewModel.currentUserId,
                    cows = bundle.cows,
                    records = bundle.breedingRecords,
                    onSaveRecord = { rec, isEdit, done -> viewModel.saveBreedingRecord(rec, isEdit, done) },
                    onDeleteRecord = { id -> viewModel.deleteBreedingRecord(id) }
                )
            }

            composable<AppRoute.Calving> {
                CalvingScreen(
                    farmId = farm.id,
                    userId = viewModel.currentUserId,
                    cows = bundle.cows,
                    records = bundle.calvingRecords,
                    suggestedCalfCode = viewModel.nextCowCode(bundle.cows),
                    onOpenCowDetail = openCowDetail,
                    onSaveCalving = { rec, breed, createCalf, isEdit, done ->
                        viewModel.saveCalvingRecord(rec, breed, createCalf, isEdit, done)
                    },
                    onDeleteCalving = { id -> viewModel.deleteCalvingRecord(id) }
                )
            }

            composable<AppRoute.Feed> {
                FeedManagementScreen(
                    farmId = farm.id,
                    userId = viewModel.currentUserId,
                    cows = bundle.cows,
                    records = bundle.feedRecords,
                    onSaveFeed = { rec, isEdit, done -> viewModel.saveFeedRecord(rec, isEdit, done) },
                    onDeleteFeed = { id -> viewModel.deleteFeedRecord(id) }
                )
            }

            composable<AppRoute.Expenses> {
                ExpensesScreen(
                    farmId = farm.id,
                    userId = viewModel.currentUserId,
                    cows = bundle.cows,
                    expenses = bundle.expenses,
                    openAddDialogInitially = openAddExpenseOnNavigate,
                    onConsumeInitialDialog = { openAddExpenseOnNavigate = false },
                    onSaveExpense = { rec, isEdit, done -> viewModel.saveExpense(rec, isEdit, done) },
                    onDeleteExpense = { id -> viewModel.deleteExpense(id) }
                )
            }

            composable<AppRoute.Reports> {
                ReportsScreen(
                    bundle = bundle,
                    onShowMessage = showLocalMessage
                )
            }

            composable<AppRoute.QrScanner> {
                QrScannerScreen(
                    cows = bundle.cows,
                    onCowMatched = openCowDetail
                )
            }

            composable<AppRoute.Settings> {
                SettingsScreen(
                    bundle = bundle,
                    userEmail = userEmail,
                    onSaveSettings = { id, name, farmer, addr, mob, leads, templates ->
                        viewModel.saveFarmSettings(id, name, farmer, addr, mob, leads, templates, loadDemoData = false)
                    },
                    onLoadSampleData = { farmId -> viewModel.loadSampleData(farmId) },
                    onClearSampleData = { farmId -> viewModel.clearSampleData(farmId) },
                    onSignOut = onSignOut
                )
            }
        }
    }

    if (showNotificationSheet) {
        NotificationCenterSheet(
            farmId = farm.id,
            cows = bundle.cows,
            reminders = bundle.reminders,
            onDismiss = { showNotificationSheet = false },
            onOpenCowDetail = openCowDetail,
            onAddCustomReminder = { fId, title, msg, due, cow ->
                viewModel.addCustomReminder(fId, title, msg, due, cow)
            },
            onToggleRead = { id, read -> viewModel.toggleReminderRead(id, read) },
            onDeleteCustomReminder = { id -> viewModel.deleteReminder(id) }
        )
    }
}
