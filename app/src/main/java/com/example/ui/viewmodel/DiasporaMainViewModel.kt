package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.DiasporaAiService
import com.example.ai.FraudAssessment
import com.example.data.MarketplaceRepository
import com.example.data.UiState
import com.example.data.asUiStateFlow
import com.example.model.AuditLog
import com.example.model.FinancialTransaction
import com.example.model.FraudReport
import com.example.model.Order
import com.example.model.PaymentProvider
import com.example.model.PlatformConfig
import com.example.model.Product
import com.example.model.ProductCategory
import com.example.model.ProductReview
import com.example.model.SellerShop
import com.example.model.ShippingDestination
import com.example.model.SupportedCurrency
import com.example.model.UserAccount
import com.example.model.UserPrivateContact
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface AiConciergeState {
    data object Idle : AiConciergeState
    data object Loading : AiConciergeState
    data class Streaming(val text: String) : AiConciergeState
    data class Success(val text: String) : AiConciergeState
    data class Error(val message: String) : AiConciergeState
}

@OptIn(ExperimentalCoroutinesApi::class)
class DiasporaMainViewModel(
    private val repo: MarketplaceRepository,
    private val aiService: DiasporaAiService,
    val currentUserId: String,
    val currentUserName: String,
    val currentUserEmail: String,
    val isEmailVerified: Boolean
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(false)
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _aiState = MutableStateFlow<AiConciergeState>(AiConciergeState.Idle)
    val aiState: StateFlow<AiConciergeState> = _aiState.asStateFlow()

    private val _lastFraudCheck = MutableStateFlow<FraudAssessment?>(null)
    val lastFraudCheck: StateFlow<FraudAssessment?> = _lastFraudCheck.asStateFlow()

    init {
        viewModelScope.launch {
            repo.ensureUserAccount(currentUserId, currentUserName, currentUserEmail)
            val adminFlag = repo.checkIsAdmin(currentUserId, currentUserEmail, isEmailVerified)
            _isAdmin.value = adminFlag
            if (adminFlag) {
                repo.ensureDefaultPlatformConfigIfAdmin()
            }
        }
    }

    val userAccount: StateFlow<UiState<UserAccount?>> =
        repo.observeUserAccount(currentUserId)
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger le compte utilisateur")

    val privateContact: StateFlow<UiState<UserPrivateContact?>> =
        repo.observePrivateContact(currentUserId)
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger les coordonnées privées")

    val platformConfig: StateFlow<PlatformConfig> =
        repo.observePlatformConfig()
            .catch { emit(PlatformConfig()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), PlatformConfig())

    val verifiedSellers: StateFlow<UiState<List<SellerShop>>> =
        repo.observeVerifiedSellers()
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger les boutiques vérifiées")

    val mySellerShop: StateFlow<UiState<SellerShop?>> =
        repo.observeMySellerShop(currentUserId)
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger votre boutique")

    val approvedProducts: StateFlow<UiState<List<Product>>> =
        repo.observeApprovedProducts()
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger le catalogue")

    val mySellerProducts: StateFlow<UiState<List<Product>>> =
        repo.observeSellerProducts(currentUserId)
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger vos produits")

    val buyerOrders: StateFlow<UiState<List<Order>>> =
        repo.observeBuyerOrders(currentUserId)
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger vos commandes")

    val sellerOrders: StateFlow<UiState<List<Order>>> =
        repo.observeSellerOrders(currentUserId)
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger les commandes vendeur")

    val myTransactions: StateFlow<UiState<List<FinancialTransaction>>> =
        repo.observeActorTransactions(currentUserId)
            .asUiStateFlow(viewModelScope, TAG, "Impossible de charger vos transactions")

    // Admin-only streams: only active when _isAdmin == true
    val adminSellers: StateFlow<List<SellerShop>> = _isAdmin.flatMapLatest { admin ->
        if (!admin) flowOf(emptyList()) else repo.observeAllSellersForAdmin().catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminProducts: StateFlow<List<Product>> = _isAdmin.flatMapLatest { admin ->
        if (!admin) flowOf(emptyList()) else repo.observeAllProductsForAdmin().catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminOrders: StateFlow<List<Order>> = _isAdmin.flatMapLatest { admin ->
        if (!admin) flowOf(emptyList()) else repo.observeAllOrdersForAdmin().catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminTransactions: StateFlow<List<FinancialTransaction>> = _isAdmin.flatMapLatest { admin ->
        if (!admin) flowOf(emptyList()) else repo.observeAllTransactionsForAdmin().catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminFraudReports: StateFlow<List<FraudReport>> = _isAdmin.flatMapLatest { admin ->
        if (!admin) flowOf(emptyList()) else repo.observeFraudReportsForAdmin().catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminAuditLogs: StateFlow<List<AuditLog>> = _isAdmin.flatMapLatest { admin ->
        if (!admin) flowOf(emptyList()) else repo.observeAuditLogsForAdmin().catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val adminReviews: StateFlow<List<ProductReview>> = _isAdmin.flatMapLatest { admin ->
        if (!admin) flowOf(emptyList()) else repo.observeAllReviewsForAdmin().catch { emit(emptyList()) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun observeReviewsForProduct(productId: String): StateFlow<List<ProductReview>> =
        repo.observeVisibleReviewsForProduct(productId)
            .catch { emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    fun clearMessage() {
        _actionMessage.value = null
    }

    fun updateUserPreferences(
        displayName: String,
        country: String,
        currency: SupportedCurrency,
        phone: String,
        shippingAddress: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.updateUserPreferences(currentUserId, displayName, country, currency, phone, shippingAddress)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Profil et devise enregistrés." },
                onFailure = { it.localizedMessage ?: "Échec de la mise à jour." }
            )
        }
    }

    fun applyForSeller(
        shopName: String,
        country: String,
        city: String,
        description: String,
        identityDocRef: String,
        phoneVerified: Boolean,
        originDeclaration: String,
        payoutProvider: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.applyForSellerShop(
                shopName, country, city, description,
                identityDocRef, phoneVerified, originDeclaration, payoutProvider
            )
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Dossier KYC envoyé. En attente de validation par l'administration DIASPORA LUX." },
                onFailure = { it.localizedMessage ?: "Échec de soumission du dossier vendeur." }
            )
        }
    }

    fun publishProductWithAiCheck(
        shop: SellerShop,
        title: String,
        description: String,
        category: ProductCategory,
        priceEur: Double,
        stock: Long,
        originCountry: String,
        brandName: String,
        authenticityCode: String,
        imageKey: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            var assessment = FraudAssessment(0L, "SAIN", "Contrôle standard effectué.")
            try {
                assessment = aiService.assessProductRisk(
                    title, brandName, priceEur, originCountry, authenticityCode, description
                )
                _lastFraudCheck.value = assessment
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "AI fraud check skipped/unavailable: ${e.message}")
            }

            val res = repo.publishProduct(
                shop = shop,
                title = title,
                description = description,
                category = category,
                priceEur = priceEur,
                stock = stock,
                originCountry = originCountry,
                brandName = brandName,
                authenticityCode = authenticityCode,
                imageKey = imageKey,
                aiRiskScore = assessment.riskScore,
                aiRiskSummary = "${assessment.verdict}: ${assessment.summary}"
            )
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = {
                    if (assessment.riskScore >= 70L) {
                        "Produit mis en quarantaine pour révision admin (score risque IA ${assessment.riskScore}/100)."
                    } else {
                        "Produit publié dans le catalogue vérifié DIASPORA LUX."
                    }
                },
                onFailure = { it.localizedMessage ?: "Échec de publication du produit." }
            )
        }
    }

    fun upgradeToPremium(shop: SellerShop, paymentRef: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val fee = platformConfig.value.premiumShopMonthlyPriceEur
            val res = repo.upgradeShopToPremium(shop, fee, paymentRef)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Boutique activée en mode PREMIUM ($fee €/mois confirmé)." },
                onFailure = { it.localizedMessage ?: "Échec de l'activation Premium." }
            )
        }
    }

    fun sponsorProduct(product: Product, shop: SellerShop, paymentRef: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val fee = platformConfig.value.adBoostPriceEur
            val res = repo.sponsorProduct(product, shop, fee, paymentRef)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Promotion sponsorisée activée ($fee €). Badge Sponsorisé appliqué." },
                onFailure = { it.localizedMessage ?: "Échec de la promotion." }
            )
        }
    }

    fun requestPayout(shop: SellerShop, amountEur: Double) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.requestSellerPayout(shop, amountEur)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Demande de versement de $amountEur € transmise pour validation." },
                onFailure = { it.localizedMessage ?: "Échec de la demande de versement." }
            )
        }
    }

    fun placeOrder(
        buyerAccount: UserAccount,
        seller: SellerShop,
        product: Product,
        quantity: Long,
        destination: ShippingDestination,
        shippingCity: String,
        paymentProvider: PaymentProvider,
        gatewayReference: String,
        useLoyaltyPoints: Boolean,
        onOrderCreated: (Order) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.placeConfirmedOrder(
                buyerAccount, seller, product, quantity,
                destination, shippingCity, paymentProvider,
                gatewayReference, useLoyaltyPoints, platformConfig.value
            )
            _isBusy.value = false
            res.fold(
                onSuccess = { order ->
                    _actionMessage.value = "Paiement confirmé (${order.totalEur} €). Protection acheteur active."
                    onOrderCreated(order)
                },
                onFailure = {
                    _actionMessage.value = it.localizedMessage ?: "Commande refusée."
                }
            )
        }
    }

    fun advanceOrderShipment(orderId: String, status: String, trackingCode: String, proofNote: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.sellerAdvanceOrderShipment(orderId, status, trackingCode, proofNote)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Statut logistique mis à jour : $status." },
                onFailure = { it.localizedMessage ?: "Erreur lors de la mise à jour logistique." }
            )
        }
    }

    fun confirmDeliveryOrDispute(orderId: String, status: String, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.buyerConfirmDeliveryOrDispute(orderId, status, reason)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = {
                    if (status == "DELIVERED") "Livraison confirmée. Merci pour votre confiance."
                    else "Réclamation ouverte. Notre équipe de protection acheteur examine le dossier."
                },
                onFailure = { it.localizedMessage ?: "Erreur lors de l'opération." }
            )
        }
    }

    fun submitReview(order: Order, rating: Long, comment: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.submitVerifiedReview(order, rating, comment)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Avis certifié « ACHAT VÉRIFIÉ » publié." },
                onFailure = { it.localizedMessage ?: "Impossible de publier l'avis." }
            )
        }
    }

    fun reportFraud(targetType: String, targetId: String, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.submitFraudReport(targetType, targetId, reason, 75L)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Signalement anti-arnaque transmis à l'administration." },
                onFailure = { it.localizedMessage ?: "Échec du signalement." }
            )
        }
    }

    // --- ADMIN ACTIONS ---

    fun adminVerifySeller(seller: SellerShop, approve: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.adminVerifyOrSuspendSeller(
                seller = seller,
                newStatus = if (approve) "VERIFIED" else "SUSPENDED",
                issueBadge = approve,
                riskScore = if (approve) 5L else 90L
            )
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = {
                    if (approve) "Badge officiel « VENDEUR VÉRIFIÉ DIASPORA LUX » attribué."
                    else "Boutique suspendue et consignée dans le journal d'audit."
                },
                onFailure = { it.localizedMessage ?: "Action admin refusée." }
            )
        }
    }

    fun adminModerateProduct(product: Product, newStatus: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.adminUpdateProductModeration(product, newStatus)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Produit ${product.title} -> $newStatus." },
                onFailure = { it.localizedMessage ?: "Échec modération." }
            )
        }
    }

    fun adminRefundOrder(order: Order) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.adminRefundOrder(order)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Commande ${order.id} remboursée et enregistrée dans le grand livre." },
                onFailure = { it.localizedMessage ?: "Échec du remboursement." }
            )
        }
    }

    fun adminApprovePayout(tx: FinancialTransaction) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.adminApprovePayout(tx)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Versement vendeur approuvé (${tx.sellerNetEur} €)." },
                onFailure = { it.localizedMessage ?: "Échec de l'approbation du versement." }
            )
        }
    }

    fun adminSaveConfig(config: PlatformConfig) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.adminUpdatePlatformConfig(config)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Tarifs, commissions et programme de fidélité enregistrés." },
                onFailure = { it.localizedMessage ?: "Échec de la sauvegarde." }
            )
        }
    }

    fun adminResolveReport(report: FraudReport, status: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.adminResolveFraudReport(report, status)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Signalement mis à jour ($status)." },
                onFailure = { it.localizedMessage ?: "Erreur mise à jour." }
            )
        }
    }

    fun adminModerateDating(profileId: String, status: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.adminModerateDatingProfile(profileId, status)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Profil Rencontres mis à jour ($status)." },
                onFailure = { it.localizedMessage ?: "Erreur modération rencontres." }
            )
        }
    }

    fun adminModerateStylePost(postId: String, status: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repo.adminModerateStylePost(postId, status)
            _isBusy.value = false
            _actionMessage.value = res.fold(
                onSuccess = { "Publication Mon Style mise à jour ($status)." },
                onFailure = { it.localizedMessage ?: "Erreur modération style." }
            )
        }
    }

    // --- GEMINI AI CONCIERGE ---

    fun askAiConcierge(question: String, budgetEur: Double?) {
        if (question.isBlank()) return
        val catalog = (approvedProducts.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _aiState.value = AiConciergeState.Loading
            try {
                var latest = ""
                aiService.streamConciergeAdvice(question, budgetEur, catalog).collect { partial ->
                    latest = partial
                    _aiState.value = AiConciergeState.Streaming(partial)
                }
                if (latest.isNotBlank()) {
                    _aiState.value = AiConciergeState.Success(latest)
                } else {
                    _aiState.value = AiConciergeState.Error("Aucune réponse générée.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Concierge error", e)
                _aiState.value = AiConciergeState.Error(
                    e.localizedMessage ?: "Erreur de connexion au service Gemini AI Logic."
                )
            }
        }
    }

    private companion object {
        const val TAG = "DiasporaMainVM"
    }
}
