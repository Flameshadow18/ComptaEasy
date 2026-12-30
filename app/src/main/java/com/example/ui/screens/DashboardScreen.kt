package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.CardSurface
import com.example.ui.components.ChartSeries
import com.example.ui.components.KpiCard
import com.example.ui.components.MonthlyAreaChart
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusPill
import com.example.ui.theme.MonoAmountStyle
import com.example.ui.theme.StatusOverdue
import com.example.ui.theme.StatusOverdueBg
import com.example.ui.theme.StatusPaid
import com.example.ui.theme.StatusPaidBg
import com.example.ui.viewmodel.ComptaUiState
import com.example.util.Formatters

@Composable
fun DashboardScreen(
    state: ComptaUiState,
    onOpenFactures: () -> Unit,
    onOpenRelances: () -> Unit,
    onOpenBanque: () -> Unit,
    onOpenVentes: () -> Unit,
    onOpenContacts: () -> Unit,
    onOpenAchats: () -> Unit,
    onOpenEtats: () -> Unit,
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val year = state.selectedYear
    val monthly = remember(state.invoices, year) { state.invoiceMonthlySeries(year) }
    val monthlyExp = remember(state.purchases, year) { state.monthlyExpenses(year) }
    val overdueCount = state.overdueInvoices.size
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .testTag("dashboard_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(152.dp)
                        .testTag("dashboard_hero_card"),
                    shape = RoundedCornerShape(20.dp),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        Image(
                            painter = painterResource(id = R.drawable.img_hero_dashboard),
                            contentDescription = "Bannière tableau de bord ComptaEasy",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.94f),
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.78f)
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Tableau de Bord & Synthèse",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = state.profile.companyName.ifBlank { "Espace local • Sans compte" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.92f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (state.isYearClosed) {
                                        MaterialTheme.colorScheme.errorContainer
                                    } else {
                                        Color.White.copy(alpha = 0.2f)
                                    }
                                ) {
                                    Text(
                                        text = "Exercice $year : ${if (state.isYearClosed) "Clos" else "Ouvert"}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (state.isYearClosed) {
                                            MaterialTheme.colorScheme.onErrorContainer
                                        } else {
                                            MaterialTheme.colorScheme.onPrimary
                                        },
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "100 % hors ligne • Données locales chiffrées sur l'appareil",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }

            if (state.profile.companyName.isBlank()) {
                item {
                    Surface(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_complete_profile_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Mode sans compte actif",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = "Ajoutez le nom de votre entreprise quand vous le souhaitez dans Paramètres.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Ouvrir Paramètres",
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }

            item {
                SectionHeader(title = "Indicateurs clés ($year)")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KpiCard(
                            label = "CA Encaissé TTC",
                            value = Formatters.formatEuro(state.caEncaisse),
                            subtitle = "Factures acquittées",
                            icon = Icons.Outlined.TrendingUp,
                            accentColor = StatusPaid,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_ca_encaisse")
                        )
                        KpiCard(
                            label = "Achats Décaissés TTC",
                            value = Formatters.formatEuro(state.achatsDecaisses),
                            subtitle = "Dépenses fournisseurs",
                            icon = Icons.Outlined.ShoppingCart,
                            accentColor = MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_achats_decaisses")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        KpiCard(
                            label = "Résultat net provisoire $year",
                            value = Formatters.formatEuro(state.resultatNet),
                            subtitle = "Produits ${Formatters.formatEuroCompact(state.produitsHt)} − Charges ${Formatters.formatEuroCompact(state.chargesHt)}",
                            icon = Icons.Outlined.Description,
                            accentColor = if (state.resultatNet >= 0) primaryColor else MaterialTheme.colorScheme.error,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_resultat_net")
                        )
                        KpiCard(
                            label = "Créances Restant Dû",
                            value = Formatters.formatEuro(state.creancesRestantDu),
                            subtitle = "$overdueCount en retard",
                            icon = Icons.Outlined.WarningAmber,
                            accentColor = if (overdueCount > 0) StatusOverdue else tertiaryColor,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kpi_creances")
                        )
                    }
                }
            }

            item {
                CardSurface(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Évolution mensuelle $year",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Encaissements clients vs achats TTC",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        StatusPill(
                            text = "${state.activeInvoices.size} fact.",
                            background = MaterialTheme.colorScheme.primaryContainer,
                            foreground = primaryColor
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    MonthlyAreaChart(
                        series = listOf(
                            ChartSeries("Encaissements", monthly.paid, secondaryColor),
                            ChartSeries("Achats TTC", monthlyExp, tertiaryColor)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    )
                }
            }

            item {
                SectionHeader(title = "Accès rapides")
                Spacer(modifier = Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ShortcutCard(
                        title = "Factures comptabilisées",
                        subtitle = "Numérotation F-AAAAMM-NNN, règlements & PDF",
                        badgeText = "${state.activeInvoices.size}",
                        badgeColor = primaryColor,
                        badgeBg = MaterialTheme.colorScheme.primaryContainer,
                        icon = Icons.Outlined.ReceiptLong,
                        onClick = onOpenFactures,
                        testTag = "shortcut_factures"
                    )
                    ShortcutCard(
                        title = "Relances impayés",
                        subtitle = if (overdueCount > 0) {
                            "$overdueCount facture(s) à relancer (${Formatters.formatEuro(state.overdueInvoices.sumOf { it.invoice.remainingDue })})"
                        } else {
                            "Aucun retard de paiement détecté"
                        },
                        badgeText = "$overdueCount Retard",
                        badgeColor = if (overdueCount > 0) StatusOverdue else StatusPaid,
                        badgeBg = if (overdueCount > 0) StatusOverdueBg else StatusPaidBg,
                        icon = Icons.Outlined.NotificationsActive,
                        onClick = onOpenRelances,
                        testTag = "shortcut_relances"
                    )
                    ShortcutCard(
                        title = "Banque & Rapprochement",
                        subtitle = "${state.unreconciledBankCount} ligne(s) à rapprocher • Import CSV ${state.profile.bankName.ifBlank { "bancaire" }}",
                        badgeText = "${state.pendingCount} à val.",
                        badgeColor = secondaryColor,
                        badgeBg = MaterialTheme.colorScheme.secondaryContainer,
                        icon = Icons.Outlined.AccountBalance,
                        onClick = onOpenBanque,
                        testTag = "shortcut_banque"
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CompactQuickAction(
                        label = "Contacts",
                        count = "${state.contacts.size}",
                        icon = Icons.Outlined.People,
                        onClick = onOpenContacts,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_contacts")
                    )
                    CompactQuickAction(
                        label = "Devis & Ventes",
                        count = "${state.salesDocs.size}",
                        icon = Icons.Outlined.Description,
                        onClick = onOpenVentes,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_ventes")
                    )
                    CompactQuickAction(
                        label = "États & FEC",
                        count = "$year",
                        icon = Icons.Outlined.AccountBalance,
                        onClick = onOpenEtats,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_etats")
                    )
                }
            }

            if (state.contacts.isEmpty() && state.activeInvoices.isEmpty() && state.purchases.isEmpty()) {
                item {
                    CardSurface(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "Démarrage vierge prêt pour le Play Store",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Créez votre premier contact, ou importez une sauvegarde JSON ComptaEasy depuis Paramètres pour restaurer vos fiches clients et écritures.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onOpenContacts,
                                modifier = Modifier.testTag("empty_start_contacts_btn")
                            ) {
                                Text("Ajouter un client")
                            }
                            Button(
                                onClick = onOpenAchats,
                                modifier = Modifier.testTag("empty_start_achats_btn")
                            ) {
                                Text("Saisir un achat")
                            }
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ShortcutCard(
    title: String,
    subtitle: String,
    badgeText: String,
    badgeColor: Color,
    badgeBg: Color,
    icon: ImageVector,
    onClick: () -> Unit,
    testTag: String
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(badgeBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = badgeColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StatusPill(
                text = badgeText,
                background = badgeBg,
                foreground = badgeColor
            )
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Ouvrir $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
private fun CompactQuickAction(
    label: String,
    count: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = count,
                style = MonoAmountStyle,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
