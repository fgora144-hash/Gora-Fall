const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_buyer_1";
const BOB_UID = "bob_seller_2";
const ADMIN_UID = "admin_owner_1";
const ADMIN_EMAIL = "fgora144@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function nowPast() {
  return new Date(Date.now() - 2000);
}

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("products").where("moderationStatus", "==", "APPROVED").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("orders").where("buyerId", "==", ALICE_UID).get());
  await assertFails(unauth.collection("datingProfiles").where("verificationStatus", "==", "VERIFIED").get());
});

test("User account creation enforces strict ownership and blocks role/status tampering", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@test.com", email_verified: true }).firestore();
  const ts = nowPast();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Diallo",
      country: "France",
      preferredCurrency: "EUR",
      loyaltyPoints: 0,
      loyaltyTier: "BRONZE",
      accountStatus: "ACTIVE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject ghost field injection
  await assertFails(
    aliceDb.collection("users").doc("spoofed_user").set({
      userId: "spoofed_user",
      displayName: "Hacker",
      country: "France",
      preferredCurrency: "EUR",
      loyaltyPoints: 0,
      loyaltyTier: "BRONZE",
      accountStatus: "ACTIVE",
      isAdmin: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user private PII isolation
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("contact").set({
      userId: ALICE_UID,
      email: "alice@test.com",
      phone: "+33600000001",
      shippingAddress: "12 Rue Royale, Paris",
      updatedAt: ts,
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("private").doc("contact").get());
});

test("Seller verification gate prevents unverified seller self-approval and product publishing", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = nowPast();

  // Bob cannot self-verify on creation
  await assertFails(
    bobDb.collection("sellers").doc(BOB_UID).set({
      ownerId: BOB_UID,
      shopName: "Maison Dakar",
      country: "France",
      city: "Paris",
      description: "Haute parfumerie et mode africaine",
      verificationStatus: "VERIFIED",
      verifiedBadgeIssued: true,
      identityDocRef: "SIRET-998877",
      phoneVerified: true,
      originDeclaration: "Origine certifiée Paris/Dakar",
      payoutProvider: "STRIPE_CONNECT",
      subscriptionTier: "STANDARD",
      subscriptionPaidEur: 0,
      rating: 5.0,
      verifiedSalesCount: 0,
      deliveryRatePercent: 100,
      claimsCount: 0,
      fraudRiskScore: 5,
      fraudFlags: [],
      availableBalanceEur: 0,
      pendingPayoutEur: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob creates PENDING shop
  await assertSucceeds(
    bobDb.collection("sellers").doc(BOB_UID).set({
      ownerId: BOB_UID,
      shopName: "Maison Dakar",
      country: "France",
      city: "Paris",
      description: "Haute parfumerie et mode africaine",
      verificationStatus: "PENDING",
      verifiedBadgeIssued: false,
      identityDocRef: "SIRET-998877",
      phoneVerified: true,
      originDeclaration: "Origine certifiée Paris/Dakar",
      payoutProvider: "STRIPE_CONNECT",
      subscriptionTier: "STANDARD",
      subscriptionPaidEur: 0,
      rating: 5.0,
      verifiedSalesCount: 0,
      deliveryRatePercent: 100,
      claimsCount: 0,
      fraudRiskScore: 5,
      fraudFlags: [],
      availableBalanceEur: 0,
      pendingPayoutEur: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unverified Bob cannot publish a product
  await assertFails(
    bobDb.collection("products").doc("prod_1").set({
      sellerId: BOB_UID,
      sellerName: "Maison Dakar",
      sellerCountry: "France",
      sellerVerified: true,
      title: "Oud Royal Diaspora",
      description: "Parfum extrait authentique 100ml",
      category: "PARFUMS",
      priceEur: 100.0,
      stock: 10,
      originCountry: "France",
      brandName: "Maison Dakar",
      authenticityCode: "AUTH-001",
      imageKey: "img_cat_parfum",
      sponsored: false,
      sponsorFeePaidEur: 0,
      moderationStatus: "APPROVED",
      salesCount: 0,
      rating: 5.0,
      reviewCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Spoofed unverified email admin claim fails
  const spoofAdmin = testEnv.authenticatedContext("spoof_uid", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  await assertFails(
    spoofAdmin.collection("sellers").doc(BOB_UID).update({
      verificationStatus: "VERIFIED",
      verifiedBadgeIssued: true,
      updatedAt: nowPast(),
    })
  );

  // Verified Owner Admin approves Bob & issues official badge
  await assertSucceeds(
    adminDb.collection("sellers").doc(BOB_UID).update({
      verificationStatus: "VERIFIED",
      verifiedBadgeIssued: true,
      updatedAt: nowPast(),
    })
  );

  // Now verified Bob can publish product
  await assertSucceeds(
    bobDb.collection("products").doc("prod_1").set({
      sellerId: BOB_UID,
      sellerName: "Maison Dakar",
      sellerCountry: "France",
      sellerVerified: true,
      title: "Oud Royal Diaspora",
      description: "Parfum extrait authentique 100ml",
      category: "PARFUMS",
      priceEur: 100.0,
      stock: 10,
      originCountry: "France",
      brandName: "Maison Dakar",
      authenticityCode: "AUTH-001",
      imageKey: "img_cat_parfum",
      sponsored: false,
      sponsorFeePaidEur: 0,
      moderationStatus: "APPROVED",
      salesCount: 0,
      rating: 5.0,
      reviewCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Orders, Verified Purchase Style Posts, and Dating Isolation enforce strict rules", async () => {
  const ts = nowPast();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("sellers").doc(BOB_UID).set({
      ownerId: BOB_UID,
      shopName: "Maison Dakar",
      country: "France",
      city: "Paris",
      description: "Haute parfumerie",
      verificationStatus: "VERIFIED",
      verifiedBadgeIssued: true,
      identityDocRef: "SIRET-998877",
      phoneVerified: true,
      originDeclaration: "Certifiée",
      payoutProvider: "STRIPE_CONNECT",
      subscriptionTier: "PREMIUM",
      subscriptionPaidEur: 49,
      rating: 4.9,
      verifiedSalesCount: 2,
      deliveryRatePercent: 99,
      claimsCount: 0,
      fraudRiskScore: 0,
      fraudFlags: [],
      availableBalanceEur: 100,
      pendingPayoutEur: 0,
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("products").doc("prod_1").set({
      sellerId: BOB_UID,
      sellerName: "Maison Dakar",
      sellerCountry: "France",
      sellerVerified: true,
      title: "Oud Royal Diaspora",
      description: "Extrait de parfum",
      category: "PARFUMS",
      priceEur: 100,
      stock: 5,
      originCountry: "France",
      brandName: "Maison Dakar",
      authenticityCode: "AUTH-001",
      imageKey: "img_cat_parfum",
      sponsored: false,
      sponsorFeePaidEur: 0,
      moderationStatus: "APPROVED",
      salesCount: 0,
      rating: 5.0,
      reviewCount: 0,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Alice cannot forge a verifiedPurchase StylePost without an order
  await assertFails(
    aliceDb.collection("stylePosts").doc("post_fake").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Mon parfum du jour",
      categoryTag: "PARFUMS",
      productId: "prod_1",
      productTitle: "Oud Royal Diaspora",
      verifiedPurchase: true,
      mediaType: "PHOTO",
      likesCount: 0,
      commentsCount: 0,
      moderationStatus: "VISIBLE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice places confirmed order
  await assertSucceeds(
    aliceDb.collection("orders").doc("ord_1").set({
      buyerId: ALICE_UID,
      buyerName: "Alice",
      sellerId: BOB_UID,
      sellerName: "Maison Dakar",
      productId: "prod_1",
      productTitle: "Oud Royal Diaspora",
      category: "PARFUMS",
      quantity: 1,
      unitPriceEur: 100,
      shippingFeeEur: 12,
      taxEur: 20,
      loyaltyDiscountEur: 0,
      totalEur: 132,
      currency: "EUR",
      commissionRate: 0.15,
      commissionEur: 15,
      sellerNetEur: 85,
      paymentProvider: "STRIPE_CARD",
      paymentStatus: "CONFIRMED",
      paymentReference: "pi_confirmed_12345",
      shippingCountry: "France",
      shippingCity: "Paris",
      estimatedDeliveryDays: 3,
      returnPolicy: "Retour accepté sous 14 jours",
      orderStatus: "PAID",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Now Alice can publish a Verified Purchase StylePost linked to ord_1
  await assertSucceeds(
    aliceDb.collection("stylePosts").doc("post_real").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      caption: "Reçu aujourd'hui, incroyable tenue !",
      categoryTag: "PARFUMS",
      productId: "prod_1",
      productTitle: "Oud Royal Diaspora",
      verifiedPurchase: true,
      orderId: "ord_1",
      mediaType: "PHOTO",
      likesCount: 0,
      commentsCount: 0,
      moderationStatus: "VISIBLE",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Dating profiles reject minors (< 18)
  await assertFails(
    aliceDb.collection("datingProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      age: 17,
      country: "France",
      city: "Paris",
      profession: "Étudiante",
      languages: ["Français"],
      interests: ["Mode"],
      relationshipGoal: "RELATION_SERIEUSE",
      bio: "Profil test mineur refusé",
      adultConfirmed: true,
      verificationStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Valid adult dating profile succeeds
  await assertSucceeds(
    aliceDb.collection("datingProfiles").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice D.",
      age: 29,
      country: "France",
      city: "Paris",
      profession: "Architecte d'intérieur",
      languages: ["Français", "Anglais"],
      interests: ["Art", "Voyages", "Gastronomie"],
      relationshipGoal: "MARIAGE",
      bio: "À la recherche d'une relation sérieuse fondée sur le respect et des projets communs.",
      adultConfirmed: true,
      verificationStatus: "PENDING",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unfiltered datingRequests list query must fail
  await assertFails(aliceDb.collection("datingRequests").get());
  await assertSucceeds(aliceDb.collection("datingRequests").where("participantIds", "array-contains", ALICE_UID).get());
});
