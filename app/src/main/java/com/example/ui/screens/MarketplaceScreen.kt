package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.UiState
import com.example.model.LoyaltyTier
import com.example.model.Order
import com.example.model.PaymentProvider
import com.example.model.PlatformConfig
import com.example.model.Product
import com.example.model.ProductCategory
import com.example.model.SellerShop
import com.example.model.ShippingDestination
import com.example.model.SupportedCurrency
import com.example.model.UserAccount
import com.example.model.safeEnum
import com.example.ui.components.DiasporaWordmark
import com.example.ui.components.LuxuryArtworkImage
import com.example.ui.components.LuxurySectionHeader
import com.example.ui.components.SponsoredBadge
import com.example.ui.components.StatusPill
import com.example.ui.components.VerifiedPurchaseBadge
import com.example.ui.components.VerifiedSellerBadge
import com.example.ui.components.formatCurrency
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.ChampagneGoldBright
import com.example.ui.theme.ChampagneGoldContainer
import com.example.ui.theme.CrimsonAlert
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldMint
import com.example.ui.theme.EmeraldRoyal
import com.example.ui.theme.IvoryWhite
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianCard
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SoftSilver
import com.example.ui.viewmodel.AiConciergeState
import com.example.ui.viewmodel.DiasporaMainViewModel
import java.util.UUID

@Composable
fun MarketplaceScreen(
    viewModel: DiasporaMainViewModel,
    onOpenSellerTab: () -> Unit,
    onOpenAdminTab: () -> Unit
) {
    val userState by viewModel.userAccount.collectAsStateWithLifecycle()
    val sellersState by viewModel.verifiedSellers.collectAsStateWithLifecycle()
    val productsState by viewModel.approvedProducts.collectAsStateWithLifecycle()
    val ordersState by viewModel.buyerOrders.collectAsStateWithLifecycle()
    val config by viewModel.platformConfig.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()

    val userAccount = (userState as? UiState.Success)?.data ?: UserAccount(
        userId = viewModel.currentUserId,
        displayName = viewModel.currentUserName
    )
    val verifiedSellers = (sellersState as? UiState.Success)?.data.orEmpty()
    val allProducts = (productsState as? UiState.Success)?.data.orEmpty()
    val availableProducts = remember(allProducts) { allProducts.filter { it.stock > 0L } }
    val myOrders = (ordersState as? UiState.Success)?.data.orEmpty()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<ProductCategory?>(null) }
    var selectedCurrency by remember(userAccount.preferredCurrency) {
        mutableStateOf(safeEnum(userAccount.preferredCurrency, SupportedCurrency.EUR))
    }
    var showAiDialog by remember { mutableStateOf(false) }
    var selectedProductForCheckout by remember { mutableStateOf<Product?>(null) }
    var showOrdersDrawer by remember { mutableStateOf(false) }

    val filteredProducts = remember(availableProducts, searchQuery, selectedCategory) {
        availableProducts.filter { product ->
            val matchesCat = selectedCategory == null || product.category == selectedCategory?.name
            val q = searchQuery.trim().lowercase()
            val matchesSearch = q.isEmpty() ||
                product.title.lowercase().contains(q) ||
                product.brandName.lowercase().contains(q) ||
                product.sellerName.lowercase().contains(q) ||
                product.originCountry.lowercase().contains(q)
            matchesCat && matchesSearch
        }
    }

    val sponsoredProducts = remember(filteredProducts) { filteredProducts.filter { it.sponsored } }
    val bestSellers = remember(filteredProducts) { filteredProducts.sortedByDescending { it.salesCount }.take(6) }
    val newArrivals = remember(filteredProducts) { filteredProducts.sortedByDescending { it.createdAt?.seconds ?: 0L }.take(6) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                DiasporaWordmark(subtitle = "Marketplace Internationale Certifiée")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showOrdersDrawer = true },
                        modifier = Modifier.testTag("my_orders_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.ShoppingBag,
                            contentDescription = "Mes commandes et suivi",
                            tint = ChampagneGold
                        )
                    }
                    IconButton(
                        onClick = { showAiDialog = true },
                        modifier = Modifier.testTag("ai_concierge_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = "Concierge IA Luxe",
                            tint = EmeraldRoyal
                        )
                    }
                }
            }
        }

        // Currency & Loyalty Ribbon
        item {
            val tier = safeEnum(userAccount.loyaltyTier, LoyaltyTier.BRONZE)
            Surface(
                color = ObsidianCard,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, ObsidianOutline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${tier.label} • ${userAccount.loyaltyPoints} pts fidélité",
                            style = MaterialTheme.typography.labelMedium,
                            color = ChampagneGoldBright
                        )
                        Text(
                            text = "Livraison Europe, USA, Canada, Afrique",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SupportedCurrency.entries.forEach { curr ->
                            FilterChip(
                                selected = selectedCurrency == curr,
                                onClick = { selectedCurrency = curr },
                                label = { Text(curr.name, style = MaterialTheme.typography.labelSmall) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = ChampagneGold,
                                    selectedLabelColor = ObsidianBlack
                                )
                            )
                        }
                    }
                }
            }
        }

        // Smart Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Rechercher parfum, créateur, chaussure, pays...") },
                leadingIcon = {
                    Icon(Icons.Filled.Search, contentDescription = "Rechercher", tint = ChampagneGold)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("marketplace_search_input")
            )
        }

        // Premium Hero Banner
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.height(176.dp)) {
                    LuxuryArtworkImage(
                        imageKey = "img_hero_diaspora",
                        contentDescription = "Bannière DIASPORA LUX",
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    listOf(ObsidianBlack.copy(alpha = 0.92f), Color.Transparent)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        VerifiedSellerBadge(compact = false)
                        Column {
                            Text(
                                text = "Haute Parfumerie & Couture Diaspora",
                                style = MaterialTheme.typography.headlineMedium,
                                color = IvoryWhite
                            )
                            Text(
                                text = "Authenticité contrôlée • Protection acheteur 14 jours",
                                style = MaterialTheme.typography.bodySmall,
                                color = SoftSilver
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { showAiDialog = true },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ChampagneGold,
                                    contentColor = ObsidianBlack
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("hero_ai_button")
                            ) {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Conseiller IA", style = MaterialTheme.typography.labelMedium)
                            }
                            if (myOrders.isNotEmpty()) {
                                OutlinedButton(
                                    onClick = { showOrdersDrawer = true },
                                    border = BorderStroke(1.dp, ChampagneGold),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        "${myOrders.size} commande(s)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = ChampagneGoldBright
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Visual Categories
        item {
            LuxurySectionHeader(title = "Catégories Officielles")
            Spacer(Modifier.height(6.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("Tout") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = EmeraldRoyal,
                            selectedLabelColor = ObsidianBlack
                        )
                    )
                }
                items(ProductCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.labelFr) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ChampagneGold,
                            selectedLabelColor = ObsidianBlack
                        )
                    )
                }
            }
        }

        // Verified Sellers Showcase
        item {
            LuxurySectionHeader(
                title = "Vendeurs Vérifiés",
                subtitle = "Boutiques ayant validé KYC, téléphone et authenticité"
            )
            Spacer(Modifier.height(8.dp))
            if (verifiedSellers.isEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            "Aucune boutique n'est encore certifiée.",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryWhite
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "DIASPORA LUX n'affiche jamais de faux vendeurs. Soumettez votre dossier vendeur ou validez un dossier depuis la Console Admin.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onOpenSellerTab,
                                border = BorderStroke(1.dp, ChampagneGold)
                            ) {
                                Text("Ouvrir une boutique", color = ChampagneGold)
                            }
                            if (isAdmin) {
                                Button(
                                    onClick = onOpenAdminTab,
                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoyal, contentColor = ObsidianBlack)
                                ) {
                                    Text("Console Admin")
                                }
                            }
                        }
                    }
                }
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(verifiedSellers, key = { it.ownerId }) { seller ->
                        SellerTrustCard(seller = seller)
                    }
                }
            }
        }

        // Sponsored Promotions (Strictly transparent)
        if (sponsoredProducts.isNotEmpty()) {
            item {
                LuxurySectionHeader(
                    title = "Sélection Sponsorisée",
                    subtitle = "Publicités identifiées • Qualité et stock vérifiés"
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(sponsoredProducts, key = { "sp_${it.id}" }) { product ->
                        ProductCarouselCard(
                            product = product,
                            currency = selectedCurrency.name,
                            onClick = { selectedProductForCheckout = product }
                        )
                    }
                }
            }
        }

        // Best Sellers & New Arrivals
        if (bestSellers.isNotEmpty()) {
            item {
                LuxurySectionHeader(
                    title = "Meilleures Ventes & Nouveautés",
                    subtitle = "Articles authentiques avec stock confirmé"
                )
            }
            items(filteredProducts, key = { it.id }) { product ->
                ProductMarketplaceRowCard(
                    product = product,
                    currency = selectedCurrency.name,
                    onClick = { selectedProductForCheckout = product }
                )
            }
        } else {
            item {
                Card(
                    colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                    border = BorderStroke(1.dp, ObsidianOutline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            Icons.Filled.Security,
                            contentDescription = null,
                            tint = ChampagneGold,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (availableProducts.isEmpty()) "Catalogue en cours de constitution" else "Aucun résultat pour ce filtre",
                            style = MaterialTheme.typography.titleMedium,
                            color = IvoryWhite
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Seuls les produits approuvés de boutiques certifiées « VENDEUR VÉRIFIÉ DIASPORA LUX » avec stock réel confirmé s'affichent ici.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver
                        )
                    }
                }
            }
        }

        // International Shipping Guarantee Footer
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = ObsidianSurface),
                border = BorderStroke(1.dp, EmeraldRoyal.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.LocalShipping, contentDescription = null, tint = EmeraldRoyal)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            "Zones desservies officiellement",
                            style = MaterialTheme.typography.titleSmall,
                            color = IvoryWhite
                        )
                        Text(
                            "Europe (FR, BE, CH, DE, UK) • Amérique (USA, Canada) • Afrique (SN, CI, MA)",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoftSilver
                        )
                    }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (showAiDialog) {
        AiConciergeDialog(
            aiState = aiState,
            onAsk = { q, budget -> viewModel.askAiConcierge(q, budget) },
            onDismiss = { showAiDialog = false }
        )
    }

    selectedProductForCheckout?.let { product ->
        val seller = verifiedSellers.firstOrNull { it.ownerId == product.sellerId }
        ProductDetailAndCheckoutDialog(
            product = product,
            seller = seller,
            userAccount = userAccount,
            currency = selectedCurrency.name,
            config = config,
            viewModel = viewModel,
            onDismiss = { selectedProductForCheckout = null }
        )
    }

    if (showOrdersDrawer) {
        BuyerOrdersDialog(
            orders = myOrders,
            currency = selectedCurrency.name,
            viewModel = viewModel,
            onDismiss = { showOrdersDrawer = false }
        )
    }
}

@Composable
private fun SellerTrustCard(seller: SellerShop) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, if (seller.subscriptionTier == "PREMIUM") ChampagneGold else ObsidianOutline),
        modifier = Modifier.width(245.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = seller.shopName,
                    style = MaterialTheme.typography.titleMedium,
                    color = IvoryWhite,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (seller.subscriptionTier == "PREMIUM") {
                    Surface(color = ChampagneGoldContainer, shape = RoundedCornerShape(6.dp)) {
                        Text(
                            "PREMIUM",
                            style = MaterialTheme.typography.labelSmall,
                            color = ChampagneGoldBright,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text("${seller.city}, ${seller.country}", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
            Spacer(Modifier.height(6.dp))
            if (seller.verifiedBadgeIssued) {
                VerifiedSellerBadge(compact = true)
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "★ ${seller.rating} • ${seller.verifiedSalesCount} ventes • Livraison ${seller.deliveryRatePercent.toInt()}% • Réclamations: ${seller.claimsCount}",
                style = MaterialTheme.typography.labelSmall,
                color = EmeraldMint
            )
        }
    }
}

@Composable
private fun ProductCarouselCard(
    product: Product,
    currency: String,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ChampagneGold.copy(alpha = 0.6f)),
        modifier = Modifier
            .width(210.dp)
            .clickable(onClick = onClick)
            .testTag("product_card_${product.id}")
    ) {
        Column {
            Box(modifier = Modifier.height(130.dp).fillMaxWidth()) {
                LuxuryArtworkImage(
                    imageKey = product.imageKey,
                    contentDescription = product.title,
                    modifier = Modifier.fillMaxSize()
                )
                if (product.sponsored) {
                    SponsoredBadge(modifier = Modifier.align(Alignment.TopStart).padding(8.dp))
                }
            }
            Column(modifier = Modifier.padding(12.dp)) {
                Text(product.title, style = MaterialTheme.typography.titleSmall, color = IvoryWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(product.sellerName, style = MaterialTheme.typography.bodySmall, color = SoftSilver, maxLines = 1)
                Spacer(Modifier.height(4.dp))
                Text(
                    formatCurrency(product.priceEur, currency),
                    style = MaterialTheme.typography.titleMedium,
                    color = ChampagneGold,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ProductMarketplaceRowCard(
    product: Product,
    currency: String,
    onClick: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = ObsidianCard),
        border = BorderStroke(1.dp, ObsidianOutline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("product_row_${product.id}")
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LuxuryArtworkImage(
                imageKey = product.imageKey,
                contentDescription = product.title,
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (product.sponsored) SponsoredBadge()
                    if (product.sellerVerified) {
                        Icon(Icons.Filled.Verified, contentDescription = "Vendeur vérifié", tint = EmeraldRoyal, modifier = Modifier.size(16.dp))
                    }
                    Text(
                        text = safeEnum(product.category, ProductCategory.PARFUMS).labelFr,
                        style = MaterialTheme.typography.labelSmall,
                        color = ChampagneGoldBright
                    )
                }
                Spacer(Modifier.height(2.dp))
                Text(product.title, style = MaterialTheme.typography.titleMedium, color = IvoryWhite, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("${product.brandName} • ${product.originCountry}", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        formatCurrency(product.priceEur, currency),
                        style = MaterialTheme.typography.titleMedium,
                        color = ChampagneGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Stock: ${product.stock}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldMint
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductDetailAndCheckoutDialog(
    product: Product,
    seller: SellerShop?,
    userAccount: UserAccount,
    currency: String,
    config: PlatformConfig,
    viewModel: DiasporaMainViewModel,
    onDismiss: () -> Unit
) {
    val reviews by viewModel.observeReviewsForProduct(product.id).collectAsStateWithLifecycle()
    var quantity by remember { mutableStateOf(1L) }
    var destination by remember { mutableStateOf(ShippingDestination.FRANCE) }
    var shippingCity by remember { mutableStateOf("Paris") }
    var provider by remember { mutableStateOf(PaymentProvider.STRIPE_CARD) }
    var gatewayRef by remember { mutableStateOf("PAY-${UUID.randomUUID().toString().take(8).uppercase()}") }
    var useLoyalty by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }
    var showReportBox by remember { mutableStateOf(false) }

    val category = safeEnum(product.category, ProductCategory.PARFUMS)
    val subtotal = product.priceEur * quantity
    val tier = safeEnum(userAccount.loyaltyTier, LoyaltyTier.BRONZE)
    val discountRate = if (useLoyalty && userAccount.loyaltyPoints >= 200L) {
        (config.loyaltyDiscountPercent + tier.bonusDiscountPercent).coerceAtMost(25L) / 100.0
    } else 0.0
    val discountEur = subtotal * discountRate
    val netSubtotal = (subtotal - discountEur).coerceAtLeast(1.0)
    val taxEur = netSubtotal * destination.taxRate
    val totalEur = netSubtotal + destination.shippingEur + taxEur

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = {
            Column {
                Text(product.title, style = MaterialTheme.typography.headlineMedium, color = IvoryWhite)
                if (seller?.verifiedBadgeIssued == true) {
                    Spacer(Modifier.height(4.dp))
                    VerifiedSellerBadge(compact = false)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LuxuryArtworkImage(
                    imageKey = product.imageKey,
                    contentDescription = product.title,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Text(product.description, style = MaterialTheme.typography.bodyMedium, color = SoftSilver)
                Text(
                    "Vendeur: ${product.sellerName} (${product.sellerCountry}) • Code authenticité: ${product.authenticityCode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ChampagneGoldBright
                )
                if (seller != null) {
                    Text(
                        "Fiabilité boutique: ★ ${seller.rating} • ${seller.verifiedSalesCount} ventes vérifiées • Livraison ${seller.deliveryRatePercent.toInt()}% • Réclamations: ${seller.claimsCount}",
                        style = MaterialTheme.typography.labelSmall,
                        color = EmeraldMint
                    )
                }

                HorizontalDivider(color = ObsidianOutline)
                Text("Protection Acheteur & Calcul Transparent", style = MaterialTheme.typography.titleSmall, color = ChampagneGold)

                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Quantité (max ${product.stock}):", style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
                    OutlinedButton(onClick = { if (quantity > 1) quantity-- }) { Text("-") }
                    Text("$quantity", style = MaterialTheme.typography.titleMedium, color = ChampagneGold)
                    OutlinedButton(onClick = { if (quantity < product.stock) quantity++ }) { Text("+") }
                }

                Text("Pays de livraison internationale :", style = MaterialTheme.typography.labelMedium, color = IvoryWhite)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ShippingDestination.entries) { dest ->
                        FilterChip(
                            selected = destination == dest,
                            onClick = { destination = dest },
                            label = { Text("${dest.country} (${dest.estimatedDays}j)") }
                        )
                    }
                }
                OutlinedTextField(
                    value = shippingCity,
                    onValueChange = { shippingCity = it },
                    label = { Text("Ville de livraison") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Prestataire de paiement sécurisé :", style = MaterialTheme.typography.labelMedium, color = IvoryWhite)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    PaymentProvider.entries.forEach { p ->
                        FilterChip(
                            selected = provider == p,
                            onClick = { provider = p },
                            label = { Text("${p.displayName} — ${p.subtitle}") }
                        )
                    }
                }
                OutlinedTextField(
                    value = gatewayRef,
                    onValueChange = { gatewayRef = it },
                    label = { Text("Référence de confirmation prestataire") },
                    supportingText = { Text("Aucune donnée bancaire sensible stockée localement") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (userAccount.loyaltyPoints >= 200L) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = useLoyalty, onCheckedChange = { useLoyalty = it })
                        Text("Utiliser 200 pts fidélité (-${config.loyaltyDiscountPercent + tier.bonusDiscountPercent}%)", style = MaterialTheme.typography.bodySmall, color = ChampagneGoldBright)
                    }
                }

                Surface(color = ObsidianCard, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, ObsidianOutline)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text("Sous-total: ${formatCurrency(subtotal, currency)}", style = MaterialTheme.typography.bodySmall, color = IvoryWhite)
                        if (discountEur > 0) {
                            Text("Remise fidélité: -${formatCurrency(discountEur, currency)}", style = MaterialTheme.typography.bodySmall, color = EmeraldRoyal)
                        }
                        Text("Livraison (${destination.country}, ~${destination.estimatedDays}j): ${formatCurrency(destination.shippingEur, currency)}", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                        Text("Taxes estimées (${(destination.taxRate * 100).toInt()}%): ${formatCurrency(taxEur, currency)}", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                        Text("Commission plateforme (${(config.commissionFor(category) * 100).toInt()}% incluse côté vendeur)", style = MaterialTheme.typography.labelSmall, color = SoftSilver)
                        Text("TOTAL CONFIRMÉ: ${formatCurrency(totalEur, currency)}", style = MaterialTheme.typography.titleMedium, color = ChampagneGold, fontWeight = FontWeight.Bold)
                        Text("Retour protégé 14 jours • Remboursement si litige justifié", style = MaterialTheme.typography.labelSmall, color = EmeraldMint)
                    }
                }

                if (reviews.isNotEmpty()) {
                    Text("Avis Clients Certifiés (${reviews.size})", style = MaterialTheme.typography.titleSmall, color = IvoryWhite)
                    reviews.take(3).forEach { rev ->
                        Surface(color = ObsidianElevated, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(8.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("${rev.authorName} • ★ ${rev.rating}/5", style = MaterialTheme.typography.labelMedium, color = ChampagneGoldBright)
                                    if (rev.verifiedPurchase) VerifiedPurchaseBadge()
                                }
                                Text(rev.comment, style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                            }
                        }
                    }
                }

                TextButton(onClick = { showReportBox = !showReportBox }) {
                    Icon(Icons.Filled.Flag, contentDescription = null, tint = CrimsonAlert, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Signaler un produit suspect / contrefaçon", color = CrimsonAlert)
                }
                if (showReportBox) {
                    OutlinedTextField(
                        value = reportReason,
                        onValueChange = { reportReason = it },
                        label = { Text("Motif du signalement anti-arnaque") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (reportReason.trim().length >= 4) {
                                viewModel.reportFraud("PRODUCT", product.id, reportReason)
                                showReportBox = false
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                    ) { Text("Envoyer à l'administration") }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (seller != null) {
                        viewModel.placeOrder(
                            buyerAccount = userAccount,
                            seller = seller,
                            product = product,
                            quantity = quantity,
                            destination = destination,
                            shippingCity = shippingCity,
                            paymentProvider = provider,
                            gatewayReference = gatewayRef,
                            useLoyaltyPoints = useLoyalty,
                            onOrderCreated = { onDismiss() }
                        )
                    }
                },
                enabled = seller != null && product.stock >= quantity,
                colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack),
                modifier = Modifier.testTag("confirm_order_button")
            ) {
                Text("Confirmer & Payer")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fermer", color = SoftSilver) }
        }
    )
}

@Composable
private fun BuyerOrdersDialog(
    orders: List<Order>,
    currency: String,
    viewModel: DiasporaMainViewModel,
    onDismiss: () -> Unit
) {
    var reviewTarget by remember { mutableStateOf<Order?>(null) }
    var reviewComment by remember { mutableStateOf("") }
    var disputeTarget by remember { mutableStateOf<Order?>(null) }
    var disputeReason by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = { Text("Mes Commandes & Protection Acheteur", color = IvoryWhite) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (orders.isEmpty()) {
                    Text("Aucune commande enregistrée pour le moment.", color = SoftSilver)
                } else {
                    orders.forEach { order ->
                        Card(
                            colors = CardDefaults.cardColors(containerColor = ObsidianCard),
                            border = BorderStroke(1.dp, ObsidianOutline),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(order.productTitle, style = MaterialTheme.typography.titleSmall, color = IvoryWhite)
                                    StatusPill(order.orderStatus)
                                }
                                Text("Facture ${order.id} • ${formatCurrency(order.totalEur, currency)} (${order.paymentProvider})", style = MaterialTheme.typography.bodySmall, color = ChampagneGoldBright)
                                Text("Livraison: ${order.shippingCity}, ${order.shippingCountry} (~${order.estimatedDeliveryDays}j)", style = MaterialTheme.typography.bodySmall, color = SoftSilver)
                                if (order.trackingCode.isNotBlank()) {
                                    Text("Suivi colis: ${order.trackingCode} (${order.shipmentProofNote})", style = MaterialTheme.typography.labelSmall, color = EmeraldMint)
                                }
                                if (order.orderStatus in listOf("PAID", "PREPARING", "SHIPPED")) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = { viewModel.confirmDeliveryOrDispute(order.id, "DELIVERED", "") },
                                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoyal, contentColor = ObsidianBlack)
                                        ) { Text("Confirmer réception", style = MaterialTheme.typography.labelSmall) }
                                        OutlinedButton(onClick = { disputeTarget = order }) {
                                            Text("Réclamation", style = MaterialTheme.typography.labelSmall, color = CrimsonAlert)
                                        }
                                    }
                                }
                                if (order.orderStatus == "DELIVERED") {
                                    OutlinedButton(onClick = { reviewTarget = order }) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = ChampagneGold, modifier = Modifier.size(14.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Laisser un avis ACHAT VÉRIFIÉ", style = MaterialTheme.typography.labelSmall, color = ChampagneGold)
                                    }
                                }
                            }
                        }
                    }
                }

                reviewTarget?.let { target ->
                    OutlinedTextField(
                        value = reviewComment,
                        onValueChange = { reviewComment = it },
                        label = { Text("Votre avis certifié sur ${target.productTitle}") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (reviewComment.trim().length >= 3) {
                                viewModel.submitReview(target, 5L, reviewComment)
                                reviewTarget = null
                                reviewComment = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = ChampagneGold, contentColor = ObsidianBlack)
                    ) { Text("Publier l'avis 5★") }
                }

                disputeTarget?.let { target ->
                    OutlinedTextField(
                        value = disputeReason,
                        onValueChange = { disputeReason = it },
                        label = { Text("Motif du litige / colis non reçu") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            if (disputeReason.trim().length >= 4) {
                                viewModel.confirmDeliveryOrDispute(target.id, "DISPUTED", disputeReason)
                                disputeTarget = null
                                disputeReason = ""
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert)
                    ) { Text("Ouvrir la réclamation") }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Fermer", color = ChampagneGold) }
        }
    )
}

@Composable
private fun AiConciergeDialog(
    aiState: AiConciergeState,
    onAsk: (String, Double?) -> Unit,
    onDismiss: () -> Unit
) {
    var question by remember { mutableStateOf("") }
    var budgetText by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = EmeraldRoyal)
                Spacer(Modifier.width(8.dp))
                Text("Concierge IA DIASPORA LUX", color = IvoryWhite)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    "Demandez un conseil parfum, tenue, guide des tailles ou recherche selon votre budget.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoftSilver
                )
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it },
                    label = { Text("Votre demande (ex: parfum boisé pour soirée)") },
                    modifier = Modifier.fillMaxWidth().testTag("ai_question_input")
                )
                OutlinedTextField(
                    value = budgetText,
                    onValueChange = { budgetText = it },
                    label = { Text("Budget maximum en € (optionnel)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                when (aiState) {
                    AiConciergeState.Idle -> {}
                    AiConciergeState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), color = ChampagneGold)
                            Spacer(Modifier.width(8.dp))
                            Text("Analyse du catalogue vérifié en cours...", color = ChampagneGoldBright)
                        }
                    }
                    is AiConciergeState.Streaming -> {
                        Surface(color = ObsidianCard, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, EmeraldRoyal)) {
                            Text(aiState.text, style = MaterialTheme.typography.bodyMedium, color = IvoryWhite, modifier = Modifier.padding(12.dp))
                        }
                    }
                    is AiConciergeState.Success -> {
                        Surface(color = ObsidianCard, shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, ChampagneGold)) {
                            Text(aiState.text, style = MaterialTheme.typography.bodyMedium, color = IvoryWhite, modifier = Modifier.padding(12.dp))
                        }
                    }
                    is AiConciergeState.Error -> {
                        Text(aiState.message, style = MaterialTheme.typography.bodySmall, color = CrimsonAlert)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAsk(question, budgetText.toDoubleOrNull()) },
                enabled = question.isNotBlank() && aiState !is AiConciergeState.Loading,
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldRoyal, contentColor = ObsidianBlack),
                modifier = Modifier.testTag("ai_send_button")
            ) {
                Text("Consulter l'IA")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Fermer", color = SoftSilver) }
        }
    )
}
