const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "owner_admin_1";
const ALICE_CLAIMS = { email: "koujizendertakahashi@gmail.com", email_verified: true };
const BOB_UID = "bob_buyer_2";
const BOB_CLAIMS = { email: "buyer@example.com", email_verified: true };

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

function validProductPayload(sellerId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    sellerId,
    sellerName: "Obito Tackle PH",
    title: "Kuro Carbon Spinning Rod 7ft",
    description: "Saltwater shore casting rod",
    category: "Rods",
    condition: "Brand New",
    pricePhp: 2499,
    stock: 10,
    specs: "7ft MH 10-25lb",
    imageKey: "gear_rod_reel",
    status: "active",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write marketplace collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("products").where("status", "==", "active").get());
  await assertFails(unauthDb.collection("products").doc("prod_1").set(validProductPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("cartItems").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("orders").get());
});

test("Products: owner-only writes, buyer read-only active catalog, and cross-user protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_CLAIMS).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, BOB_CLAIMS).firestore();

  // Regular buyer CANNOT create products
  await assertFails(
    bobDb.collection("products").doc("prod_bob_blocked").set(validProductPayload(BOB_UID))
  );

  // Create valid active product as owner
  await assertSucceeds(
    aliceDb.collection("products").doc("prod_alice_1").set(validProductPayload(ALICE_UID))
  );

  // Reject extra ghost field / @DocumentId id field
  await assertFails(
    aliceDb.collection("products").doc("prod_alice_bad").set(
      validProductPayload(ALICE_UID, { id: "prod_alice_bad" })
    )
  );

  // Reject future timestamp spoofing
  await assertFails(
    aliceDb.collection("products").doc("prod_alice_future").set(
      validProductPayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) })
    )
  );

  // Reject invalid category / negative price
  await assertFails(
    aliceDb.collection("products").doc("prod_alice_price").set(
      validProductPayload(ALICE_UID, { pricePhp: 0 })
    )
  );

  // Active catalog query succeeds for buyers
  await assertSucceeds(
    bobDb.collection("products").where("status", "==", "active").get()
  );

  // Unfiltered product list fails for buyers
  await assertFails(bobDb.collection("products").get());

  // Seller query succeeds for owner
  await assertSucceeds(
    aliceDb.collection("products").where("sellerId", "==", ALICE_UID).get()
  );

  // Buyer cannot update or delete owner's product
  await assertFails(
    bobDb.collection("products").doc("prod_alice_1").update({
      pricePhp: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("products").doc("prod_alice_1").delete());

  // Owner can pause her own product (partial update preserving createdAt)
  await assertSucceeds(
    aliceDb.collection("products").doc("prod_alice_1").update({
      status: "paused",
      stock: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Once paused, buyer cannot read product directly
  await assertFails(bobDb.collection("products").doc("prod_alice_1").get());

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb.collection("products").doc("prod_alice_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cart, favorites, and user profile enforce strict owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Profile create & partial update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      shopName: "Alice Tackle",
      phone: "09171234567",
      address: "Cebu City",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Cart item create, list, update, cross-user deny
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("obito_rod_1").set({
      userId: ALICE_UID,
      productId: "obito_rod_1",
      title: "Kuro Carbon Spinning Rod 7ft",
      category: "Rods",
      pricePhp: 2499,
      imageKey: "gear_rod_reel",
      sellerId: "obito_official",
      sellerName: "Obito Official Store",
      quantity: 2,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("cartItems").doc("obito_rod_1").update({
      quantity: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("cartItems").get()
  );

  // Favorites create, list, delete
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("obito_rod_1").set({
      userId: ALICE_UID,
      productId: "obito_rod_1",
      title: "Kuro Carbon Spinning Rod 7ft",
      category: "Rods",
      pricePhp: 2499,
      imageKey: "gear_rod_reel",
      sellerName: "Obito Official Store",
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("favorites").get()
  );
});

test("Orders enforce valid total math and terminal state lock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 3000);

  const validOrder = {
    userId: ALICE_UID,
    orderNumber: "OBT-123456",
    buyerName: "Alice Santos",
    contactNumber: "09171234567",
    shippingAddress: "123 Pier Rd, Manila",
    paymentMethod: "COD",
    paymentRef: "",
    paymentStatus: "unpaid",
    itemsSummary: "2x Kuro Carbon Spinning Rod 7ft",
    itemLines: ["2x Kuro Carbon Spinning Rod 7ft (₱4,998)"],
    itemCount: 2,
    subtotalPhp: 4998,
    shippingPhp: 0,
    totalPhp: 4998,
    status: "pending",
    createdAt: now,
    updatedAt: now,
  };

  // Tampered total fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("order_bad").set({
      ...validOrder,
      totalPhp: 1,
    })
  );

  // Valid order create succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("order_1").set(validOrder)
  );

  // Bob cannot view Alice's order
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("orders").doc("order_1").get()
  );

  // State machine: cannot skip directly from pending to delivered
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("order_1").update({
      status: "delivered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid progression: pending -> packed -> shipped -> delivered
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("order_1").update({
      status: "packed",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("order_1").update({
      status: "shipped",
      updatedAt: new Date(Date.now() - 800),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("order_1").update({
      status: "delivered",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Terminal state locked: delivered cannot revert to cancelled
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("order_1").update({
      status: "cancelled",
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Orders cannot be deleted
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("order_1").delete()
  );
});

test("GCash orders auto-approve and storeConfig/sellerPayment enforce owner-only write", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, ALICE_CLAIMS).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, BOB_CLAIMS).firestore();
  const now = new Date(Date.now() - 2000);

  const gcashBase = {
    userId: ALICE_UID,
    orderNumber: "OBT-998877",
    buyerName: "Alice Santos",
    contactNumber: "09171234567",
    shippingAddress: "123 Pier Rd, Manila",
    paymentMethod: "GCash",
    paymentRef: "1023456789012",
    paymentStatus: "approved",
    itemsSummary: "1x Trench SW 4000",
    itemLines: ["1x Trench SW 4000 (₱3,250)"],
    itemCount: 1,
    subtotalPhp: 3250,
    shippingPhp: 0,
    totalPhp: 3250,
    status: "pending",
    createdAt: now,
    updatedAt: now,
  };

  // GCash without valid ref fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("gcash_noref").set({
      ...gcashBase,
      paymentRef: "123",
    })
  );

  // GCash with valid ref and approved status succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("orders").doc("gcash_ok").set(gcashBase)
  );

  // Owner publishes GCash QR profile
  await assertSucceeds(
    aliceDb.collection("sellerPayment").doc(ALICE_UID).set({
      sellerId: ALICE_UID,
      gcashName: "Obito Official",
      gcashNumber: "09171234567",
      gcashQrBase64: "",
      updatedAt: now,
    })
  );

  // Buyer cannot create their own sellerPayment or edit owner's
  await assertFails(
    bobDb.collection("sellerPayment").doc(BOB_UID).set({
      sellerId: BOB_UID,
      gcashName: "Fake",
      gcashNumber: "09999999999",
      gcashQrBase64: "",
      updatedAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("sellerPayment").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("sellerPayment").get());

  // Owner publishes official storeConfig/main
  await assertSucceeds(
    aliceDb.collection("storeConfig").doc("main").set({
      ownerId: ALICE_UID,
      shopName: "Obito Official Store",
      announcement: "New saltwater reels in stock!",
      gcashName: "Obito Official",
      gcashNumber: "09171234567",
      gcashQrBase64: "",
      contactPhone: "09171234567",
      socialLink: "https://facebook.com/obito",
      updatedAt: now,
    })
  );

  // Reject unsafe non-https socialLink
  await assertFails(
    aliceDb.collection("storeConfig").doc("main").set({
      ownerId: ALICE_UID,
      shopName: "Obito Official Store",
      announcement: "",
      gcashName: "",
      gcashNumber: "",
      gcashQrBase64: "",
      contactPhone: "",
      socialLink: "javascript:alert(1)",
      updatedAt: now,
    })
  );

  // Buyer can read storeConfig/main but cannot modify or delete it
  await assertSucceeds(bobDb.collection("storeConfig").doc("main").get());
  await assertFails(bobDb.collection("storeConfig").doc("main").update({
    announcement: "Hacked",
    updatedAt: new Date(Date.now() - 500),
  }));
  await assertFails(bobDb.collection("storeConfig").doc("main").delete());
});

test("Remote buyer cartActivity and storeOrders are live for owner and blocked for other buyers", async () => {
  const ownerDb = testEnv.authenticatedContext(ALICE_UID, ALICE_CLAIMS).firestore();
  const buyerDb = testEnv.authenticatedContext(BOB_UID, BOB_CLAIMS).firestore();
  const otherDb = testEnv.authenticatedContext("charlie_buyer_3", {
    email: "charlie@example.com",
    email_verified: true,
  }).firestore();
  const now = new Date(Date.now() - 2000);
  const actId = `${BOB_UID}_obito_rod_1`;

  // Buyer CAN get and delete their own non-existent cartActivity doc (first-time Add to Cart / legacy cleanup)
  await assertSucceeds(buyerDb.collection("cartActivity").doc(actId).get());
  await assertSucceeds(buyerDb.collection("cartActivity").doc(actId).delete());

  // Other buyer CANNOT get or delete Bob's non-existent cartActivity doc
  await assertFails(otherDb.collection("cartActivity").doc(actId).get());
  await assertFails(otherDb.collection("cartActivity").doc(actId).delete());

  // Buyer writes own cartActivity mirror
  await assertSucceeds(
    buyerDb.collection("cartActivity").doc(actId).set({
      userId: BOB_UID,
      buyerName: "Bob Angler",
      buyerEmail: "buyer@example.com",
      productId: "obito_rod_1",
      title: "Kuro Carbon Spinning Rod 7ft",
      category: "Rods",
      pricePhp: 2499,
      imageKey: "gear_rod_reel",
      quantity: 2,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Buyer CANNOT spoof another buyer's cartActivity ID
  await assertFails(
    otherDb.collection("cartActivity").doc(actId).set({
      userId: "charlie_buyer_3",
      buyerName: "Charlie",
      buyerEmail: "charlie@example.com",
      productId: "obito_rod_1",
      title: "Spoof",
      category: "Rods",
      pricePhp: 100,
      imageKey: "gear_rod_reel",
      quantity: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Buyers CANNOT list all cartActivity; ONLY owner can list
  await assertFails(buyerDb.collection("cartActivity").get());
  await assertFails(otherDb.collection("cartActivity").get());
  await assertFails(otherDb.collection("cartActivity").doc(actId).get());
  await assertSucceeds(ownerDb.collection("cartActivity").get());

  // Buyer updates own quantity; other buyer cannot update or delete
  await assertSucceeds(
    buyerDb.collection("cartActivity").doc(actId).update({
      quantity: 3,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(otherDb.collection("cartActivity").doc(actId).delete());

  // Buyer places remote order mirrored to storeOrders
  const bobOrder = {
    userId: BOB_UID,
    orderNumber: "OBT-554433",
    buyerName: "Bob Angler",
    contactNumber: "09170001111",
    shippingAddress: "Davao City Pier 4",
    paymentMethod: "GCash",
    paymentRef: "998877665544",
    paymentStatus: "approved",
    itemsSummary: "3x Kuro Carbon Spinning Rod 7ft",
    itemLines: ["3x Kuro Carbon Spinning Rod 7ft (₱7,497)"],
    itemCount: 3,
    subtotalPhp: 7497,
    shippingPhp: 0,
    totalPhp: 7497,
    status: "pending",
    createdAt: now,
    updatedAt: now,
  };
  await assertSucceeds(
    buyerDb.collection("users").doc(BOB_UID).collection("orders").doc("bob_ord_1").set(bobOrder)
  );
  await assertSucceeds(
    buyerDb.collection("storeOrders").doc("bob_ord_1").set(bobOrder)
  );

  // Other buyer CANNOT read storeOrders or Bob's order
  await assertFails(buyerDb.collection("storeOrders").get());
  await assertFails(otherDb.collection("storeOrders").get());
  await assertFails(otherDb.collection("storeOrders").doc("bob_ord_1").get());

  // Owner CAN list storeOrders, read Bob's order, and advance status on both docs
  await assertSucceeds(ownerDb.collection("storeOrders").get());
  await assertSucceeds(ownerDb.collection("users").doc(BOB_UID).collection("orders").doc("bob_ord_1").get());
  await assertSucceeds(
    ownerDb.collection("storeOrders").doc("bob_ord_1").update({
      status: "packed",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(BOB_UID).collection("orders").doc("bob_ord_1").update({
      status: "packed",
      updatedAt: new Date(Date.now() - 400),
    })
  );
  // Owner CANNOT skip state machine directly to delivered
  await assertFails(
    ownerDb.collection("storeOrders").doc("bob_ord_1").update({
      status: "delivered",
      updatedAt: new Date(Date.now() - 300),
    })
  );
});
