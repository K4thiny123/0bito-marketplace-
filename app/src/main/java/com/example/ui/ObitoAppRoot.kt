package com.example.ui.screens

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddBusiness
import androidx.compose.material.icons.outlined.LocalShipping
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.rounded.AddBusiness
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.R
import com.example.auth.signOutUser
import com.example.data.GearConstants
import com.example.data.MarketplaceRepository
import com.example.data.UiState
import com.example.ui.AiAssistantViewModel
import com.example.ui.MarketplaceViewModel
import com.example.ui.components.WelcomeSplashOverlay
import com.example.ui.theme.ObitoMarketplaceTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

private const val ROUTE_SHOP = "shop"
private const val ROUTE_CART = "cart"
private const val ROUTE_SELL = "sell"
private const val ROUTE_ORDERS = "orders"
private const val ROUTE_PROFILE = "profile"

private data class NavTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val APP_TABS = listOf(
    NavTab(ROUTE_SHOP, R.string.nav_shop, Icons.Rounded.Storefront, Icons.Outlined.Storefront),
    NavTab(ROUTE_CART, R.string.nav_cart, Icons.Rounded.ShoppingCart, Icons.Outlined.ShoppingCart),
    NavTab(ROUTE_SELL, R.string.nav_sell, Icons.Rounded.AddBusiness, Icons.Outlined.AddBusiness),
    NavTab(ROUTE_ORDERS, R.string.nav_orders, Icons.Rounded.LocalShipping, Icons.Outlined.LocalShipping),
    NavTab(ROUTE_PROFILE, R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person)
)

@Composable
fun ObitoAppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var showWelcomeSplash by remember { mutableStateOf(true) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    ObitoMarketplaceTheme {
        Box(modifier = Modifier.fillMaxSize()) {
            val user = currentUser
            if (user == null) {
                AuthScreen(
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser }
                )
            } else {
                val uid = user.uid
                key(uid) {
                    val context = LocalContext.current.applicationContext
                    val displayName = user.displayName.orEmpty().ifBlank {
                        user.email?.substringBefore("@").orEmpty().ifBlank { "Angler" }
                    }
                    val isSellerAdmin = GearConstants.isOwnerEmail(user.email)
                    val viewModel: MarketplaceViewModel = viewModel(
                        key = uid,
                        factory = viewModelFactory {
                            initializer {
                                MarketplaceViewModel(
                                    repository = MarketplaceRepository(context),
                                    currentUserId = uid,
                                    initialDisplayName = displayName,
                                    isSellerAdmin = isSellerAdmin
                                )
                            }
                        }
                    )
                    val aiViewModel: AiAssistantViewModel = viewModel(key = "ai_$uid")
                    ObitoMainScaffold(
                        viewModel = viewModel,
                        aiViewModel = aiViewModel,
                        userEmail = user.email.orEmpty(),
                        initialDisplayName = displayName,
                        isSellerAdmin = isSellerAdmin,
                        onSignedOut = { currentUser = null }
                    )
                }
            }

            WelcomeSplashOverlay(
                visible = showWelcomeSplash,
                storeName = stringResource(R.string.app_name),
                onFinish = { showWelcomeSplash = false }
            )
        }
    }
}

@Composable
private fun ObitoMainScaffold(
    viewModel: MarketplaceViewModel,
    aiViewModel: AiAssistantViewModel,
    userEmail: String,
    initialDisplayName: String,
    isSellerAdmin: Boolean,
    onSignedOut: () -> Unit
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_SHOP
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val visibleTabs = remember(isSellerAdmin) {
        if (isSellerAdmin) APP_TABS else APP_TABS.filter { it.route != ROUTE_SELL }
    }

    val catalogProducts by viewModel.catalogProducts.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val selectedSort by viewModel.selectedSort.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val favoriteIds by viewModel.favoriteIds.collectAsStateWithLifecycle()
    val selectedProduct by viewModel.selectedProduct.collectAsStateWithLifecycle()
    val cartBadgeCount by viewModel.cartBadgeCount.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val cartState by viewModel.cartState.collectAsStateWithLifecycle()
    val sellerState by viewModel.sellerProductsState.collectAsStateWithLifecycle()
    val visibleOrders by viewModel.visibleOrders.collectAsStateWithLifecycle()
    val liveCartActivityState by viewModel.liveCartActivityState.collectAsStateWithLifecycle()
    val ownerOrdersBadgeCount by viewModel.ownerOrdersBadgeCount.collectAsStateWithLifecycle()
    val favoritesState by viewModel.favoritesState.collectAsStateWithLifecycle()
    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val storeConfigState by viewModel.storeConfigState.collectAsStateWithLifecycle()
    val myPaymentProfileState by viewModel.myPaymentProfileState.collectAsStateWithLifecycle()
    val checkoutSellerPayment by viewModel.checkoutSellerPayment.collectAsStateWithLifecycle()

    val cartItems = (cartState as? UiState.Success)?.data.orEmpty()
    val sellerProducts = (sellerState as? UiState.Success)?.data.orEmpty()
    val liveCartItems = (liveCartActivityState as? UiState.Success)?.data.orEmpty()
    val favorites = (favoritesState as? UiState.Success)?.data.orEmpty()
    val profile = (profileState as? UiState.Success)?.data
    val storeConfig = (storeConfigState as? UiState.Success)?.data
    val myPaymentProfile = (myPaymentProfileState as? UiState.Success)?.data
    val activeStoreName = storeConfig?.shopName?.ifBlank { null } ?: stringResource(R.string.app_name)

    val aiMessages by aiViewModel.messages.collectAsStateWithLifecycle()
    val aiInputState by aiViewModel.inputState.collectAsStateWithLifecycle()
    var showAiAssistant by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.consumeMessage()
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        cartCount = cartBadgeCount,
                                        ordersAlertCount = if (isSellerAdmin) ownerOrdersBadgeCount else 0
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer
                                ),
                                modifier = Modifier.testTag("nav_${tab.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        visibleTabs.forEach { tab ->
                            val selected = currentRoute == tab.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateToTab(tab.route) },
                                icon = {
                                    TabIconWithBadge(
                                        tab = tab,
                                        selected = selected,
                                        cartCount = cartBadgeCount,
                                        ordersAlertCount = if (isSellerAdmin) ownerOrdersBadgeCount else 0
                                    )
                                },
                                label = { Text(stringResource(tab.labelRes)) }
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_SHOP,
                    enterTransition = {
                        fadeIn(tween(220)) + slideInHorizontally(
                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                            initialOffsetX = { it / 18 }
                        )
                    },
                    exitTransition = {
                        fadeOut(tween(180)) + slideOutHorizontally(
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                            targetOffsetX = { -it / 24 }
                        )
                    },
                    popEnterTransition = {
                        fadeIn(tween(220)) + slideInHorizontally(
                            animationSpec = tween(260, easing = FastOutSlowInEasing),
                            initialOffsetX = { -it / 18 }
                        )
                    },
                    popExitTransition = {
                        fadeOut(tween(180)) + slideOutHorizontally(
                            animationSpec = tween(220, easing = FastOutSlowInEasing),
                            targetOffsetX = { it / 24 }
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_SHOP) {
                        ShopScreen(
                            products = catalogProducts,
                            selectedCategory = selectedCategory,
                            selectedSort = selectedSort,
                            searchQuery = searchQuery,
                            favoriteIds = favoriteIds,
                            selectedProduct = selectedProduct,
                            isSellerAdmin = isSellerAdmin,
                            storeAnnouncement = storeConfig?.announcement.orEmpty(),
                            storeName = activeStoreName,
                            onCategorySelected = viewModel::setCategory,
                            onSortSelected = viewModel::setSort,
                            onSearchChanged = viewModel::setSearchQuery,
                            onProductClick = viewModel::openProduct,
                            onDismissProduct = viewModel::closeProduct,
                            onToggleFavorite = viewModel::toggleFavorite,
                            onAddToCart = viewModel::addToCart,
                            onNavigateToSell = { if (isSellerAdmin) navigateToTab(ROUTE_SELL) },
                            onOpenAi = { showAiAssistant = true }
                        )
                    }
                    composable(ROUTE_CART) {
                        CartScreen(
                            cartItems = cartItems,
                            profile = profile,
                            sellerPayment = checkoutSellerPayment,
                            initialName = initialDisplayName,
                            isBusy = isBusy,
                            onLoadSellerPayment = viewModel::loadSellerPaymentForCheckout,
                            onUpdateQuantity = viewModel::updateCartQuantity,
                            onRemoveItem = viewModel::removeFromCart,
                            onPlaceOrder = { name, phone, address, method, paymentRef, onSuccess ->
                                viewModel.placeOrder(
                                    cartItems = cartItems,
                                    buyerName = name,
                                    contactNumber = phone,
                                    shippingAddress = address,
                                    paymentMethod = method,
                                    paymentRef = paymentRef
                                ) {
                                    onSuccess()
                                    navigateToTab(ROUTE_ORDERS)
                                }
                            },
                            onExploreShop = { navigateToTab(ROUTE_SHOP) }
                        )
                    }
                    if (isSellerAdmin) {
                        composable(ROUTE_SELL) {
                            val sellerName = storeConfig?.shopName?.ifBlank { null }
                                ?: profile?.shopName?.ifBlank { null }
                                ?: profile?.displayName?.ifBlank { null }
                                ?: initialDisplayName
                            SellScreen(
                                sellerProducts = sellerProducts,
                                defaultSellerName = sellerName,
                                isBusy = isBusy,
                                onSaveListing = viewModel::publishListing,
                                onDeleteListing = viewModel::deleteListing
                            )
                        }
                    }
                    composable(ROUTE_ORDERS) {
                        OrdersScreen(
                            orders = visibleOrders,
                            isSellerAdmin = isSellerAdmin,
                            ownerUserId = viewModel.currentUserId,
                            liveCartItems = liveCartItems,
                            onAdvanceStatus = viewModel::advanceOrderStatus,
                            onExploreShop = { navigateToTab(ROUTE_SHOP) }
                        )
                    }
                    composable(ROUTE_PROFILE) {
                        ProfileScreen(
                            email = userEmail,
                            initialDisplayName = initialDisplayName,
                            isSellerAdmin = isSellerAdmin,
                            profile = profile,
                            storeConfig = storeConfig,
                            paymentProfile = myPaymentProfile,
                            favorites = favorites,
                            listingCount = sellerProducts.size,
                            orderCount = visibleOrders.size,
                            isBusy = isBusy,
                            onSaveProfile = { name, shop, phone, address ->
                                viewModel.saveProfile(name, shop, phone, address)
                            },
                            onSaveStoreConfig = { shopName, announcement, gcashName, gcashNumber, gcashQrBase64, contactPhone, socialLink ->
                                viewModel.saveStoreConfig(
                                    shopName = shopName,
                                    announcement = announcement,
                                    gcashName = gcashName,
                                    gcashNumber = gcashNumber,
                                    gcashQrBase64 = gcashQrBase64,
                                    contactPhone = contactPhone,
                                    socialLink = socialLink
                                )
                            },
                            onSignOut = {
                                signOutUser(
                                    credentialManager = credentialManager,
                                    scope = scope,
                                    onSignOutComplete = onSignedOut
                                )
                            }
                        )
                    }
                }
            }
        }
        }

        AiAssistantOverlay(
            visible = showAiAssistant,
            storeName = activeStoreName,
            catalogProducts = catalogProducts,
            messages = aiMessages,
            inputState = aiInputState,
            onSendMessage = { question ->
                aiViewModel.sendMessage(question, catalogProducts, activeStoreName)
            },
            onRetry = {
                aiViewModel.retryLastMessage(catalogProducts, activeStoreName)
            },
            onClearChat = aiViewModel::clearChat,
            onOpenProduct = { product ->
                navigateToTab(ROUTE_SHOP)
                viewModel.openProduct(product)
            },
            onDismiss = { showAiAssistant = false }
        )
    }
}

@Composable
private fun TabIconWithBadge(
    tab: NavTab,
    selected: Boolean,
    cartCount: Int,
    ordersAlertCount: Int = 0
) {
    val icon = if (selected) tab.selectedIcon else tab.unselectedIcon
    val badgeCount = when (tab.route) {
        ROUTE_CART -> cartCount
        ROUTE_ORDERS -> ordersAlertCount
        else -> 0
    }
    if (badgeCount > 0) {
        BadgedBox(
            badge = {
                Badge(
                    containerColor = if (tab.route == ROUTE_ORDERS) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.secondary
                    },
                    contentColor = if (tab.route == ROUTE_ORDERS) {
                        MaterialTheme.colorScheme.onTertiary
                    } else {
                        MaterialTheme.colorScheme.onSecondary
                    }
                ) {
                    Text(if (badgeCount > 99) "99+" else badgeCount.toString())
                }
            }
        ) {
            Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
        }
    } else {
        Icon(imageVector = icon, contentDescription = stringResource(tab.labelRes))
    }
}
