const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_UID = "admin_789";
const ADMIN_EMAIL = "mjd.alhamwi1994@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
}

function validUserPayload(uid, overrides = {}) {
  const now = pastDate(5000);
  return {
    userId: uid,
    fullName: "Alice Roast",
    phone: "+15550101",
    email: "alice@example.com",
    balance: 0,
    outstandingDues: 0,
    accountStatus: "CLEAR",
    totalOrders: 0,
    completedOrders: 0,
    recentOrderIds: [],
    activeDiscountPercent: 0,
    freeDrinkCredits: 0,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validOrderPayload(uid, overrides = {}) {
  const now = pastDate(4000);
  return {
    userId: uid,
    customerName: "Alice Roast",
    customerPhone: "+15550101",
    items: [
      { menuItemId: "item_1", name: "Caramel Latte", unitPrice: 4.5, quantity: 1 },
    ],
    itemsSummary: "1x Caramel Latte",
    subtotal: 4.5,
    discountAmount: 0,
    totalAmount: 4.5,
    note: "Extra hot, oat milk",
    status: "PENDING",
    paymentStatus: "ON_TAB",
    usedFreeDrink: false,
    statusNote: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validMenuItemPayload(overrides = {}) {
  const now = pastDate(4000);
  return {
    name: "Spanish Latte",
    description: "Rich espresso with condensed milk.",
    category: "Espresso",
    price: 5.0,
    imageUrl: "preset:signature",
    available: true,
    featured: true,
    sortOrder: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validLoyaltyPayload(uid, overrides = {}) {
  const now = pastDate(4000);
  return {
    userId: uid,
    stampsCount: 0,
    targetStamps: 10,
    freeDrinksAvailable: 0,
    totalRedeemed: 0,
    couponVisible: true,
    lastStampedOrderId: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validConfigPayload(overrides = {}) {
  return {
    cafeName: "Roast & Order",
    open: true,
    couponFeatureEnabled: true,
    wheelFeatureEnabled: true,
    primaryColorHex: "#4E2A1E",
    accentColorHex: "#D49B35",
    fontStyle: "CLASSIC",
    bannerImageKey: "preset:hero",
    currencyLabel: "$",
    wheelPrizes: [
      { label: "10% Off", type: "DISCOUNT", value: 10, colorHex: "#D49B35" },
      { label: "Free Drink", type: "FREE_DRINK", value: 1, colorHex: "#4E2A1E" },
      { label: "Try Again", type: "TRY_AGAIN", value: 0, colorHex: "#8D6E63" },
    ],
    updatedAt: pastDate(2000),
    ...overrides,
  };
}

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

test("Unauthenticated user: denied private collections and CafeConfig list/writes", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("Users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("Orders").where("userId", "==", ALICE_UID).get());
  await assertFails(unauth.collection("MenuItems").get());
  await assertFails(unauth.collection("LoyaltyCoupons").doc(ALICE_UID).get());
  await assertFails(unauth.collection("CafeConfig").get());
  await assertFails(unauth.collection("CafeConfig").doc("main").set(validConfigPayload()));
  await assertFails(unauth.collection("Notifications").where("recipientId", "==", ALICE_UID).get());
  await assertFails(unauth.collection("CustomerMessages").get());
});

test("Users: owner create, profile update, PII isolation, and anti-debt-wipe", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Owner creates own profile with zeroed financial fields
  await assertSucceeds(aliceDb.collection("Users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  // Reject creating profile with pre-loaded free credits or ghost field
  await assertFails(
    bobDb.collection("Users").doc(BOB_UID).set(validUserPayload(BOB_UID, { freeDrinkCredits: 5 }))
  );
  await assertFails(
    bobDb.collection("Users").doc(BOB_UID).set(validUserPayload(BOB_UID, { isVerified: true }))
  );

  // Reject PII read/write by another user
  await assertFails(bobDb.collection("Users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("Users").get());
  await assertFails(
    bobDb.collection("Users").doc(ALICE_UID).update({ phone: "0000", updatedAt: pastDate(500) })
  );

  // Owner updates own profile contact info and FCM token
  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      fullName: "Alice M.",
      phone: "+15559999",
      fcmToken: "sample_fcm_token_abc123",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bobDb.collection("Users").doc(ALICE_UID).update({
      fcmToken: "hijacked_token",
      updatedAt: pastDate(450),
    })
  );

  // Admin bills dues, customer cannot wipe dues, Admin can settle dues
  await assertSucceeds(
    adminDb.collection("Users").doc(ALICE_UID).update({
      outstandingDues: 12.5,
      accountStatus: "HAS_DUES",
      updatedAt: pastDate(400),
    })
  );
  await assertFails(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      outstandingDues: 0,
      accountStatus: "SETTLED",
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    adminDb.collection("Users").doc(ALICE_UID).update({
      outstandingDues: 0,
      accountStatus: "SETTLED",
      updatedAt: pastDate(200),
    })
  );
});

test("Orders: scoped queries, status transitions, and admin management", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Order creation requires existing Users doc
  await assertFails(aliceDb.collection("Orders").doc("ord_0").set(validOrderPayload(ALICE_UID)));

  await aliceDb.collection("Users").doc(ALICE_UID).set(validUserPayload(ALICE_UID));
  await assertSucceeds(aliceDb.collection("Orders").doc("ord_1").set(validOrderPayload(ALICE_UID)));

  // Reject future timestamp or skipping initial PENDING status
  await assertFails(
    aliceDb.collection("Orders").doc("ord_bad_status").set(
      validOrderPayload(ALICE_UID, { status: "COMPLETED" })
    )
  );
  await assertFails(
    aliceDb.collection("Orders").doc("ord_future").set(
      validOrderPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Customer scoped list query succeeds; unfiltered query fails for non-admin
  await assertSucceeds(aliceDb.collection("Orders").where("userId", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("Orders").get());
  await assertFails(bobDb.collection("Orders").doc("ord_1").get());

  // Admin confirms and updates status + paymentStatus
  await assertSucceeds(adminDb.collection("Orders").get());
  await assertSucceeds(
    adminDb.collection("Orders").doc("ord_1").update({
      status: "CONFIRMED",
      statusNote: "Brewing now",
      updatedAt: pastDate(500),
    })
  );

  // Customer cannot cancel once CONFIRMED
  await assertFails(
    aliceDb.collection("Orders").doc("ord_1").update({
      status: "CANCELLED",
      updatedAt: pastDate(400),
    })
  );

  // Admin completes and marks PAID
  await assertSucceeds(
    adminDb.collection("Orders").doc("ord_1").update({
      status: "COMPLETED",
      paymentStatus: "PAID",
      updatedAt: pastDate(300),
    })
  );
});

test("MenuItems & CafeConfig: catalog readable by signed-in users, writable only by admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof_1", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Spoofed unverified email rejected
  await assertFails(spoofedAdminDb.collection("MenuItems").doc("m1").set(validMenuItemPayload()));
  await assertFails(aliceDb.collection("MenuItems").doc("m1").set(validMenuItemPayload()));
  await assertFails(aliceDb.collection("CafeConfig").doc("main").set(validConfigPayload()));

  // Verified admin creates MenuItem and CafeConfig
  await assertSucceeds(adminDb.collection("MenuItems").doc("m1").set(validMenuItemPayload()));
  await assertSucceeds(adminDb.collection("CafeConfig").doc("main").set(validConfigPayload()));

  // Verified admin can update customizable working hours, closed message, and visibility toggles
  await assertSucceeds(
    adminDb.collection("CafeConfig").doc("main").update({
      open: false,
      statusNoticeVisible: false,
      workingHoursVisible: true,
      workingHoursText: "يومياً 8:00 ص - 10:00 م",
      closedStatusMessage: "نستأنف استقبال الطلبات غداً صباحاً.",
      updatedAt: pastDate(1000),
    })
  );

  // Oversized workingHoursText or non-boolean statusNoticeVisible rejected
  await assertFails(
    adminDb.collection("CafeConfig").doc("main").update({
      workingHoursText: "a".repeat(121),
      updatedAt: pastDate(800),
    })
  );
  await assertFails(
    adminDb.collection("CafeConfig").doc("main").update({
      statusNoticeVisible: "true",
      updatedAt: pastDate(700),
    })
  );

  // Signed-in customer reads menu and config
  await assertSucceeds(aliceDb.collection("MenuItems").get());
  await assertSucceeds(aliceDb.collection("CafeConfig").doc("main").get());
});

test("LoyaltyCoupons: customer cannot self-stamp; admin grants stamps; customer redeems earned drink", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("LoyaltyCoupons").doc(ALICE_UID).set(validLoyaltyPayload(ALICE_UID))
  );

  // Customer cannot award themselves stamps
  await assertFails(
    aliceDb.collection("LoyaltyCoupons").doc(ALICE_UID).update({
      stampsCount: 10,
      freeDrinksAvailable: 1,
      updatedAt: pastDate(500),
    })
  );

  // Admin awards 10th stamp -> 1 free drink
  await assertSucceeds(
    adminDb.collection("LoyaltyCoupons").doc(ALICE_UID).update({
      stampsCount: 0,
      freeDrinksAvailable: 1,
      lastStampedOrderId: "ord_10",
      updatedAt: pastDate(400),
    })
  );

  // Customer redeems the earned free drink
  await assertSucceeds(
    aliceDb.collection("LoyaltyCoupons").doc(ALICE_UID).update({
      freeDrinksAvailable: 0,
      totalRedeemed: 1,
      updatedAt: pastDate(300),
    })
  );
});

test("Notifications: customer notifies ADMIN on NEW_ORDER; admin sends custom & status alerts", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Customer can create NEW_ORDER notification for ADMIN
  await assertSucceeds(
    aliceDb.collection("Notifications").doc("n1").set({
      recipientId: "ADMIN",
      title: "New Order",
      body: "Alice ordered 1x Caramel Latte",
      type: "NEW_ORDER",
      orderId: "ord_1",
      read: false,
      createdAt: pastDate(1000),
    })
  );

  // Customer cannot broadcast to ALL
  await assertFails(
    aliceDb.collection("Notifications").doc("n_bad").set({
      recipientId: "ALL",
      title: "Fake Promo",
      body: "Free everything",
      type: "ADMIN_BROADCAST",
      orderId: "",
      read: false,
      createdAt: pastDate(1000),
    })
  );

  // Admin sends ORDER_STATUS alert and reads ADMIN notifications
  await assertSucceeds(adminDb.collection("Notifications").where("recipientId", "==", "ADMIN").get());
  await assertSucceeds(
    adminDb.collection("Notifications").doc("n2").set({
      recipientId: ALICE_UID,
      title: "Order Confirmed",
      body: "Your Caramel Latte is being prepared!",
      type: "ORDER_STATUS",
      orderId: "ord_1",
      read: false,
      createdAt: pastDate(800),
    })
  );

  // Customer reads their own notifications and marks read
  await assertSucceeds(
    aliceDb.collection("Notifications").where("recipientId", "==", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb.collection("Notifications").doc("n2").update({ read: true })
  );
});

test("Users & Orders: mandatory shopName/floor updates and 24h spin cooldown", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).set(
      validUserPayload(ALICE_UID, { shopName: "متجر النور", floor: "الطابق الثاني" })
    )
  );

  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      fullName: "أحمد العلي",
      phone: "+963944112233",
      shopName: "محل الشام",
      floor: "الطابق الأول",
      updatedAt: pastDate(500),
    })
  );

  await assertSucceeds(
    aliceDb.collection("Orders").doc("ord_shop_1").set(
      validOrderPayload(ALICE_UID, {
        shopName: "محل الشام",
        floor: "الطابق الأول",
      })
    )
  );

  // First spin succeeds
  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      lastSpinAt: pastDate(1000),
      discountGrantedAt: pastDate(1000),
      activeDiscountPercent: 15,
      updatedAt: pastDate(400),
    })
  );

  // Second spin within 24 hours is denied
  await assertFails(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      lastSpinAt: pastDate(200),
      discountGrantedAt: pastDate(200),
      activeDiscountPercent: 25,
      updatedAt: pastDate(200),
    })
  );

  // Admin backdates lastSpinAt to 25 hours ago -> customer can spin again
  const twentyFiveHoursAgo = new Date(Date.now() - 25 * 60 * 60 * 1000);
  await assertSucceeds(
    adminDb.collection("Users").doc(ALICE_UID).update({
      lastSpinAt: twentyFiveHoursAgo,
      updatedAt: pastDate(150),
    })
  );
  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      lastSpinAt: pastDate(100),
      discountGrantedAt: pastDate(100),
      activeDiscountPercent: 20,
      updatedAt: pastDate(100),
    })
  );

  // Even if admin granted >50% promo discount earlier, subsequent spin after 24h keeping activeDiscountPercent unchanged succeeds
  await assertSucceeds(
    adminDb.collection("Users").doc(ALICE_UID).update({
      activeDiscountPercent: 60,
      lastSpinAt: new Date(Date.now() - 25 * 60 * 60 * 1000),
      spinCount: 2,
      updatedAt: pastDate(90),
    })
  );
  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      lastSpinAt: pastDate(50),
      spinCount: 3,
      activeDiscountPercent: 60,
      updatedAt: pastDate(50),
    })
  );
});

test("Profile avatar, Forest/Sage theme + promoAds config, cancellation ADMIN alert, and notification delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await aliceDb.collection("Users").doc(ALICE_UID).set(validUserPayload(ALICE_UID));

  // Owner updates personal avatar photo
  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      avatarImageUrl: "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQAAAQABAAD/",
      updatedAt: pastDate(400),
    })
  );

  // Admin saves Forest & Sage theme colors + wide promo banner ads
  await assertSucceeds(
    adminDb.collection("CafeConfig").doc("main").set(
      validConfigPayload({
        primaryColorHex: "#0F2A1D",
        accentColorHex: "#375534",
        backgroundColorHex: "#E3EED4",
        promoAds: [
          {
            id: "promo_1",
            title: "عرض الصباح",
            subtitle: "سبانيش لاتيه بارد",
            discountBadge: "حسم 25%",
            imageUrl: "preset:signature",
            active: true,
          },
        ],
        menuCategories: [
          {
            id: "cat_custom_1",
            name: "قهوة عربية",
            active: true,
            customizationMode: "DRINK",
            sortOrder: 1,
          },
          {
            id: "cat_custom_2",
            name: "حلويات",
            active: false,
            customizationMode: "PASTRY",
            sortOrder: 2,
          },
        ],
      })
    )
  );

  // Customer cancels pending order and notifies ADMIN with ORDER_STATUS + orderId
  await assertSucceeds(aliceDb.collection("Orders").doc("ord_cancel").set(validOrderPayload(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("Orders").doc("ord_cancel").update({
      status: "CANCELLED",
      updatedAt: pastDate(300),
    })
  );
  await assertSucceeds(
    aliceDb.collection("Notifications").doc("n_cancel_admin").set({
      recipientId: "ADMIN",
      title: "ألغى زبون طلبه",
      body: "تم إلغاء 1× لاتيه",
      type: "ORDER_STATUS",
      orderId: "ord_cancel",
      read: false,
      createdAt: pastDate(250),
    })
  );
  // Customer cannot send ORDER_STATUS to ADMIN without a valid orderId
  await assertFails(
    aliceDb.collection("Notifications").doc("n_cancel_bad").set({
      recipientId: "ADMIN",
      title: "تنبيه وهمي",
      body: "بدون معرف طلب",
      type: "ORDER_STATUS",
      orderId: "",
      read: false,
      createdAt: pastDate(250),
    })
  );

  // Customers cannot delete notifications manually (24h auto-expiry); admin can delete notifications
  await adminDb.collection("Notifications").doc("n_alice").set({
    recipientId: ALICE_UID,
    title: "تم التسليم",
    body: "طلبك جاهز",
    type: "ORDER_STATUS",
    orderId: "ord_1",
    read: false,
    createdAt: pastDate(200),
  });
  await assertFails(bobDb.collection("Notifications").doc("n_alice").delete());
  await assertFails(aliceDb.collection("Notifications").doc("n_alice").delete());
  await assertSucceeds(adminDb.collection("Notifications").doc("n_cancel_admin").delete());

  // Customer placing order updates order tracking refs without altering dues/totalOrders
  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      recentOrderIds: ["ord_cancel"],
      lastOrderId: "ord_cancel",
      lastOrderStatus: "PENDING",
      updatedAt: pastDate(150),
    })
  );
  await assertFails(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      outstandingDues: 50,
      totalOrders: 1,
      recentOrderIds: ["ord_cancel"],
      lastOrderId: "ord_cancel",
      lastOrderStatus: "PENDING",
      updatedAt: pastDate(120),
    })
  );

  // Admin can create, update, and delete a customer profile & coupon
  await assertSucceeds(
    adminDb.collection("Users").doc("manual_cust_1").set(
      validUserPayload("manual_cust_1", {
        fullName: "زبون جديد",
        phone: "+963933000111",
        shopName: "متجر الياسمين",
        floor: "الأول",
        outstandingDues: 150,
        accountStatus: "HAS_DUES",
      })
    )
  );
  await assertSucceeds(
    adminDb.collection("LoyaltyCoupons").doc("manual_cust_1").set(validLoyaltyPayload("manual_cust_1"))
  );
  await assertSucceeds(
    adminDb.collection("Users").doc("manual_cust_1").update({
      fullName: "زبون محدث",
      outstandingDues: 0,
      accountStatus: "SETTLED",
      updatedAt: pastDate(100),
    })
  );
  await assertSucceeds(adminDb.collection("Users").doc("manual_cust_1").delete());
  await assertSucceeds(adminDb.collection("LoyaltyCoupons").doc("manual_cust_1").delete());
});

test("AdminEmails: primary admin adds/removes additional verified admin with full permissions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, {
    email: "alice@example.com",
    email_verified: true,
  }).firestore();
  const secondAdminEmail = "co.admin@example.com";
  const secondAdminDb = testEnv.authenticatedContext("second_admin_uid", {
    email: "Co.Admin@Example.com",
    email_verified: true,
  }).firestore();
  const primaryAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Customer cannot add themselves as admin
  await assertFails(
    aliceDb.collection("AdminEmails").doc("alice@example.com").set({
      email: "alice@example.com",
      addedByUid: ALICE_UID,
      addedByEmail: "alice@example.com",
      createdAt: pastDate(1000),
    })
  );

  // Primary admin adds co-admin email (lowercase doc ID)
  await assertSucceeds(
    primaryAdminDb.collection("AdminEmails").doc(secondAdminEmail).set({
      email: secondAdminEmail,
      addedByUid: ADMIN_UID,
      addedByEmail: ADMIN_EMAIL,
      createdAt: pastDate(900),
    })
  );

  // Co-admin can read own AdminEmails doc (case-insensitive token check) and manage CafeConfig & MenuItems
  await assertSucceeds(secondAdminDb.collection("AdminEmails").doc(secondAdminEmail).get());
  await assertSucceeds(secondAdminDb.collection("CafeConfig").doc("main").set(validConfigPayload()));
  await assertSucceeds(secondAdminDb.collection("MenuItems").doc("m_admin2").set(validMenuItemPayload()));

  // Non-admin cannot read another user's AdminEmails doc
  await assertFails(aliceDb.collection("AdminEmails").doc(secondAdminEmail).get());
  await assertFails(aliceDb.collection("AdminEmails").get());

  // Primary admin email cannot be deleted; added co-admin can be removed
  await assertFails(primaryAdminDb.collection("AdminEmails").doc(ADMIN_EMAIL).delete());
  await assertSucceeds(primaryAdminDb.collection("AdminEmails").doc(secondAdminEmail).delete());

  // Removed co-admin immediately loses admin permissions
  await assertFails(secondAdminDb.collection("CafeConfig").doc("main").set(validConfigPayload()));
});

test("ReferralCodes & ReferralClaims: unique code redemption rewards referrer atomically", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await adminDb.collection("CafeConfig").doc("main").set(
    validConfigPayload({
      referralEnabled: true,
      referralRewardType: "FREE_DRINK",
      referralDiscountPercent: 15,
    })
  );

  await aliceDb.collection("Users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, { referralCode: "RO-ALICE1" }));
  await aliceDb.collection("ReferralCodes").doc("RO-ALICE1").set({
    code: "RO-ALICE1",
    ownerUserId: ALICE_UID,
    createdAt: pastDate(3000),
  });
  await bobDb.collection("Users").doc(BOB_UID).set(validUserPayload(BOB_UID, { referralCode: "RO-BOB002" }));
  await bobDb.collection("ReferralCodes").doc("RO-BOB002").set({
    code: "RO-BOB002",
    ownerUserId: BOB_UID,
    createdAt: pastDate(3000),
  });

  // Cannot overwrite existing referralCode once assigned
  await assertFails(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      referralCode: "RO-OTHER",
      updatedAt: pastDate(1000),
    })
  );

  // Self-referral fails
  const selfBatch = aliceDb.batch();
  selfBatch.set(aliceDb.collection("ReferralClaims").doc(ALICE_UID), {
    claimerUserId: ALICE_UID,
    referrerUserId: ALICE_UID,
    code: "RO-ALICE1",
    rewardType: "FREE_DRINK",
    discountPercent: 15,
    createdAt: pastDate(500),
  });
  await assertFails(selfBatch.commit());

  // Bob redeems Alice's code atomically (FREE_DRINK configured)
  const bobBatch = bobDb.batch();
  bobBatch.set(bobDb.collection("ReferralClaims").doc(BOB_UID), {
    claimerUserId: BOB_UID,
    referrerUserId: ALICE_UID,
    code: "RO-ALICE1",
    rewardType: "FREE_DRINK",
    discountPercent: 15,
    createdAt: pastDate(400),
  });
  bobBatch.update(bobDb.collection("Users").doc(BOB_UID), {
    referredByCode: "RO-ALICE1",
    referredByUserId: ALICE_UID,
    updatedAt: pastDate(400),
  });
  bobBatch.update(bobDb.collection("Users").doc(ALICE_UID), {
    freeDrinkCredits: 1,
    updatedAt: pastDate(400),
  });
  bobBatch.set(bobDb.collection("Notifications").doc("ref_notif_1"), {
    recipientId: ALICE_UID,
    title: "مكافأة إحالة جديدة",
    body: "حصلت على مشروب مجاني",
    type: "LOYALTY_REWARD",
    orderId: "",
    read: false,
    createdAt: pastDate(400),
  });
  await assertSucceeds(bobBatch.commit());

  // Second claim by Bob is rejected
  const dupBatch = bobDb.batch();
  dupBatch.set(bobDb.collection("ReferralClaims").doc(BOB_UID), {
    claimerUserId: BOB_UID,
    referrerUserId: ALICE_UID,
    code: "RO-ALICE1",
    rewardType: "FREE_DRINK",
    discountPercent: 15,
    createdAt: pastDate(300),
  });
  await assertFails(dupBatch.commit());

  // Switch CafeConfig to DISCOUNT (20%) and have Charlie redeem Bob's code
  await adminDb.collection("CafeConfig").doc("main").update({
    referralRewardType: "DISCOUNT",
    referralDiscountPercent: 20,
    updatedAt: pastDate(250),
  });
  const charlieDb = testEnv.authenticatedContext("charlie_999").firestore();
  await charlieDb.collection("Users").doc("charlie_999").set(validUserPayload("charlie_999", { referralCode: "RO-CHAR9" }));
  const charlieBatch = charlieDb.batch();
  charlieBatch.set(charlieDb.collection("ReferralClaims").doc("charlie_999"), {
    claimerUserId: "charlie_999",
    referrerUserId: BOB_UID,
    code: "RO-BOB002",
    rewardType: "DISCOUNT",
    discountPercent: 20,
    createdAt: pastDate(200),
  });
  charlieBatch.update(charlieDb.collection("Users").doc("charlie_999"), {
    referredByCode: "RO-BOB002",
    referredByUserId: BOB_UID,
    updatedAt: pastDate(200),
  });
  charlieBatch.update(charlieDb.collection("Users").doc(BOB_UID), {
    referralDiscountPercent: 20,
    updatedAt: pastDate(200),
  });
  await assertSucceeds(charlieBatch.commit());
});

test("Referral discount and spin wheel discount coexist independently on referrer", async () => {
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieUid = "charlie_coexist_1";
  const charlieDb = testEnv.authenticatedContext(charlieUid).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(adminDb.collection("CafeConfig").doc("main").set(validConfigPayload({
    referralEnabled: true,
    referralRewardType: "DISCOUNT",
    referralDiscountPercent: 20,
  })));
  await assertSucceeds(bobDb.collection("Users").doc(BOB_UID).set(validUserPayload(BOB_UID, {
    referralCode: "RO-BOB002",
  })));
  await assertSucceeds(bobDb.collection("ReferralCodes").doc("RO-BOB002").set({
    code: "RO-BOB002",
    ownerUserId: BOB_UID,
    createdAt: pastDate(2000),
  }));
  await assertSucceeds(charlieDb.collection("Users").doc(charlieUid).set(validUserPayload(charlieUid)));

  // Bob wins 10% spin wheel discount first
  await assertSucceeds(bobDb.collection("Users").doc(BOB_UID).update({
    lastSpinAt: pastDate(1000),
    spinCount: 1,
    activeDiscountPercent: 10,
    discountGrantedAt: pastDate(1000),
    updatedAt: pastDate(1000),
  }));

  // Charlie redeems Bob's referral code (20% referral discount)
  const batch = charlieDb.batch();
  batch.set(charlieDb.collection("ReferralClaims").doc(charlieUid), {
    claimerUserId: charlieUid,
    referrerUserId: BOB_UID,
    code: "RO-BOB002",
    rewardType: "DISCOUNT",
    discountPercent: 20,
    createdAt: pastDate(500),
  });
  batch.update(charlieDb.collection("Users").doc(charlieUid), {
    referredByCode: "RO-BOB002",
    referredByUserId: BOB_UID,
    updatedAt: pastDate(500),
  });
  batch.update(charlieDb.collection("Users").doc(BOB_UID), {
    referralDiscountPercent: 20,
    updatedAt: pastDate(500),
  });
  await assertSucceeds(batch.commit());

  const bobDoc = await bobDb.collection("Users").doc(BOB_UID).get();
  if (bobDoc.data().activeDiscountPercent !== 10 || bobDoc.data().referralDiscountPercent !== 20) {
    throw new Error(`Expected activeDiscountPercent=10 and referralDiscountPercent=20, got ${JSON.stringify(bobDoc.data())}`);
  }

  // Attempting to overwrite activeDiscountPercent via referral batch fails
  const frankUid = "frank_coexist_2";
  const frankDb = testEnv.authenticatedContext(frankUid).firestore();
  await assertSucceeds(frankDb.collection("Users").doc(frankUid).set(validUserPayload(frankUid)));
  const badBatch = frankDb.batch();
  badBatch.set(frankDb.collection("ReferralClaims").doc(frankUid), {
    claimerUserId: frankUid,
    referrerUserId: BOB_UID,
    code: "RO-BOB002",
    rewardType: "DISCOUNT",
    discountPercent: 20,
    createdAt: pastDate(200),
  });
  badBatch.update(frankDb.collection("Users").doc(BOB_UID), {
    activeDiscountPercent: 20,
    discountGrantedAt: pastDate(200),
    updatedAt: pastDate(200),
  });
  await assertFails(badBatch.commit());
});

test("CustomerMessages: readByCustomer tracks unread replies and clears only by owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    aliceDb.collection("CustomerMessages").doc("msg_1").set({
      userId: ALICE_UID,
      customerName: "Alice Roast",
      text: "هل يوجد حليب شوفان؟",
      adminReply: "",
      readByAdmin: false,
      readByCustomer: true,
      createdAt: pastDate(1000),
    })
  );

  // Admin replies and marks unread for customer
  await assertSucceeds(
    adminDb.collection("CustomerMessages").doc("msg_1").update({
      adminReply: "نعم متوفر",
      readByAdmin: true,
      readByCustomer: false,
      repliedAt: pastDate(800),
    })
  );

  // Bob cannot mark Alice's reply read
  await assertFails(
    bobDb.collection("CustomerMessages").doc("msg_1").update({ readByCustomer: true })
  );

  // Alice cannot forge adminReply, only clear readByCustomer = true
  await assertFails(
    aliceDb.collection("CustomerMessages").doc("msg_1").update({ adminReply: "خصم 90%" })
  );
  await assertSucceeds(
    aliceDb.collection("CustomerMessages").doc("msg_1").update({ readByCustomer: true })
  );
});

test("Referral linking: invitee links referral code prior to order, reward activates upon order", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const daveUid = "dave_user_101";
  const daveDb = testEnv.authenticatedContext(daveUid).firestore();

  // Alice has a referral code
  await aliceDb.collection("Users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, { referralCode: "RO-ALICE99" }));
  await aliceDb.collection("ReferralCodes").doc("RO-ALICE99").set({
    code: "RO-ALICE99",
    ownerUserId: ALICE_UID,
    createdAt: pastDate(2000),
  });

  // Dave creates user profile
  await daveDb.collection("Users").doc(daveUid).set(validUserPayload(daveUid));

  // Dave links Alice's code without placing an order yet (no claim created, Alice not yet rewarded)
  await assertSucceeds(
    daveDb.collection("Users").doc(daveUid).update({
      referredByCode: "RO-ALICE99",
      referredByUserId: ALICE_UID,
      updatedAt: pastDate(100),
    })
  );

  // Self-referral linking fails
  const eveUid = "eve_user_102";
  const eveDb = testEnv.authenticatedContext(eveUid).firestore();
  await eveDb.collection("Users").doc(eveUid).set(validUserPayload(eveUid, { referralCode: "RO-EVE102" }));
  await eveDb.collection("ReferralCodes").doc("RO-EVE102").set({
    code: "RO-EVE102",
    ownerUserId: eveUid,
    createdAt: pastDate(2000),
  });
  await assertFails(
    eveDb.collection("Users").doc(eveUid).update({
      referredByCode: "RO-EVE102",
      referredByUserId: eveUid,
      updatedAt: pastDate(100),
    })
  );
});

test("Stress test: 60 concurrent customer accounts, 120 concurrent orders, referrals, and bounded admin queries", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(adminDb.collection("CafeConfig").doc("main").set(validConfigPayload()));

  // 1. Concurrently create 60 customer accounts, referral codes, and loyalty coupons
  const CUSTOMER_COUNT = 60;
  const customerContexts = [];
  for (let i = 0; i < CUSTOMER_COUNT; i++) {
    const uid = `stress_user_${i}`;
    customerContexts.push({
      uid,
      code: `RO-STR${String(i).padStart(4, "0")}`,
      db: testEnv.authenticatedContext(uid).firestore(),
    });
  }

  await Promise.all(
    customerContexts.map(async ({ uid, code, db }, i) => {
      await assertSucceeds(
        db.collection("Users").doc(uid).set(validUserPayload(uid, {
          fullName: `Stress Customer ${i}`,
          referralCode: code,
        }))
      );
      await assertSucceeds(
        db.collection("ReferralCodes").doc(code).set({
          code,
          ownerUserId: uid,
          createdAt: pastDate(1500),
        })
      );
      await assertSucceeds(
        db.collection("LoyaltyCoupons").doc(uid).set(validLoyaltyPayload(uid))
      );
    })
  );

  // 2. Place 120 concurrent orders (2 orders per customer) + 120 admin notifications
  const ORDERS_PER_CUSTOMER = 2;
  const orderIds = [];
  await Promise.all(
    customerContexts.flatMap(({ uid, db }, i) =>
      Array.from({ length: ORDERS_PER_CUSTOMER }, async (_, j) => {
        const orderId = `stress_ord_${i}_${j}`;
        orderIds.push({ orderId, uid });
        await assertSucceeds(
          db.collection("Orders").doc(orderId).set(
            validOrderPayload(uid, {
              customerName: `Stress Customer ${i}`,
              totalAmount: 100 + j * 25,
              subtotal: 100 + j * 25,
            })
          )
        );
        await assertSucceeds(
          db.collection("Notifications").doc(`notif_${orderId}`).set({
            recipientId: "ADMIN",
            title: `طلب جديد ${orderId}`,
            body: "1× Caramel Latte",
            type: "NEW_ORDER",
            orderId,
            read: false,
            createdAt: pastDate(1000),
          })
        );
      })
    )
  );

  // 3. Concurrently cancel half of order #0s by customers, and complete remaining orders by admin
  await Promise.all(
    customerContexts.map(async ({ uid, db }, i) => {
      if (i % 2 === 0) {
        const cancelId = `stress_ord_${i}_0`;
        await assertSucceeds(
          db.collection("Orders").doc(cancelId).update({
            status: "CANCELLED",
            updatedAt: pastDate(500),
          })
        );
      } else {
        const completeId = `stress_ord_${i}_0`;
        await assertSucceeds(
          adminDb.collection("Orders").doc(completeId).update({
            status: "COMPLETED",
            paymentStatus: "ON_TAB",
            statusNote: "Delivered",
            updatedAt: pastDate(500),
          })
        );
      }
    })
  );

  // 4. Verify bounded admin queries succeed cleanly and return expected counts
  const ordersSnap = await assertSucceeds(
    adminDb.collection("Orders").orderBy("createdAt", "desc").limit(500).get()
  );
  const usersSnap = await assertSucceeds(
    adminDb.collection("Users").orderBy("updatedAt", "desc").limit(500).get()
  );
  if (ordersSnap.size !== CUSTOMER_COUNT * ORDERS_PER_CUSTOMER) {
    throw new Error(`Expected ${CUSTOMER_COUNT * ORDERS_PER_CUSTOMER} orders, got ${ordersSnap.size}`);
  }
  if (usersSnap.size !== CUSTOMER_COUNT) {
    throw new Error(`Expected ${CUSTOMER_COUNT} users, got ${usersSnap.size}`);
  }
});

test("Spin wheel cadence: FREE_DRINK credit blocked before 10th spin and permitted from 10th spin onward", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(aliceDb.collection("Users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  // Spin #1 cannot claim FREE_DRINK
  await assertFails(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      lastSpinAt: pastDate(1000),
      spinCount: 1,
      lastFreeDrinkSpinCount: 1,
      freeDrinkCredits: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Spin #1 with discount succeeds and increments spinCount
  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      lastSpinAt: pastDate(1000),
      spinCount: 1,
      activeDiscountPercent: 10,
      discountGrantedAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );

  // Admin advances Alice to 9 spins (25h cooldown cleared)
  const twentyFiveHoursAgo = new Date(Date.now() - 25 * 60 * 60 * 1000);
  await assertSucceeds(
    adminDb.collection("Users").doc(ALICE_UID).update({
      spinCount: 9,
      lastFreeDrinkSpinCount: 0,
      lastSpinAt: twentyFiveHoursAgo,
      updatedAt: pastDate(500),
    })
  );

  // 10th spin claims FREE_DRINK and resets lastFreeDrinkSpinCount = 10
  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      lastSpinAt: pastDate(200),
      spinCount: 10,
      lastFreeDrinkSpinCount: 10,
      freeDrinkCredits: 1,
      updatedAt: pastDate(200),
    })
  );

  // Admin clears 24h cooldown; 11th spin cannot claim another FREE_DRINK yet
  await assertSucceeds(
    adminDb.collection("Users").doc(ALICE_UID).update({
      lastSpinAt: twentyFiveHoursAgo,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      lastSpinAt: pastDate(50),
      spinCount: 11,
      lastFreeDrinkSpinCount: 11,
      freeDrinkCredits: 2,
      updatedAt: pastDate(50),
    })
  );
});

test("Existing user doc with null optional fields permits referralCode backfill and spin updates", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("Users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "زبون المقهى",
      phone: "",
      shopName: null,
      floor: null,
      email: "keko543215@gmail.com",
      avatarImageUrl: null,
      fcmToken: null,
      balance: 0,
      outstandingDues: 0,
      accountStatus: "CLEAR",
      totalOrders: 0,
      completedOrders: 0,
      recentOrderIds: [],
      lastOrderId: null,
      lastOrderStatus: null,
      lastSpinAt: null,
      spinCount: 0,
      lastFreeDrinkSpinCount: 0,
      discountGrantedAt: null,
      activeDiscountPercent: 0,
      referralDiscountPercent: 0,
      freeDrinkCredits: 0,
      referralCode: null,
      referredByCode: null,
      referredByUserId: null,
      customFieldValues: null,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      referralCode: "RO-TEST99",
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      lastSpinAt: pastDate(500),
      spinCount: 1,
      activeDiscountPercent: 15,
      discountGrantedAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );
});

test("Orders accept discount tracking fields and admin cancellation restores user rewards and marks rewardsRestoredOnCancel", async () => {
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const discountGranted = pastDate(3600000); // 1 hour ago

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("Users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      fullName: "زبون المقهى",
      phone: "0999888777",
      shopName: "متجر النور",
      floor: "2",
      email: "alice@example.com",
      avatarImageUrl: "",
      fcmToken: "",
      balance: 0,
      outstandingDues: 0,
      accountStatus: "CLEAR",
      totalOrders: 0,
      completedOrders: 0,
      recentOrderIds: [],
      lastOrderId: "",
      lastOrderStatus: "",
      lastSpinAt: discountGranted,
      spinCount: 1,
      lastFreeDrinkSpinCount: 0,
      discountGrantedAt: discountGranted,
      activeDiscountPercent: 20,
      referralDiscountPercent: 10,
      freeDrinkCredits: 1,
      referralCode: "RO-ORDER1",
      referredByCode: "",
      referredByUserId: "",
      customFieldValues: {},
      createdAt: pastDate(10000),
      updatedAt: pastDate(5000),
    });
  });

  // Customer places order consuming wheel + referral discounts and records tracking fields
  await assertSucceeds(
    aliceDb.collection("Orders").doc("order_discount_restore_1").set({
      userId: ALICE_UID,
      customerName: "أحمد",
      customerPhone: "0999888777",
      shopName: "متجر النور",
      floor: "2",
      items: [{ menuItemId: "m1", name: "لاتيه", unitPrice: 100, quantity: 1 }],
      itemsSummary: "1× لاتيه",
      subtotal: 100,
      discountAmount: 30,
      totalAmount: 70,
      note: "",
      status: "PENDING",
      paymentStatus: "ON_TAB",
      usedFreeDrink: false,
      statusNote: "",
      appliedWheelDiscountPercent: 20,
      appliedWheelDiscountGrantedAt: discountGranted,
      appliedReferralDiscountPercent: 10,
      usedWheelFreeDrink: false,
      usedLoyaltyFreeDrink: false,
      rewardsRestoredOnCancel: false,
      createdAt: pastDate(200),
      updatedAt: pastDate(200),
    })
  );

  // Customer cannot pre-set rewardsRestoredOnCancel = true on creation
  await assertFails(
    aliceDb.collection("Orders").doc("order_discount_bad").set({
      userId: ALICE_UID,
      customerName: "أحمد",
      customerPhone: "0999888777",
      shopName: "متجر النور",
      floor: "2",
      items: [{ menuItemId: "m1", name: "لاتيه", unitPrice: 100, quantity: 1 }],
      itemsSummary: "1× لاتيه",
      subtotal: 100,
      discountAmount: 20,
      totalAmount: 80,
      note: "",
      status: "PENDING",
      paymentStatus: "ON_TAB",
      usedFreeDrink: false,
      statusNote: "",
      appliedWheelDiscountPercent: 20,
      rewardsRestoredOnCancel: true,
      createdAt: pastDate(150),
      updatedAt: pastDate(150),
    })
  );

  // Admin cancels order and marks rewardsRestoredOnCancel = true, then restores customer rewards
  await assertSucceeds(
    adminDb.collection("Orders").doc("order_discount_restore_1").update({
      status: "CANCELLED",
      statusNote: "إلغاء إداري",
      rewardsRestoredOnCancel: true,
      updatedAt: pastDate(50),
    })
  );
  await assertSucceeds(
    adminDb.collection("Users").doc(ALICE_UID).update({
      activeDiscountPercent: 20,
      discountGrantedAt: discountGranted,
      referralDiscountPercent: 10,
      lastOrderStatus: "CANCELLED",
      updatedAt: pastDate(50),
    })
  );
});

test("Customer cancelling PENDING order atomically restores consumed discounts & free drinks within rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const discountGranted = pastDate(3600000); // 1 hour ago

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("Users").doc(ALICE_UID).set(
      validUserPayload(ALICE_UID, {
        activeDiscountPercent: 0,
        referralDiscountPercent: 0,
        freeDrinkCredits: 0,
      })
    );
    await db.collection("LoyaltyCoupons").doc(ALICE_UID).set(
      validLoyaltyPayload(ALICE_UID, {
        stampsCount: 10,
        freeDrinksAvailable: 0,
        totalRedeemed: 1,
      })
    );
    await db.collection("Orders").doc("ord_cust_restore_1").set({
      userId: ALICE_UID,
      customerName: "Alice Roast",
      customerPhone: "+15550101",
      shopName: "متجر النور",
      floor: "1",
      items: [{ menuItemId: "m1", name: "سبانيش لاتيه (دبل)", unitPrice: 360, quantity: 1 }],
      itemsSummary: "1× سبانيش لاتيه (دبل)",
      subtotal: 360,
      discountAmount: 108,
      totalAmount: 252,
      note: "سكر وسط",
      status: "PENDING",
      paymentStatus: "ON_TAB",
      usedFreeDrink: true,
      statusNote: "",
      appliedWheelDiscountPercent: 20,
      appliedWheelDiscountGrantedAt: discountGranted,
      appliedReferralDiscountPercent: 10,
      usedWheelFreeDrink: true,
      usedLoyaltyFreeDrink: true,
      rewardsRestoredOnCancel: false,
      createdAt: pastDate(2000),
      updatedAt: pastDate(2000),
    });
  });

  // Forgery: customer cannot restore rewards with a fake timestamp or unconsumed higher discount
  const forgedBatch = aliceDb.batch();
  forgedBatch.update(aliceDb.collection("Orders").doc("ord_cust_restore_1"), {
    status: "CANCELLED",
    rewardsRestoredOnCancel: true,
    updatedAt: pastDate(200),
  });
  forgedBatch.update(aliceDb.collection("Users").doc(ALICE_UID), {
    lastOrderId: "ord_cust_restore_1",
    lastOrderStatus: "CANCELLED",
    activeDiscountPercent: 50, // forged higher than 20
    discountGrantedAt: pastDate(100), // forged newer timestamp
    updatedAt: pastDate(200),
  });
  await assertFails(forgedBatch.commit());

  // Valid atomic customer cancel batch restores wheel discount (preserving original grantedAt), referral discount, wheel free drink, and loyalty coupon
  const validBatch = aliceDb.batch();
  validBatch.update(aliceDb.collection("Orders").doc("ord_cust_restore_1"), {
    status: "CANCELLED",
    rewardsRestoredOnCancel: true,
    updatedAt: pastDate(150),
  });
  validBatch.update(aliceDb.collection("Users").doc(ALICE_UID), {
    lastOrderId: "ord_cust_restore_1",
    lastOrderStatus: "CANCELLED",
    activeDiscountPercent: 20,
    discountGrantedAt: discountGranted,
    referralDiscountPercent: 10,
    freeDrinkCredits: 1,
    updatedAt: pastDate(150),
  });
  validBatch.update(aliceDb.collection("LoyaltyCoupons").doc(ALICE_UID), {
    freeDrinksAvailable: 1,
    totalRedeemed: 0,
    updatedAt: pastDate(150),
  });
  await assertSucceeds(validBatch.commit());

  // Customer creates own LOYALTY_REWARD notification tied to the restored cancelled order
  await assertSucceeds(
    aliceDb.collection("Notifications").doc("n_cust_restore_1").set({
      recipientId: ALICE_UID,
      title: "تمت إعادة مكافأتك بعد إلغاء الطلب",
      body: "تمت إعادة حسم 20% ضمن مدة صلاحيته",
      type: "LOYALTY_REWARD",
      orderId: "ord_cust_restore_1",
      read: false,
      createdAt: pastDate(100),
    })
  );

  // Double-restore attempt on the already-cancelled/restored order must fail
  await assertFails(
    aliceDb.collection("Users").doc(ALICE_UID).update({
      lastOrderId: "ord_cust_restore_1",
      lastOrderStatus: "CANCELLED",
      freeDrinkCredits: 2,
      updatedAt: pastDate(50),
    })
  );

  // Customer cannot forge a LOYALTY_REWARD notification for a non-restored order
  await aliceDb.collection("Orders").doc("ord_plain_1").set(validOrderPayload(ALICE_UID));
  await assertFails(
    aliceDb.collection("Notifications").doc("n_cust_restore_bad").set({
      recipientId: ALICE_UID,
      title: "مكافأة وهمية",
      body: "محاولة غير صالحة",
      type: "LOYALTY_REWARD",
      orderId: "ord_plain_1",
      read: false,
      createdAt: pastDate(50),
    })
  );

  // Loyalty-free-drink-only order cancel (with null discountGrantedAt on Users doc) restores coupon cleanly
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("Users").doc(BOB_UID).set({
      ...validUserPayload(BOB_UID),
      discountGrantedAt: null,
      referralDiscountPercent: null,
    });
    await db.collection("LoyaltyCoupons").doc(BOB_UID).set(
      validLoyaltyPayload(BOB_UID, {
        stampsCount: 10,
        freeDrinksAvailable: 0,
        totalRedeemed: 2,
      })
    );
    await db.collection("Orders").doc("ord_bob_loyalty").set({
      ...validOrderPayload(BOB_UID),
      usedFreeDrink: true,
      usedLoyaltyFreeDrink: true,
      rewardsRestoredOnCancel: false,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const bobBatch = bobDb.batch();
  bobBatch.update(bobDb.collection("Orders").doc("ord_bob_loyalty"), {
    status: "CANCELLED",
    rewardsRestoredOnCancel: true,
    updatedAt: pastDate(100),
  });
  bobBatch.update(bobDb.collection("Users").doc(BOB_UID), {
    lastOrderId: "ord_bob_loyalty",
    lastOrderStatus: "CANCELLED",
    updatedAt: pastDate(100),
  });
  bobBatch.update(bobDb.collection("LoyaltyCoupons").doc(BOB_UID), {
    freeDrinksAvailable: 1,
    totalRedeemed: 1,
    updatedAt: pastDate(100),
  });
  await assertSucceeds(bobBatch.commit());
});

test("Referral linking grants invitee instant referralDiscountPercent matching CafeConfig and blocks forgery", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieUid = "charlie_ref_1";
  const charlieDb = testEnv.authenticatedContext(charlieUid).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  await assertSucceeds(
    adminDb.collection("CafeConfig").doc("main").set(
      validConfigPayload({
        referralEnabled: true,
        referralRewardType: "DISCOUNT",
        referralDiscountPercent: 15,
      })
    )
  );
  await assertSucceeds(
    aliceDb.collection("Users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, { referralCode: "RO-ALICE1" }))
  );
  await assertSucceeds(
    aliceDb.collection("ReferralCodes").doc("RO-ALICE1").set({
      code: "RO-ALICE1",
      ownerUserId: ALICE_UID,
      createdAt: pastDate(3000),
    })
  );
  await assertSucceeds(bobDb.collection("Users").doc(BOB_UID).set(validUserPayload(BOB_UID)));
  await assertSucceeds(charlieDb.collection("Users").doc(charlieUid).set(validUserPayload(charlieUid)));

  // Forgery: Bob cannot grant himself 50% when CafeConfig/main specifies 15%
  await assertFails(
    bobDb.collection("Users").doc(BOB_UID).update({
      referredByCode: "RO-ALICE1",
      referredByUserId: ALICE_UID,
      referralDiscountPercent: 50,
      updatedAt: pastDate(200),
    })
  );

  // Valid link grants invitee Bob the configured 15% immediately
  await assertSucceeds(
    bobDb.collection("Users").doc(BOB_UID).update({
      referredByCode: "RO-ALICE1",
      referredByUserId: ALICE_UID,
      referralDiscountPercent: 15,
      updatedAt: pastDate(150),
    })
  );

  // When referral program is disabled, invitee cannot grant referralDiscountPercent
  await assertSucceeds(
    adminDb.collection("CafeConfig").doc("main").update({
      referralEnabled: false,
      updatedAt: pastDate(100),
    })
  );
  await assertFails(
    charlieDb.collection("Users").doc(charlieUid).update({
      referredByCode: "RO-ALICE1",
      referredByUserId: ALICE_UID,
      referralDiscountPercent: 15,
      updatedAt: pastDate(50),
    })
  );
});

test("Customer cancelling PENDING order tolerates minor clock skew in restored discountGrantedAt", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const slightlyAheadGranted = new Date(Date.now() + 30 * 1000); // +30s minor client clock skew

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("Users").doc(ALICE_UID).set(
      validUserPayload(ALICE_UID, {
        activeDiscountPercent: 0,
      })
    );
    await db.collection("Orders").doc("ord_skew_cancel_1").set({
      ...validOrderPayload(ALICE_UID),
      appliedWheelDiscountPercent: 25,
      appliedWheelDiscountGrantedAt: slightlyAheadGranted,
      rewardsRestoredOnCancel: false,
    });
  });

  const cancelBatch = aliceDb.batch();
  cancelBatch.update(aliceDb.collection("Orders").doc("ord_skew_cancel_1"), {
    status: "CANCELLED",
    rewardsRestoredOnCancel: true,
    updatedAt: pastDate(100),
  });
  cancelBatch.update(aliceDb.collection("Users").doc(ALICE_UID), {
    lastOrderId: "ord_skew_cancel_1",
    lastOrderStatus: "CANCELLED",
    activeDiscountPercent: 25,
    discountGrantedAt: slightlyAheadGranted,
    updatedAt: pastDate(100),
  });
  await assertSucceeds(cancelBatch.commit());
});

test("Customer cancelling PENDING order succeeds on fully populated Users document within expression quota", async () => {
  const uid = "igz56bRzSqTerSl9USTCHeE0Gsx2";
  const orderId = "0aJhfwVj83IoGYmTWmAg";
  const userDb = testEnv.authenticatedContext(uid, {
    email: "keko543215@gmail.com",
    email_verified: true,
  }).firestore();
  const grantedAt = pastDate(3600000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("Users").doc(uid).set({
      userId: uid,
      fullName: "أحمد",
      phone: "0999111222",
      shopName: "محل النور",
      floor: "2",
      email: "keko543215@gmail.com",
      avatarImageUrl: "",
      fcmToken: "tok_123",
      balance: 0,
      outstandingDues: 500,
      accountStatus: "HAS_DUES",
      totalOrders: 5,
      completedOrders: 4,
      recentOrderIds: [orderId],
      lastOrderId: orderId,
      lastOrderStatus: "PENDING",
      lastSpinAt: grantedAt,
      spinCount: 3,
      lastFreeDrinkSpinCount: 0,
      discountGrantedAt: grantedAt,
      activeDiscountPercent: 0,
      referralDiscountPercent: 0,
      freeDrinkCredits: 0,
      referralCode: "RO-KEKO12",
      referredByCode: "",
      referredByUserId: "",
      customFieldValues: {},
      createdAt: pastDate(100000),
      updatedAt: pastDate(5000),
    });
    await db.collection("LoyaltyCoupons").doc(uid).set(
      validLoyaltyPayload(uid, {
        stampsCount: 10,
        freeDrinksAvailable: 0,
        totalRedeemed: 1,
      })
    );
    await db.collection("Orders").doc(orderId).set({
      userId: uid,
      customerName: "أحمد",
      customerPhone: "0999111222",
      shopName: "محل النور",
      floor: "2",
      items: [{ menuItemId: "m1", name: "قهوة", unitPrice: 100, quantity: 1 }],
      itemsSummary: "1x قهوة",
      subtotal: 100,
      discountAmount: 100,
      totalAmount: 0,
      note: "",
      status: "PENDING",
      paymentStatus: "ON_TAB",
      usedFreeDrink: true,
      statusNote: "",
      appliedWheelDiscountPercent: 20,
      appliedWheelDiscountGrantedAt: grantedAt,
      appliedReferralDiscountPercent: 10,
      usedWheelFreeDrink: true,
      usedLoyaltyFreeDrink: true,
      rewardsRestoredOnCancel: false,
      createdAt: pastDate(5000),
      updatedAt: pastDate(5000),
    });
  });

  const batch = userDb.batch();
  batch.update(userDb.collection("Orders").doc(orderId), {
    status: "CANCELLED",
    rewardsRestoredOnCancel: true,
    updatedAt: pastDate(100),
  });
  batch.update(userDb.collection("Users").doc(uid), {
    lastOrderId: orderId,
    lastOrderStatus: "CANCELLED",
    activeDiscountPercent: 20,
    discountGrantedAt: grantedAt,
    referralDiscountPercent: 10,
    freeDrinkCredits: 1,
    updatedAt: pastDate(100),
  });
  batch.update(userDb.collection("LoyaltyCoupons").doc(uid), {
    freeDrinksAvailable: 1,
    totalRedeemed: 0,
    updatedAt: pastDate(100),
  });
  await assertSucceeds(batch.commit());
});



