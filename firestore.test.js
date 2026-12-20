const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_angler_1";
const BOB_UID = "bob_angler_2";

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

test("Products: seller CRUD, active query alignment, and cross-user protection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Create valid active product (no @DocumentId id field)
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

  // Active catalog query succeeds for another signed-in user
  await assertSucceeds(
    bobDb.collection("products").where("status", "==", "active").get()
  );

  // Unfiltered product list fails
  await assertFails(bobDb.collection("products").get());

  // Seller query succeeds for owner
  await assertSucceeds(
    aliceDb.collection("products").where("sellerId", "==", ALICE_UID).get()
  );

  // Bob cannot update or delete Alice's product
  await assertFails(
    bobDb.collection("products").doc("prod_alice_1").update({
      pricePhp: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("products").doc("prod_alice_1").delete());

  // Alice can pause her own product (partial update preserving createdAt)
  await assertSucceeds(
    aliceDb.collection("products").doc("prod_alice_1").update({
      status: "paused",
      stock: 5,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Once paused, Bob cannot read Alice's product directly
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

test("GCash orders auto-approve with reference number and sellerPayment enforces owner-write", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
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

  // Seller publishes GCash QR profile
  await assertSucceeds(
    aliceDb.collection("sellerPayment").doc(ALICE_UID).set({
      sellerId: ALICE_UID,
      gcashName: "Alice Tackle",
      gcashNumber: "09171234567",
      gcashQrBase64: "",
      updatedAt: now,
    })
  );

  // Signed-in buyer can read seller's payment QR by ID, but cannot list or modify
  await assertSucceeds(bobDb.collection("sellerPayment").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("sellerPayment").get());
  await assertFails(
    bobDb.collection("sellerPayment").doc(ALICE_UID).update({
      gcashNumber: "09999999999",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
