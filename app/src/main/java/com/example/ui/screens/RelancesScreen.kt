package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.accounting.round2
import com.example.data.local.ContactEntity
import com.example.data.local.InvoiceFull
import com.example.ui.components.CardSurface
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.StatusOverdue
import com.example.ui.theme.StatusOverdueBg
import com.example.ui.theme.StatusPaid
import com.example.ui.theme.StatusPending
import com.example.ui.theme.StatusPendingBg
import com.example.ui.viewmodel.ComptaUiState
import com.example.ui.viewmodel.ComptaViewModel
import com.example.util.daysDelayFrom
import com.example.util.formatDate
import com.example.util.formatEuro

@Composable
fun RelancesScreen(
    state: ComptaUiState,
    viewModel: ComptaViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val overdue = remember(state.overdueInvoices) {
        state.overdueInvoices.sortedByDescending { daysDelayFrom(it.invoice.dueDateMillis) }
    }
    val totalOverdue = remember(overdue) { round2(overdue.sumOf { it.invoice.remainingDue }) }
    var reminderTarget by remember { mutableStateOf<InvoiceFull?>(null) }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                SectionHeader(
                    title = "Relances clients impayés",
                    subtitle = "Détection automatique des échéances dépassées et courriers prêts à l'envoi"
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiCard(
                        label = "Factures en retard",
                        value = "${overdue.size}",
                        subtitle = if (overdue.isEmpty()) "Aucun retard" else "À relancer",
                        accentColor = if (overdue.isEmpty()) StatusPaid else StatusOverdue,
                        icon = Icons.Default.NotificationsActive,
                        modifier = Modifier.weight(1f)
                    )
                    KpiCard(
                        label = "Montant impayé",
                        value = formatEuro(totalOverdue),
                        subtitle = "Reste dû échu",
                        accentColor = if (totalOverdue > 0.005) StatusPending else StatusPaid,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            if (overdue.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Aucun retard de paiement",
                        message = "Toutes vos factures émises sont réglées ou dans les délais d'échéance."
                    )
                }
            } else {
                items(overdue, key = { it.invoice.id }) { full ->
                    val inv = full.invoice
                    val delay = daysDelayFrom(inv.dueDateMillis)
                    val reminders = inv.reminderDates
                    CardSurface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("relance_card_${inv.id}")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    StatusPill(
                                        text = "$delay jour(s) de retard",
                                        background = StatusOverdueBg,
                                        foreground = StatusOverdue
                                    )
                                    Text(
                                        text = "${inv.number} — ${inv.clientName}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Échéance : ${formatDate(inv.dueDateMillis)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = formatEuro(inv.remainingDue),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = StatusOverdue
                                )
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (reminders.isEmpty()) {
                                    Text(
                                        text = "Jamais relancée",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    StatusPill(
                                        text = "Relancée ${reminders.size}× (dernière : ${reminders.last()})",
                                        background = StatusPendingBg,
                                        foreground = StatusPending
                                    )
                                }
                                Button(
                                    onClick = { reminderTarget = full },
                                    modifier = Modifier.testTag("relance_open_btn_${inv.id}")
                                ) {
                                    Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Relancer")
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    reminderTarget?.let { target ->
        val contact = state.contacts.find { it.id == target.invoice.contactId }
        ReminderComposeDialog(
            invFull = target,
            contact = contact,
            companyName = state.profile.companyName,
            context = context,
            onCopy = { text ->
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("Relance ${target.invoice.number}", text))
                viewModel.emit("Message copié dans le presse-papiers")
            },
            onEmailError = { viewModel.emit("Aucune application e-mail disponible.") },
            onMarkSent = {
                viewModel.logReminderSent(target.invoice)
                reminderTarget = null
            },
            onDismiss = { reminderTarget = null }
        )
    }
}

@Composable
private fun ReminderComposeDialog(
    invFull: InvoiceFull,
    contact: ContactEntity?,
    companyName: String,
    context: Context,
    onCopy: (String) -> Unit,
    onEmailError: () -> Unit,
    onMarkSent: () -> Unit,
    onDismiss: () -> Unit
) {
    val inv = invFull.invoice
    val who = contact?.contactPerson?.takeIf { it.isNotBlank() } ?: "Madame, Monsieur"
    val defaultSubject = "Relance amiable - Facture N° ${inv.number}"
    val signature = companyName.trim().ifBlank { "Le service comptabilité" }
    val defaultBody = "Bonjour $who,\n\n" +
        "Sauf erreur ou omission de notre part, nous constatons que la facture N° ${inv.number}, " +
        "d'un montant de ${formatEuro(inv.remainingDue)} et arrivée à échéance le ${formatDate(inv.dueDateMillis)}, " +
        "n'a pas encore été réglée.\n\n" +
        "Nous vous remercions de bien vouloir procéder à son traitement dans les meilleurs délais.\n\n" +
        "Si votre virement a été effectué entre-temps, merci de ne pas tenir compte de cette relance.\n\n" +
        "Cordialement,\n\n$signature"

    var toEmail by remember { mutableStateOf(inv.clientEmail.ifBlank { contact?.email.orEmpty() }) }
    var subject by remember { mutableStateOf(defaultSubject) }
    var body by remember { mutableStateOf(defaultBody) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Relance amiable • ${inv.number}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = toEmail,
                    onValueChange = { toEmail = it },
                    label = { Text("Destinataire") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("relance_to_input")
                )
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it },
                    label = { Text("Objet") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("relance_subject_input")
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it },
                    label = { Text("Message") },
                    minLines = 7,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("relance_body_input")
                )
                if (inv.reminderDates.isNotEmpty()) {
                    Text(
                        text = "Déjà relancée ${inv.reminderDates.size}× — dernière : ${inv.reminderDates.last()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { onCopy("$subject\n\n$body") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("relance_copy_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Copier")
                    }
                    OutlinedButton(
                        onClick = {
                            val intent = Intent(Intent.ACTION_SENDTO).apply {
                                data = Uri.parse("mailto:${Uri.encode(toEmail.trim())}")
                                putExtra(Intent.EXTRA_SUBJECT, subject)
                                putExtra(Intent.EXTRA_TEXT, body)
                            }
                            runCatching { context.startActivity(intent) }
                                .onFailure { onEmailError() }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("relance_send_mail_button")
                    ) {
                        Icon(Icons.Default.Email, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Envoyer")
                    }
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fermer") }
        },
        confirmButton = {
            Button(
                onClick = onMarkSent,
                modifier = Modifier.testTag("relance_mark_sent_button")
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Marquer envoyée")
            }
        }
    )
}
