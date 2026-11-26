package com.signalsdk.models

/**
 * Result of [com.signalsdk.SignalSDK.linkTelegram].
 *
 * @param success     True when a link was issued and the Telegram URL was handed to the system to open.
 * @param url         The `https://t.me/<bot>?start=<token>` link that was opened (valid for 1 hour).
 * @param botUsername The brand's Telegram bot username.
 * @param errorCode   Machine-readable reason when [success] is false:
 *                    - `not_initialized`         — initSDK() hasn't been called.
 *                    - `no_identity`             — no user is set; call setIdentity() first.
 *                    - `anonymous_identity`      — the current identity is the anonymous one; link after login.
 *                    - `telegram_not_configured` — this brand has no Telegram bot set up (HTTP 409).
 *                    - `user_not_found`          — this user was never identified on the backend (HTTP 404).
 *                    - `rate_limited`            — too many requests; try again shortly (HTTP 429).
 *                    - `http_error`              — any other HTTP error.
 *                    - `network_error`           — the request couldn't be made.
 *                    - `open_failed`             — the link was issued but no app could open it.
 * @param error       Human-readable message (not for display to players as-is).
 */
data class TelegramLinkResult(
    val success: Boolean,
    val url: String? = null,
    val botUsername: String? = null,
    val errorCode: String? = null,
    val error: String? = null
)
