package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CartActivity
import com.example.data.FavoriteItem
import com.example.data.GearConstants
import com.example.data.OrderRecord
import com.example.data.OrderStatus
import com.example.data.PaymentStatus
import com.example.data.SellerPaymentProfile
import com.example.data.StoreConfig
import com.example.data.UserProfile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.LiveCartsPanel
import com.example.ui.components.OrderStatusChip
import com.example.ui.components.QrCodeZoomDialog
import com.example.ui.components.decodeBase64ToImageBitmap
import com.example.ui.components.encodeImageUriToBase64
import com.example.ui.theme.SuccessGreen
import kotlinx.coroutines.launch

@Composable
fun OrdersScreen(
    orders: List<OrderRecord>,
    isSellerAdmin: Boolean = false,
    ownerUserId: String = "",
    liveCartItems: List<CartActivity> = emptyList(),
    onAdvanceStatus: (OrderRecord, OrderStatus) -> Unit,
    onExploreShop: () -> Unit
) {
    val context = LocalContext.current
    var ownerMode by remember { mutableStateOf("Orders") }
    var filter by remember { mutableStateOf("All") }
    val activeBuyerCartCount = remember(liveCartItems) {
        liveCartItems.map { it.userId }.distinct().size
    }
    val filtered = remember(orders, filter) {
        when (filter) {
            "Active" -> orders.filter {
                val st = OrderStatus.fromWire(it.status)
                st == OrderStatus.PENDING || st == OrderStatus.PACKED || st == OrderStatus.SHIPPED
            }
            "Completed" -> orders.filter {
                val st = OrderStatus.fromWire(it.status)
                st == OrderStatus.DELIVERED || st == OrderStatus.CANCELLED
            }
            else -> orders
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = if (isSellerAdmin) "Store Orders & Live Carts" else "Orders & Deliveries",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = if (isSellerAdmin) {
                    "${orders.size} customer ${if (orders.size == 1) "order" else "orders"} • $activeBuyerCartCount live ${if (activeBuyerCartCount == 1) "cart" else "carts"}"
                } else {
                    "${orders.size} total ${if (orders.size == 1) "order" else "orders"} on Obito Marketplace"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isSellerAdmin) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = ownerMode == "Orders",
                        onClick = { ownerMode = "Orders" },
                        label = { Text("Orders (${orders.size})") },
                        shape = RoundedCornerShape(50.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondary,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondary
                        ),
                        modifier = Modifier.testTag("owner_tab_orders")
                    )
                    FilterChip(
                        selected = ownerMode == "Carts",
                        onClick = { ownerMode = "Carts" },
                        label = { Text("Live Carts ($activeBuyerCartCount)") },
                        shape = RoundedCornerShape(50.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiary,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiary
                        ),
                        modifier = Modifier.testTag("owner_tab_live_carts")
                    )
                }
            }

            if (!isSellerAdmin || ownerMode == "Orders") {
                Spacer(modifier = Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("All", "Active", "Completed").forEach { tab ->
                        FilterChip(
                            selected = filter == tab,
                            onClick = { filter = tab },
                            label = { Text(tab) },
                            shape = RoundedCornerShape(50.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }
            }
        }

        if (isSellerAdmin && ownerMode == "Carts") {
            LiveCartsPanel(
                cartActivities = liveCartItems,
                ownerUserId = ownerUserId,
                modifier = Modifier.weight(1f)
            )
        } else if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.ReceiptLong,
                title = stringResource(R.string.empty_orders_title),
                subtitle = stringResource(R.string.empty_orders_subtitle),
                actionLabel = "Shop Fishing Gear",
                onAction = onExploreShop,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(filtered, key = { it.id }) { order ->
                    val status = OrderStatus.fromWire(order.status)
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = order.orderNumber,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                OrderStatusChip(status = status)
                            }

                            order.itemLines.take(4).forEach { line ->
                                Text(
                                    text = "• $line",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (order.itemLines.size > 4) {
                                Text(
                                    text = "+ ${order.itemLines.size - 4} more item(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            HorizontalDivider()

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "${order.buyerName} • ${order.shippingAddress}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (isSellerAdmin && order.contactNumber.isNotBlank()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Phone,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = order.contactNumber,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                            clipboard.setPrimaryClip(ClipData.newPlainText("Buyer Phone", order.contactNumber))
                                            Toast.makeText(context, "Copied ${order.contactNumber}", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = "Copy buyer phone number",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Payments,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${order.paymentMethod} • ${order.itemCount} pc(s)",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = GearConstants.formatPhp(order.totalPhp),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            if (order.paymentStatus == PaymentStatus.APPROVED.wireValue || order.paymentRef.isNotBlank()) {
                                Surface(
                                    color = SuccessGreen.copy(alpha = 0.12f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Verified,
                                            contentDescription = "Payment auto-approved",
                                            tint = SuccessGreen,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = buildString {
                                                append("Paid • Auto-Approved")
                                                if (order.paymentRef.isNotBlank()) {
                                                    append("  •  Ref: ${order.paymentRef}")
                                                }
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = SuccessGreen,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            val nextStatus = when (status) {
                                OrderStatus.PENDING -> OrderStatus.PACKED to "Mark Packed"
                                OrderStatus.PACKED -> OrderStatus.SHIPPED to "Mark Shipped"
                                OrderStatus.SHIPPED -> OrderStatus.DELIVERED to "Confirm Delivery"
                                else -> null
                            }

                            if (nextStatus != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (status == OrderStatus.PENDING || status == OrderStatus.PACKED) {
                                        TextButton(onClick = { onAdvanceStatus(order, OrderStatus.CANCELLED) }) {
                                            Text("Cancel", color = MaterialTheme.colorScheme.error)
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                    }
                                    Button(
                                        onClick = { onAdvanceStatus(order, nextStatus.first) },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary
                                        ),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Rounded.LocalShipping, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(nextStatus.second, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    email: String,
    initialDisplayName: String,
    isSellerAdmin: Boolean,
    profile: UserProfile?,
    storeConfig: StoreConfig?,
    paymentProfile: SellerPaymentProfile?,
    favorites: List<FavoriteItem>,
    listingCount: Int,
    orderCount: Int,
    isBusy: Boolean,
    onSaveProfile: (displayName: String, shopName: String, phone: String, address: String) -> Unit,
    onSaveStoreConfig: (
        shopName: String,
        announcement: String,
        gcashName: String,
        gcashNumber: String,
        gcashQrBase64: String,
        contactPhone: String,
        socialLink: String
    ) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var displayName by remember { mutableStateOf(profile?.displayName?.ifBlank { initialDisplayName } ?: initialDisplayName) }
    var shopName by remember { mutableStateOf(profile?.shopName.orEmpty()) }
    var phone by remember { mutableStateOf(profile?.phone.orEmpty()) }
    var address by remember { mutableStateOf(profile?.address.orEmpty()) }

    var officialShopName by remember { mutableStateOf(storeConfig?.shopName?.ifBlank { GearConstants.OFFICIAL_SELLER_NAME } ?: GearConstants.OFFICIAL_SELLER_NAME) }
    var announcement by remember { mutableStateOf(storeConfig?.announcement.orEmpty()) }
    var gcashName by remember { mutableStateOf(storeConfig?.gcashName?.ifBlank { paymentProfile?.gcashName.orEmpty() } ?: paymentProfile?.gcashName.orEmpty()) }
    var gcashNumber by remember { mutableStateOf(storeConfig?.gcashNumber?.ifBlank { paymentProfile?.gcashNumber.orEmpty() } ?: paymentProfile?.gcashNumber.orEmpty()) }
    var gcashQrBase64 by remember { mutableStateOf(storeConfig?.gcashQrBase64?.ifBlank { paymentProfile?.gcashQrBase64.orEmpty() } ?: paymentProfile?.gcashQrBase64.orEmpty()) }
    var contactPhone by remember { mutableStateOf(storeConfig?.contactPhone.orEmpty()) }
    var socialLink by remember { mutableStateOf(storeConfig?.socialLink.orEmpty()) }
    var qrEncoding by remember { mutableStateOf(false) }
    var qrError by remember { mutableStateOf<String?>(null) }
    var showQrZoom by remember { mutableStateOf(false) }

    val qrPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                qrEncoding = true
                qrError = null
                val encoded = encodeImageUriToBase64(context, uri)
                qrEncoding = false
                if (encoded != null) {
                    gcashQrBase64 = encoded
                } else {
                    qrError = "Could not process that image. Please pick a smaller QR screenshot."
                }
            }
        }
    }

    LaunchedEffect(profile) {
        if (profile != null) {
            if (profile.displayName.isNotBlank()) displayName = profile.displayName
            shopName = profile.shopName
            phone = profile.phone
            address = profile.address
        }
    }

    LaunchedEffect(storeConfig, paymentProfile) {
        if (storeConfig != null) {
            if (storeConfig.shopName.isNotBlank()) officialShopName = storeConfig.shopName
            announcement = storeConfig.announcement
            gcashName = storeConfig.gcashName
            gcashNumber = storeConfig.gcashNumber
            gcashQrBase64 = storeConfig.gcashQrBase64
            contactPhone = storeConfig.contactPhone
            socialLink = storeConfig.socialLink
        } else if (paymentProfile != null) {
            gcashName = paymentProfile.gcashName
            gcashNumber = paymentProfile.gcashNumber
            gcashQrBase64 = paymentProfile.gcashQrBase64
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Profile Header Card
        Surface(
            color = MaterialTheme.colorScheme.primary,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.secondary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Person,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName.ifBlank { "Obito Angler" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Text(
                            text = email.ifBlank { "Google Account" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.78f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isSellerAdmin) {
                        ProfileStatPill(Icons.Rounded.Storefront, "$listingCount Listings", Modifier.weight(1f))
                    }
                    ProfileStatPill(Icons.Rounded.ReceiptLong, "$orderCount Orders", Modifier.weight(1f))
                    ProfileStatPill(Icons.Rounded.Favorite, "${favorites.size} Saved", Modifier.weight(1f))
                }
            }
        }

        // Saved Wishlist Horizontal Strip
        if (favorites.isNotEmpty()) {
            Text(
                text = "Saved Gear",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(favorites, key = { it.id.ifBlank { it.productId } }) { fav ->
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.width(150.dp)
                    ) {
                        Column {
                            Image(
                                painter = painterResource(id = GearConstants.drawableForKey(fav.imageKey)),
                                contentDescription = fav.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(86.dp)
                            )
                            Column(modifier = Modifier.padding(10.dp)) {
                                Text(
                                    text = fav.title,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = GearConstants.formatPhp(fav.pricePhp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Shop & Delivery Profile Form
        Card(
            shape = RoundedCornerShape(20.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = if (isSellerAdmin) "Shop & Delivery Details" else "Delivery Details",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                if (isSellerAdmin) {
                    OutlinedTextField(
                        value = shopName,
                        onValueChange = { shopName = it },
                        label = { Text("Seller Shop Name") },
                        placeholder = { Text("e.g., Obito Tackle PH") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text("Mobile Number") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = address,
                    onValueChange = { address = it },
                    label = { Text("Default Delivery Address") },
                    minLines = 2,
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = { onSaveProfile(displayName, shopName, phone, address) },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("save_profile_button")
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Profile", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // Official Store Support Card (shown to buyers when owner adds phone or social link)
        if (!isSellerAdmin && (storeConfig?.contactPhone.orEmpty().isNotBlank() || storeConfig?.socialLink.orEmpty().isNotBlank())) {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                        Text(
                            text = "Contact ${storeConfig?.shopName?.ifBlank { GearConstants.OFFICIAL_SELLER_NAME } ?: GearConstants.OFFICIAL_SELLER_NAME}",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    val supportPhone = storeConfig?.contactPhone.orEmpty()
                    if (supportPhone.isNotBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Phone,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(text = supportPhone, style = MaterialTheme.typography.bodyMedium)
                                }
                                IconButton(
                                    onClick = {
                                        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        clipboard.setPrimaryClip(ClipData.newPlainText("Store Phone", supportPhone))
                                        Toast.makeText(context, "Copied $supportPhone", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy store contact number",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                    val supportLink = storeConfig?.socialLink.orEmpty()
                    if (supportLink.startsWith("https://")) {
                        OutlinedButton(
                            onClick = {
                                try {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(supportLink)))
                                } catch (_: Exception) {
                                    Toast.makeText(context, "Could not open link", Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Message Store / Visit Page")
                        }
                    }
                }
            }
        }

        // Owner-Only Official Store & GCash QR Setup Card
        if (isSellerAdmin) {
            val previewQrBitmap = remember(gcashQrBase64) {
                gcashQrBase64.takeIf { it.isNotBlank() }?.let { decodeBase64ToImageBitmap(it) }
            }
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Store & GCash Setup (Owner Only)",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Synced live to all buyers — announcement, support link & GCash QR",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    OutlinedTextField(
                        value = officialShopName,
                        onValueChange = { officialShopName = it },
                        label = { Text("Official Store Name") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = announcement,
                        onValueChange = { announcement = it.take(160) },
                        label = { Text("Live Announcement Banner") },
                        placeholder = { Text("e.g., New Shimano reels dropped! Free shipping ₱2,500+") },
                        leadingIcon = { Icon(Icons.Rounded.Campaign, contentDescription = null) },
                        minLines = 1,
                        maxLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gcashName,
                        onValueChange = { gcashName = it },
                        label = { Text("GCash Account Name") },
                        placeholder = { Text("e.g., Juan Dela Cruz") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = gcashNumber,
                        onValueChange = { gcashNumber = it },
                        label = { Text("GCash Mobile Number") },
                        placeholder = { Text("09XX XXX XXXX") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = contactPhone,
                        onValueChange = { contactPhone = it },
                        label = { Text("Store Contact Number (Optional)") },
                        placeholder = { Text("Shown in buyer Account tab") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = socialLink,
                        onValueChange = { socialLink = it },
                        label = { Text("Facebook / Messenger Link (Optional)") },
                        placeholder = { Text("https://m.me/yourpage") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (previewQrBitmap != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                bitmap = previewQrBitmap,
                                contentDescription = "Your uploaded GCash QR code",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .size(92.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.White)
                                    .clickable { showQrZoom = true }
                                    .padding(6.dp)
                            )
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "GCash QR Ready",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = SuccessGreen,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tap image to preview full size",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = { gcashQrBase64 = "" },
                                    contentPadding = PaddingValues(0.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Remove QR", color = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            qrPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        enabled = !qrEncoding && !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("upload_gcash_qr_button")
                    ) {
                        if (qrEncoding) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Processing QR...")
                        } else {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (previewQrBitmap != null) "Replace GCash QR Photo" else "Upload GCash QR Photo")
                        }
                    }

                    if (qrError != null) {
                        Text(
                            text = qrError.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    Button(
                        onClick = {
                            onSaveStoreConfig(
                                officialShopName,
                                announcement,
                                gcashName,
                                gcashNumber,
                                gcashQrBase64,
                                contactPhone,
                                socialLink
                            )
                        },
                        enabled = !isBusy && !qrEncoding,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.tertiary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("save_gcash_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Publish Store & GCash Setup", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            if (showQrZoom && previewQrBitmap != null) {
                QrCodeZoomDialog(
                    title = "My GCash QR",
                    subtitle = listOf(gcashName, gcashNumber).filter { it.isNotBlank() }.joinToString(" • "),
                    bitmap = previewQrBitmap,
                    onDismiss = { showQrZoom = false }
                )
            }
        }

        OutlinedButton(
            onClick = onSignOut,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.sign_out), style = MaterialTheme.typography.labelLarge)
        }

        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun ProfileStatPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary,
                maxLines = 1
            )
        }
    }
}
