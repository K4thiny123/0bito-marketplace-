package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.PauseCircleOutline
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.GearConstants
import com.example.data.ListingStatus
import com.example.data.Product
import com.example.ui.components.EmptyStatePanel
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SellScreen(
    sellerProducts: List<Product>,
    defaultSellerName: String,
    isBusy: Boolean,
    onSaveListing: (
        editingId: String?,
        sellerName: String,
        title: String,
        description: String,
        category: String,
        condition: String,
        pricePhp: Long,
        stock: Long,
        specs: String,
        imageKey: String,
        status: String,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteListing: (Product) -> Unit
) {
    var showFormSheet by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var pendingDelete by remember { mutableStateOf<Product?>(null) }

    val activeCount = sellerProducts.count { it.status == ListingStatus.ACTIVE.wireValue }
    val totalStock = sellerProducts.sumOf { it.stock }
    val inventoryValue = sellerProducts.sumOf { it.pricePhp * it.stock }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    editingProduct = null
                    showFormSheet = true
                },
                containerColor = MaterialTheme.colorScheme.secondary,
                contentColor = MaterialTheme.colorScheme.onSecondary,
                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                text = { Text("Sell Gear") },
                modifier = Modifier.testTag("sell_gear_fab")
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column {
                    Text(
                        text = "Seller Business Hub",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Manage your Obito Marketplace fishing gear inventory",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // KPI Summary Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SellerKpiCard(
                        label = "Active",
                        value = activeCount.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    SellerKpiCard(
                        label = "Units",
                        value = totalStock.toString(),
                        modifier = Modifier.weight(1f)
                    )
                    SellerKpiCard(
                        label = "Stock Value",
                        value = GearConstants.formatPhp(inventoryValue),
                        modifier = Modifier.weight(1.4f)
                    )
                }
            }

            if (sellerProducts.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Storefront,
                        title = stringResource(R.string.empty_listings_title),
                        subtitle = stringResource(R.string.empty_listings_subtitle),
                        actionLabel = "Publish First Item",
                        onAction = {
                            editingProduct = null
                            showFormSheet = true
                        }
                    )
                }
            } else {
                items(sellerProducts, key = { it.id }) { product ->
                    val status = ListingStatus.fromWire(product.status)
                    val (statusBg, statusFg) = when (status) {
                        ListingStatus.ACTIVE -> SuccessGreen.copy(alpha = 0.14f) to SuccessGreen
                        ListingStatus.PAUSED -> WarningAmber.copy(alpha = 0.14f) to WarningAmber
                        ListingStatus.SOLD_OUT -> MaterialTheme.colorScheme.error.copy(alpha = 0.12f) to MaterialTheme.colorScheme.error
                    }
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
                                painter = painterResource(id = GearConstants.drawableForKey(product.imageKey)),
                                contentDescription = product.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = product.category,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Surface(color = statusBg, shape = RoundedCornerShape(50.dp)) {
                                        Text(
                                            text = status.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = statusFg,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = product.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${GearConstants.formatPhp(product.pricePhp)} • ${product.stock} in stock",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    IconButton(
                                        onClick = {
                                            val nextStatus = if (status == ListingStatus.ACTIVE) {
                                                ListingStatus.PAUSED.wireValue
                                            } else {
                                                ListingStatus.ACTIVE.wireValue
                                            }
                                            onSaveListing(
                                                product.id,
                                                product.sellerName,
                                                product.title,
                                                product.description,
                                                product.category,
                                                product.condition,
                                                product.pricePhp,
                                                product.stock,
                                                product.specs,
                                                product.imageKey,
                                                nextStatus
                                            ) {}
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (status == ListingStatus.ACTIVE) {
                                                Icons.Rounded.PauseCircleOutline
                                            } else {
                                                Icons.Rounded.PlayCircleOutline
                                            },
                                            contentDescription = if (status == ListingStatus.ACTIVE) "Pause listing" else "Activate listing",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingProduct = product
                                            showFormSheet = true
                                        },
                                        modifier = Modifier.testTag("edit_listing_${product.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = "Edit ${product.title}",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    IconButton(
                                        onClick = { pendingDelete = product },
                                        modifier = Modifier.testTag("delete_listing_${product.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete ${product.title}",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFormSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { if (!isBusy) showFormSheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            ListingFormSheet(
                existing = editingProduct,
                defaultSellerName = defaultSellerName,
                isBusy = isBusy,
                onSubmit = { sellerName, title, desc, cat, cond, price, stock, specs, imageKey, status ->
                    onSaveListing(
                        editingProduct?.id,
                        sellerName,
                        title,
                        desc,
                        cat,
                        cond,
                        price,
                        stock,
                        specs,
                        imageKey,
                        status
                    ) {
                        showFormSheet = false
                    }
                }
            )
        }
    }

    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            icon = { Icon(Icons.Rounded.Inventory2, contentDescription = null) },
            title = { Text("Delete Listing?") },
            text = { Text("Remove \"${pendingDelete?.title}\" from Obito Marketplace? This cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDelete?.let(onDeleteListing)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun SellerKpiCard(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ListingFormSheet(
    existing: Product?,
    defaultSellerName: String,
    isBusy: Boolean,
    onSubmit: (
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
    ) -> Unit
) {
    var title by remember(existing?.id) { mutableStateOf(existing?.title.orEmpty()) }
    var sellerName by remember(existing?.id) { mutableStateOf(existing?.sellerName?.ifBlank { defaultSellerName } ?: defaultSellerName) }
    var category by remember(existing?.id) { mutableStateOf(existing?.category ?: "Rods") }
    var condition by remember(existing?.id) { mutableStateOf(existing?.condition ?: "Brand New") }
    var priceText by remember(existing?.id) { mutableStateOf(existing?.pricePhp?.toString().orEmpty()) }
    var stockText by remember(existing?.id) { mutableStateOf(existing?.stock?.toString() ?: "5") }
    var specs by remember(existing?.id) { mutableStateOf(existing?.specs.orEmpty()) }
    var description by remember(existing?.id) { mutableStateOf(existing?.description.orEmpty()) }
    var imageKey by remember(existing?.id) {
        mutableStateOf(existing?.imageKey ?: GearConstants.defaultImageKeyForCategory("Rods"))
    }
    var pickedPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) pickedPhotoUri = uri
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
            text = if (existing == null) "Publish Fishing Gear" else "Edit Listing",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onSurface
        )

        // Photo Picker preview + marketplace thumbnail selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .clickable {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                if (pickedPhotoUri != null) {
                    AsyncImage(
                        model = pickedPhotoUri,
                        contentDescription = "Selected gear photo preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Image(
                        painter = painterResource(id = GearConstants.drawableForKey(imageKey)),
                        contentDescription = "Listing cover preview",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Gear Photo Style",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = "Pick a marketplace photo preset below or preview a gallery photo.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                ) {
                    Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Preview Photo")
                }
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GearConstants.IMAGE_PRESETS) { preset ->
                val selected = preset.key == imageKey
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .width(78.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            pickedPhotoUri = null
                            imageKey = preset.key
                        }
                        .padding(2.dp)
                ) {
                    Image(
                        painter = painterResource(id = GearConstants.drawableForKey(preset.key)),
                        contentDescription = preset.label,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(4f / 3f)
                            .clip(RoundedCornerShape(10.dp))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(10.dp)
                            )
                    )
                    Text(
                        text = preset.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = if (selected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Product Name") },
            placeholder = { Text("e.g., Shimano FX 4000 Spinning Reel") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("listing_title_input")
        )

        OutlinedTextField(
            value = sellerName,
            onValueChange = { sellerName = it },
            label = { Text("Shop / Seller Name") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        Text(text = "Category", style = MaterialTheme.typography.labelLarge)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(GearConstants.PRODUCT_CATEGORIES) { cat ->
                FilterChip(
                    selected = cat == category,
                    onClick = {
                        category = cat
                        if (existing == null && pickedPhotoUri == null) {
                            imageKey = GearConstants.defaultImageKeyForCategory(cat)
                        }
                    },
                    label = { Text(cat) },
                    shape = RoundedCornerShape(50.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
            }
        }

        Text(text = "Condition", style = MaterialTheme.typography.labelLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GearConstants.CONDITIONS.forEach { cond ->
                FilterChip(
                    selected = cond == condition,
                    onClick = { condition = cond },
                    label = { Text(cond) },
                    shape = RoundedCornerShape(50.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiary,
                        selectedLabelColor = MaterialTheme.colorScheme.onTertiary
                    )
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedTextField(
                value = priceText,
                onValueChange = { priceText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Price (₱)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("listing_price_input")
            )
            OutlinedTextField(
                value = stockText,
                onValueChange = { stockText = it.filter { ch -> ch.isDigit() } },
                label = { Text("Stock Qty") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .weight(1f)
                    .testTag("listing_stock_input")
            )
        }

        OutlinedTextField(
            value = specs,
            onValueChange = { specs = it },
            label = { Text("Specs (Optional)") },
            placeholder = { Text("e.g., 7'0\" • MH • 10–20 lb") },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = description,
            onValueChange = { description = it },
            label = { Text("Description") },
            placeholder = { Text("Condition notes, target species, included accessories...") },
            minLines = 2,
            maxLines = 4,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        if (errorMsg != null) {
            Text(
                text = errorMsg.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Button(
            onClick = {
                val price = priceText.toLongOrNull() ?: 0L
                val stock = stockText.toLongOrNull() ?: -1L
                when {
                    title.trim().length < 2 -> errorMsg = "Enter a product name (at least 2 characters)."
                    price !in 1L..500_000L -> errorMsg = "Enter a valid price between ₱1 and ₱500,000."
                    stock !in 0L..10_000L -> errorMsg = "Enter a valid stock quantity."
                    else -> {
                        errorMsg = null
                        onSubmit(
                            sellerName.trim().ifBlank { defaultSellerName },
                            title.trim(),
                            description.trim(),
                            category,
                            condition,
                            price,
                            stock,
                            specs.trim(),
                            imageKey,
                            existing?.status ?: ListingStatus.ACTIVE.wireValue
                        )
                    }
                }
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("publish_listing_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    color = MaterialTheme.colorScheme.onSecondary,
                    strokeWidth = 2.dp
                )
            } else {
                Text(
                    text = if (existing == null) "Publish to Obito Marketplace" else "Save Changes",
                    style = MaterialTheme.typography.labelLarge
                )
            }
        }
    }
}
