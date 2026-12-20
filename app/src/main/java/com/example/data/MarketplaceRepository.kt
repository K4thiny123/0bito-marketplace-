package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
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
import kotlin.random.Random

class MarketplaceRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Please sign in with Google to continue.")
        }
        return uid
    }

    private fun currentBuyerName(): String {
        val user = auth.currentUser
        val name = user?.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?: user?.email?.substringBefore("@")?.trim()?.takeIf { it.isNotBlank() }
            ?: "Angler"
        return name.take(80)
    }

    private fun currentBuyerEmail(): String =
        auth.currentUser?.email?.trim()?.take(120).orEmpty()

    private fun cartActivityDocId(uid: String, productId: String): String =
        "${uid}_$productId"

    private fun <T> Flow<T>.logAndRethrow(operationType: OperationType, path: String, expectedUid: String): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: error
            if (auth.currentUser?.uid == expectedUid) {
                handleFirestoreError(toLog, operationType, path)
            }
            throw error
        }

    // --- MARKETPLACE PRODUCTS ---
    fun observeActiveProducts(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection("products")
                .whereEqualTo("status", ListingStatus.ACTIVE.wireValue)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeSellerProducts(): Flow<List<Product>> = flow {
        val uid = requireUserId()
        val path = "products"
        emitAll(
            db.collection("products")
                .whereEqualTo("sellerId", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Product::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun createProduct(
        sellerName: String,
        title: String,
        description: String,
        category: String,
        condition: String,
        pricePhp: Long,
        stock: Long,
        specs: String,
        imageKey: String
    ): Result<String> {
        var docPath = "products"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanSpecs = specs.trim()
            val cleanSeller = sellerName.trim().ifBlank { "Obito Seller" }.take(80)
            require(cleanTitle.length in 2..100) { "Product name must be 2 to 100 characters." }
            require(cleanDesc.length <= 600) { "Description must be under 600 characters." }
            require(cleanSpecs.length <= 160) { "Specs must be under 160 characters." }
            require(category in GearConstants.PRODUCT_CATEGORIES) { "Choose a valid category." }
            require(condition in GearConstants.CONDITIONS) { "Choose a valid condition." }
            require(pricePhp in 1L..500_000L) { "Price must be between ₱1 and ₱500,000." }
            require(stock in 0L..10_000L) { "Stock must be between 0 and 10,000." }
            val safeImageKey = imageKey.takeIf { key ->
                GearConstants.IMAGE_PRESETS.any { it.key == key }
            } ?: GearConstants.defaultImageKeyForCategory(category)

            val docRef = db.collection("products").document()
            docPath = docRef.path
            val status = if (stock > 0L) ListingStatus.ACTIVE.wireValue else ListingStatus.SOLD_OUT.wireValue
            val payload = mapOf(
                "sellerId" to uid,
                "sellerName" to cleanSeller,
                "title" to cleanTitle,
                "description" to cleanDesc,
                "category" to category,
                "condition" to condition,
                "pricePhp" to pricePhp,
                "stock" to stock,
                "specs" to cleanSpecs,
                "imageKey" to safeImageKey,
                "status" to status,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateProduct(
        productId: String,
        sellerName: String,
        title: String,
        description: String,
        category: String,
        condition: String,
        pricePhp: Long,
        stock: Long,
        specs: String,
        imageKey: String,
        status: String
    ): Result<Unit> {
        val docPath = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank()) { "Invalid product ID." }
            val cleanTitle = title.trim()
            val cleanDesc = description.trim()
            val cleanSpecs = specs.trim()
            val cleanSeller = sellerName.trim().ifBlank { "Obito Seller" }.take(80)
            require(cleanTitle.length in 2..100) { "Product name must be 2 to 100 characters." }
            require(cleanDesc.length <= 600) { "Description must be under 600 characters." }
            require(cleanSpecs.length <= 160) { "Specs must be under 160 characters." }
            require(category in GearConstants.PRODUCT_CATEGORIES) { "Choose a valid category." }
            require(condition in GearConstants.CONDITIONS) { "Choose a valid condition." }
            require(pricePhp in 1L..500_000L) { "Price must be between ₱1 and ₱500,000." }
            require(stock in 0L..10_000L) { "Stock must be between 0 and 10,000." }
            val safeStatus = ListingStatus.fromWire(status).wireValue
            val resolvedStatus = if (stock == 0L && safeStatus == ListingStatus.ACTIVE.wireValue) {
                ListingStatus.SOLD_OUT.wireValue
            } else {
                safeStatus
            }
            val safeImageKey = imageKey.takeIf { key ->
                GearConstants.IMAGE_PRESETS.any { it.key == key }
            } ?: GearConstants.defaultImageKeyForCategory(category)

            db.collection("products").document(productId)
                .update(
                    mapOf(
                        "sellerName" to cleanSeller,
                        "title" to cleanTitle,
                        "description" to cleanDesc,
                        "category" to category,
                        "condition" to condition,
                        "pricePhp" to pricePhp,
                        "stock" to stock,
                        "specs" to cleanSpecs,
                        "imageKey" to safeImageKey,
                        "status" to resolvedStatus,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteProduct(productId: String): Result<Unit> {
        val docPath = "products/$productId"
        return try {
            requireUserId()
            require(productId.isNotBlank()) { "Invalid product ID." }
            db.collection("products").document(productId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- CART ---
    fun observeCart(): Flow<List<CartItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/cartItems"
        emitAll(
            db.collection("users").document(uid).collection("cartItems")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CartItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun addOrIncrementCartItem(product: Product, quantityToAdd: Long = 1L): Result<Unit> {
        var docPath = "users/unknown/cartItems/${product.id}"
        return try {
            val uid = requireUserId()
            val safeProdId = sanitizeId(product.id)
            docPath = "users/$uid/cartItems/$safeProdId"
            val docRef = db.collection("users").document(uid).collection("cartItems").document(safeProdId)
            val actRef = db.collection("cartActivity").document(cartActivityDocId(uid, safeProdId))
            val existingSnap = docRef.get().await()
            val existingActSnap = actRef.get().await()
            val safeTitle = product.title.trim().take(100).ifBlank { "Fishing Gear" }
            val safeCategory = product.category.take(40).ifBlank { "Tackle" }
            val safePrice = product.pricePhp.coerceIn(1L, 500_000L)
            val safeImageKey = product.imageKey.takeIf { key ->
                GearConstants.IMAGE_PRESETS.any { it.key == key }
            } ?: GearConstants.defaultImageKeyForCategory(product.category)
            val buyerName = currentBuyerName()
            val buyerEmail = currentBuyerEmail()
            val batch = db.batch()

            val nextQty = if (existingSnap.exists()) {
                val currentQty = (existingSnap.data?.get("quantity") as? Number)?.toLong() ?: 1L
                (currentQty + quantityToAdd).coerceIn(1L, 99L)
            } else {
                quantityToAdd.coerceIn(1L, 99L)
            }

            if (existingSnap.exists()) {
                batch.update(
                    docRef,
                    mapOf(
                        "quantity" to nextQty,
                        "pricePhp" to safePrice,
                        "title" to safeTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "productId" to safeProdId,
                        "title" to safeTitle,
                        "category" to safeCategory,
                        "pricePhp" to safePrice,
                        "imageKey" to safeImageKey,
                        "sellerId" to sanitizeId(product.sellerId.ifBlank { GearConstants.OFFICIAL_SELLER_ID }),
                        "sellerName" to product.sellerName.take(80).ifBlank { GearConstants.OFFICIAL_SELLER_NAME },
                        "quantity" to nextQty,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (existingActSnap.exists()) {
                batch.update(
                    actRef,
                    mapOf(
                        "buyerName" to buyerName,
                        "buyerEmail" to buyerEmail,
                        "quantity" to nextQty,
                        "pricePhp" to safePrice,
                        "title" to safeTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            } else {
                batch.set(
                    actRef,
                    mapOf(
                        "userId" to uid,
                        "buyerName" to buyerName,
                        "buyerEmail" to buyerEmail,
                        "productId" to safeProdId,
                        "title" to safeTitle,
                        "category" to safeCategory,
                        "pricePhp" to safePrice,
                        "imageKey" to safeImageKey,
                        "quantity" to nextQty,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCartQuantity(productId: String, quantity: Long): Result<Unit> {
        var docPath = "users/unknown/cartItems/$productId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/cartItems/$productId"
            val docRef = db.collection("users").document(uid).collection("cartItems").document(productId)
            val actRef = db.collection("cartActivity").document(cartActivityDocId(uid, productId))
            val batch = db.batch()
            if (quantity <= 0L) {
                batch.delete(docRef)
                batch.delete(actRef)
            } else {
                val safeQty = quantity.coerceIn(1L, 99L)
                batch.update(
                    docRef,
                    mapOf(
                        "quantity" to safeQty,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                val actSnap = actRef.get().await()
                if (actSnap.exists()) {
                    batch.update(
                        actRef,
                        mapOf(
                            "buyerName" to currentBuyerName(),
                            "buyerEmail" to currentBuyerEmail(),
                            "quantity" to safeQty,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeCartItem(productId: String): Result<Unit> {
        var docPath = "users/unknown/cartItems/$productId"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid/cartItems/$productId"
            val docRef = db.collection("users").document(uid).collection("cartItems").document(productId)
            val actRef = db.collection("cartActivity").document(cartActivityDocId(uid, productId))
            val batch = db.batch()
            batch.delete(docRef)
            batch.delete(actRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- OWNER-ONLY LIVE BUYER CART ACTIVITY ---
    fun observeAllCartActivity(): Flow<List<CartActivity>> = flow {
        val uid = requireUserId()
        val path = "cartActivity"
        emitAll(
            db.collection("cartActivity")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CartActivity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    // --- FAVORITES ---
    fun observeFavorites(): Flow<List<FavoriteItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/favorites"
        emitAll(
            db.collection("users").document(uid).collection("favorites")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FavoriteItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun toggleFavorite(product: Product, currentlyFavorite: Boolean): Result<Unit> {
        var docPath = "users/unknown/favorites/${product.id}"
        return try {
            val uid = requireUserId()
            val safeProdId = sanitizeId(product.id)
            docPath = "users/$uid/favorites/$safeProdId"
            val docRef = db.collection("users").document(uid).collection("favorites").document(safeProdId)
            if (currentlyFavorite) {
                docRef.delete().await()
            } else {
                val safeImageKey = product.imageKey.takeIf { key ->
                    GearConstants.IMAGE_PRESETS.any { it.key == key }
                } ?: GearConstants.defaultImageKeyForCategory(product.category)
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "productId" to safeProdId,
                        "title" to product.title.trim().take(100).ifBlank { "Fishing Gear" },
                        "category" to product.category.take(40).ifBlank { "Tackle" },
                        "pricePhp" to product.pricePhp.coerceIn(1L, 500_000L),
                        "imageKey" to safeImageKey,
                        "sellerName" to product.sellerName.take(80).ifBlank { GearConstants.OFFICIAL_SELLER_NAME },
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- ORDERS ---
    fun observeOrders(): Flow<List<OrderRecord>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/orders"
        emitAll(
            db.collection("users").document(uid).collection("orders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(OrderRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    fun observeAllStoreOrders(): Flow<List<OrderRecord>> = flow {
        val uid = requireUserId()
        val path = "storeOrders"
        emitAll(
            db.collection("storeOrders")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(OrderRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt?.seconds ?: 0L }
                }
                .logAndRethrow(OperationType.LIST, path, uid)
        )
    }

    suspend fun placeOrder(
        cartItems: List<CartItem>,
        buyerName: String,
        contactNumber: String,
        shippingAddress: String,
        paymentMethod: String,
        paymentRef: String = ""
    ): Result<String> {
        var docPath = "users/unknown/orders"
        return try {
            val uid = requireUserId()
            require(cartItems.isNotEmpty()) { "Your cart is empty." }
            val cleanName = buyerName.trim()
            val cleanPhone = contactNumber.trim()
            val cleanAddress = shippingAddress.trim()
            val cleanPaymentRef = paymentRef.trim().take(40)
            require(cleanName.length in 1..80) { "Please enter your full name." }
            require(cleanPhone.length in 5..30) { "Please enter a valid contact number." }
            require(cleanAddress.length in 5..250) { "Please enter a complete delivery address." }
            require(paymentMethod in GearConstants.PAYMENT_METHODS) { "Select a valid payment method." }
            val isGcash = paymentMethod == "GCash"
            if (isGcash) {
                require(cleanPaymentRef.length >= 6) { "Enter your GCash reference number (at least 6 characters)." }
            }
            val resolvedPaymentStatus = if (isGcash) PaymentStatus.APPROVED.wireValue else PaymentStatus.UNPAID.wireValue

            val itemCount = cartItems.sumOf { it.quantity }.coerceIn(1L, 200L)
            val subtotal = cartItems.sumOf { it.pricePhp * it.quantity }.coerceIn(1L, 5_000_000L)
            val shipping = if (subtotal >= GearConstants.FREE_SHIPPING_THRESHOLD_PHP) 0L else GearConstants.STANDARD_SHIPPING_PHP
            val total = subtotal + shipping

            val lines = cartItems.take(20).map { item ->
                "${item.quantity}x ${item.title} (${GearConstants.formatPhp(item.pricePhp * item.quantity)})"
            }
            val summary = cartItems.joinToString(", ") { "${it.quantity}x ${it.title}" }.take(400)
            val orderNumber = "OBT-${Random.nextInt(100000, 999999)}"

            val orderRef = db.collection("users").document(uid).collection("orders").document()
            val storeOrderRef = db.collection("storeOrders").document(orderRef.id)
            docPath = orderRef.path
            val orderPayload = mapOf(
                "userId" to uid,
                "orderNumber" to orderNumber,
                "buyerName" to cleanName,
                "contactNumber" to cleanPhone,
                "shippingAddress" to cleanAddress,
                "paymentMethod" to paymentMethod,
                "paymentRef" to cleanPaymentRef,
                "paymentStatus" to resolvedPaymentStatus,
                "itemsSummary" to summary.ifBlank { "Fishing Gear Order" },
                "itemLines" to lines,
                "itemCount" to itemCount,
                "subtotalPhp" to subtotal,
                "shippingPhp" to shipping,
                "totalPhp" to total,
                "status" to OrderStatus.PENDING.wireValue,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val batch = db.batch()
            batch.set(orderRef, orderPayload)
            batch.set(storeOrderRef, orderPayload)
            cartItems.forEach { cartItem ->
                val prodDocId = cartItem.id.ifBlank { cartItem.productId }
                val cartRef = db.collection("users").document(uid).collection("cartItems").document(prodDocId)
                val actRef = db.collection("cartActivity").document(cartActivityDocId(uid, prodDocId))
                batch.delete(cartRef)
                batch.delete(actRef)
            }
            batch.commit().await()
            Result.success(orderNumber)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun advanceOrderStatus(order: OrderRecord, nextStatus: OrderStatus): Result<Unit> {
        var docPath = "storeOrders/${order.id}"
        return try {
            val uid = requireUserId()
            val buyerUid = order.userId.ifBlank { uid }
            val userOrderRef = db.collection("users").document(buyerUid).collection("orders").document(order.id)
            val storeOrderRef = db.collection("storeOrders").document(order.id)
            docPath = userOrderRef.path

            val updatePayload = mapOf(
                "status" to nextStatus.wireValue,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            val userSnap = userOrderRef.get().await()
            val storeExists = try {
                storeOrderRef.get().await().exists()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            val batch = db.batch()
            var hasWrites = false
            if (userSnap.exists()) {
                batch.update(userOrderRef, updatePayload)
                hasWrites = true
            }
            if (storeExists) {
                batch.update(storeOrderRef, updatePayload)
                hasWrites = true
            }
            if (hasWrites) {
                batch.commit().await()
            } else {
                throw IllegalStateException("Order could not be found.")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    // --- USER PROFILE ---
    fun observeUserProfile(): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        val path = "users/$uid"
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    suspend fun saveUserProfile(
        displayName: String,
        shopName: String,
        phone: String,
        address: String
    ): Result<Unit> {
        var docPath = "users/unknown"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            val cleanName = displayName.trim().ifBlank { "Angler" }.take(80)
            val cleanShop = shopName.trim().take(80)
            val cleanPhone = phone.trim().take(30)
            val cleanAddress = address.trim().take(250)
            val docRef = db.collection("users").document(uid)
            val existingSnap = docRef.get().await()
            if (existingSnap.exists()) {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "shopName" to cleanShop,
                        "phone" to cleanPhone,
                        "address" to cleanAddress,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to cleanName,
                        "shopName" to cleanShop,
                        "phone" to cleanPhone,
                        "address" to cleanAddress,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- SELLER PAYMENT QR PROFILE ---
    fun observeMySellerPaymentProfile(): Flow<SellerPaymentProfile?> = flow {
        val uid = requireUserId()
        val path = "sellerPayment/$uid"
        emitAll(
            db.collection("sellerPayment").document(uid)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(SellerPaymentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    suspend fun getSellerPaymentProfile(sellerId: String): SellerPaymentProfile? {
        return try {
            requireUserId()
            val safeId = sanitizeId(sellerId)
            val snap = db.collection("sellerPayment").document(safeId).get().await()
            if (snap.exists()) {
                snap.toObject(SellerPaymentProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    suspend fun saveSellerPaymentProfile(
        gcashName: String,
        gcashNumber: String,
        gcashQrBase64: String
    ): Result<Unit> {
        var docPath = "sellerPayment/unknown"
        return try {
            val uid = requireUserId()
            docPath = "sellerPayment/$uid"
            val cleanName = gcashName.trim().take(80)
            val cleanNumber = gcashNumber.trim().take(30)
            val cleanQr = gcashQrBase64.trim()
            require(cleanQr.length <= 150_000) { "QR image is too large. Please pick a smaller screenshot." }
            val docRef = db.collection("sellerPayment").document(uid)
            docRef.set(
                mapOf(
                    "sellerId" to uid,
                    "gcashName" to cleanName,
                    "gcashNumber" to cleanNumber,
                    "gcashQrBase64" to cleanQr,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // --- OFFICIAL STORE CONFIG (SINGLE-SELLER STOREFRONT) ---
    fun observeStoreConfig(): Flow<StoreConfig?> = flow {
        val uid = requireUserId()
        val path = "storeConfig/main"
        emitAll(
            db.collection("storeConfig").document("main")
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(StoreConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                }
                .logAndRethrow(OperationType.GET, path, uid)
        )
    }

    suspend fun saveStoreConfig(
        shopName: String,
        announcement: String,
        gcashName: String,
        gcashNumber: String,
        gcashQrBase64: String,
        contactPhone: String,
        socialLink: String
    ): Result<Unit> {
        val docPath = "storeConfig/main"
        return try {
            val uid = requireUserId()
            val cleanShop = shopName.trim().ifBlank { GearConstants.OFFICIAL_SELLER_NAME }.take(80)
            val cleanAnnouncement = announcement.trim().take(160)
            val cleanGcashName = gcashName.trim().take(80)
            val cleanGcashNumber = gcashNumber.trim().take(30)
            val cleanQr = gcashQrBase64.trim()
            val cleanContact = contactPhone.trim().take(30)
            val rawLink = socialLink.trim()
            val cleanLink = when {
                rawLink.isBlank() -> ""
                rawLink.startsWith("https://", ignoreCase = true) -> rawLink.take(200)
                rawLink.startsWith("http://", ignoreCase = true) -> "https://" + rawLink.removePrefix("http://").take(192)
                else -> "https://$rawLink".take(200)
            }
            require(cleanQr.length <= 150_000) { "QR image is too large. Please pick a smaller screenshot." }

            db.collection("storeConfig").document("main")
                .set(
                    mapOf(
                        "ownerId" to uid,
                        "shopName" to cleanShop,
                        "announcement" to cleanAnnouncement,
                        "gcashName" to cleanGcashName,
                        "gcashNumber" to cleanGcashNumber,
                        "gcashQrBase64" to cleanQr,
                        "contactPhone" to cleanContact,
                        "socialLink" to cleanLink,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeId(raw: String): String {
        val cleaned = raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
        return cleaned.take(120).ifBlank { "item_default" }
    }
}
