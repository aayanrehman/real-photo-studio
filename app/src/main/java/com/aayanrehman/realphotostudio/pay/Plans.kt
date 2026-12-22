package com.aayanrehman.realphotostudio.pay

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.aayanrehman.realphotostudio.shoot.Shot
import com.aayanrehman.realphotostudio.shoot.Shots
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/** Something that the user can buy. Google Play gives the price in the money of the user. */
data class Offer(val id: String, val name: String, val price: String, val yearly: Boolean)

/** The product names. Make the same names in Google Play Console. */
const val PACK_PRODUCT = "matrimony_pack"
const val YEAR_PRODUCT = "yearly"

/** The photos that need the pack. Portrait, casual and all others are free, so the first photo of the pack is free too. */
private val PAID_SHOTS = setOf(Shots.traditional.id, Shots.formal.id, Shots.full.id)

/**
 * True when the user must pay before the guide helps with [shot]. The lock is on the photo, not on the pack,
 * because the same photo is also in other packs, in the ideas and in the list of the camera.
 * With no offers from Google Play, nothing is locked. This is so for all builds that do not come from the store.
 */
fun isLocked(shot: Shot, offers: List<Offer>, owned: Set<String>): Boolean =
    shot.id in PAID_SHOTS && offers.isNotEmpty() && owned.isEmpty()

/** Reads the offers and the purchases from Google Play. */
class Plans(context: Context) {
    var offers by mutableStateOf(emptyList<Offer>())
        private set
    var owned by mutableStateOf(emptySet<String>())
        private set
    private val details = mutableMapOf<String, ProductDetails>()

    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener { result, purchases -> if (result.ok) purchases.orEmpty().forEach(::accept) }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    init {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (!result.ok) return // The app did not come from Google Play. All features stay free.
                find(PACK_PRODUCT, BillingClient.ProductType.INAPP)
                find(YEAR_PRODUCT, BillingClient.ProductType.SUBS)
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    private fun find(id: String, type: String) {
        // The purchases come first, so that a user who paid never sees a lock.
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(type).build()) { result, purchases ->
            if (!result.ok) return@queryPurchasesAsync
            purchases.forEach(::accept)
            val product = QueryProductDetailsParams.Product.newBuilder().setProductId(id).setProductType(type).build()
            client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()) { found, answer ->
                if (found.ok) answer.productDetailsList.forEach(::add)
            }
        }
    }

    private fun add(product: ProductDetails) {
        val price = product.oneTimePurchaseOfferDetails?.formattedPrice
            ?: product.subscriptionOfferDetails?.firstOrNull()?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice ?: return
        details[product.productId] = product
        offers = (offers.filter { it.id != product.productId } + Offer(product.productId, product.name, price, product.productType == BillingClient.ProductType.SUBS)).sortedBy { it.yearly }
    }

    private fun accept(purchase: Purchase) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
        owned = owned + purchase.products
        // Google Play gives the money back after three days when the app does not confirm.
        if (!purchase.isAcknowledged) {
            client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()) {}
        }
    }

    /** Opens the payment screen of Google Play. */
    fun buy(activity: Activity, offer: Offer) {
        val product = details[offer.id] ?: return
        val item = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(product)
        product.subscriptionOfferDetails?.firstOrNull()?.let { item.setOfferToken(it.offerToken) }
        client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(item.build())).build())
    }

    fun close() = client.endConnection()

    private val BillingResult.ok get() = responseCode == BillingClient.BillingResponseCode.OK
}
