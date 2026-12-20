package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CartActivity
import com.example.data.CartItem
import com.example.data.FavoriteItem
import com.example.data.GearConstants
import com.example.data.MarketplaceRepository
import com.example.data.ObitoOfficialCatalog
import com.example.data.OrderRecord
import com.example.data.OrderStatus
import com.example.data.Product
import com.example.data.ProductSort
import com.example.data.SellerPaymentProfile
import com.example.data.StoreConfig
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.friendlyFirestoreMessage
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class MarketplaceViewModel(
    private val repository: MarketplaceRepository,
    val currentUserId: String,
    val initialDisplayName: String,
    val isSellerAdmin: Boolean = false
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    private val _selectedSort = MutableStateFlow(ProductSort.NEWEST)
    val selectedSort: StateFlow<ProductSort> = _selectedSort.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _selectedProduct = MutableStateFlow<Product?>(null)
    val selectedProduct: StateFlow<Product?> = _selectedProduct.asStateFlow()

    private fun <T> unwrapAndCatch(fallback: String, flow: kotlinx.coroutines.flow.Flow<T>): StateFlow<UiState<T>> =
        flow
            .map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(UiState.Error(friendlyFirestoreMessage(firestoreError ?: error, fallback)))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading
            )

    val liveProductsState: StateFlow<UiState<List<Product>>> = unwrapAndCatch(
        "Unable to load marketplace listings.",
        repository.observeActiveProducts()
    )

    val sellerProductsState: StateFlow<UiState<List<Product>>> = if (isSellerAdmin) {
        unwrapAndCatch(
            "Unable to load your seller listings.",
            repository.observeSellerProducts()
        )
    } else {
        MutableStateFlow(UiState.Success(emptyList()))
    }

    val cartState: StateFlow<UiState<List<CartItem>>> = unwrapAndCatch(
        "Unable to load your cart.",
        repository.observeCart()
    )

    val favoritesState: StateFlow<UiState<List<FavoriteItem>>> = unwrapAndCatch(
        "Unable to load saved items.",
        repository.observeFavorites()
    )

    val ordersState: StateFlow<UiState<List<OrderRecord>>> = unwrapAndCatch(
        "Unable to load orders.",
        repository.observeOrders()
    )

    val storeOrdersState: StateFlow<UiState<List<OrderRecord>>> = if (isSellerAdmin) {
        unwrapAndCatch(
            "Unable to load customer orders.",
            repository.observeAllStoreOrders()
        )
    } else {
        MutableStateFlow(UiState.Success(emptyList()))
    }

    val liveCartActivityState: StateFlow<UiState<List<CartActivity>>> = if (isSellerAdmin) {
        unwrapAndCatch(
            "Unable to load live buyer carts.",
            repository.observeAllCartActivity()
        )
    } else {
        MutableStateFlow(UiState.Success(emptyList()))
    }

    val visibleOrders: StateFlow<List<OrderRecord>> = if (isSellerAdmin) {
        combine(storeOrdersState, ordersState) { storeState, myState ->
            val storeList = (storeState as? UiState.Success)?.data.orEmpty()
            val myList = (myState as? UiState.Success)?.data.orEmpty()
            (storeList + myList.filter { mine -> storeList.none { it.id == mine.id } })
                .sortedByDescending { it.createdAt?.seconds ?: 0L }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptyList()
        )
    } else {
        ordersState.map { (it as? UiState.Success)?.data.orEmpty() }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = emptyList()
            )
    }

    val ownerOrdersBadgeCount: StateFlow<Int> = if (isSellerAdmin) {
        combine(visibleOrders, liveCartActivityState) { ordersList, cartActState ->
            val pendingOrders = ordersList.count {
                OrderStatus.fromWire(it.status) == OrderStatus.PENDING
            }
            val activeCartBuyers = (cartActState as? UiState.Success)?.data
                ?.map { it.userId }
                ?.distinct()
                ?.size ?: 0
            pendingOrders + activeCartBuyers
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0
        )
    } else {
        MutableStateFlow(0)
    }

    val profileState: StateFlow<UiState<UserProfile?>> = unwrapAndCatch(
        "Unable to load account profile.",
        repository.observeUserProfile()
    )

    val storeConfigState: StateFlow<UiState<StoreConfig?>> = unwrapAndCatch(
        "Unable to load store details.",
        repository.observeStoreConfig()
    )

    val myPaymentProfileState: StateFlow<UiState<SellerPaymentProfile?>> = unwrapAndCatch(
        "Unable to load GCash payment setup.",
        repository.observeMySellerPaymentProfile()
    )

    private val _checkoutSellerPayment = MutableStateFlow<SellerPaymentProfile?>(null)
    val checkoutSellerPayment: StateFlow<SellerPaymentProfile?> = _checkoutSellerPayment.asStateFlow()

    fun loadSellerPaymentForCheckout(sellerId: String) {
        viewModelScope.launch {
            // Single-seller store: always prefer official storeConfig/main GCash QR first
            val officialConfig = (storeConfigState.value as? UiState.Success)?.data
            val fromOfficial = officialConfig?.takeIf {
                it.gcashName.isNotBlank() || it.gcashNumber.isNotBlank() || it.gcashQrBase64.isNotBlank()
            }?.toSellerPaymentProfile()

            val loaded = fromOfficial ?: if (sellerId.isNotBlank() && sellerId != GearConstants.OFFICIAL_SELLER_ID) {
                repository.getSellerPaymentProfile(sellerId)
            } else {
                null
            }
            _checkoutSellerPayment.value = loaded ?: (myPaymentProfileState.value as? UiState.Success)?.data
        }
    }

    val catalogProducts: StateFlow<List<Product>> = combine(
        liveProductsState,
        _selectedCategory,
        _searchQuery,
        _selectedSort
    ) { liveState, category, query, sort ->
        val remote = (liveState as? UiState.Success)?.data.orEmpty()
        val combined = remote + ObitoOfficialCatalog.items.filter { official ->
            remote.none { it.id == official.id }
        }
        val cleanQuery = query.trim().lowercase()
        val filtered = combined.filter { item ->
            val categoryMatch = category == "All" || item.category.equals(category, ignoreCase = true)
            val queryMatch = cleanQuery.isEmpty() ||
                item.title.lowercase().contains(cleanQuery) ||
                item.category.lowercase().contains(cleanQuery) ||
                item.description.lowercase().contains(cleanQuery) ||
                item.specs.lowercase().contains(cleanQuery) ||
                item.sellerName.lowercase().contains(cleanQuery)
            categoryMatch && queryMatch
        }
        when (sort) {
            ProductSort.NEWEST -> filtered.sortedByDescending { it.createdAt?.seconds ?: 0L }
            ProductSort.PRICE_LOW -> filtered.sortedBy { it.pricePhp }
            ProductSort.PRICE_HIGH -> filtered.sortedByDescending { it.pricePhp }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = ObitoOfficialCatalog.items
    )

    val favoriteIds: StateFlow<Set<String>> = favoritesState
        .map { state ->
            (state as? UiState.Success)?.data?.map { it.productId }?.toSet().orEmpty()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = emptySet()
        )

    val cartBadgeCount: StateFlow<Int> = cartState
        .map { state ->
            (state as? UiState.Success)?.data?.sumOf { it.quantity.toInt() } ?: 0
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = 0
        )

    fun setCategory(category: String) {
        _selectedCategory.value = category
    }

    fun setSort(sort: ProductSort) {
        _selectedSort.value = sort
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openProduct(product: Product) {
        _selectedProduct.value = product
    }

    fun closeProduct() {
        _selectedProduct.value = null
    }

    fun consumeMessage() {
        _snackbarMessage.value = null
    }

    fun addToCart(product: Product, quantity: Long = 1L) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addOrIncrementCartItem(product, quantity)
            _isBusy.value = false
            _snackbarMessage.value = result.fold(
                onSuccess = { "Added ${product.title} to cart" },
                onFailure = { friendlyFirestoreMessage(it, it.message ?: "Could not add item to cart.") }
            )
        }
    }

    fun updateCartQuantity(item: CartItem, nextQuantity: Long) {
        viewModelScope.launch {
            val docId = item.id.ifBlank { item.productId }
            val result = repository.updateCartQuantity(docId, nextQuantity)
            result.onFailure {
                _snackbarMessage.value = friendlyFirestoreMessage(it, "Could not update quantity.")
            }
        }
    }

    fun removeFromCart(item: CartItem) {
        viewModelScope.launch {
            val docId = item.id.ifBlank { item.productId }
            val result = repository.removeCartItem(docId)
            _snackbarMessage.value = result.fold(
                onSuccess = { "Removed from cart" },
                onFailure = { friendlyFirestoreMessage(it, "Could not remove item.") }
            )
        }
    }

    fun toggleFavorite(product: Product) {
        val isFav = product.id in favoriteIds.value
        viewModelScope.launch {
            val result = repository.toggleFavorite(product, isFav)
            _snackbarMessage.value = result.fold(
                onSuccess = { if (isFav) "Removed from saved gear" else "Saved to wishlist" },
                onFailure = { friendlyFirestoreMessage(it, "Could not update wishlist.") }
            )
        }
    }

    fun placeOrder(
        cartItems: List<CartItem>,
        buyerName: String,
        contactNumber: String,
        shippingAddress: String,
        paymentMethod: String,
        paymentRef: String = "",
        onSuccess: (String) -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.placeOrder(
                cartItems = cartItems,
                buyerName = buyerName,
                contactNumber = contactNumber,
                shippingAddress = shippingAddress,
                paymentMethod = paymentMethod,
                paymentRef = paymentRef
            )
            _isBusy.value = false
            result.fold(
                onSuccess = { orderNumber ->
                    _snackbarMessage.value = if (paymentMethod == "GCash") {
                        "Order $orderNumber placed • GCash Payment Auto-Approved!"
                    } else {
                        "Order $orderNumber placed!"
                    }
                    onSuccess(orderNumber)
                },
                onFailure = { err ->
                    _snackbarMessage.value = friendlyFirestoreMessage(err, err.message ?: "Checkout failed.")
                }
            )
        }
    }

    fun advanceOrderStatus(order: OrderRecord, nextStatus: OrderStatus) {
        viewModelScope.launch {
            val result = repository.advanceOrderStatus(order, nextStatus)
            _snackbarMessage.value = result.fold(
                onSuccess = { "Order marked as ${nextStatus.label}" },
                onFailure = { friendlyFirestoreMessage(it, "Unable to update order status.") }
            )
        }
    }

    fun publishListing(
        editingProductId: String?,
        sellerName: String,
        title: String,
        description: String,
        category: String,
        condition: String,
        pricePhp: Long,
        stock: Long,
        specs: String,
        imageKey: String,
        status: String = "active",
        onDone: () -> Unit
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val cleanSeller = sellerName.trim().ifBlank {
                (profileState.value as? UiState.Success)?.data?.shopName?.ifBlank { null }
                    ?: (profileState.value as? UiState.Success)?.data?.displayName?.ifBlank { null }
                    ?: initialDisplayName.ifBlank { "Obito Seller" }
            }
            val result = if (editingProductId.isNullOrBlank()) {
                repository.createProduct(
                    sellerName = cleanSeller,
                    title = title,
                    description = description,
                    category = category,
                    condition = condition,
                    pricePhp = pricePhp,
                    stock = stock,
                    specs = specs,
                    imageKey = imageKey
                ).map { Unit }
            } else {
                repository.updateProduct(
                    productId = editingProductId,
                    sellerName = cleanSeller,
                    title = title,
                    description = description,
                    category = category,
                    condition = condition,
                    pricePhp = pricePhp,
                    stock = stock,
                    specs = specs,
                    imageKey = imageKey,
                    status = status
                )
            }
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = if (editingProductId == null) {
                        "Listing published to Obito Marketplace!"
                    } else {
                        "Listing updated!"
                    }
                    onDone()
                },
                onFailure = { err ->
                    _snackbarMessage.value = friendlyFirestoreMessage(err, err.message ?: "Failed to save listing.")
                }
            )
        }
    }

    fun deleteListing(product: Product) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteProduct(product.id)
            _isBusy.value = false
            _snackbarMessage.value = result.fold(
                onSuccess = { "Listing deleted" },
                onFailure = { friendlyFirestoreMessage(it, "Could not delete listing.") }
            )
        }
    }

    fun saveProfile(
        displayName: String,
        shopName: String,
        phone: String,
        address: String,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveUserProfile(displayName, shopName, phone, address)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "Account profile saved"
                    onSaved()
                },
                onFailure = { err ->
                    _snackbarMessage.value = friendlyFirestoreMessage(err, err.message ?: "Could not save profile.")
                }
            )
        }
    }

    fun saveSellerPayment(
        gcashName: String,
        gcashNumber: String,
        gcashQrBase64: String,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveSellerPaymentProfile(gcashName, gcashNumber, gcashQrBase64)
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "GCash QR & payment details saved!"
                    onSaved()
                },
                onFailure = { err ->
                    _snackbarMessage.value = friendlyFirestoreMessage(err, err.message ?: "Could not save GCash details.")
                }
            )
        }
    }

    fun saveStoreConfig(
        shopName: String,
        announcement: String,
        gcashName: String,
        gcashNumber: String,
        gcashQrBase64: String,
        contactPhone: String,
        socialLink: String,
        onSaved: () -> Unit = {}
    ) {
        if (!isSellerAdmin) {
            _snackbarMessage.value = "Only the store owner can update store settings."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveStoreConfig(
                shopName = shopName,
                announcement = announcement,
                gcashName = gcashName,
                gcashNumber = gcashNumber,
                gcashQrBase64 = gcashQrBase64,
                contactPhone = contactPhone,
                socialLink = socialLink
            )
            // Keep legacy sellerPayment doc synced too so older lookups stay consistent
            if (result.isSuccess) {
                repository.saveSellerPaymentProfile(gcashName, gcashNumber, gcashQrBase64)
            }
            _isBusy.value = false
            result.fold(
                onSuccess = {
                    _snackbarMessage.value = "Official store settings & GCash QR published!"
                    onSaved()
                },
                onFailure = { err ->
                    _snackbarMessage.value = friendlyFirestoreMessage(err, err.message ?: "Could not save store settings.")
                }
            )
        }
    }

    fun suggestedShipping(subtotal: Long): Long =
        if (subtotal >= GearConstants.FREE_SHIPPING_THRESHOLD_PHP || subtotal <= 0L) 0L
        else GearConstants.STANDARD_SHIPPING_PHP
}
