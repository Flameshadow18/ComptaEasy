package com.example.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Percent
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.local.SalesDocType
import com.example.data.local.SalesDocWithLines
import com.example.ui.components.CardSurface
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.screens.AchatsJournalScreen
import com.example.ui.screens.BanqueScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EtatsScreen
import com.example.ui.screens.FacturesScreen
import com.example.ui.screens.ProfileSetupScreen
import com.example.ui.screens.RelancesScreen
import com.example.ui.screens.SalesDocEditorScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TvaScreen
import com.example.ui.screens.VentesScreen
import com.example.ui.theme.StatusOverdue
import com.example.ui.theme.StatusOverdueBg
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingBg
import com.example.ui.viewmodel.ComptaViewModel
import com.example.util.Formatters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class AppRoute(val label: String, val icon: ImageVector) {
    DASHBOARD("Accueil", Icons.Default.Home),
    VENTES("Ventes", Icons.Default.Description),
    FACTURES("Factures", Icons.Default.ReceiptLong),
    BANQUE("Banque", Icons.Default.AccountBalance),
    PLUS("Plus", Icons.Default.Menu),
    CONTACTS("Contacts", Icons.Default.Contacts),
    RELANCES("Relances", Icons.Default.NotificationsActive),
    ACHATS("Achats & Journal", Icons.Default.ShoppingCart),
    TVA("TVA", Icons.Default.Percent),
    ETATS("États", Icons.Default.Analytics),
    SETTINGS("Paramètres", Icons.Default.Settings)
}

private data class EditorSession(
    val docType: SalesDocType,
    val directInvoice: Boolean,
    val existing: SalesDocWithLines? = null
)

private enum class PendingExport {
    INVOICES_CSV,
    CONTACTS_CSV,
    PURCHASES_CSV,
    JOURNAL_CSV,
    BALANCE_CSV,
    FEC,
    BACKUP_JSON
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComptaEasyApp(viewModel: ComptaViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val prefs = remember(context) {
        context.getSharedPreferences("comptaeasy_prefs", android.content.Context.MODE_PRIVATE)
    }
    var skipSetup by remember { mutableStateOf(prefs.getBoolean("skip_profile_setup", false)) }
    val scope = rememberCoroutineScope()

    var currentRoute by rememberSaveable { mutableStateOf(AppRoute.DASHBOARD) }
    var clientFilterId by rememberSaveable { mutableStateOf<Long?>(null) }
    var editorSession by remember { mutableStateOf<EditorSession?>(null) }
    var pendingExport by remember { mutableStateOf<PendingExport?>(null) }
    var exportYear by rememberSaveable { mutableStateOf(state.selectedYear) }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // --- SAF & Photo Picker Launchers ---
    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val savedPath = withContext(Dispatchers.IO) {
                    runCatching {
                        val dest = File(context.filesDir, "company_logo.png")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            dest.outputStream().use { output -> input.copyTo(output) }
                        }
                        dest.absolutePath
                    }.getOrNull()
                }
                if (savedPath != null) {
                    viewModel.saveProfile(state.profile.copy(logoUri = savedPath))
                } else {
                    viewModel.emit("Impossible de charger le logo.")
                }
            }
        }
    }

    val createCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        val kind = pendingExport
        pendingExport = null
        if (uri != null && kind != null) {
            val bytes = when (kind) {
                PendingExport.INVOICES_CSV -> viewModel.buildInvoicesCsv()
                PendingExport.CONTACTS_CSV -> viewModel.buildContactsCsv()
                PendingExport.PURCHASES_CSV -> viewModel.buildPurchasesCsv()
                PendingExport.JOURNAL_CSV -> viewModel.buildJournalCsv()
                PendingExport.BALANCE_CSV -> viewModel.buildBalanceCsv(exportYear)
                else -> return@rememberLauncherForActivityResult
            }
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        true
                    }.getOrDefault(false)
                }
                viewModel.emit(if (ok) "Export CSV enregistré." else "Échec de l'enregistrement CSV.")
            }
        }
    }

    val createFecLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri: Uri? ->
        pendingExport = null
        if (uri != null) {
            val (bytes, fileName) = viewModel.buildFecExport(exportYear)
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { it.write(bytes) }
                        true
                    }.getOrDefault(false)
                }
                viewModel.emit(if (ok) "FEC enregistré : $fileName" else "Échec de l'export FEC.")
            }
        }
    }

    val createBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        pendingExport = null
        if (uri != null) {
            scope.launch {
                val json = viewModel.buildBackupJson()
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                        true
                    }.getOrDefault(false)
                }
                viewModel.emit(if (ok) "Sauvegarde JSON exportée." else "Échec de la sauvegarde.")
            }
        }
    }

    val openBankCsvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                }
                if (!raw.isNullOrBlank()) {
                    viewModel.importBankCsv(uri.lastPathSegment ?: "releve.csv", raw)
                } else {
                    viewModel.emit("Fichier CSV vide ou illisible.")
                }
            }
        }
    }

    val createHtmlLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/html")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = withContext(Dispatchers.IO) {
                    runCatching {
                        context.assets.open("ComptaEasy_web.html").use { input ->
                            context.contentResolver.openOutputStream(uri)?.use { out ->
                                input.copyTo(out)
                            }
                        }
                        true
                    }.getOrDefault(false)
                }
                viewModel.emit(
                    if (ok) "Version web enregistrée (ComptaEasy.html)."
                    else "Échec de l'export de la version web."
                )
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val raw = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    }.getOrNull()
                }
                if (!raw.isNullOrBlank()) {
                    viewModel.restoreBackupJson(raw)
                } else {
                    viewModel.emit("Fichier de sauvegarde illisible.")
                }
            }
        }
    }

    val topLevelRoutes = remember {
        listOf(
            AppRoute.DASHBOARD,
            AppRoute.VENTES,
            AppRoute.FACTURES,
            AppRoute.BANQUE,
            AppRoute.PLUS
        )
    }

    val isSecondary = currentRoute !in topLevelRoutes

    val needsProfileSetup = state.isLoaded && state.profile.companyName.isBlank() && !skipSetup

    // Handle Android Back button for secondary screens
    if (!needsProfileSetup && isSecondary && editorSession == null) {
        BackHandler { currentRoute = AppRoute.PLUS }
    }

    val selectedNavRoute = if (isSecondary) AppRoute.PLUS else currentRoute

    if (!state.isLoaded) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
        return
    }

    if (needsProfileSetup) {
        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            ProfileSetupScreen(
                initialProfile = state.profile,
                onCreateProfile = { newProfile ->
                    prefs.edit().putBoolean("skip_profile_setup", true).apply()
                    skipSetup = true
                    currentRoute = AppRoute.DASHBOARD
                    viewModel.saveProfile(newProfile)
                },
                onSkipSetup = {
                    prefs.edit().putBoolean("skip_profile_setup", true).apply()
                    skipSetup = true
                    currentRoute = AppRoute.DASHBOARD
                },
                onImportBackupJson = {
                    openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                },
                modifier = Modifier.padding(innerPadding)
            )
        }
        return
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                if (editorSession == null && isSecondary) {
                    TopAppBar(
                        title = { Text(currentRoute.label, fontWeight = FontWeight.SemiBold) },
                        navigationIcon = {
                            IconButton(
                                onClick = { currentRoute = AppRoute.PLUS },
                                modifier = Modifier.testTag("secondary_back_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Retour"
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                }
            },
            bottomBar = {
                if (!useRail && editorSession == null) {
                    NavigationBar {
                        topLevelRoutes.forEach { route ->
                            val badgeCount = when (route) {
                                AppRoute.BANQUE -> state.unreconciledBankCount
                                AppRoute.PLUS -> state.overdueInvoices.size + state.pendingCount
                                else -> 0
                            }
                            NavigationBarItem(
                                selected = selectedNavRoute == route,
                                onClick = { currentRoute = route },
                                icon = {
                                    if (badgeCount > 0) {
                                        BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
                                            Icon(route.icon, contentDescription = route.label)
                                        }
                                    } else {
                                        Icon(route.icon, contentDescription = route.label)
                                    }
                                },
                                label = { Text(route.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${route.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && editorSession == null) {
                    NavigationRail {
                        topLevelRoutes.forEach { route ->
                            val badgeCount = when (route) {
                                AppRoute.BANQUE -> state.unreconciledBankCount
                                AppRoute.PLUS -> state.overdueInvoices.size + state.pendingCount
                                else -> 0
                            }
                            NavigationRailItem(
                                selected = selectedNavRoute == route,
                                onClick = { currentRoute = route },
                                icon = {
                                    if (badgeCount > 0) {
                                        BadgedBox(badge = { Badge { Text(badgeCount.toString()) } }) {
                                            Icon(route.icon, contentDescription = route.label)
                                        }
                                    } else {
                                        Icon(route.icon, contentDescription = route.label)
                                    }
                                },
                                label = { Text(route.label) },
                                modifier = Modifier.testTag("rail_${route.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    val activeEditor = editorSession
                    if (activeEditor != null) {
                        SalesDocEditorScreen(
                            state = state,
                            viewModel = viewModel,
                            docType = activeEditor.docType,
                            directInvoice = activeEditor.directInvoice,
                            existing = activeEditor.existing,
                            onDone = { editorSession = null }
                        )
                    } else {
                        when (currentRoute) {
                            AppRoute.DASHBOARD -> DashboardScreen(
                                state = state,
                                onOpenFactures = { currentRoute = AppRoute.FACTURES },
                                onOpenRelances = { currentRoute = AppRoute.RELANCES },
                                onOpenBanque = { currentRoute = AppRoute.BANQUE },
                                onOpenVentes = { currentRoute = AppRoute.VENTES },
                                onOpenContacts = { currentRoute = AppRoute.CONTACTS },
                                onOpenAchats = { currentRoute = AppRoute.ACHATS },
                                onOpenEtats = { currentRoute = AppRoute.ETATS },
                                onOpenSettings = { currentRoute = AppRoute.SETTINGS }
                            )

                            AppRoute.VENTES -> VentesScreen(
                                state = state,
                                viewModel = viewModel,
                                onCreateDoc = { type ->
                                    editorSession = EditorSession(type, false, null)
                                },
                                onEditDoc = { doc ->
                                    editorSession = EditorSession(
                                        docType = runCatching { SalesDocType.valueOf(doc.doc.type) }
                                            .getOrDefault(SalesDocType.DEVIS),
                                        directInvoice = false,
                                        existing = doc
                                    )
                                },
                                onOpenFactures = { currentRoute = AppRoute.FACTURES }
                            )

                            AppRoute.FACTURES -> FacturesScreen(
                                state = state,
                                viewModel = viewModel,
                                initialClientFilterId = clientFilterId,
                                onClearClientFilter = { clientFilterId = null },
                                onNewInvoice = {
                                    editorSession = EditorSession(SalesDocType.FACTURE_BROUILLON, true, null)
                                },
                                onExportCsv = {
                                    pendingExport = PendingExport.INVOICES_CSV
                                    createCsvLauncher.launch("factures_${Formatters.formatFileTimestamp()}.csv")
                                },
                                onNavigateRelances = { currentRoute = AppRoute.RELANCES }
                            )

                            AppRoute.BANQUE -> BanqueScreen(
                                state = state,
                                viewModel = viewModel,
                                onImportCsv = {
                                    openBankCsvLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
                                }
                            )

                            AppRoute.PLUS -> PlusHubScreen(
                                overdueCount = state.overdueInvoices.size,
                                pendingCount = state.pendingCount,
                                onOpenRoute = { currentRoute = it }
                            )

                            AppRoute.CONTACTS -> ContactsScreen(
                                state = state,
                                viewModel = viewModel,
                                onExportCsv = {
                                    pendingExport = PendingExport.CONTACTS_CSV
                                    createCsvLauncher.launch("contacts_${Formatters.formatFileTimestamp()}.csv")
                                },
                                onOpenInvoicesForClient = { cid ->
                                    clientFilterId = cid
                                    currentRoute = AppRoute.FACTURES
                                }
                            )

                            AppRoute.RELANCES -> RelancesScreen(
                                state = state,
                                viewModel = viewModel
                            )

                            AppRoute.ACHATS -> AchatsJournalScreen(
                                state = state,
                                viewModel = viewModel,
                                onExportPurchasesCsv = {
                                    pendingExport = PendingExport.PURCHASES_CSV
                                    createCsvLauncher.launch("achats_${Formatters.formatFileTimestamp()}.csv")
                                }
                            )

                            AppRoute.TVA -> TvaScreen(
                                state = state,
                                viewModel = viewModel
                            )

                            AppRoute.ETATS -> EtatsScreen(
                                state = state,
                                viewModel = viewModel,
                                onExportFec = { year ->
                                    exportYear = year
                                    pendingExport = PendingExport.FEC
                                    val (_, suggestedName) = viewModel.buildFecExport(year)
                                    createFecLauncher.launch(suggestedName)
                                },
                                onExportJournalCsv = {
                                    pendingExport = PendingExport.JOURNAL_CSV
                                    createCsvLauncher.launch("journal_${Formatters.formatFileTimestamp()}.csv")
                                },
                                onExportBalanceCsv = { year ->
                                    exportYear = year
                                    pendingExport = PendingExport.BALANCE_CSV
                                    createCsvLauncher.launch("balance_${year}_${Formatters.formatFileTimestamp()}.csv")
                                }
                            )

                            AppRoute.SETTINGS -> SettingsScreen(
                                state = state,
                                viewModel = viewModel,
                                onPickLogo = {
                                    logoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onExportBackupJson = {
                                    pendingExport = PendingExport.BACKUP_JSON
                                    createBackupLauncher.launch("ComptaEasy_sauvegarde_${Formatters.formatFileTimestamp()}.json")
                                },
                                onImportBackupJson = {
                                    openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                },
                                onExportWebApp = {
                                    createHtmlLauncher.launch("ComptaEasy.html")
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class HubItem(
    val route: AppRoute,
    val title: String,
    val subtitle: String,
    val badgeText: String? = null,
    val isAlert: Boolean = false
)

@Composable
private fun PlusHubScreen(
    overdueCount: Int,
    pendingCount: Int,
    onOpenRoute: (AppRoute) -> Unit
) {
    val items = remember(overdueCount, pendingCount) {
        listOf(
            HubItem(AppRoute.CONTACTS, "Contacts", "Clients et fournisseurs"),
            HubItem(
                route = AppRoute.RELANCES,
                title = "Relances",
                subtitle = "Suivi des factures en retard",
                badgeText = if (overdueCount > 0) "$overdueCount retard${if (overdueCount > 1) "s" else ""}" else null,
                isAlert = overdueCount > 0
            ),
            HubItem(
                route = AppRoute.ACHATS,
                title = "Achats & Journal",
                subtitle = "Dépenses PCG, écritures à valider et saisie manuelle",
                badgeText = if (pendingCount > 0) "$pendingCount à valider" else null,
                isAlert = false
            ),
            HubItem(AppRoute.TVA, "TVA", "Déclarations sur encaissements"),
            HubItem(AppRoute.ETATS, "États", "Comptes, journal, grand livre, balance, résultat, bilan"),
            HubItem(AppRoute.SETTINGS, "Paramètres", "Identité, logo, sauvegardes JSON et confidentialité")
        )
    }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                SectionHeader(
                    title = "Plus de modules",
                    subtitle = "Accès complet aux 10 modules ComptaEasy"
                )
            }

            items(items, key = { it.route.name }) { item ->
                Surface(
                    onClick = { onOpenRoute(item.route) },
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hub_${item.route.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Icon(
                            imageVector = item.route.icon,
                            contentDescription = item.title,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = item.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (item.badgeText != null) {
                            StatusPill(
                                text = item.badgeText,
                                background = if (item.isAlert) StatusOverdueBg else StatusPendingBg,
                                foreground = if (item.isAlert) StatusOverdue else StatusPending
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}
