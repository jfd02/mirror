package com.android.billingclient.api

import org.json.JSONArray
import org.json.JSONObject

/** The JSON-backed product and offer data exposed by Play Billing 8.3.0. */
class ProductDetails internal constructor(private val jsonString: String) {
    private val json = JSONObject(jsonString)
    val productId: String = json.optString("productId")
    val productType: String = json.optString("type")

    init {
        require(productId.isNotEmpty()) { "Product id cannot be empty." }
        require(productType.isNotEmpty()) { "Product type cannot be empty." }
    }

    val title: String = json.optString("title")
    val name: String = json.optString("name")
    val description: String = json.optString("description")
    val subscriptionOfferDetails: List<SubscriptionOfferDetails>? =
        json.optJSONArray("subscriptionOfferDetails")?.let { array ->
            List(array.length()) { SubscriptionOfferDetails(array.getJSONObject(it)) }
        } ?: if (productType == BillingClient.ProductType.SUBS || productType == "play_pass_subs") emptyList() else null
    val oneTimePurchaseOfferDetailsList: List<OneTimePurchaseOfferDetails>? =
        json.optJSONArray("oneTimePurchaseOfferDetailsList")?.let { array ->
            List(array.length()) { OneTimePurchaseOfferDetails(array.getJSONObject(it)) }
        } ?: json.optJSONObject("oneTimePurchaseOfferDetails")?.let { listOf(OneTimePurchaseOfferDetails(it)) }
    val oneTimePurchaseOfferDetails: OneTimePurchaseOfferDetails? get() = oneTimePurchaseOfferDetailsList?.firstOrNull()

    class OneTimePurchaseOfferDetails internal constructor(json: JSONObject) {
        val formattedPrice: String = json.optString("formattedPrice")
        val priceAmountMicros: Long = json.optLong("priceAmountMicros")
        val priceCurrencyCode: String = json.optString("priceCurrencyCode")
        val offerToken: String? = json.optionalString("offerIdToken")
        val offerId: String? = json.optionalString("offerId")
        val purchaseOptionId: String? = json.optionalString("purchaseOptionId")
        val offerTags: List<String> = json.offerTags()
        val fullPriceMicros: Long? = json.optionalLong("fullPriceMicros")
        val discountDisplayInfo = json.optJSONObject("discountDisplayInfo")?.let(::DiscountDisplayInfo)
        val validTimeWindow = json.optJSONObject("validTimeWindow")?.let(::ValidTimeWindow)
        val limitedQuantityInfo = json.optJSONObject("limitedQuantityInfo")?.let(::LimitedQuantityInfo)
        val preorderDetails = json.optJSONObject("preorderDetails")?.let(::PreorderDetails)
        val rentalDetails = json.optJSONObject("rentalDetails")?.let(::RentalDetails)

        class DiscountDisplayInfo internal constructor(json: JSONObject) {
            val percentageDiscount: Int? = if (json.has("percentageDiscount")) json.optInt("percentageDiscount") else null
            val discountAmount = json.optJSONObject("discountAmount")?.let(::DiscountAmount)

            class DiscountAmount internal constructor(json: JSONObject) {
                val formattedDiscountAmount: String = json.optString("formattedDiscountAmount")
                val discountAmountMicros: Long = json.optLong("discountAmountMicros")
                val discountAmountCurrencyCode: String = json.optString("discountAmountCurrencyCode")
            }
        }

        class ValidTimeWindow internal constructor(json: JSONObject) {
            val startTimeMillis = json.optionalLong("startTimeMillis")
            val endTimeMillis = json.optionalLong("endTimeMillis")
        }

        class LimitedQuantityInfo internal constructor(json: JSONObject) {
            val maximumQuantity: Int = json.optInt("maximumQuantity")
            val remainingQuantity: Int = json.optInt("remainingQuantity")
        }

        class PreorderDetails internal constructor(json: JSONObject) {
            val preorderReleaseTimeMillis: Long = json.optLong("preorderReleaseTimeMillis")
            val preorderPresaleEndTimeMillis: Long = json.optLong("preorderPresaleEndTimeMillis")
        }

        class RentalDetails internal constructor(json: JSONObject) {
            val rentalPeriod: String = json.optString("rentalPeriod")
            val rentalExpirationPeriod: String? = json.optionalString("rentalExpirationPeriod")
        }
    }

    class SubscriptionOfferDetails internal constructor(json: JSONObject) {
        val basePlanId: String = json.getString("basePlanId")
        val offerId: String? = json.optionalString("offerId")
        val offerToken: String = json.getString("offerIdToken")
        val pricingPhases = PricingPhases(json.getJSONArray("pricingPhases"))
        val installmentPlanDetails = json.optJSONObject("installmentPlanDetails")?.let(::InstallmentPlanDetails)
        val offerTags: List<String> = json.offerTags()
    }

    class InstallmentPlanDetails internal constructor(json: JSONObject) {
        val installmentPlanCommitmentPaymentsCount: Int = json.optInt("commitmentPaymentsCount")
        val subsequentInstallmentPlanCommitmentPaymentsCount: Int = json.optInt("subsequentCommitmentPaymentsCount")
    }

    class PricingPhases internal constructor(json: JSONArray) {
        val pricingPhaseList: List<PricingPhase> = (0 until json.length()).mapNotNull {
            json.optJSONObject(it)?.let(::PricingPhase)
        }
    }

    class PricingPhase internal constructor(json: JSONObject) {
        val billingPeriod: String = json.optString("billingPeriod")
        val priceCurrencyCode: String = json.optString("priceCurrencyCode")
        val formattedPrice: String = json.optString("formattedPrice")
        val priceAmountMicros: Long = json.optLong("priceAmountMicros")
        val recurrenceMode: Int = json.optInt("recurrenceMode")
        val billingCycleCount: Int = json.optInt("billingCycleCount")
    }

    annotation class RecurrenceMode {
        companion object {
            const val INFINITE_RECURRING = 1
            const val FINITE_RECURRING = 2
            const val NON_RECURRING = 3
        }
    }

    override fun equals(other: Any?): Boolean = other is ProductDetails && jsonString == other.jsonString
    override fun hashCode(): Int = jsonString.hashCode()
    override fun toString(): String = "ProductDetails{jsonString='$jsonString', parsedJson=$json, " +
        "productId='$productId', productType='$productType', title='$title', " +
        "productDetailsToken='${json.optString("skuDetailsToken")}', subscriptionOfferDetails=$subscriptionOfferDetails}"
}

private fun JSONObject.optionalString(name: String): String? = optString(name).takeIf { it.isNotEmpty() }
private fun JSONObject.optionalLong(name: String): Long? = if (has(name)) optLong(name) else null
private fun JSONObject.offerTags(): List<String> =
    optJSONArray("offerTags")?.let { tags -> List(tags.length()) { tags.getString(it) } }.orEmpty()
