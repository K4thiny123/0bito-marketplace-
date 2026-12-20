package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

object GearConstants {
    const val OFFICIAL_SELLER_ID = "obito_official"
    const val OFFICIAL_SELLER_NAME = "Obito Official Store"
    const val ADMIN_OWNER_EMAIL = "koujizendertakahashi@gmail.com"
    const val STANDARD_SHIPPING_PHP = 99L
    const val FREE_SHIPPING_THRESHOLD_PHP = 2500L

    fun isOwnerEmail(email: String?): Boolean =
        email?.trim()?.equals(ADMIN_OWNER_EMAIL, ignoreCase = true) == true

    val CATEGORIES = listOf("All", "Rods", "Reels", "Lures", "Lines", "Tackle", "Combos")
    val PRODUCT_CATEGORIES = listOf("Rods", "Reels", "Lures", "Lines", "Tackle", "Combos")
    val CONDITIONS = listOf("Brand New", "Like New", "Used")
    val PAYMENT_METHODS = listOf("COD", "GCash", "Bank Transfer")
    val IMAGE_PRESETS = listOf(
        ImagePreset("gear_rod_reel", "Rod & Reel"),
        ImagePreset("gear_lures", "Lure Box"),
        ImagePreset("gear_tackle_line", "Line & Tools"),
        ImagePreset("hero_fishing", "Coastal Setup")
    )

    fun formatPhp(amount: Long): String {
        val formatter = NumberFormat.getNumberInstance(Locale.US)
        return "₱${formatter.format(amount)}"
    }

    @DrawableRes
    fun drawableForKey(imageKey: String): Int = when (imageKey) {
        "hero_fishing" -> R.drawable.img_hero_fishing
        "gear_lures" -> R.drawable.img_gear_lures
        "gear_tackle_line" -> R.drawable.img_gear_tackle_line
        else -> R.drawable.img_gear_rod_reel
    }

    fun defaultImageKeyForCategory(category: String): String = when (category) {
        "Lures" -> "gear_lures"
        "Lines", "Tackle" -> "gear_tackle_line"
        "Combos" -> "hero_fishing"
        else -> "gear_rod_reel"
    }
}

data class ImagePreset(val key: String, val label: String)

enum class OrderStatus(val wireValue: String, val label: String) {
    PENDING("pending", "To Pack"),
    PACKED("packed", "Packed"),
    SHIPPED("shipped", "In Transit"),
    DELIVERED("delivered", "Delivered"),
    CANCELLED("cancelled", "Cancelled");

    companion object {
        fun fromWire(raw: String): OrderStatus =
            entries.firstOrNull { it.wireValue == raw } ?: PENDING
    }
}

enum class ListingStatus(val wireValue: String, val label: String) {
    ACTIVE("active", "Active"),
    PAUSED("paused", "Paused"),
    SOLD_OUT("sold_out", "Sold Out");

    companion object {
        fun fromWire(raw: String): ListingStatus =
            entries.firstOrNull { it.wireValue == raw } ?: ACTIVE
    }
}

enum class PaymentStatus(val wireValue: String, val label: String) {
    UNPAID("unpaid", "Pay on Delivery / Pending"),
    APPROVED("approved", "Paid • Auto-Approved");

    companion object {
        fun fromWire(raw: String): PaymentStatus =
            entries.firstOrNull { it.wireValue == raw } ?: UNPAID
    }
}

enum class ProductSort(val label: String) {
    NEWEST("Newest"),
    PRICE_LOW("Price: Low"),
    PRICE_HIGH("Price: High")
}

@Keep
@IgnoreExtraProperties
data class SellerPaymentProfile(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val gcashName: String = "",
    val gcashNumber: String = "",
    val gcashQrBase64: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class StoreConfig(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val shopName: String = GearConstants.OFFICIAL_SELLER_NAME,
    val announcement: String = "",
    val gcashName: String = "",
    val gcashNumber: String = "",
    val gcashQrBase64: String = "",
    val contactPhone: String = "",
    val socialLink: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toSellerPaymentProfile(): SellerPaymentProfile = SellerPaymentProfile(
        id = id,
        sellerId = ownerId,
        gcashName = gcashName,
        gcashNumber = gcashNumber,
        gcashQrBase64 = gcashQrBase64,
        updatedAt = updatedAt
    )
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val shopName: String = "",
    val phone: String = "",
    val address: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Product(
    @DocumentId val id: String = "",
    val sellerId: String = "",
    val sellerName: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Rods",
    val condition: String = "Brand New",
    val pricePhp: Long = 0L,
    val stock: Long = 0L,
    val specs: String = "",
    val imageKey: String = "gear_rod_reel",
    val status: String = "active",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val title: String = "",
    val category: String = "Rods",
    val pricePhp: Long = 0L,
    val imageKey: String = "gear_rod_reel",
    val sellerId: String = "",
    val sellerName: String = "",
    val quantity: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CartActivity(
    @DocumentId val id: String = "",
    val userId: String = "",
    val buyerName: String = "",
    val buyerEmail: String = "",
    val productId: String = "",
    val title: String = "",
    val category: String = "Rods",
    val pricePhp: Long = 0L,
    val imageKey: String = "gear_rod_reel",
    val quantity: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val productId: String = "",
    val title: String = "",
    val category: String = "Rods",
    val pricePhp: Long = 0L,
    val imageKey: String = "gear_rod_reel",
    val sellerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class OrderRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val orderNumber: String = "",
    val buyerName: String = "",
    val contactNumber: String = "",
    val shippingAddress: String = "",
    val paymentMethod: String = "COD",
    val paymentRef: String = "",
    val paymentStatus: String = "unpaid",
    val itemsSummary: String = "",
    val itemLines: List<String> = emptyList(),
    val itemCount: Long = 0L,
    val subtotalPhp: Long = 0L,
    val shippingPhp: Long = 0L,
    val totalPhp: Long = 0L,
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

object ObitoOfficialCatalog {
    val items: List<Product> = listOf(
        Product(
            id = "obito_rod_kuro_7ft",
            sellerId = GearConstants.OFFICIAL_SELLER_ID,
            sellerName = GearConstants.OFFICIAL_SELLER_NAME,
            title = "Kuro Carbon Spinning Rod 7ft",
            description = "Fast-action Toray carbon blank built for shore casting and coastal jetty fishing. Fitted with saltwater-resistant ceramic guides and high-grip cork handle.",
            category = "Rods",
            condition = "Brand New",
            pricePhp = 2499L,
            stock = 18L,
            specs = "7'0\" • MH Power • 10–25 lb • 14–42g Lure",
            imageKey = "gear_rod_reel",
            status = "active"
        ),
        Product(
            id = "obito_reel_trench_4000",
            sellerId = GearConstants.OFFICIAL_SELLER_ID,
            sellerName = GearConstants.OFFICIAL_SELLER_NAME,
            title = "Trench SW 4000 Saltwater Reel",
            description = "Sealed aluminum body saltwater spinning reel with bronze gear drive and smooth carbon drag washers ready for talakitok, barracuda, and grouper runs.",
            category = "Reels",
            condition = "Brand New",
            pricePhp = 3250L,
            stock = 11L,
            specs = "5.2:1 Ratio • 12 kg Max Drag • 7+1 Bearings",
            imageKey = "gear_rod_reel",
            status = "active"
        ),
        Product(
            id = "obito_lure_pro_box_12",
            sellerId = GearConstants.OFFICIAL_SELLER_ID,
            sellerName = GearConstants.OFFICIAL_SELLER_NAME,
            title = "Reef Hunter 12-Piece Lure Kit",
            description = "Complete waterproof tackle box stocked with deep-diving minnows, flashy metal casting jigs, and coral topwater poppers with sharp treble hooks.",
            category = "Lures",
            condition = "Brand New",
            pricePhp = 899L,
            stock = 32L,
            specs = "12 Lures • 7g–30g • Waterproof Smoke Case",
            imageKey = "gear_lures",
            status = "active"
        ),
        Product(
            id = "obito_line_pe3_300m",
            sellerId = GearConstants.OFFICIAL_SELLER_ID,
            sellerName = GearConstants.OFFICIAL_SELLER_NAME,
            title = "Obito 8-Strand Braided PE Line",
            description = "Ultra-smooth seafoam teal 8-carrier PE braid with low stretch for crisp hooksets and high abrasion resistance around reefs and pilings.",
            category = "Lines",
            condition = "Brand New",
            pricePhp = 549L,
            stock = 45L,
            specs = "300m Spool • 30 lb (PE 2.5) • Low Memory",
            imageKey = "gear_tackle_line",
            status = "active"
        ),
        Product(
            id = "obito_tools_angler_kit",
            sellerId = GearConstants.OFFICIAL_SELLER_ID,
            sellerName = GearConstants.OFFICIAL_SELLER_NAME,
            title = "Pro Saltwater Pliers & Gripper Set",
            description = "Corrosion-resistant stainless split-ring pliers paired with an anodized navy aluminum fish lip gripper, coiled lanyard, and barbless hook pouch.",
            category = "Tackle",
            condition = "Brand New",
            pricePhp = 1150L,
            stock = 20L,
            specs = "316 Stainless • Aluminum Gripper • Coiled Lanyard",
            imageKey = "gear_tackle_line",
            status = "active"
        ),
        Product(
            id = "obito_combo_sunrise_pier",
            sellerId = GearConstants.OFFICIAL_SELLER_ID,
            sellerName = GearConstants.OFFICIAL_SELLER_NAME,
            title = "Sunrise Pier Ready-to-Fish Combo",
            description = "All-in-one saltwater starter bundle featuring a balanced 6'6\" carbon rod, pre-spooled 3000 spinning reel, fluorocarbon leader, and starter jigs.",
            category = "Combos",
            condition = "Brand New",
            pricePhp = 3899L,
            stock = 9L,
            specs = "6'6\" Rod + 3000 Reel + PE Line + Starter Jigs",
            imageKey = "hero_fishing",
            status = "active"
        ),
        Product(
            id = "obito_lure_jig_pack",
            sellerId = GearConstants.OFFICIAL_SELLER_ID,
            sellerName = GearConstants.OFFICIAL_SELLER_NAME,
            title = "Silver Sardine Casting Jig Pack",
            description = "Holographic blue-silver shore jigs engineered for long aerodynamic casts into wind and aggressive fluttering action on the fall.",
            category = "Lures",
            condition = "Brand New",
            pricePhp = 450L,
            stock = 54L,
            specs = "5 pcs • 20g / 30g Mix • Assist Hooks Included",
            imageKey = "gear_lures",
            status = "active"
        ),
        Product(
            id = "obito_rod_ultralight_6ft",
            sellerId = GearConstants.OFFICIAL_SELLER_ID,
            sellerName = GearConstants.OFFICIAL_SELLER_NAME,
            title = "Breeze Ultralight Stream Rod 6ft",
            description = "Featherweight graphite blank designed for freshwater ponds, creeks, and light estuary fishing targeting tilapia, dalag, and small jacks.",
            category = "Rods",
            condition = "Brand New",
            pricePhp = 1690L,
            stock = 14L,
            specs = "6'0\" • UL Power • 2–6 lb • 1–7g Lure",
            imageKey = "gear_rod_reel",
            status = "active"
        )
    )
}
