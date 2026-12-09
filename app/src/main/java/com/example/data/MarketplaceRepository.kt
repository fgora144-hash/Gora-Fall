package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AuditLog
import com.example.model.FinancialTransaction
import com.example.model.FraudReport
import com.example.model.LoyaltyTier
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
import com.example.model.safeEnum
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID
import kotlin.math.roundToInt

class MarketplaceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Connexion Google requise avant d'accéder à DIASPORA LUX.")

    private fun <T> safeCollectionFlow(
        path: String,
        flowProvider: (String) -> Flow<T>
    ): Flow<T> = flow {
        val uid = requireUserId()
        emitAll(
            flowProvider(uid).catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val exceptionToLog = firestoreError ?: (error as? Exception)
                if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                    handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                }
                throw error
            }
        )
    }

    suspend fun checkIsAdmin(uid: String, email: String?, emailVerified: Boolean): Boolean {
        if (emailVerified && email == OWNER_ADMIN_EMAIL) return true
        return try {
            db.collection("admins").document(uid).get().await().exists()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun ensureUserAccount(uid: String, displayName: String, email: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId()
            val ref = db.collection("users").document(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.ifBlank { "Client Diaspora Lux" }.take(80)
                val userPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "country" to "France",
                    "preferredCurrency" to SupportedCurrency.EUR.name,
                    "loyaltyPoints" to 0L,
                    "loyaltyTier" to LoyaltyTier.BRONZE.name,
                    "accountStatus" to "ACTIVE",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(userPayload).await()
                val contactPayload = mapOf(
                    "userId" to uid,
                    "email" to email.take(160),
                    "phone" to "",
                    "shippingAddress" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.collection("private").document("contact").set(contactPayload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun ensureDefaultPlatformConfigIfAdmin(): Result<Unit> {
        val path = "platformConfig/settings"
        return try {
            requireUserId()
            val ref = db.collection("platformConfig").document("settings")
            val snap = ref.get().await()
            if (!snap.exists()) {
                val defaults = PlatformConfig()
                val payload = mapOf(
                    "commissionParfum" to defaults.commissionParfum,
                    "commissionShoes" to defaults.commissionShoes,
                    "commissionClothing" to defaults.commissionClothing,
                    "commissionMen" to defaults.commissionMen,
                    "commissionWomen" to defaults.commissionWomen,
                    "commissionAfricanLuxury" to defaults.commissionAfricanLuxury,
                    "commissionAccessories" to defaults.commissionAccessories,
                    "premiumShopMonthlyPriceEur" to defaults.premiumShopMonthlyPriceEur,
                    "adBoostPriceEur" to defaults.adBoostPriceEur,
                    "loyaltyPointsPerEuro" to defaults.loyaltyPointsPerEuro,
                    "loyaltyDiscountPercent" to defaults.loyaltyDiscountPercent,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserAccount(uid: String): Flow<UserAccount?> =
        safeCollectionFlow("users/$uid") {
            db.collection("users").document(uid).snapshots().map {
                it.toObject(UserAccount::class.java, ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observePrivateContact(uid: String): Flow<UserPrivateContact?> =
        safeCollectionFlow("users/$uid/private/contact") {
            db.collection("users").document(uid).collection("private").document("contact")
                .snapshots().map {
                    it.toObject(UserPrivateContact::class.java, ServerTimestampBehavior.ESTIMATE)
                }
        }

    fun observePlatformConfig(): Flow<PlatformConfig> =
        safeCollectionFlow("platformConfig/settings") {
            db.collection("platformConfig").document("settings").snapshots().map {
                it.toObject(PlatformConfig::class.java, ServerTimestampBehavior.ESTIMATE)
                    ?: PlatformConfig()
            }
        }

    fun observeVerifiedSellers(): Flow<List<SellerShop>> =
        safeCollectionFlow("sellers") {
            db.collection("sellers")
                .whereEqualTo("verificationStatus", "VERIFIED")
                .snapshots()
                .map { snap ->
                    snap.toObjects(SellerShop::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.verifiedSalesCount }
                }
        }

    fun observeMySellerShop(uid: String): Flow<SellerShop?> =
        safeCollectionFlow("sellers/$uid") {
            db.collection("sellers").document(uid).snapshots().map {
                it.toObject(SellerShop::class.java, ServerTimestampBehavior.ESTIMATE)
            }
        }

    fun observeAllSellersForAdmin(): Flow<List<SellerShop>> =
        safeCollectionFlow("sellers") {
            db.collection("sellers").snapshots().map { snap ->
                snap.toObjects(SellerShop::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    fun observeApprovedProducts(): Flow<List<Product>> =
        safeCollectionFlow("products") {
            db.collection("products")
                .whereEqualTo("moderationStatus", "APPROVED")
                .snapshots()
                .map { snap ->
                    snap.toObjects(Product::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<Product> { it.sponsored }
                                .thenByDescending { it.salesCount }
                        )
                }
        }

    fun observeSellerProducts(sellerId: String): Flow<List<Product>> =
        safeCollectionFlow("products") {
            db.collection("products")
                .whereEqualTo("sellerId", sellerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Product::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    fun observeAllProductsForAdmin(): Flow<List<Product>> =
        safeCollectionFlow("products") {
            db.collection("products").snapshots().map { snap ->
                snap.toObjects(Product::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    fun observeBuyerOrders(buyerId: String): Flow<List<Order>> =
        safeCollectionFlow("orders") {
            db.collection("orders")
                .whereEqualTo("buyerId", buyerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Order::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    fun observeSellerOrders(sellerId: String): Flow<List<Order>> =
        safeCollectionFlow("orders") {
            db.collection("orders")
                .whereEqualTo("sellerId", sellerId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Order::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    fun observeAllOrdersForAdmin(): Flow<List<Order>> =
        safeCollectionFlow("orders") {
            db.collection("orders").snapshots().map { snap ->
                snap.toObjects(Order::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    fun observeActorTransactions(actorId: String): Flow<List<FinancialTransaction>> =
        safeCollectionFlow("transactions") {
            db.collection("transactions")
                .whereEqualTo("actorId", actorId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(FinancialTransaction::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    fun observeAllTransactionsForAdmin(): Flow<List<FinancialTransaction>> =
        safeCollectionFlow("transactions") {
            db.collection("transactions").snapshots().map { snap ->
                snap.toObjects(FinancialTransaction::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    fun observeVisibleReviewsForProduct(productId: String): Flow<List<ProductReview>> =
        safeCollectionFlow("reviews") {
            db.collection("reviews")
                .whereEqualTo("productId", productId)
                .whereEqualTo("moderationStatus", "VISIBLE")
                .snapshots()
                .map { snap ->
                    snap.toObjects(ProductReview::class.java, ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
        }

    fun observeAllReviewsForAdmin(): Flow<List<ProductReview>> =
        safeCollectionFlow("reviews") {
            db.collection("reviews").snapshots().map { snap ->
                snap.toObjects(ProductReview::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    fun observeFraudReportsForAdmin(): Flow<List<FraudReport>> =
        safeCollectionFlow("fraudReports") {
            db.collection("fraudReports").snapshots().map { snap ->
                snap.toObjects(FraudReport::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    fun observeAuditLogsForAdmin(): Flow<List<AuditLog>> =
        safeCollectionFlow("auditLogs") {
            db.collection("auditLogs").snapshots().map { snap ->
                snap.toObjects(AuditLog::class.java, ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
        }

    suspend fun updateUserPreferences(
        uid: String,
        displayName: String,
        country: String,
        currency: SupportedCurrency,
        phone: String,
        shippingAddress: String
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            val currentUid = requireUserId()
            check(currentUid == uid)
            require(displayName.trim().length in 1..80) { "Nom invalide" }
            val batch = db.batch()
            val userRef = db.collection("users").document(uid)
            batch.update(
                userRef,
                mapOf(
                    "displayName" to displayName.trim(),
                    "country" to country.trim().ifBlank { "France" },
                    "preferredCurrency" to currency.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            val contactRef = userRef.collection("private").document("contact")
            batch.set(
                contactRef,
                mapOf(
                    "userId" to uid,
                    "email" to (auth.currentUser?.email ?: ""),
                    "phone" to phone.trim().take(40),
                    "shippingAddress" to shippingAddress.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun applyForSellerShop(
        shopName: String,
        country: String,
        city: String,
        description: String,
        identityDocRef: String,
        phoneVerified: Boolean,
        originDeclaration: String,
        payoutProvider: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val path = "sellers/$uid"
        return try {
            val currentUid = requireUserId()
            require(shopName.trim().length in 2..80) { "Le nom de boutique doit contenir 2 à 80 caractères." }
            require(identityDocRef.trim().length >= 3) { "Référence commerciale/KYC obligatoire." }
            require(originDeclaration.trim().length >= 3) { "Déclaration d'origine et d'authenticité obligatoire." }
            val payload = mapOf(
                "ownerId" to currentUid,
                "shopName" to shopName.trim(),
                "country" to country.trim(),
                "city" to city.trim(),
                "description" to description.trim(),
                "verificationStatus" to "PENDING",
                "verifiedBadgeIssued" to false,
                "identityDocRef" to identityDocRef.trim(),
                "phoneVerified" to phoneVerified,
                "originDeclaration" to originDeclaration.trim(),
                "payoutProvider" to payoutProvider,
                "subscriptionTier" to "STANDARD",
                "subscriptionPaidEur" to 0.0,
                "rating" to 5.0,
                "verifiedSalesCount" to 0L,
                "deliveryRatePercent" to 100.0,
                "claimsCount" to 0L,
                "fraudRiskScore" to 0L,
                "fraudFlags" to emptyList<String>(),
                "availableBalanceEur" to 0.0,
                "pendingPayoutEur" to 0.0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("sellers").document(currentUid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun publishProduct(
        shop: SellerShop,
        title: String,
        description: String,
        category: ProductCategory,
        priceEur: Double,
        stock: Long,
        originCountry: String,
        brandName: String,
        authenticityCode: String,
        imageKey: String,
        aiRiskScore: Long,
        aiRiskSummary: String
    ): Result<Unit> {
        val productId = "prod_${UUID.randomUUID().toString().take(12)}"
        val path = "products/$productId"
        return try {
            val uid = requireUserId()
            check(shop.ownerId == uid && shop.verificationStatus == "VERIFIED") {
                "Seul un vendeur vérifié DIASPORA LUX peut publier des articles."
            }
            require(title.trim().length in 3..100) { "Titre entre 3 et 100 caractères requis." }
            require(priceEur > 0.0) { "Le prix doit être strictement positif." }
            require(stock >= 1L) { "Le stock confirmé doit être au moins 1." }
            val moderationStatus = if (aiRiskScore >= 70L) "FLAGGED" else "APPROVED"
            val payload = mapOf(
                "sellerId" to uid,
                "sellerName" to shop.shopName,
                "sellerCountry" to shop.country,
                "sellerVerified" to shop.verifiedBadgeIssued,
                "title" to title.trim(),
                "description" to description.trim(),
                "category" to category.name,
                "priceEur" to roundMoney(priceEur),
                "stock" to stock,
                "originCountry" to originCountry.trim(),
                "brandName" to brandName.trim(),
                "authenticityCode" to authenticityCode.trim(),
                "imageKey" to imageKey.ifBlank { defaultImageForCategory(category) },
                "sponsored" to false,
                "sponsorFeePaidEur" to 0.0,
                "moderationStatus" to moderationStatus,
                "aiRiskSummary" to aiRiskSummary.take(400),
                "salesCount" to 0L,
                "rating" to 5.0,
                "reviewCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("products").document(productId).set(payload).await()
            if (aiRiskScore >= 70L) {
                val reportId = "rep_${UUID.randomUUID().toString().take(10)}"
                db.collection("fraudReports").document(reportId).set(
                    mapOf(
                        "reporterId" to uid,
                        "targetType" to "PRODUCT",
                        "targetId" to productId,
                        "reason" to "Alerte IA automatique à la publication: $aiRiskSummary".take(400),
                        "aiRiskScore" to aiRiskScore.coerceIn(0L, 100L),
                        "status" to "OPEN",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun upgradeShopToPremium(shop: SellerShop, feeEur: Double, paymentRef: String): Result<Unit> {
        val path = "sellers/${shop.ownerId}"
        return try {
            val uid = requireUserId()
            check(shop.ownerId == uid)
            require(paymentRef.trim().length >= 4) { "Référence de paiement prestataire requise." }
            val txId = "tx_sub_${UUID.randomUUID().toString().take(10)}"
            val batch = db.batch()
            batch.update(
                db.collection("sellers").document(uid),
                mapOf(
                    "subscriptionTier" to "PREMIUM",
                    "subscriptionPaidEur" to roundMoney(shop.subscriptionPaidEur + feeEur),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "type" to "SELLER_SUBSCRIPTION",
                    "actorId" to uid,
                    "actorName" to shop.shopName,
                    "orderId" to "",
                    "grossAmountEur" to roundMoney(feeEur),
                    "ownerRevenueEur" to roundMoney(feeEur),
                    "sellerNetEur" to 0.0,
                    "status" to "CONFIRMED",
                    "provider" to shop.payoutProvider,
                    "reference" to paymentRef.trim(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun sponsorProduct(product: Product, shop: SellerShop, adFeeEur: Double, paymentRef: String): Result<Unit> {
        val path = "products/${product.id}"
        return try {
            val uid = requireUserId()
            check(product.sellerId == uid && shop.verificationStatus == "VERIFIED")
            check(product.moderationStatus == "APPROVED") {
                "La publicité ne peut jamais contourner la validation qualité du produit."
            }
            require(paymentRef.trim().length >= 4) { "Référence prestataire requise." }
            val txId = "tx_ad_${UUID.randomUUID().toString().take(10)}"
            val batch = db.batch()
            batch.update(
                db.collection("products").document(product.id),
                mapOf(
                    "sponsored" to true,
                    "sponsorFeePaidEur" to roundMoney(product.sponsorFeePaidEur + adFeeEur),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "type" to "AD_PROMOTION",
                    "actorId" to uid,
                    "actorName" to shop.shopName,
                    "orderId" to product.id,
                    "grossAmountEur" to roundMoney(adFeeEur),
                    "ownerRevenueEur" to roundMoney(adFeeEur),
                    "sellerNetEur" to 0.0,
                    "status" to "CONFIRMED",
                    "provider" to shop.payoutProvider,
                    "reference" to paymentRef.trim(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestSellerPayout(shop: SellerShop, amountEur: Double): Result<Unit> {
        val path = "sellers/${shop.ownerId}"
        return try {
            val uid = requireUserId()
            check(shop.ownerId == uid)
            require(amountEur > 0.0 && amountEur <= shop.availableBalanceEur) {
                "Montant supérieur au solde vendeur disponible."
            }
            val txId = "tx_pay_${UUID.randomUUID().toString().take(10)}"
            val batch = db.batch()
            batch.update(
                db.collection("sellers").document(uid),
                mapOf(
                    "availableBalanceEur" to roundMoney(shop.availableBalanceEur - amountEur),
                    "pendingPayoutEur" to roundMoney(shop.pendingPayoutEur + amountEur),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "type" to "SELLER_PAYOUT",
                    "actorId" to uid,
                    "actorName" to shop.shopName,
                    "orderId" to "",
                    "grossAmountEur" to roundMoney(amountEur),
                    "ownerRevenueEur" to 0.0,
                    "sellerNetEur" to roundMoney(amountEur),
                    "status" to "PENDING_PAYOUT",
                    "provider" to shop.payoutProvider,
                    "reference" to "PO-${UUID.randomUUID().toString().take(8).uppercase()}",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun placeConfirmedOrder(
        buyerAccount: UserAccount,
        seller: SellerShop,
        product: Product,
        quantity: Long,
        destination: ShippingDestination,
        shippingCity: String,
        paymentProvider: PaymentProvider,
        gatewayReference: String,
        useLoyaltyPoints: Boolean,
        config: PlatformConfig
    ): Result<Order> {
        val orderId = "ord_${UUID.randomUUID().toString().take(12)}"
        val path = "orders/$orderId"
        return try {
            val uid = requireUserId()
            check(buyerAccount.userId == uid)
            check(product.moderationStatus == "APPROVED" && product.stock >= quantity) {
                "Stock confirmé insuffisant pour cet article."
            }
            check(seller.verificationStatus == "VERIFIED") {
                "Le vendeur n'est pas encore vérifié par DIASPORA LUX."
            }
            require(gatewayReference.trim().length >= 4) {
                "Confirmation réelle du prestataire requise avant de valider la commande."
            }
            require(shippingCity.trim().length >= 2) { "Ville de livraison requise." }

            val category = safeEnum(product.category, ProductCategory.PARFUMS)
            val subtotalEur = roundMoney(product.priceEur * quantity)
            val tier = safeEnum(buyerAccount.loyaltyTier, LoyaltyTier.BRONZE)
            val discountRate = if (useLoyaltyPoints && buyerAccount.loyaltyPoints >= 200L) {
                (config.loyaltyDiscountPercent + tier.bonusDiscountPercent).coerceAtMost(25L) / 100.0
            } else 0.0
            val discountEur = roundMoney(subtotalEur * discountRate)
            val discountedSubtotal = (subtotalEur - discountEur).coerceAtLeast(1.0)
            val shippingEur = destination.shippingEur
            val taxEur = roundMoney(discountedSubtotal * destination.taxRate)
            val totalEur = roundMoney(discountedSubtotal + shippingEur + taxEur)

            val commissionRate = config.commissionFor(category)
            val commissionEur = roundMoney(discountedSubtotal * commissionRate)
            val sellerNetEur = roundMoney((discountedSubtotal - commissionEur).coerceAtLeast(0.0))

            val earnedPoints = (totalEur * config.loyaltyPointsPerEuro).roundToInt().toLong()
            val updatedPoints = (buyerAccount.loyaltyPoints - (if (useLoyaltyPoints && buyerAccount.loyaltyPoints >= 200L) 200L else 0L) + earnedPoints).coerceAtLeast(0L)
            val updatedTier = when {
                updatedPoints >= LoyaltyTier.DIAMOND.minPoints -> LoyaltyTier.DIAMOND
                updatedPoints >= LoyaltyTier.GOLD.minPoints -> LoyaltyTier.GOLD
                updatedPoints >= LoyaltyTier.SILVER.minPoints -> LoyaltyTier.SILVER
                else -> LoyaltyTier.BRONZE
            }

            val txId = "tx_ord_${UUID.randomUUID().toString().take(10)}"
            val batch = db.batch()
            val orderPayload = mapOf(
                "buyerId" to uid,
                "buyerName" to buyerAccount.displayName,
                "sellerId" to seller.ownerId,
                "sellerName" to seller.shopName,
                "productId" to product.id,
                "productTitle" to product.title,
                "category" to category.name,
                "quantity" to quantity,
                "unitPriceEur" to product.priceEur,
                "shippingFeeEur" to shippingEur,
                "taxEur" to taxEur,
                "loyaltyDiscountEur" to discountEur,
                "totalEur" to totalEur,
                "currency" to buyerAccount.preferredCurrency,
                "commissionRate" to commissionRate,
                "commissionEur" to commissionEur,
                "sellerNetEur" to sellerNetEur,
                "paymentProvider" to paymentProvider.name,
                "paymentStatus" to "CONFIRMED",
                "paymentReference" to gatewayReference.trim(),
                "shippingCountry" to destination.country,
                "shippingCity" to shippingCity.trim(),
                "estimatedDeliveryDays" to destination.estimatedDays,
                "returnPolicy" to "Protection Acheteur 14 jours • Remboursement garanti",
                "trackingCode" to "",
                "shipmentProofNote" to "",
                "orderStatus" to "PAID",
                "disputeReason" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(db.collection("orders").document(orderId), orderPayload)
            batch.update(
                db.collection("products").document(product.id),
                mapOf(
                    "stock" to (product.stock - quantity).coerceAtLeast(0L),
                    "salesCount" to product.salesCount + quantity,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("sellers").document(seller.ownerId),
                mapOf(
                    "verifiedSalesCount" to seller.verifiedSalesCount + 1L,
                    "availableBalanceEur" to roundMoney(seller.availableBalanceEur + sellerNetEur),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.update(
                db.collection("users").document(uid),
                mapOf(
                    "loyaltyPoints" to updatedPoints,
                    "loyaltyTier" to updatedTier.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("transactions").document(txId),
                mapOf(
                    "type" to "ORDER_COMMISSION",
                    "actorId" to uid,
                    "actorName" to buyerAccount.displayName,
                    "orderId" to orderId,
                    "grossAmountEur" to totalEur,
                    "ownerRevenueEur" to commissionEur,
                    "sellerNetEur" to sellerNetEur,
                    "status" to "CONFIRMED",
                    "provider" to paymentProvider.name,
                    "reference" to gatewayReference.trim(),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()

            val created = Order(
                id = orderId,
                buyerId = uid,
                buyerName = buyerAccount.displayName,
                sellerId = seller.ownerId,
                sellerName = seller.shopName,
                productId = product.id,
                productTitle = product.title,
                category = category.name,
                quantity = quantity,
                unitPriceEur = product.priceEur,
                shippingFeeEur = shippingEur,
                taxEur = taxEur,
                loyaltyDiscountEur = discountEur,
                totalEur = totalEur,
                currency = buyerAccount.preferredCurrency,
                commissionRate = commissionRate,
                commissionEur = commissionEur,
                sellerNetEur = sellerNetEur,
                paymentProvider = paymentProvider.name,
                paymentStatus = "CONFIRMED",
                paymentReference = gatewayReference.trim(),
                shippingCountry = destination.country,
                shippingCity = shippingCity.trim(),
                estimatedDeliveryDays = destination.estimatedDays,
                orderStatus = "PAID"
            )
            Result.success(created)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sellerAdvanceOrderShipment(
        orderId: String,
        newStatus: String,
        trackingCode: String,
        proofNote: String
    ): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            require(newStatus in listOf("PREPARING", "SHIPPED"))
            db.collection("orders").document(orderId).update(
                mapOf(
                    "orderStatus" to newStatus,
                    "trackingCode" to trackingCode.trim().take(80),
                    "shipmentProofNote" to proofNote.trim().take(200),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun buyerConfirmDeliveryOrDispute(
        orderId: String,
        newStatus: String,
        reason: String
    ): Result<Unit> {
        val path = "orders/$orderId"
        return try {
            requireUserId()
            require(newStatus in listOf("DELIVERED", "DISPUTED"))
            db.collection("orders").document(orderId).update(
                mapOf(
                    "orderStatus" to newStatus,
                    "disputeReason" to reason.trim().take(300),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitVerifiedReview(
        order: Order,
        rating: Long,
        comment: String
    ): Result<Unit> {
        val reviewId = "rev_${order.id}"
        val path = "reviews/$reviewId"
        return try {
            val uid = requireUserId()
            check(order.buyerId == uid)
            require(rating in 1L..5L)
            require(comment.trim().length in 3..400)
            db.collection("reviews").document(reviewId).set(
                mapOf(
                    "productId" to order.productId,
                    "orderId" to order.id,
                    "authorId" to uid,
                    "authorName" to order.buyerName,
                    "rating" to rating,
                    "comment" to comment.trim(),
                    "verifiedPurchase" to true,
                    "moderationStatus" to "VISIBLE",
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun submitFraudReport(
        targetType: String,
        targetId: String,
        reason: String,
        aiRiskScore: Long
    ): Result<Unit> {
        val reportId = "rep_${UUID.randomUUID().toString().take(10)}"
        val path = "fraudReports/$reportId"
        return try {
            val uid = requireUserId()
            require(reason.trim().length >= 4)
            db.collection("fraudReports").document(reportId).set(
                mapOf(
                    "reporterId" to uid,
                    "targetType" to targetType,
                    "targetId" to targetId,
                    "reason" to reason.trim().take(400),
                    "aiRiskScore" to aiRiskScore.coerceIn(0L, 100L),
                    "status" to "OPEN",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- ADMIN / OWNER GOVERNANCE ACTIONS ---

    private suspend fun writeAuditLog(action: String, targetType: String, targetId: String, details: String) {
        val uid = requireUserId()
        val email = auth.currentUser?.email ?: OWNER_ADMIN_EMAIL
        val logId = "aud_${UUID.randomUUID().toString().take(12)}"
        db.collection("auditLogs").document(logId).set(
            mapOf(
                "actorId" to uid,
                "actorEmail" to email,
                "action" to action.take(80),
                "targetType" to targetType.take(60),
                "targetId" to targetId.take(128),
                "details" to details.take(500),
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()
    }

    suspend fun adminVerifyOrSuspendSeller(
        seller: SellerShop,
        newStatus: String,
        issueBadge: Boolean,
        riskScore: Long
    ): Result<Unit> {
        val path = "sellers/${seller.ownerId}"
        return try {
            requireUserId()
            val batch = db.batch()
            batch.update(
                db.collection("sellers").document(seller.ownerId),
                mapOf(
                    "verificationStatus" to newStatus,
                    "verifiedBadgeIssued" to (newStatus == "VERIFIED" && issueBadge),
                    "fraudRiskScore" to riskScore.coerceIn(0L, 100L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            writeAuditLog(
                action = "SELLER_$newStatus",
                targetType = "SELLER",
                targetId = seller.ownerId,
                details = "Boutique ${seller.shopName} -> $newStatus (badge=${newStatus == "VERIFIED" && issueBadge})"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdateProductModeration(product: Product, newStatus: String): Result<Unit> {
        val path = "products/${product.id}"
        return try {
            requireUserId()
            db.collection("products").document(product.id).update(
                mapOf(
                    "moderationStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                action = "PRODUCT_$newStatus",
                targetType = "PRODUCT",
                targetId = product.id,
                details = "Produit ${product.title} -> $newStatus"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminRefundOrder(order: Order): Result<Unit> {
        val path = "orders/${order.id}"
        return try {
            requireUserId()
            val refundTxId = "tx_ref_${UUID.randomUUID().toString().take(10)}"
            val batch = db.batch()
            batch.update(
                db.collection("orders").document(order.id),
                mapOf(
                    "orderStatus" to "REFUNDED",
                    "paymentStatus" to "REFUNDED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("transactions").document(refundTxId),
                mapOf(
                    "type" to "REFUND",
                    "actorId" to order.buyerId,
                    "actorName" to order.buyerName,
                    "orderId" to order.id,
                    "grossAmountEur" to -order.totalEur,
                    "ownerRevenueEur" to -order.commissionEur,
                    "sellerNetEur" to -order.sellerNetEur,
                    "status" to "REVERSED",
                    "provider" to order.paymentProvider,
                    "reference" to "REF-${order.paymentReference}".take(120),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().await()
            writeAuditLog(
                action = "ORDER_REFUNDED",
                targetType = "ORDER",
                targetId = order.id,
                details = "Remboursement commande ${order.id} (${order.totalEur} €)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminApprovePayout(tx: FinancialTransaction): Result<Unit> {
        val path = "transactions/${tx.id}"
        return try {
            requireUserId()
            val sellerSnap = db.collection("sellers").document(tx.actorId).get().await()
            val seller = sellerSnap.toObject(SellerShop::class.java, ServerTimestampBehavior.ESTIMATE)
            val batch = db.batch()
            batch.update(
                db.collection("transactions").document(tx.id),
                mapOf("status" to "COMPLETED")
            )
            if (seller != null) {
                batch.update(
                    db.collection("sellers").document(tx.actorId),
                    mapOf(
                        "pendingPayoutEur" to roundMoney((seller.pendingPayoutEur - tx.sellerNetEur).coerceAtLeast(0.0)),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            writeAuditLog(
                action = "PAYOUT_COMPLETED",
                targetType = "TRANSACTION",
                targetId = tx.id,
                details = "Versement vendeur ${tx.actorName} de ${tx.sellerNetEur} € exécuté"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminUpdatePlatformConfig(config: PlatformConfig): Result<Unit> {
        val path = "platformConfig/settings"
        return try {
            requireUserId()
            val payload = mapOf(
                "commissionParfum" to config.commissionParfum,
                "commissionShoes" to config.commissionShoes,
                "commissionClothing" to config.commissionClothing,
                "commissionMen" to config.commissionMen,
                "commissionWomen" to config.commissionWomen,
                "commissionAfricanLuxury" to config.commissionAfricanLuxury,
                "commissionAccessories" to config.commissionAccessories,
                "premiumShopMonthlyPriceEur" to roundMoney(config.premiumShopMonthlyPriceEur),
                "adBoostPriceEur" to roundMoney(config.adBoostPriceEur),
                "loyaltyPointsPerEuro" to config.loyaltyPointsPerEuro,
                "loyaltyDiscountPercent" to config.loyaltyDiscountPercent,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("platformConfig").document("settings").set(payload).await()
            writeAuditLog(
                action = "CONFIG_UPDATED",
                targetType = "PLATFORM_CONFIG",
                targetId = "settings",
                details = "Mise à jour tarifs & commissions (Parfums ${(config.commissionParfum * 100).toInt()}%, Premium ${config.premiumShopMonthlyPriceEur}€)"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveFraudReport(report: FraudReport, newStatus: String): Result<Unit> {
        val path = "fraudReports/${report.id}"
        return try {
            requireUserId()
            db.collection("fraudReports").document(report.id).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                action = "REPORT_$newStatus",
                targetType = report.targetType,
                targetId = report.targetId,
                details = "Signalement ${report.id} marqué $newStatus"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminModerateDatingProfile(profileId: String, newStatus: String): Result<Unit> {
        val path = "datingProfiles/$profileId"
        return try {
            requireUserId()
            db.collection("datingProfiles").document(profileId).update(
                mapOf(
                    "verificationStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                action = "DATING_PROFILE_$newStatus",
                targetType = "DATING_PROFILE",
                targetId = profileId,
                details = "Profil rencontres $profileId -> $newStatus"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminModerateStylePost(postId: String, newStatus: String): Result<Unit> {
        val path = "stylePosts/$postId"
        return try {
            requireUserId()
            db.collection("stylePosts").document(postId).update(
                mapOf(
                    "moderationStatus" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            writeAuditLog(
                action = "STYLE_POST_$newStatus",
                targetType = "STYLE_POST",
                targetId = postId,
                details = "Publication Mon Style $postId -> $newStatus"
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    companion object {
        const val OWNER_ADMIN_EMAIL = "fgora144@gmail.com"

        fun roundMoney(value: Double): Double = (value * 100.0).roundToInt() / 100.0

        fun defaultImageForCategory(category: ProductCategory): String = when (category) {
            ProductCategory.PARFUMS -> "img_cat_parfum"
            ProductCategory.CHAUSSURES, ProductCategory.ACCESSOIRES -> "img_cat_souliers"
            else -> "img_cat_mode"
        }
    }
}
