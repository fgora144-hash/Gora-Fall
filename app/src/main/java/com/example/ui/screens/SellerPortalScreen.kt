package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.model.Order
import com.example.model.Product
import com.example.model.ProductCategory
import com.example.model.SellerShop
import com.example.model.safeEnum
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.components.LuxuryStatCard
import com.example.ui.components.SponsoredBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedSellerBadge
import com.example.ui.components.formatCurrency
import com.example.ui.theme.AmberContainer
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
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SoftSilver
import com.example.ui.viewmodel.DiasporaMainViewModel
import java.util.UUID

@Composable
fun SellerPortalScreen(
    viewModel: DiasporaMainViewModel
) {
    val shopState by viewModel.mySellerShop.collectAsStateWithLifecycle()
    val productsState by viewModel.mySellerProducts.collectAsStateWithLifecycle()
    val ordersState by viewModel.sellerOrders.collectAsStateWithLifecycle()
    val config by viewModel.platformConfig.collectAsStateWithLifecycle()
    val lastFraudCheck by viewModel.lastFraudCheck.collectAsStateWithLifecycle()

    val shop = (shopState as? UiState.Success)?.data
    val myProducts = (productsState as? UiState.Success)?.data.orEmpty()
    val myOrders = (ordersState as? UiState.Success)?.data.orEmpty()

    var showAddProductDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            LuxurySectionHeader(
                title = "Espace Vendeur Professionnel",
                subtitle = "Vérification obligatoire, gestion des stocks, commissions et versements"
            )
        }

        if (shop == null) {
            item {
                SellerOnboardingCard(viewModel = viewModel)
            }
        } else {
            item {
                SellerShopHeaderCard(
                    shop = shop,
                    premiumFeeEur = config.premiumShopMonthlyPriceEur,
                    onUpgradePremium = { ref -> viewModel.upgradeToPremium(shop, ref) },
                    onRequestPayout = { amount -> viewModel.requestPayout(shop, amount) }
                )
            }

            if (shop.verificationStatus != "VERIFIED") {
                item {
                    Surface(
                        color = AmberContainer,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, AmberGold),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Lock, contentDescription = null, tint = AmberGold)
                            Spacer(Modifier.width(12.dp))
                            Column {
                                Text(
                                    "Validation administrative requise avant mise en vente",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = IvoryWhite
                                )
                                Text(
                                    "Statut actuel: ${shop.verificationStatus}. Aucun vendeur ne peut publier ni encaisser avant d'avoir reçu le badge « VENDEUR VÉRIFIÉ DIASPORA LUX ».",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SoftSilver
                                )
                            }
                        }
                    }
                }
            } else {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        LuxuryStatCard(
                            label = "Solde disponible",
                            value = formatCurrency(shop.availableBalanceEur, "EUR"),
                            accentColor = EmeraldRoyal,
                            modifier = Modifier.weight(1f)
                        )
                        LuxuryStatCard(
                            label = "Ventes vérifiées",
                            value = "${shop.verifiedSalesCount}",
                            accentColor = ChampagneGold,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                lastFraudCheck?.let { check ->
                    item {
                        Surface(
                            color = if (check.riskScore >= 70) CrimsonAlert.copy(alpha = 0.2f) else EmeraldContainer,
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, if (check.riskScore >= 70) CrimsonAlert else EmeraldRoyal),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    "Dernier audit IA anti-contrefaçon : ${check.verdict} (${check.riskScore}/100)",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = IvoryWhite
                                )
                                Text(check.summary, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                            }
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Mes Produits (${myProducts.size})", style = MaterialTheme.typography.titleLarge, color = IvoryWhite)
                        Button(
                            onClick = { showAddProductDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                            modifier = Modifier.testTag("add_product_button")
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Ajouter un produit")
                        }
                    }
                }

                items(myProducts, key = { it.id }) { prod ->
                    SellerProductRow(
                        product = prod,
                        adFeeEur = config.adBoostPriceEur,
                        commissionRate = config.commissionFor(safeEnum(prod.category, ProductCategory.PARFUMS)),
                        onSponsor = {
                            val ref = "AD-${UUID.randomUUID().toString().take(8).uppercase()}"
                            viewModel.sponsorProduct(prod, shop, ref)
                        }
                    )
                }

                item {
                    Spacer(Modifier.height(6.dp))
                    Text("Commandes à préparer (${myOrders.size})", style = MaterialTheme.typography.titleLarge, color = IvoryWhite)
                }

                if (myOrders.isEmpty()) {
                    item {
                        Text("Aucune commande reçue pour le moment.", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                    }
                } else {
                    items(myOrders, key = { it.id }) { order ->
                        SellerOrderRow(
                            order = order,
                            onPrepare = { viewModel.advanceOrderShipment(order.id, "PREPARING", "", "Colis en préparation") },
                            onShip = { track, proof -> viewModel.advanceOrderShipment(order.id, "SHIPPED", track, proof) }
                        )
                    }
                }
            }
        }
    }

    if (showAddProductDialog && shop != null) {
        AddProductDialog(
            onPublish = { title, desc, cat, price, stock, origin, brand, code, img ->
                viewModel.publishProductWithAiCheck(shop, title, desc, cat, price, stock, origin, brand, code, img)
                showAddProductDialog = false
            },
            onDismiss = { showAddProductDialog = false }
        )
    }
}

@Composable
private fun SellerOnboardingCard(viewModel: DiasporaMainViewModel) {
    var shopName by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("France") }
    var city by remember { mutableStateOf("Paris") }
    var description by remember { mutableStateOf("") }
    var identityDocRef by remember { mutableStateOf("") }
    var originDeclaration by remember { mutableStateOf("") }
    var phoneVerified by remember { mutableStateOf(false) }
    var payoutProvider by remember { mutableStateOf("STRIPE_CONNECT") }

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Storefront, contentDescription = null, tint = ChampagneGold)
                Spacer(Modifier.width(8.dp))
                Text("Créer une Boutique Vérifiée", style = MaterialTheme.typography.titleLarge, color = IvoryWhite)
            }
            Text(
                "Vérification stricte obligatoire (identité, téléphone, documents commerciaux, origine des marques) avant toute activation.",
                style = MaterialTheme.typography.bodySmall,
                color = SoftSilver
            )
            OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("Nom officiel de la boutique") }, modifier = Modifier.fillMaxWidth().testTag("seller_shop_name_input"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = country, onValueChange = { country = it }, label = { Text("Pays") }, modifier = Modifier.weight(1f))
                OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("Ville") }, modifier = Modifier.weight(1f))
            }
            OutlinedTextField(value = description, onValueChange = { description = it }, label = { Text("Présentation et spécialités") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = identityDocRef, onValueChange = { identityDocRef = it }, label = { Text("N° Pièce d'identité / SIRET / Registre commerce") }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = originDeclaration, onValueChange = { originDeclaration = it }, label = { Text("Origine des marchandises & authenticité des marques") }, modifier = Modifier.fillMaxWidth())

            Text("Prestataire de versement sécurisé :", style = MaterialTheme.typography.labelMedium, color = IvoryWhite)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("STRIPE_CONNECT", "PAYPAL_PAYOUTS", "MOBILE_MONEY").forEach { prov ->
                    FilterChip(
                        selected = payoutProvider == prov,
                        onClick = { payoutProvider = prov },
                        label = { Text(prov, style = MaterialTheme.typography.labelSmall) }
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = phoneVerified, onCheckedChange = { phoneVerified = it })
                Text("Numéro de téléphone professionnel vérifié", style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
            }

            Button(
                onClick = {
                    viewModel.applyForSeller(
                        shopName, country, city, description,
                        identityDocRef, phoneVerified, originDeclaration, payoutProvider
                    )
                },
                enabled = shopName.isNotBlank() && identityDocRef.isNotBlank() && originDeclaration.isNotBlank() && phoneVerified,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                modifier = Modifier.fillMaxWidth().testTag("submit_seller_kyc_button")
            ) {
                Text("Soumettre le dossier KYC à l'administration")
            }
        }
    }
}

@Composable
private fun SellerShopHeaderCard(
    shop: SellerShop,
    premiumFeeEur: Double,
    onUpgradePremium: (String) -> Unit,
    onRequestPayout: (Double) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, if (shop.verifiedBadgeIssued) EmeraldRoyal else ChampagneGold),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(shop.shopName, style = MaterialTheme.typography.headlineMedium, color = IvoryWhite)
                    Text("${shop.city}, ${shop.country} • ${shop.payoutProvider}", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                }
                StatusPill(shop.verificationStatus)
            }
            if (shop.verifiedBadgeIssued) {
                VerifiedSellerBadge(compact = false)
            }
            Text(
                "Note ★ ${shop.rating} • Ventes: ${shop.verifiedSalesCount} • Livraison: ${shop.deliveryRatePercent.toInt()}% • Réclamations: ${shop.claimsCount}",
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldMint
            )
            if (shop.verificationStatus == "VERIFIED") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (shop.subscriptionTier != "PREMIUM") {
                        Button(
                            onClick = { onUpgradePremium("SUB-${UUID.randomUUID().toString().take(8).uppercase()}") },
                            colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.WorkspacePremium, contentDescription = null)
                            Spacer(Modifier.width(4.dp))
                            Text("Passer Premium ($premiumFeeEur €)", style = MaterialTheme.typography.labelSmall)
                        }
                    } else {
                        Surface(color = EmeraldContainer, shape = RoundedCornerShape(8.dp)) {
                            Text("BOUTIQUE PREMIUM ACTIVE", style = MaterialTheme.typography.labelSmall, color = EmeraldRoyal, modifier = Modifier.padding(10.dp))
                        }
                    }
                    if (shop.availableBalanceEur > 0.0) {
                        OutlinedButton(
                            onClick = { onRequestPayout(shop.availableBalanceEur) },
                            border = BorderStroke(1.dp, EmeraldRoyal),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Verser ${formatCurrency(shop.availableBalanceEur, "EUR")}", style = MaterialTheme.typography.labelSmall, color = EmeraldRoyal)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SellerProductRow(
    product: Product,
    adFeeEur: Double,
    commissionRate: Double,
    onSponsor: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text(product.title, style = MaterialTheme.typography.titleMedium, color = IvoryWhite)
                StatusPill(product.moderationStatus)
            }
            Text(
                "${formatCurrency(product.priceEur, "EUR")} • Stock: ${product.stock} • Commission catégorie: ${(commissionRate * 100).toInt()}%",
                style = MaterialTheme.typography.bodySmall,
                color = ChampagneGoldBright
            )
            if (product.aiRiskSummary.isNotBlank()) {
                Text("Audit IA: ${product.aiRiskSummary}", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
            }
            if (product.sponsored) {
                SponsoredBadge()
            } else if (product.moderationStatus == "APPROVED") {
                OutlinedButton(
                    onClick = onSponsor,
                    border = BorderStroke(1.dp, ChampagneGold)
                ) {
                    Icon(Icons.Filled.Campaign, contentDescription = null, tint = ChampagneGold)
                    Spacer(Modifier.width(6.dp))
                    Text("Sponsoriser ce produit ($adFeeEur €)", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                }
            }
        }
    }
}

@Composable
private fun SellerOrderRow(
    order: Order,
    onPrepare: () -> Unit,
    onShip: (String, String) -> Unit
) {
    var tracking by remember { mutableStateOf("") }
    var proof by remember { mutableStateOf("") }

    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianOutline),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Text("${order.productTitle} x${order.quantity}", style = MaterialTheme.typography.titleSmall, color = IvoryWhite)
                StatusPill(order.orderStatus)
            }
            Text(
                "Net vendeur: ${formatCurrency(order.sellerNetEur, "EUR")} (Commission ${(order.commissionRate * 100).toInt()}% = ${formatCurrency(order.commissionEur, "EUR")})",
                style = MaterialTheme.typography.bodySmall,
                color = EmeraldMint
            )
            if (order.orderStatus == "PAID") {
                Button(
                    onClick = onPrepare,
                    colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                ) { Text("Préparer la commande") }
            }
            if (order.orderStatus in listOf("PAID", "PREPARING")) {
                OutlinedTextField(value = tracking, onValueChange = { tracking = it }, label = { Text("N° de suivi transporteur") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = proof, onValueChange = { proof = it }, label = { Text("Preuve d'expédition (DHL/Colissimo/UPS)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Button(
                    onClick = { if (tracking.isNotBlank()) onShip(tracking, proof) },
                    enabled = tracking.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoyal, contentColor = ObsidianBlack)
                ) { Text("Confirmer expédition") }
            }
        }
    }
}

@Composable
private fun AddProductDialog(
    onPublish: (String, String, ProductCategory, Double, Long, String, String, String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(ProductCategory.PARFUMS) }
    var priceText by remember { mutableStateOf("") }
    var stockText by remember { mutableStateOf("5") }
    var origin by remember { mutableStateOf("France") }
    var brand by remember { mutableStateOf("") }
    var code by remember { mutableStateOf("LOT-AUTH-2026") }
    var pickedPhotoUri by remember { mutableStateOf("") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedPhotoUri = uri.toString()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("Publier un Produit Authentique", color = IvoryWhite) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Nom du produit") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text("Marque officielle") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = desc, onValueChange = { desc = it }, label = { Text("Description détaillée") }, modifier = Modifier.fillMaxWidth())
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ProductCategory.entries) { cat ->
                        FilterChip(selected = category == cat, onClick = { category = cat }, label = { Text(cat.labelFr) })
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = priceText, onValueChange = { priceText = it }, label = { Text("Prix (€)") }, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = stockText, onValueChange = { stockText = it }, label = { Text("Stock confirmé") }, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = origin, onValueChange = { origin = it }, label = { Text("Pays d'origine") }, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = code, onValueChange = { code = it }, label = { Text("Code / Lot d'authenticité") }, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Filled.PhotoLibrary, contentDescription = null, tint = ChampagneGold)
                    Spacer(Modifier.width(6.dp))
                    Text(if (pickedPhotoUri.isBlank()) "Importer photo produit (Photo Picker)" else "Photo sélectionnée ✓", color = ChampagneGold)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = priceText.toDoubleOrNull() ?: 0.0
                    val s = stockText.toLongOrNull() ?: 0L
                    if (title.trim().length >= 3 && p > 0 && s >= 1 && brand.isNotBlank()) {
                        onPublish(title, desc, category, p, s, origin, brand, code, pickedPhotoUri)
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                modifier = Modifier.testTag("publish_product_confirm_button")
            ) { Text("Contrôle IA & Publier") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Annuler", color = SoftSilver) }
        }
    )
}
