package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalShipping
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CartItem
import com.example.data.GearConstants
import com.example.data.SellerPaymentProfile
import com.example.data.UserProfile
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.QrCodeZoomDialog
import com.example.ui.components.decodeBase64ToImageBitmap
import com.example.ui.components.generateQrBitmap
import com.example.ui.theme.SuccessGreen
import kotlin.random.Random

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CartScreen(
    cartItems: List<CartItem>,
    profile: UserProfile?,
    sellerPayment: SellerPaymentProfile?,
    initialName: String,
    isBusy: Boolean,
    onLoadSellerPayment: (String) -> Unit,
    onUpdateQuantity: (CartItem, Long) -> Unit,
    onRemoveItem: (CartItem) -> Unit,
    onPlaceOrder: (buyerName: String, phone: String, address: String, paymentMethod: String, paymentRef: String, onSuccess: () -> Unit) -> Unit,
    onExploreShop: () -> Unit
) {
    var showCheckoutSheet by remember { mutableStateOf(false) }

    val subtotal = cartItems.sumOf { it.pricePhp * it.quantity }
    val shipping = if (subtotal >= GearConstants.FREE_SHIPPING_THRESHOLD_PHP || subtotal <= 0L) 0L else GearConstants.STANDARD_SHIPPING_PHP
    val total = subtotal + shipping
    val freeShipProgress = (subtotal.toFloat() / GearConstants.FREE_SHIPPING_THRESHOLD_PHP.toFloat()).coerceIn(0f, 1f)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Text(
                text = "Your Tackle Cart",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "${cartItems.sumOf { it.quantity }} ${if (cartItems.sumOf { it.quantity } == 1L) "item" else "items"} ready for checkout",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (cartItems.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Rounded.ShoppingCart,
                title = stringResource(R.string.empty_cart_title),
                subtitle = stringResource(R.string.empty_cart_subtitle),
                actionLabel = "Browse Fishing Gear",
                onAction = onExploreShop,
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Free Shipping Meter
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (shipping == 0L) Icons.Rounded.CheckCircle else Icons.Rounded.LocalShipping,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (shipping == 0L) {
                                        "You unlocked FREE nationwide shipping!"
                                    } else {
                                        "Add ${GearConstants.formatPhp(GearConstants.FREE_SHIPPING_THRESHOLD_PHP - subtotal)} more for FREE shipping"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            LinearProgressIndicator(
                                progress = { freeShipProgress },
                                color = MaterialTheme.colorScheme.tertiary,
                                trackColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(50.dp))
                            )
                        }
                    }
                }

                items(cartItems, key = { it.id.ifBlank { it.productId } }) { item ->
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Image(
                                painter = painterResource(id = GearConstants.drawableForKey(item.imageKey)),
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(76.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.sellerName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = GearConstants.formatPhp(item.pricePhp * item.quantity),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = { onUpdateQuantity(item, item.quantity - 1L) }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Remove,
                                                    contentDescription = "Decrease quantity",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            Text(
                                                text = item.quantity.toString(),
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                            IconButton(
                                                onClick = { onUpdateQuantity(item, (item.quantity + 1L).coerceAtMost(99L)) }
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Add,
                                                    contentDescription = "Increase quantity",
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }
                                    IconButton(
                                        onClick = { onRemoveItem(item) },
                                        modifier = Modifier.testTag("remove_cart_${item.productId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Remove ${item.title}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Bottom Checkout Summary
            Surface(
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SummaryRow("Subtotal", GearConstants.formatPhp(subtotal))
                    SummaryRow(
                        "Shipping",
                        if (shipping == 0L) "FREE" else GearConstants.formatPhp(shipping)
                    )
                    HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Total",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = GearConstants.formatPhp(total),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = { showCheckoutSheet = true },
                        shape = RoundedCornerShape(16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("proceed_checkout_button")
                    ) {
                        Text(
                            text = "Proceed to Checkout",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            }
        }
    }

    if (showCheckoutSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { if (!isBusy) showCheckoutSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            CheckoutSheetContent(
                subtotal = subtotal,
                shipping = shipping,
                total = total,
                primarySellerId = cartItems.firstOrNull()?.sellerId.orEmpty(),
                primarySellerName = cartItems.firstOrNull()?.sellerName.orEmpty().ifBlank { GearConstants.OFFICIAL_SELLER_NAME },
                sellerPayment = sellerPayment,
                onLoadSellerPayment = onLoadSellerPayment,
                defaultName = profile?.displayName?.ifBlank { initialName } ?: initialName,
                defaultPhone = profile?.phone.orEmpty(),
                defaultAddress = profile?.address.orEmpty(),
                isBusy = isBusy,
                onConfirm = { name, phone, address, method, paymentRef ->
                    onPlaceOrder(name, phone, address, method, paymentRef) {
                        showCheckoutSheet = false
                    }
                }
            )
        }
    }
}

@Composable
private fun SummaryRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun CheckoutSheetContent(
    subtotal: Long,
    shipping: Long,
    total: Long,
    primarySellerId: String,
    primarySellerName: String,
    sellerPayment: SellerPaymentProfile?,
    onLoadSellerPayment: (String) -> Unit,
    defaultName: String,
    defaultPhone: String,
    defaultAddress: String,
    isBusy: Boolean,
    onConfirm: (name: String, phone: String, address: String, method: String, paymentRef: String) -> Unit
) {
    var name by remember { mutableStateOf(defaultName) }
    var phone by remember { mutableStateOf(defaultPhone) }
    var address by remember { mutableStateOf(defaultAddress) }
    var paymentMethod by remember { mutableStateOf(GearConstants.PAYMENT_METHODS.first()) }
    var paymentRef by remember { mutableStateOf("") }
    var validationError by remember { mutableStateOf<String?>(null) }
    val paymentTag = remember { "OBT-PAY-${Random.nextInt(100000, 999999)}" }

    LaunchedEffect(paymentMethod, primarySellerId) {
        if (paymentMethod == "GCash") {
            onLoadSellerPayment(primarySellerId)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Checkout Order",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Recipient Full Name") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("checkout_name_input")
        )
        OutlinedTextField(
            value = phone,
            onValueChange = { phone = it },
            label = { Text("Mobile Number") },
            placeholder = { Text("09XX XXX XXXX") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("checkout_phone_input")
        )
        OutlinedTextField(
            value = address,
            onValueChange = { address = it },
            label = { Text("Complete Delivery Address") },
            placeholder = { Text("House/Street, Barangay, City, Province") },
            minLines = 2,
            maxLines = 3,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("checkout_address_input")
        )

        Text(
            text = "Payment Method",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GearConstants.PAYMENT_METHODS.forEach { method ->
                FilterChip(
                    selected = method == paymentMethod,
                    onClick = {
                        paymentMethod = method
                        validationError = null
                    },
                    label = { Text(method) },
                    shape = RoundedCornerShape(50.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("payment_chip_${method.lowercase().replace(" ", "_")}")
                )
            }
        }

        if (paymentMethod == "GCash") {
            GcashQrPaymentCard(
                totalPhp = total,
                paymentTag = paymentTag,
                sellerName = primarySellerName,
                sellerPayment = sellerPayment,
                paymentRef = paymentRef,
                onPaymentRefChange = {
                    paymentRef = it
                    if (validationError != null) validationError = null
                }
            )
        }

        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                SummaryRow("Items Subtotal", GearConstants.formatPhp(subtotal))
                SummaryRow("Shipping Fee", if (shipping == 0L) "FREE" else GearConstants.formatPhp(shipping))
                HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Total Due",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = GearConstants.formatPhp(total),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        if (validationError != null) {
            Text(
                text = validationError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = {
                when {
                    name.trim().isEmpty() -> validationError = "Please enter the recipient's name."
                    phone.trim().length < 5 -> validationError = "Please enter a valid mobile number."
                    address.trim().length < 5 -> validationError = "Please enter your delivery address."
                    paymentMethod == "GCash" && paymentRef.trim().length < 6 ->
                        validationError = "Please enter your GCash reference number (at least 6 characters)."
                    else -> {
                        validationError = null
                        onConfirm(
                            name.trim(),
                            phone.trim(),
                            address.trim(),
                            paymentMethod,
                            if (paymentMethod == "GCash") paymentRef.trim() else ""
                        )
                    }
                }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (paymentMethod == "GCash") SuccessGreen else MaterialTheme.colorScheme.secondary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("place_order_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onSecondary,
                    strokeWidth = 2.dp
                )
            } else {
                val ctaLabel = if (paymentMethod == "GCash") {
                    "I Paid via GCash • ${GearConstants.formatPhp(total)}"
                } else {
                    "Place Order • ${GearConstants.formatPhp(total)}"
                }
                Text(
                    text = ctaLabel,
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}

@Composable
private fun GcashQrPaymentCard(
    totalPhp: Long,
    paymentTag: String,
    sellerName: String,
    sellerPayment: SellerPaymentProfile?,
    paymentRef: String,
    onPaymentRefChange: (String) -> Unit
) {
    val context = LocalContext.current
    var zoomBitmap by remember { mutableStateOf<ImageBitmap?>(null) }

    val customQrBitmap = remember(sellerPayment?.gcashQrBase64) {
        sellerPayment?.gcashQrBase64?.takeIf { it.isNotBlank() }?.let { decodeBase64ToImageBitmap(it) }
    }
    val hasCustomQr = customQrBitmap != null
    val qrPayload = remember(paymentTag, totalPhp, sellerPayment?.gcashName, sellerPayment?.gcashNumber) {
        buildString {
            append("OBITO-GCASH|")
            append("REF:").append(paymentTag).append("|")
            append("AMT:PHP").append(totalPhp)
            val num = sellerPayment?.gcashNumber.orEmpty()
            if (num.isNotBlank()) append("|NUM:").append(num)
            val acct = sellerPayment?.gcashName.orEmpty()
            if (acct.isNotBlank()) append("|NAME:").append(acct)
        }
    }
    val displayedBitmap = remember(customQrBitmap, qrPayload) {
        customQrBitmap ?: generateQrBitmap(qrPayload, 512)
    }

    val displayName = sellerPayment?.gcashName?.ifBlank { sellerName } ?: sellerName
    val displayNumber = sellerPayment?.gcashNumber.orEmpty()

    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gcash_qr_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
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
                        imageVector = Icons.Rounded.QrCode2,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Scan to Pay via GCash",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Surface(
                    color = SuccessGreen.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(50.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Verified,
                            contentDescription = null,
                            tint = SuccessGreen,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Auto-Approve",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = SuccessGreen
                        )
                    }
                }
            }

            if (displayedBitmap != null) {
                Box(
                    modifier = Modifier
                        .size(196.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .clickable { zoomBitmap = displayedBitmap }
                        .padding(10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        bitmap = displayedBitmap,
                        contentDescription = "GCash QR code for payment",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(50.dp),
                        modifier = Modifier.align(Alignment.BottomEnd)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomIn,
                            contentDescription = "Tap to enlarge QR code",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .padding(5.dp)
                                .size(16.dp)
                        )
                    }
                }
            }

            Text(
                text = if (hasCustomQr) {
                    "Tap QR to zoom • Send ${GearConstants.formatPhp(totalPhp)} then enter your Ref. No."
                } else {
                    "Payment Ref QR ($paymentTag) • Sellers can upload their real GCash QR in Profile → GCash Setup"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (displayNumber.isNotBlank()) "GCash: $displayNumber" else "Ref Tag: $paymentTag",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            val toCopy = displayNumber.ifBlank { paymentTag }
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(ClipData.newPlainText("GCash", toCopy))
                            Toast.makeText(context, "Copied $toCopy", Toast.LENGTH_SHORT).show()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy GCash number",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            OutlinedTextField(
                value = paymentRef,
                onValueChange = { onPaymentRefChange(it.take(40)) },
                label = { Text("GCash Reference Number *") },
                placeholder = { Text("e.g. 1023456789012") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                supportingText = {
                    Text("Order payment is auto-approved on submit. Keep your receipt for seller check.")
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("gcash_ref_input")
            )
        }
    }

    val activeZoom = zoomBitmap
    if (activeZoom != null) {
        QrCodeZoomDialog(
            title = if (hasCustomQr) "GCash QR • $displayName" else "Payment Reference QR",
            subtitle = "Amount Due: ${GearConstants.formatPhp(totalPhp)}" +
                if (displayNumber.isNotBlank()) " • $displayNumber" else " • $paymentTag",
            bitmap = activeZoom,
            onDismiss = { zoomBitmap = null }
        )
    }
}
