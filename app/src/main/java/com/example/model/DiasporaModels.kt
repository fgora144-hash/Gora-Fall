package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T =
    enumValues<T>().firstOrNull { it.name == raw } ?: default

enum class ProductCategory(val labelFr: String, val defaultCommission: Double) {
    PARFUMS("Parfums authentiques", 0.15),
    CHAUSSURES("Chaussures premium", 0.15),
    VETEMENTS("Vêtements de qualité", 0.10),
    MODE_HOMME("Mode homme élégante", 0.10),
    MODE_FEMME("Mode femme élégante", 0.15),
    MODE_AFRICAINE("Mode africaine luxe", 0.15),
    ACCESSOIRES("Accessoires de mode", 0.20)
}

enum class SupportedCurrency(val symbol: String, val rateFromEur: Double) {
    EUR("€", 1.0),
    USD("$", 1.09),
    CAD("CA$", 1.52),
    GBP("£", 0.85)
}

enum class PaymentProvider(val displayName: String, val subtitle: String) {
    STRIPE_CARD("Carte Bancaire (Stripe)", "Visa, Mastercard, Amex • 3D Secure"),
    PAYPAL("PayPal International", "Protection acheteur incluse"),
    APPLE_GOOGLE_PAY("Google Pay", "Paiement instantané sécurisé"),
    MOBILE_MONEY("Mobile Money", "Orange Money / Wave / MTN (zones éligibles)")
}

enum class ShippingDestination(
    val country: String,
    val regionLabel: String,
    val shippingEur: Double,
    val taxRate: Double,
    val estimatedDays: Long
) {
    FRANCE("France", "Europe", 9.0, 0.20, 3L),
    BELGIUM("Belgique", "Europe", 12.0, 0.21, 4L),
    SWITZERLAND("Suisse", "Europe", 18.0, 0.081, 4L),
    GERMANY("Allemagne", "Europe", 12.0, 0.19, 4L),
    UK("Royaume-Uni", "Europe", 16.0, 0.20, 5L),
    USA("États-Unis", "Amérique du Nord", 24.0, 0.08, 6L),
    CANADA("Canada", "Amérique du Nord", 24.0, 0.13, 6L),
    SENEGAL("Sénégal", "Afrique de l'Ouest", 22.0, 0.18, 7L),
    IVORY_COAST("Côte d'Ivoire", "Afrique de l'Ouest", 22.0, 0.18, 7L),
    MOROCCO("Maroc", "Afrique du Nord", 19.0, 0.20, 6L)
}

enum class LoyaltyTier(val label: String, val minPoints: Long, val bonusDiscountPercent: Long) {
    BRONZE("Membre Privé", 0L, 0L),
    SILVER("Cercle Argent", 500L, 5L),
    GOLD("Cercle Or", 2000L, 10L),
    DIAMOND("Ambassadeur Diamant", 5000L, 15L)
}

enum class RelationshipGoal(val label: String) {
    MARIAGE("Projet de mariage"),
    RELATION_SERIEUSE("Relation sérieuse"),
    PARTENAIRE_DE_VIE("Partenaire de vie")
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val country: String = "France",
    val preferredCurrency: String = SupportedCurrency.EUR.name,
    val loyaltyPoints: Long = 0L,
    val loyaltyTier: String = LoyaltyTier.BRONZE.name,
    val accountStatus: String = "ACTIVE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserPrivateContact(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val phone: String = "",
    val shippingAddress: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlatformConfig(
    @DocumentId val id: String = "settings",
    val commissionParfum: Double = 0.15,
    val commissionShoes: Double = 0.15,
    val commissionClothing: Double = 0.10,
    val commissionMen: Double = 0.10,
    val commissionWomen: Double = 0.15,
    val commissionAfricanLuxury: Double = 0.15,
    val commissionAccessories: Double = 0.20,
    val premiumShopMonthlyPriceEur: Double = 49.0,
    val adBoostPriceEur: Double = 19.0,
    val loyaltyPointsPerEuro: Long = 10L,
    val loyaltyDiscountPercent: Long = 5L,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun commissionFor(category: ProductCategory): Double = when (category) {
        ProductCategory.PARFUMS -> commissionParfum
        ProductCategory.CHAUSSURES -> commissionShoes
        ProductCategory.VETEMENTS -> commissionClothing
        ProductCategory.MODE_HOMME -> commissionMen
        ProductCategory.MODE_FEMME -> commissionWomen
        ProductCategory.MODE_AFRICAINE -> commissionAfricanLuxury
        ProductCategory.ACCESSOIRES -> commissionAccessories
    }
}

@Keep
@IgnoreExtraProperties
data class SellerShop(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val shopName: String = "",
    val country: String = "France",
    val city: String = "",
    val description: String = "",
    val verificationStatus: String = "PENDING",
    val verifiedBadgeIssued: Boolean = false,
    val identityDocRef: String = "",
    val phoneVerified: Boolean = false,
    val originDeclaration: String = "",
    val payoutProvider: String = "STRIPE_CONNECT",
    val subscriptionTier: String = "STANDARD",
    val subscriptionPaidEur: Double = 0.0,
    val rating: Double = 5.0,
    val verifiedSalesCount: Long = 0L,
    val deliveryRatePercent: Double = 100.0,
    val claimsCount: Long = 0L,
    val fraudRiskScore: Long = 0L,
    val fraudFlags: List<String> = emptyList(),
    val availableBalanceEur: Double = 0.0,
    val pendingPayoutEur: Double = 0.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val sellerCountry: String = "",
    val sellerVerified: Boolean = false,
    val title: String = "",
    val description: String = "",
    val category: String = ProductCategory.PARFUMS.name,
    val priceEur: Double = 0.0,
    val stock: Long = 0L,
    val originCountry: String = "",
    val brandName: String = "",
    val authenticityCode: String = "",
    val imageKey: String = "img_cat_parfum",
    val sponsored: Boolean = false,
    val sponsorFeePaidEur: Double = 0.0,
    val moderationStatus: String = "APPROVED",
    val aiRiskSummary: String = "",
    val salesCount: Long = 0L,
    val rating: Double = 5.0,
    val reviewCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Order(
    @DocumentId val id: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val productId: String = "",
    val productTitle: String = "",
    val category: String = ProductCategory.PARFUMS.name,
    val quantity: Long = 1L,
    val unitPriceEur: Double = 0.0,
    val shippingFeeEur: Double = 0.0,
    val taxEur: Double = 0.0,
    val loyaltyDiscountEur: Double = 0.0,
    val totalEur: Double = 0.0,
    val currency: String = SupportedCurrency.EUR.name,
    val commissionRate: Double = 0.15,
    val commissionEur: Double = 0.0,
    val sellerNetEur: Double = 0.0,
    val paymentProvider: String = PaymentProvider.STRIPE_CARD.name,
    val paymentStatus: String = "CONFIRMED",
    val paymentReference: String = "",
    val shippingCountry: String = "France",
    val shippingCity: String = "",
    val estimatedDeliveryDays: Long = 3L,
    val returnPolicy: String = "Retour protégé 14 jours • Remboursement si non conforme",
    val trackingCode: String = "",
    val shipmentProofNote: String = "",
    val orderStatus: String = "PAID",
    val disputeReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinancialTransaction(
    @DocumentId val id: String = "",
    val type: String = "ORDER_COMMISSION",
    val actorId: String = "",
    val actorName: String = "",
    val orderId: String = "",
    val grossAmountEur: Double = 0.0,
    val ownerRevenueEur: Double = 0.0,
    val sellerNetEur: Double = 0.0,
    val status: String = "CONFIRMED",
    val provider: String = "",
    val reference: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ProductReview(
    @DocumentId val id: String = "",
    val productId: String = "",
    val orderId: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val rating: Long = 5L,
    val comment: String = "",
    val verifiedPurchase: Boolean = true,
    val moderationStatus: String = "VISIBLE",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StylePost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val caption: String = "",
    val categoryTag: String = "PARFUMS",
    val productId: String = "",
    val productTitle: String = "",
    val verifiedPurchase: Boolean = false,
    val orderId: String = "",
    val mediaType: String = "PHOTO",
    val mediaUri: String = "",
    val likesCount: Long = 0L,
    val commentsCount: Long = 0L,
    val moderationStatus: String = "VISIBLE",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StyleComment(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DatingProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val age: Long = 25L,
    val country: String = "France",
    val city: String = "",
    val profession: String = "",
    val languages: List<String> = emptyList(),
    val interests: List<String> = emptyList(),
    val relationshipGoal: String = RelationshipGoal.RELATION_SERIEUSE.name,
    val bio: String = "",
    val photoKey: String = "",
    val adultConfirmed: Boolean = true,
    val verificationStatus: String = "PENDING",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DatingRequest(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val receiverId: String = "",
    val receiverName: String = "",
    val participantIds: List<String> = emptyList(),
    val status: String = "PENDING",
    val introMessage: String = "",
    val reportReason: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DatingMessage(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val participantIds: List<String> = emptyList(),
    val text: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FraudReport(
    @DocumentId val id: String = "",
    val reporterId: String = "",
    val targetType: String = "PRODUCT",
    val targetId: String = "",
    val reason: String = "",
    val aiRiskScore: Long = 0L,
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorId: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetType: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
