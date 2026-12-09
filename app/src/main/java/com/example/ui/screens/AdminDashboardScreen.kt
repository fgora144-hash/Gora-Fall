package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.ProductCategory
import com.example.model.safeEnum
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.components.LuxuryStatCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberGold
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.EmeraldRoyal
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.SoftSilver
import com.example.ui.viewmodel.DiasporaMainViewModel
import com.example.ui.viewmodel.SocialAndDatingViewModel

private enum class AdminSection(val label: String) {
    FINANCES("Finances"),
    VENDEURS("Vendeurs KYC"),
    COMMANDES("Commandes & Versements"),
    MODERATION("Modération & Fraude"),
    TARIFS("Commissions & Fidélité"),
    AUDIT("Journal d'audit")
}

@Composable
fun AdminDashboardScreen(
    mainVm: DiasporaMainViewModel,
    socialVm: SocialAndDatingViewModel
) {
    val context = LocalContext.current
    val isAdmin by mainVm.isAdmin.collectAsStateWithLifecycle()
    val config by mainVm.platformConfig.collectAsStateWithLifecycle()
    val sellers by mainVm.adminSellers.collectAsStateWithLifecycle()
    val products by mainVm.adminProducts.collectAsStateWithLifecycle()
    val orders by mainVm.adminOrders.collectAsStateWithLifecycle()
    val transactions by mainVm.adminTransactions.collectAsStateWithLifecycle()
    val fraudReports by mainVm.adminFraudReports.collectAsStateWithLifecycle()
    val auditLogs by mainVm.adminAuditLogs.collectAsStateWithLifecycle()
    val stylePosts by socialVm.adminStylePosts.collectAsStateWithLifecycle()
    val datingProfiles by socialVm.adminDatingProfiles.collectAsStateWithLifecycle()

    if (!isAdmin) {
        Column(
            modifier = Modifier.fillMaxSize().background(ObsidianBlack).padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(Icons.Filled.Lock, contentDescription = null, tint = CrimsonAlert)
            Spacer(Modifier.height(10.dp))
            Text("Accès réservé au Propriétaire & Administrateurs", style = MaterialTheme.typography.titleLarge, color = IvoryWhite)
            Text(
                "Cette console privée est protégée par contrôle d'accès par rôle Firebase.",
                style = MaterialTheme.typography.bodySmall,
                color = SoftSilver
            )
        }
        return
    }

    var activeSection by remember { mutableStateOf(AdminSection.FINANCES) }

    // Real financial calculations ONLY from confirmed transactions and orders
    val confirmedOrders = remember(orders) { orders.filter { it.paymentStatus == "CONFIRMED" } }
    val refundedOrders = remember(orders) { orders.filter { it.orderStatus == "REFUNDED" || it.paymentStatus == "REFUNDED" } }
    val paidOrders = remember(orders) { orders.filter { it.orderStatus in listOf("PAID", "PREPARING", "SHIPPED", "DELIVERED") } }
    val pendingOrders = remember(orders) { orders.filter { it.orderStatus in listOf("PAID", "PREPARING") } }

    val totalSalesEur = remember(confirmedOrders) { confirmedOrders.sumOf { it.totalEur } }
    val totalCommissionsEur = remember(confirmedOrders) { confirmedOrders.sumOf { it.commissionEur } }
    val totalSellerNetEur = remember(confirmedOrders) { confirmedOrders.sumOf { it.sellerNetEur } }
    val subscriptionRevEur = remember(transactions) {
        transactions.filter { it.type == "SELLER_SUBSCRIPTION" && it.status == "CONFIRMED" }.sumOf { it.ownerRevenueEur }
    }
    val adRevEur = remember(transactions) {
        transactions.filter { it.type == "AD_PROMOTION" && it.status == "CONFIRMED" }.sumOf { it.ownerRevenueEur }
    }
    val refundTotalEur = remember(transactions) {
        transactions.filter { it.type == "REFUND" }.sumOf { -it.ownerRevenueEur }
    }
    val netOwnerRevenueEur = (totalCommissionsEur + subscriptionRevEur + adRevEur - refundTotalEur).coerceAtLeast(0.0)

    val revenueByCategory = remember(confirmedOrders) {
        confirmedOrders.groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.commissionEur } }
    }
    val revenueByCountry = remember(confirmedOrders) {
        confirmedOrders.groupBy { it.shippingCountry }
            .mapValues { (_, list) -> list.sumOf { it.totalEur } }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LuxurySectionHeader(
                title = "Console Propriétaire DIASPORA LUX",
                subtitle = "Revenus réels confirmés, gouvernance vendeurs et sécurité",
                trailing = {
                    OutlinedButton(
                        onClick = {
                            val csv = buildString {
                                appendLine("ID,Type,Acteur,MontantBrutEUR,RevenuProprietaireEUR,NetVendeurEUR,Statut,Reference")
                                transactions.forEach { t ->
                                    appendLine("${t.id},${t.type},${t.actorName},${t.grossAmountEur},${t.ownerRevenueEur},${t.sellerNetEur},${t.status},${t.reference}")
                                }
                            }
                            val share = Intent(Intent.ACTION_SEND).apply {
                                type = "text/csv"
                                putExtra(Intent.EXTRA_SUBJECT, "Rapport Financier DIASPORA LUX")
                                putExtra(Intent.EXTRA_TEXT, csv)
                            }
                            context.startActivity(Intent.createChooser(share, "Exporter le rapport financier"))
                        },
                        border = BorderStroke(1.dp, ChampagneGold)
                    ) {
                        Icon(Icons.Filled.Download, contentDescription = null, tint = ChampagneGold)
                        Spacer(Modifier.width(4.dp))
                        Text("Export CSV", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                    }
                }
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(AdminSection.entries) { section ->
                    FilterChip(
                        selected = activeSection == section,
                        onClick = { activeSection = section },
                        label = { Text(section.label) }
                    )
                }
            }
        }

        when (activeSection) {
            AdminSection.FINANCES -> {
                item {
                    Surface(color = EmeraldContainer, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, EmeraldRoyal), modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Calcul strict : seules les transactions réellement confirmées sont comptabilisées. Les fonds vendeurs sont isolés de vos revenus nets.",
                            style = MaterialTheme.typography.bodySmall,
                            color = EmeraldMint,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        LuxuryStatCard("Revenus nets Propriétaire", formatCurrency(netOwnerRevenueEur, "EUR"), EmeraldRoyal, Icons.Filled.AccountBalance, Modifier.weight(1f))
                        LuxuryStatCard("Total ventes confirmées", formatCurrency(totalSalesEur, "EUR"), ChampagneGold, Icons.AutoMirrored.Filled.TrendingUp, Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        LuxuryStatCard("Commissions (10/15/20%)", formatCurrency(totalCommissionsEur, "EUR"), ChampagneGoldBright, modifier = Modifier.weight(1f))
                        LuxuryStatCard("Fonds dus aux vendeurs", formatCurrency(totalSellerNetEur, "EUR"), IvoryWhite, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        LuxuryStatCard("Abonnements Premium", formatCurrency(subscriptionRevEur, "EUR"), EmeraldMint, modifier = Modifier.weight(1f))
                        LuxuryStatCard("Revenus Publicitaires", formatCurrency(adRevEur, "EUR"), AmberGold, modifier = Modifier.weight(1f))
                    }
                }
                item {
                    Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, ObsidianOutline), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("État des Commandes", style = MaterialTheme.typography.titleMedium, color = IvoryWhite)
                            Text("En attente/préparation : ${pendingOrders.size} • Payées actives : ${paidOrders.size} • Remboursées : ${refundedOrders.size} (${formatCurrency(refundTotalEur, "EUR")})", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                            Spacer(Modifier.height(6.dp))
                            Text("Commissions par catégorie :", style = MaterialTheme.typography.labelMedium, color = ChampagneGoldBright)
                            if (revenueByCategory.isEmpty()) {
                                Text("Aucune vente confirmée pour le moment.", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                            } else {
                                revenueByCategory.forEach { (cat, amt) ->
                                    Text("• ${safeEnum(cat, ProductCategory.PARFUMS).labelFr}: ${formatCurrency(amt, "EUR")}", style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text("Chiffre d'affaires par pays :", style = MaterialTheme.typography.labelMedium, color = ChampagneGoldBright)
                            revenueByCountry.forEach { (country, amt) ->
                                Text("• $country: ${formatCurrency(amt, "EUR")}", style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
                            }
                        }
                    }
                }
            }

            AdminSection.VENDEURS -> {
                if (sellers.isEmpty()) {
                    item { Text("Aucun dossier vendeur enregistré.", color = SoftSilver) }
                } else {
                    items(sellers, key = { it.ownerId }) { seller ->
                        Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, ObsidianOutline), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(seller.shopName, style = MaterialTheme.typography.titleMedium, color = IvoryWhite)
                                    StatusPill(seller.verificationStatus)
                                }
                                Text("${seller.city}, ${seller.country} • KYC: ${seller.identityDocRef} • Tél vérifié: ${seller.phoneVerified}", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                                Text("Origine déclarée: ${seller.originDeclaration}", style = MaterialTheme.typography.bodySmall, color = ChampagneGoldBright)
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = { mainVm.adminVerifySeller(seller, approve = true) },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoyal, contentColor = ObsidianBlack),
                                        modifier = Modifier.testTag("admin_verify_seller_${seller.ownerId}")
                                    ) { Text("Valider & Badge officiel", style = MaterialTheme.typography.labelSmall) }
                                    OutlinedButton(onClick = { mainVm.adminVerifySeller(seller, approve = false) }) {
                                        Text("Suspendre", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            AdminSection.COMMANDES -> {
                item { Text("Demandes de versements vendeurs", style = MaterialTheme.typography.titleMedium, color = ChampagneGold) }
                val pendingPayouts = transactions.filter { it.type == "SELLER_PAYOUT" && it.status == "PENDING_PAYOUT" }
                if (pendingPayouts.isEmpty()) {
                    item { Text("Aucun versement en attente.", style = MaterialTheme.typography.bodySmall, color = SoftSilver) }
                } else {
                    items(pendingPayouts, key = { it.id }) { tx ->
                        Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, EmeraldRoyal), modifier = Modifier.fillMaxWidth()) {
                            Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column {
                                    Text("${tx.actorName} (${tx.provider})", style = MaterialTheme.typography.titleSmall, color = IvoryWhite)
                                    Text("Net: ${formatCurrency(tx.sellerNetEur, "EUR")} • Réf: ${tx.reference}", style = MaterialTheme.typography.bodySmall, color = EmeraldMint)
                                }
                                Button(onClick = { mainVm.adminApprovePayout(tx) }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoyal, contentColor = ObsidianBlack)) {
                                    Text("Approuver", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }

                item { Text("Toutes les Commandes (${orders.size})", style = MaterialTheme.typography.titleMedium, color = ChampagneGold) }
                items(orders, key = { it.id }) { order ->
                    Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, ObsidianOutline), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("${order.productTitle} (${order.buyerName})", style = MaterialTheme.typography.titleSmall, color = IvoryWhite)
                                StatusPill(order.orderStatus)
                            }
                            Text("Total: ${formatCurrency(order.totalEur, "EUR")} • Commission: ${formatCurrency(order.commissionEur, "EUR")}", style = MaterialTheme.typography.bodySmall, color = ChampagneGoldBright)
                            if (order.disputeReason.isNotBlank()) {
                                Text("Litige: ${order.disputeReason}", style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
                            }
                            if (order.orderStatus != "REFUNDED") {
                                OutlinedButton(onClick = { mainVm.adminRefundOrder(order) }) {
                                    Text("Rembourser l'acheteur", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                                }
                            }
                        }
                    }
                }
            }

            AdminSection.MODERATION -> {
                item { Text("Signalements Anti-Fraude (${fraudReports.size})", style = MaterialTheme.typography.titleMedium, color = ChampagneGold) }
                items(fraudReports, key = { it.id }) { rep ->
                    Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, CrimsonAlert.copy(alpha = 0.5f)), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("${rep.targetType} (${rep.targetId})", style = MaterialTheme.typography.titleSmall, color = IvoryWhite)
                                StatusPill(rep.status)
                            }
                            Text("Score risque IA: ${rep.aiRiskScore}/100 • ${rep.reason}", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                            if (rep.status == "OPEN") {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(onClick = { mainVm.adminResolveReport(rep, "RESOLVED") }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoyal, contentColor = ObsidianBlack)) {
                                        Text("Résolu", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(onClick = { mainVm.adminResolveReport(rep, "DISMISSED") }) {
                                        Text("Classer", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                                    }
                                }
                            }
                        }
                    }
                }

                item { Text("Contrôle Produits (${products.size})", style = MaterialTheme.typography.titleMedium, color = ChampagneGold) }
                items(products, key = { it.id }) { prod ->
                    Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, ObsidianOutline), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text(prod.title, style = MaterialTheme.typography.titleSmall, color = IvoryWhite)
                                StatusPill(prod.moderationStatus)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { mainVm.adminModerateProduct(prod, "APPROVED") }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoyal, contentColor = ObsidianBlack)) {
                                    Text("Approuver", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(onClick = { mainVm.adminModerateProduct(prod, "SUSPENDED") }) {
                                    Text("Suspendre", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                                }
                            }
                        }
                    }
                }

                item { Text("Profils Rencontres Sérieuses (${datingProfiles.size})", style = MaterialTheme.typography.titleMedium, color = ChampagneGold) }
                items(datingProfiles, key = { it.userId }) { dp ->
                    Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, ObsidianOutline), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                Text("${dp.displayName}, ${dp.age} ans (${dp.country})", style = MaterialTheme.typography.titleSmall, color = IvoryWhite)
                                StatusPill(dp.verificationStatus)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = { mainVm.adminModerateDating(dp.userId, "VERIFIED") }, colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoyal, contentColor = ObsidianBlack)) {
                                    Text("Vérifier profil", style = MaterialTheme.typography.labelSmall)
                                }
                                OutlinedButton(onClick = { mainVm.adminModerateDating(dp.userId, "SUSPENDED") }) {
                                    Text("Suspendre", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                                }
                            }
                        }
                    }
                }

                item { Text("Publications Mon Style (${stylePosts.size})", style = MaterialTheme.typography.titleMedium, color = ChampagneGold) }
                items(stylePosts, key = { it.id }) { post ->
                    Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, ObsidianOutline), modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${post.authorName}: ${post.caption}", style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
                                StatusPill(post.moderationStatus)
                            }
                            OutlinedButton(onClick = { mainVm.adminModerateStylePost(post.id, "REMOVED") }) {
                                Text("Retirer", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                            }
                        }
                    }
                }
            }

            AdminSection.TARIFS -> {
                item {
                    var commParfum by remember(config) { mutableStateOf(config.commissionParfum) }
                    var commShoes by remember(config) { mutableStateOf(config.commissionShoes) }
                    var commClothing by remember(config) { mutableStateOf(config.commissionClothing) }
                    var commMen by remember(config) { mutableStateOf(config.commissionMen) }
                    var commWomen by remember(config) { mutableStateOf(config.commissionWomen) }
                    var commAfrican by remember(config) { mutableStateOf(config.commissionAfricanLuxury) }
                    var commAccessories by remember(config) { mutableStateOf(config.commissionAccessories) }
                    var premiumPrice by remember(config) { mutableStateOf(config.premiumShopMonthlyPriceEur.toString()) }
                    var adPrice by remember(config) { mutableStateOf(config.adBoostPriceEur.toString()) }
                    var loyaltyPct by remember(config) { mutableStateOf(config.loyaltyDiscountPercent.toString()) }

                    Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, ChampagneGold), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Barème Officiel des Commissions (10%, 15%, 20%)", style = MaterialTheme.typography.titleMedium, color = IvoryWhite)
                            CommissionPickerRow("Parfums authentiques", commParfum) { commParfum = it }
                            CommissionPickerRow("Chaussures premium", commShoes) { commShoes = it }
                            CommissionPickerRow("Vêtements de qualité", commClothing) { commClothing = it }
                            CommissionPickerRow("Mode homme", commMen) { commMen = it }
                            CommissionPickerRow("Mode femme", commWomen) { commWomen = it }
                            CommissionPickerRow("Mode africaine haut de gamme", commAfrican) { commAfrican = it }
                            CommissionPickerRow("Accessoires de mode", commAccessories) { commAccessories = it }
                            OutlinedTextField(value = premiumPrice, onValueChange = { premiumPrice = it }, label = { Text("Abonnement Boutique Premium (€/mois)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = adPrice, onValueChange = { adPrice = it }, label = { Text("Tarif Sponsorisation Produit (€)") }, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = loyaltyPct, onValueChange = { loyaltyPct = it }, label = { Text("Remise fidélité de base (%)") }, modifier = Modifier.fillMaxWidth())
                            Button(
                                onClick = {
                                    mainVm.adminSaveConfig(
                                        config.copy(
                                            commissionParfum = commParfum,
                                            commissionShoes = commShoes,
                                            commissionClothing = commClothing,
                                            commissionMen = commMen,
                                            commissionWomen = commWomen,
                                            commissionAfricanLuxury = commAfrican,
                                            commissionAccessories = commAccessories,
                                            premiumShopMonthlyPriceEur = premiumPrice.toDoubleOrNull() ?: 49.0,
                                            adBoostPriceEur = adPrice.toDoubleOrNull() ?: 19.0,
                                            loyaltyDiscountPercent = loyaltyPct.toLongOrNull() ?: 5L
                                        )
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Enregistrer la grille tarifaire") }
                        }
                    }
                }
            }

            AdminSection.AUDIT -> {
                item {
                    Text("Journal d'audit immuable (${auditLogs.size})", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                }
                items(auditLogs, key = { it.id }) { log ->
                    Card(colors = CardDefaults.cardColors(containerColor = ObsidianCard), border = BorderStroke(1.dp, ObsidianOutline), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Gavel, contentDescription = null, tint = ChampagneGold)
                                Spacer(Modifier.width(6.dp))
                                Text(log.action, style = MaterialTheme.typography.titleSmall, color = IvoryWhite)
                            }
                            Text(log.details, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                            Text("Admin: ${log.actorEmail}", style = MaterialTheme.typography.labelSmall, color = EmeraldMint)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommissionPickerRow(label: String, current: Double, onSelect: (Double) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(0.10, 0.15, 0.20).forEach { rate ->
                FilterChip(
                    selected = current == rate,
                    onClick = { onSelect(rate) },
                    label = { Text("${(rate * 100).toInt()}%") }
                )
            }
        }
    }
}
