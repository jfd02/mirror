// Adapted from Bitwarden SDK 569e7756, bitwarden-policies’ Kotlin bindings.
// Modified for Mirror on 2026-12-15. See LICENSE_GPL.txt.
// SPDX-License-Identifier: GPL-3.0-only
package com.bitwarden.policies

enum class PolicyType(val value: UByte) {

    /**
     * Requires members to have two-step login enabled on their account.
     */
    TWO_FACTOR_AUTHENTICATION(0u),
    /**
     * Sets minimum requirements for members' master passwords.
     */
    MASTER_PASSWORD(1u),
    /**
     * Sets minimum requirements for the password generator.
     */
    PASSWORD_GENERATOR(2u),
    /**
     * Restricts members to being part of a single organization.
     */
    SINGLE_ORG(3u),
    /**
     * Requires members to authenticate with single sign-on.
     */
    REQUIRE_SSO(4u),
    /**
     * Forces newly added or cloned items to be owned by the organization rather than the
     * member's personal vault. Also enables My Items functionality.
     */
    ORGANIZATION_DATA_OWNERSHIP(5u),
    /**
     * Disables the ability to create and edit Bitwarden Sends.
     *
     * Superseded by [`SendControls`](Self::SendControls) when the
     * `pm-31885-send-controls` feature flag is active.
     */
    DISABLE_SEND(6u),
    /**
     * Sets restrictions or defaults for Bitwarden Sends.
     *
     * Superseded by [`SendControls`](Self::SendControls) when the
     * `pm-31885-send-controls` feature flag is active.
     */
    SEND_OPTIONS(7u),
    /**
     * Allows administrators to recover member accounts.
     */
    RESET_PASSWORD(8u),
    /**
     * Sets the maximum allowed vault timeout for members.
     */
    MAXIMUM_VAULT_TIMEOUT(9u),
    /**
     * Disables members' ability to export their personal vault.
     */
    DISABLE_PERSONAL_VAULT_EXPORT(10u),
    /**
     * Activates autofill on page load in the browser extension.
     */
    ACTIVATE_AUTOFILL(11u),
    /**
     * Automatically logs members into apps using single sign-on.
     */
    AUTOMATIC_APP_LOG_IN(12u),
    /**
     * Removes members' access to the free Bitwarden Families sponsorship benefit.
     */
    FREE_FAMILIES_SPONSORSHIP(13u),
    /**
     * Prevents members from unlocking the app with a PIN.
     */
    REMOVE_UNLOCK_WITH_PIN(14u),
    /**
     * Restricts the item types that members can create.
     */
    RESTRICTED_ITEM_TYPES(15u),
    /**
     * Sets the default URI match detection strategy for autofill.
     */
    URI_MATCH_DEFAULTS(16u),
    /**
     * Sets the default behavior for the autotype feature.
     */
    AUTOTYPE_DEFAULT_SETTING(17u),
    /**
     * Automatically confirms invited users into the organization.
     */
    AUTOMATIC_USER_CONFIRMATION(18u),
    /**
     * Blocks account creation for users with email addresses on claimed domains.
     */
    BLOCK_CLAIMED_DOMAIN_ACCOUNT_CREATION(19u),
    /**
     * Displays an organization-configured banner message to members in their vault.
     */
    ORGANIZATION_USER_NOTIFICATION(20u),
    /**
     * Configures Send-related behavior: disabling Sends, email visibility, access controls,
     * Send types, and deletion.
     *
     * Supersedes [`DisableSend`](Self::DisableSend) and [`SendOptions`](Self::SendOptions) when
     * the `pm-31885-send-controls` feature flag is active on the server.
     */
    SEND_CONTROLS(21u),
    /**
     * Enables the Fill Assist targeting-rules autofill engine as the default for members who
     * have not explicitly set their Fill Assist preference, and optionally overrides the default
     * rules feed URL.
     */
    FILL_ASSIST(22u),
    /**
     * Enables AutoType GA policy for members who have not explicitly set their AutoType GA
     * preference.
     */
    AUTOTYPE_GA_POLICY(23u);




    companion object
}
