package com.android.billingclient.api

/** The Play Billing 8.3.0 constants used by preview state. */
abstract class BillingClient {
    annotation class BillingResponseCode {
        companion object {
            const val SERVICE_TIMEOUT = -3
            const val FEATURE_NOT_SUPPORTED = -2
            const val SERVICE_DISCONNECTED = -1
            const val OK = 0
            const val USER_CANCELED = 1
            const val SERVICE_UNAVAILABLE = 2
            const val BILLING_UNAVAILABLE = 3
            const val ITEM_UNAVAILABLE = 4
            const val DEVELOPER_ERROR = 5
            const val ERROR = 6
            const val ITEM_ALREADY_OWNED = 7
            const val ITEM_NOT_OWNED = 8
            const val NETWORK_ERROR = 12
        }
    }

    annotation class ProductType {
        companion object {
            const val INAPP = "inapp"
            const val SUBS = "subs"
        }
    }

    annotation class SkuType {
        companion object {
            const val INAPP = ProductType.INAPP
            const val SUBS = ProductType.SUBS
        }
    }

    annotation class ConnectionState {
        companion object {
            const val DISCONNECTED = 0
            const val CONNECTING = 1
            const val CONNECTED = 2
            const val CLOSED = 3
        }
    }

    annotation class BillingProgram {
        companion object {
            const val UNSPECIFIED_BILLING_PROGRAM = 0
            const val EXTERNAL_CONTENT_LINK = 1
            const val EXTERNAL_OFFER = 3
            const val EXTERNAL_PAYMENTS = 4
        }
    }

    annotation class OnPurchasesUpdatedSubResponseCode {
        companion object {
            const val NO_APPLICABLE_SUB_RESPONSE_CODE = 0
            const val PAYMENT_DECLINED_DUE_TO_INSUFFICIENT_FUNDS = 1
            const val USER_INELIGIBLE = 2
        }
    }

    annotation class FeatureType {
        companion object {
            const val SUBSCRIPTIONS = "subscriptions"
            const val SUBSCRIPTIONS_UPDATE = "subscriptionsUpdate"
            const val PRICE_CHANGE_CONFIRMATION = "priceChangeConfirmation"
            const val IN_APP_MESSAGING = "bbb"
            const val PRODUCT_DETAILS = "fff"
            const val BILLING_CONFIG = "ggg"
            const val ALTERNATIVE_BILLING_ONLY = "jjj"
            const val EXTERNAL_OFFER = "kkk"
            const val INCLUDE_SUSPENDED_SUBSCRIPTIONS = "nnn"
        }
    }
}
