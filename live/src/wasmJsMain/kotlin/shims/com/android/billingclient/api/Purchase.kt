package com.android.billingclient.api

import org.json.JSONObject

/** The JSON-backed purchase data exposed by Play Billing 8.3.0. */
open class Purchase(val originalJson: String, val signature: String) {
    private val json = JSONObject(originalJson)

    annotation class PurchaseState {
        companion object {
            const val UNSPECIFIED_STATE = 0
            const val PURCHASED = 1
            const val PENDING = 2
        }
    }

    val purchaseState: Int get() = if (json.optInt("purchaseState", 1) == 4)
        PurchaseState.PENDING else PurchaseState.PURCHASED
    val quantity: Int get() = json.optInt("quantity", 1)
    val purchaseTime: Long get() = json.optLong("purchaseTime")
    val developerPayload: String get() = json.optString("developerPayload")
    val orderId: String? get() = json.optString("orderId").takeIf { it.isNotEmpty() }
    val packageName: String get() = json.optString("packageName")
    val purchaseToken: String get() = json.optString("token", json.optString("purchaseToken"))
    val isAcknowledged: Boolean get() = json.optBoolean("acknowledged", true)
    val isAutoRenewing: Boolean get() = json.optBoolean("autoRenewing")
    val isSuspended: Boolean get() = json.optBoolean("suspended")
    val accountIdentifiers: AccountIdentifiers? get() =
        AccountIdentifiers(json.optString("obfuscatedAccountId"), json.optString("obfuscatedProfileId"))
    val pendingPurchaseUpdate: PendingPurchaseUpdate? get() =
        json.optJSONObject("pendingPurchaseUpdate")?.let(::PendingPurchaseUpdate)

    val products: List<String> get() = skus
    val skus: ArrayList<String> get() = when {
        json.has("productIds") -> json.optJSONArray("productIds")?.let { array ->
            ArrayList(List(array.length()) { array.optString(it) })
        } ?: arrayListOf()
        json.has("productId") -> arrayListOf(json.optString("productId"))
        else -> arrayListOf()
    }

    class PendingPurchaseUpdate internal constructor(private val json: JSONObject) {
        val purchaseToken: String get() = json.optString("purchaseToken")
        val products: List<String> get() = json.optJSONArray("productIds")?.let { array ->
            List(array.length()) { array.optString(it) }
        }.orEmpty()
    }

    override fun equals(other: Any?): Boolean =
        other is Purchase && originalJson == other.originalJson && signature == other.signature

    override fun hashCode(): Int = originalJson.hashCode()
    override fun toString(): String = "Purchase. Json: $originalJson"
}

class AccountIdentifiers internal constructor(
    val obfuscatedAccountId: String?,
    val obfuscatedProfileId: String?,
)
