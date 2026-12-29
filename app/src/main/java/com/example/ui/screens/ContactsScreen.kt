package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Business
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.COUNTRIES_FR
import com.example.data.local.ContactEntity
import com.example.data.local.ContactKind
import com.example.data.local.ContactType
import com.example.data.local.PAYMENT_MODES
import com.example.data.local.frVatFromSiretOrSiren
import com.example.data.local.validateLegalVat
import com.example.ui.components.CardSurface
import com.example.ui.components.ConfirmDialog
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.FilterChipRow
import com.example.ui.components.SearchField
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.StatusDraft
import com.example.ui.theme.StatusDraftBg
import com.example.ui.theme.StatusOverdue
import com.example.ui.theme.StatusOverdueBg
import com.example.ui.theme.StatusPaid
import com.example.ui.theme.StatusPaidBg
import com.example.ui.viewmodel.ComptaUiState
import com.example.ui.viewmodel.ComptaViewModel
import com.example.util.Formatters

private enum class ContactsTab(val label: String) {
    CLIENT("Clients"),
    FOURNISSEUR("Fournisseurs"),
    TOUS("Tous")
}

@Composable
fun ContactsScreen(
    state: ComptaUiState,
    viewModel: ComptaViewModel,
    onExportCsv: () -> Unit,
    onOpenInvoicesForClient: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var activeTab by remember { mutableStateOf(ContactsTab.CLIENT) }
    var search by remember { mutableStateOf("") }
    var onlyActive by remember { mutableStateOf(false) }
    var editingContact by remember { mutableStateOf<ContactEntity?>(null) }
    var showForm by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<ContactEntity?>(null) }

    val statsMap = remember(state.contacts, state.invoices, state.purchases) {
        state.contacts.associate { c ->
            if (c.typeEnum == ContactType.FOURNISSEUR) {
                val key = c.name.trim().lowercase()
                val achats = state.purchases.filter { it.supplier.trim().lowercase() == key }
                    .sumOf { it.totalTtc }
                c.id to (0.0 to achats)
            } else {
                val invs = state.activeInvoices.filter { it.invoice.contactId == c.id }
                val solde = invs.sumOf { it.invoice.remainingDue.coerceAtLeast(0.0) }
                val ventes = invs.sumOf { it.invoice.totalTtc }
                c.id to (solde to ventes)
            }
        }
    }

    val filtered = remember(state.contacts, activeTab, search, onlyActive) {
        val q = Formatters.normalizeAscii(search)
        state.contacts.filter { c ->
            val tabOk = when (activeTab) {
                ContactsTab.CLIENT -> c.typeEnum == ContactType.CLIENT
                ContactsTab.FOURNISSEUR -> c.typeEnum == ContactType.FOURNISSEUR
                ContactsTab.TOUS -> true
            }
            val activeOk = !onlyActive || c.active
            val qOk = q.isBlank() || Formatters.normalizeAscii(
                "${c.code} ${c.name} ${c.email} ${c.siret} ${c.siren} ${c.city} ${c.phone} ${c.mobile}"
            ).contains(q)
            tabOk && activeOk && qOk
        }.sortedBy { it.name.lowercase() }
    }

    if (showForm) {
        BackHandler { showForm = false }
        ContactEditorDialog(
            initial = editingContact ?: ContactEntity(
                name = "",
                type = if (activeTab == ContactsTab.FOURNISSEUR) ContactType.FOURNISSEUR.name else ContactType.CLIENT.name,
                accountCode = if (activeTab == ContactsTab.FOURNISSEUR) "401000" else "411000"
            ),
            onDismiss = { showForm = false },
            onSave = { contact ->
                viewModel.saveContact(contact) { showForm = false }
            }
        )
        return
    }

    val totalSolde = filtered.sumOf { statsMap[it.id]?.first ?: 0.0 }
    val totalCumul = filtered.sumOf { statsMap[it.id]?.second ?: 0.0 }
    val clientCount = state.contacts.count { it.typeEnum == ContactType.CLIENT }
    val supplierCount = state.contacts.count { it.typeEnum == ContactType.FOURNISSEUR }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingContact = null
                    showForm = true
                },
                modifier = Modifier.testTag("contacts_add_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = "Nouveau contact")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 840.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Contacts",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Clients et fournisseurs • Solde & cumul calculés",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    OutlinedButton(
                        onClick = onExportCsv,
                        modifier = Modifier.testTag("contacts_export_csv_btn")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("CSV")
                    }
                }

                SecondaryTabRow(selectedTabIndex = activeTab.ordinal) {
                    ContactsTab.entries.forEach { tab ->
                        val count = when (tab) {
                            ContactsTab.CLIENT -> clientCount
                            ContactsTab.FOURNISSEUR -> supplierCount
                            ContactsTab.TOUS -> state.contacts.size
                        }
                        Tab(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            text = { Text("${tab.label} ($count)", maxLines = 1) },
                            modifier = Modifier.testTag("contacts_tab_${tab.name.lowercase()}")
                        )
                    }
                }

                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SearchField(
                        query = search,
                        onQueryChange = { search = it },
                        placeholder = "Nom, e-mail, SIRET, ville...",
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contacts_search_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${filtered.size} fiche(s) • Solde ${Formatters.formatEuro(totalSolde)} • Cumul ${Formatters.formatEuro(totalCumul)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = onlyActive,
                                onCheckedChange = { onlyActive = it },
                                modifier = Modifier.testTag("contacts_only_active_cb")
                            )
                            Text("Actifs", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyStateCard(
                        title = "Aucun contact trouvé",
                        message = "Ajoutez un client ou un fournisseur, ou restaurez votre sauvegarde JSON dans Paramètres.",
                        actionLabel = "Nouveau contact",
                        onAction = {
                            editingContact = null
                            showForm = true
                        },
                        modifier = Modifier.padding(16.dp)
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 96.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.testTag("contacts_list")
                    ) {
                        items(filtered, key = { it.id }) { contact ->
                            val stats = statsMap[contact.id] ?: (0.0 to 0.0)
                            ContactRowCard(
                                contact = contact,
                                solde = stats.first,
                                cumul = stats.second,
                                onEdit = {
                                    editingContact = contact
                                    showForm = true
                                },
                                onDelete = { deleteTarget = contact },
                                onCall = {
                                    val num = contact.mobile.ifBlank { contact.phone }
                                    if (num.isNotBlank()) {
                                        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$num"))
                                        context.startActivity(intent)
                                    }
                                },
                                onMail = {
                                    if (contact.email.isNotBlank()) {
                                        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:${contact.email}"))
                                        context.startActivity(intent)
                                    }
                                },
                                onOpenInvoices = { onOpenInvoicesForClient(contact.id) }
                            )
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { target ->
        ConfirmDialog(
            title = "Supprimer le contact",
            message = "Supprimer définitivement « ${target.name} » ? S'il est lié à des documents, la suppression sera bloquée.",
            confirmLabel = "Supprimer",
            isDestructive = true,
            onConfirm = {
                viewModel.deleteContact(target)
                deleteTarget = null
            },
            onDismiss = { deleteTarget = null }
        )
    }
}

@Composable
private fun ContactRowCard(
    contact: ContactEntity,
    solde: Double,
    cumul: Double,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onCall: () -> Unit,
    onMail: () -> Unit,
    onOpenInvoices: () -> Unit
) {
    CardSurface(
        modifier = Modifier
            .fillMaxWidth()
            .alpha(if (contact.active) 1f else 0.6f)
            .clickable(onClick = onEdit)
            .testTag("contact_card_${contact.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = if (contact.kindEnum == ContactKind.PARTICULIER) Icons.Outlined.Person else Icons.Outlined.Business,
                contentDescription = contact.kind,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = contact.name,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (!contact.active) {
                        StatusPill(text = "Inactif", background = StatusDraftBg, foreground = StatusDraft)
                    }
                }
                val location = listOf(contact.zip, contact.city).filter { it.isNotBlank() }.joinToString(" ")
                val meta = listOfNotNull(
                    contact.code.takeIf { it.isNotBlank() }?.let { "Code $it" },
                    location.takeIf { it.isNotBlank() },
                    contact.email.takeIf { it.isNotBlank() }
                ).joinToString(" • ")
                if (meta.isNotBlank()) {
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                if (contact.typeEnum == ContactType.CLIENT) {
                    Text(
                        text = Formatters.formatEuro(solde),
                        style = MonoAmountStyle,
                        color = if (solde > 0.005) StatusOverdue else StatusPaid
                    )
                    Text(
                        text = "Ventes ${Formatters.formatEuroCompact(cumul)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = Formatters.formatEuro(cumul),
                        style = MonoAmountStyle,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Achats cumulés",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (contact.phone.isNotBlank() || contact.mobile.isNotBlank()) {
                    IconButton(onClick = onCall) {
                        Icon(Icons.Outlined.Call, contentDescription = "Appeler ${contact.name}")
                    }
                }
                if (contact.email.isNotBlank()) {
                    IconButton(onClick = onMail) {
                        Icon(Icons.Outlined.Email, contentDescription = "Écrire à ${contact.name}")
                    }
                }
                if (contact.typeEnum == ContactType.CLIENT) {
                    TextButton(onClick = onOpenInvoices) {
                        Text("Factures")
                    }
                }
            }
            Row {
                IconButton(onClick = onEdit) {
                    Icon(Icons.Outlined.Edit, contentDescription = "Modifier ${contact.name}")
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        Icons.Outlined.Delete,
                        contentDescription = "Supprimer ${contact.name}",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ContactEditorDialog(
    initial: ContactEntity,
    onDismiss: () -> Unit,
    onSave: (ContactEntity) -> Unit
) {
    var tabIndex by remember { mutableIntStateOf(0) }
    var type by remember { mutableStateOf(initial.typeEnum) }
    var kind by remember { mutableStateOf(initial.kindEnum) }
    var code by remember { mutableStateOf(initial.code) }
    var name by remember { mutableStateOf(if (initial.kindEnum == ContactKind.PARTICULIER) initial.lastName.ifBlank { initial.name } else initial.name) }
    var firstName by remember { mutableStateOf(initial.firstName) }
    var street by remember { mutableStateOf(initial.street) }
    var street2 by remember { mutableStateOf(initial.street2) }
    var zip by remember { mutableStateOf(initial.zip) }
    var city by remember { mutableStateOf(initial.city) }
    var country by remember { mutableStateOf(initial.country.ifBlank { "France" }) }
    var shipOn by remember { mutableStateOf(initial.shipOn) }
    var shipAddress by remember { mutableStateOf(initial.shipAddress) }
    var phone by remember { mutableStateOf(initial.phone) }
    var mobile by remember { mutableStateOf(initial.mobile) }
    var fax by remember { mutableStateOf(initial.fax) }
    var email by remember { mutableStateOf(initial.email) }
    var website by remember { mutableStateOf(initial.website) }
    var siren by remember { mutableStateOf(initial.siren) }
    var siret by remember { mutableStateOf(initial.siret) }
    var vat by remember { mutableStateOf(initial.vat) }
    var active by remember { mutableStateOf(initial.active) }
    var accountCode by remember { mutableStateOf(initial.accountCode.ifBlank { if (type == ContactType.FOURNISSEUR) "401000" else "411000" }) }
    var paymentDelay by remember { mutableStateOf(initial.paymentDelay.toString()) }
    var paymentMode by remember { mutableStateOf(initial.paymentMode.ifBlank { "Virement" }) }
    var contactPerson by remember { mutableStateOf(initial.contactPerson) }
    var notes by remember { mutableStateOf(initial.notes) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        if (initial.id == 0L) "Nouveau ${type.name.lowercase()}" else initial.name,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Retour")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            val trimmedName = name.trim()
                            if (trimmedName.isEmpty()) {
                                errorMsg = "Le nom est obligatoire."
                                tabIndex = 0
                                return@TextButton
                            }
                            val cleanSiret = siret.replace("\\s".toRegex(), "")
                            if (cleanSiret.isNotEmpty() && !cleanSiret.matches("^\\d{14}$".toRegex())) {
                                errorMsg = "Le SIRET doit comporter 14 chiffres."
                                tabIndex = 0
                                return@TextButton
                            }
                            val cleanSiren = siren.replace("\\s".toRegex(), "").ifBlank {
                                cleanSiret.take(9)
                            }
                            if (cleanSiren.isNotEmpty() && !cleanSiren.matches("^\\d{9}$".toRegex())) {
                                errorMsg = "Le SIREN doit comporter 9 chiffres."
                                tabIndex = 0
                                return@TextButton
                            }
                            val cleanVat = vat.replace("\\s".toRegex(), "").uppercase()
                            val vatErr = validateLegalVat(cleanVat, cleanSiren)
                            if (vatErr != null) {
                                errorMsg = vatErr
                                tabIndex = 0
                                return@TextButton
                            }
                            val displayName = if (kind == ContactKind.PARTICULIER) {
                                listOf(trimmedName, firstName.trim()).filter { it.isNotBlank() }.joinToString(" ")
                            } else {
                                trimmedName
                            }
                            onSave(
                                initial.copy(
                                    type = type.name,
                                    kind = kind.name,
                                    code = code.trim(),
                                    name = displayName,
                                    lastName = trimmedName,
                                    firstName = if (kind == ContactKind.PARTICULIER) firstName.trim() else "",
                                    street = street.trim(),
                                    street2 = street2.trim(),
                                    zip = zip.trim(),
                                    city = city.trim(),
                                    country = country.trim().ifBlank { "France" },
                                    shipOn = shipOn,
                                    shipAddress = shipAddress.trim(),
                                    phone = phone.trim(),
                                    mobile = mobile.trim(),
                                    fax = fax.trim(),
                                    email = email.trim(),
                                    website = website.trim(),
                                    siren = cleanSiren,
                                    siret = cleanSiret,
                                    vat = cleanVat,
                                    active = active,
                                    accountCode = accountCode.trim().ifBlank {
                                        if (type == ContactType.FOURNISSEUR) "401000" else "411000"
                                    },
                                    paymentDelay = paymentDelay.toIntOrNull()?.coerceIn(0, 365) ?: 30,
                                    paymentMode = paymentMode,
                                    contactPerson = contactPerson.trim(),
                                    notes = notes.trim()
                                )
                            )
                        },
                        modifier = Modifier.testTag("contact_save_btn")
                    ) {
                        Text("Enregistrer", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            SecondaryTabRow(selectedTabIndex = tabIndex) {
                Tab(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    text = { Text("Informations de contact") },
                    modifier = Modifier.testTag("contact_form_tab_info")
                )
                Tab(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    text = { Text("Autres informations") },
                    modifier = Modifier.testTag("contact_form_tab_other")
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                errorMsg?.let { msg ->
                    StatusPill(
                        text = msg,
                        background = StatusOverdueBg,
                        foreground = StatusOverdue,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (tabIndex == 0) {
                    FilterChipRow(
                        items = ContactKind.entries,
                        selected = kind,
                        label = { if (it == ContactKind.SOCIETE) "Société" else "Particulier" },
                        onSelect = { kind = it }
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; errorMsg = null },
                            label = { Text(if (kind == ContactKind.PARTICULIER) "Nom *" else "Raison sociale *") },
                            modifier = Modifier
                                .weight(2f)
                                .testTag("contact_name_input"),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = code,
                            onValueChange = { code = it },
                            label = { Text("Code") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    if (kind == ContactKind.PARTICULIER) {
                        OutlinedTextField(
                            value = firstName,
                            onValueChange = { firstName = it },
                            label = { Text("Prénom") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = street,
                        onValueChange = { street = it },
                        label = { Text("Adresse") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = street2,
                        onValueChange = { street2 = it },
                        label = { Text("Complément d'adresse") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = zip,
                            onValueChange = { zip = it },
                            label = { Text("Code postal") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = city,
                            onValueChange = { city = it },
                            label = { Text("Ville") },
                            modifier = Modifier.weight(2f),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it },
                        label = { Text("Pays") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    FilterChipRow(
                        items = COUNTRIES_FR.take(5),
                        selected = country,
                        label = { it },
                        onSelect = { country = it }
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Adresse de livraison différente", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = shipOn, onCheckedChange = { shipOn = it })
                    }
                    if (shipOn) {
                        OutlinedTextField(
                            value = shipAddress,
                            onValueChange = { shipAddress = it },
                            label = { Text("Adresse de livraison") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2,
                            maxLines = 4
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = phone,
                            onValueChange = { phone = it },
                            label = { Text("Téléphone") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = mobile,
                            onValueChange = { mobile = it },
                            label = { Text("Portable") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                    }
                    OutlinedTextField(
                        value = fax,
                        onValueChange = { fax = it },
                        label = { Text("Fax") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = { Text("E-mail") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = website,
                        onValueChange = { website = it },
                        label = { Text("Site web") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = siren,
                            onValueChange = { siren = it; errorMsg = null },
                            label = { Text("SIREN (9 ch.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedTextField(
                            value = siret,
                            onValueChange = { siret = it; errorMsg = null },
                            label = { Text("SIRET (14 ch.)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            modifier = Modifier.weight(1.4f),
                            singleLine = true
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = vat,
                            onValueChange = { vat = it; errorMsg = null },
                            label = { Text("N° TVA intracommunautaire") },
                            modifier = Modifier.weight(1f),
                            singleLine = true
                        )
                        OutlinedButton(
                            onClick = {
                                val computed = frVatFromSiretOrSiren(siret.ifBlank { siren })
                                if (computed.isBlank()) {
                                    errorMsg = "Saisissez d'abord le SIREN ou le SIRET."
                                } else {
                                    vat = computed
                                    errorMsg = null
                                }
                            },
                            modifier = Modifier.testTag("contact_calc_vat_btn")
                        ) {
                            Icon(Icons.Outlined.Calculate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Calc.")
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Contact actif (proposé dans les factures)")
                        Switch(checked = active, onCheckedChange = { active = it })
                    }
                    FilterChipRow(
                        items = ContactType.entries,
                        selected = type,
                        label = { if (it == ContactType.CLIENT) "Client" else "Fournisseur" },
                        onSelect = {
                            type = it
                            if (accountCode == "411000" || accountCode == "401000" || accountCode.isBlank()) {
                                accountCode = if (it == ContactType.FOURNISSEUR) "401000" else "411000"
                            }
                        }
                    )
                    OutlinedTextField(
                        value = accountCode,
                        onValueChange = { accountCode = it },
                        label = { Text("Compte comptable") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = paymentDelay,
                        onValueChange = { paymentDelay = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Délai de règlement (jours)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    Text("Mode de règlement", style = MaterialTheme.typography.labelLarge)
                    FilterChipRow(
                        items = PAYMENT_MODES,
                        selected = paymentMode,
                        label = { it },
                        onSelect = { paymentMode = it }
                    )
                    OutlinedTextField(
                        value = contactPerson,
                        onValueChange = { contactPerson = it },
                        label = { Text("Interlocuteur") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Notes internes") },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = 3
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))
                Button(
                    onClick = {
                        val trimmedName = name.trim()
                        if (trimmedName.isEmpty()) {
                            errorMsg = "Le nom est obligatoire."
                            tabIndex = 0
                            return@Button
                        }
                        val cleanSiret = siret.replace("\\s".toRegex(), "")
                        val cleanSiren = siren.replace("\\s".toRegex(), "").ifBlank { cleanSiret.take(9) }
                        val cleanVat = vat.replace("\\s".toRegex(), "").uppercase()
                        val vatErr = validateLegalVat(cleanVat, cleanSiren)
                        if (vatErr != null) {
                            errorMsg = vatErr
                            tabIndex = 0
                            return@Button
                        }
                        val displayName = if (kind == ContactKind.PARTICULIER) {
                            listOf(trimmedName, firstName.trim()).filter { it.isNotBlank() }.joinToString(" ")
                        } else trimmedName
                        onSave(
                            initial.copy(
                                type = type.name,
                                kind = kind.name,
                                code = code.trim(),
                                name = displayName,
                                lastName = trimmedName,
                                firstName = if (kind == ContactKind.PARTICULIER) firstName.trim() else "",
                                street = street.trim(),
                                street2 = street2.trim(),
                                zip = zip.trim(),
                                city = city.trim(),
                                country = country.trim().ifBlank { "France" },
                                shipOn = shipOn,
                                shipAddress = shipAddress.trim(),
                                phone = phone.trim(),
                                mobile = mobile.trim(),
                                fax = fax.trim(),
                                email = email.trim(),
                                website = website.trim(),
                                siren = cleanSiren,
                                siret = cleanSiret,
                                vat = cleanVat,
                                active = active,
                                accountCode = accountCode.trim().ifBlank {
                                    if (type == ContactType.FOURNISSEUR) "401000" else "411000"
                                },
                                paymentDelay = paymentDelay.toIntOrNull()?.coerceIn(0, 365) ?: 30,
                                paymentMode = paymentMode,
                                contactPerson = contactPerson.trim(),
                                notes = notes.trim()
                            )
                        )
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(if (initial.id == 0L) "Créer la fiche" else "Enregistrer")
                }
            }
        }
    }
}


