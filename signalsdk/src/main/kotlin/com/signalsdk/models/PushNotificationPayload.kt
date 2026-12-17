package com.signalsdk.models

// Parsed from the FCM data payload (always Map<String, String>) for campaign pushes that use
// one of the SDK-rendered templates. `template` selects which fields PushNotificationBuilder
// reads — see docs/push-templates.md for the full contract.
internal data class PushNotificationPayload(
    val template: String,
    val title: String,
    val body: String,
    val accentColorHex: String?,
    val imageUrl: String?,
    // The composer's "Add a rich image" — full-width image above the title/body on the
    // "standard" and "branded" templates only (hero_banner has its own imageUrl).
    val richImageUrl: String?,
    // Overrides the title/body text color on all three templates — unlike accentColorHex/
    // imageUrl/richImageUrl, not scoped to a single template.
    val textColor: String?,
    val notificationTapType: String?,
    val notificationTapAction1: String?,
    val notificationTapAction2: String?,
    // Carried through unchanged so the tap intent can still populate handleNotificationClick's
    // existing campaign fields when they're present alongside the new template fields.
    val campaignId: String?,
    val campaignName: String?,
    val notificationType: String?,
    val channel: String?,
    val templateId: String?,
    val actionId: String?,
    val deepLink: String?,
    // "photo_carousel" only — image URLs, parsed from the JSON-encoded `slides` string.
    // Empty when missing or malformed (the builder then falls back to standard).
    val slides: List<String> = emptyList(),
    // "countdown" / "countdown_bar" only. timerEndAtMs is when the countdown ends (epoch ms);
    // when the backend didn't send timer_end_at it's taken as receipt + timer_minutes. Null when
    // neither is usable (the builder then falls back to standard).
    val timerEndAtMs: Long? = null,
    val timerColor: String? = null
) {
    companion object {
        private fun String?.blankToNull(): String? = this?.takeIf { it.isNotBlank() }

        // Carousels show at most this many slides (the CRM allows 2–5).
        internal const val MAX_SLIDES = 5

        // `slides` is a JSON-encoded list of image URLs ("[\"https://…\",…]"). Anything that
        // isn't a JSON array of http(s) strings is ignored rather than failing the whole push.
        internal fun parseSlides(raw: String?): List<String> {
            raw ?: return emptyList()
            return try {
                val array = org.json.JSONArray(raw)
                (0 until array.length())
                    .mapNotNull { array.optString(it, null)?.trim() }
                    .filter { it.startsWith("https://", ignoreCase = true) || it.startsWith("http://", ignoreCase = true) }
                    .take(MAX_SLIDES)
            } catch (e: Exception) {
                emptyList()
            }
        }

        // timer_end_at is epoch milliseconds; a value that looks like seconds is scaled up.
        // Without it, the countdown runs timer_minutes from now. Null when neither is a number.
        internal fun parseTimerEndAt(endAtRaw: String?, minutesRaw: String?, nowMs: Long): Long? {
            endAtRaw?.trim()?.toDoubleOrNull()?.toLong()?.takeIf { it > 0 }?.let { endAt ->
                return if (endAt < 1_000_000_000_000L) endAt * 1000 else endAt
            }
            val minutes = minutesRaw?.trim()?.toDoubleOrNull()?.takeIf { it > 0 } ?: return null
            return nowMs + (minutes * 60_000).toLong()
        }

        fun fromData(data: Map<String, String>): PushNotificationPayload? {
            val title = data["title"].blankToNull() ?: return null
            // The composer sends the description text as "content", not "body" -- "body" is kept
            // as a fallback for any already-scheduled campaigns/older backend versions still
            // using the old key.
            val body = (data["content"] ?: data["body"]).blankToNull() ?: return null

            return PushNotificationPayload(
                // Lowercased once here so every downstream template == "branded" / "hero_banner"
                // check works regardless of how the backend/composer capitalizes it in the payload.
                template                = data["template"].blankToNull()?.lowercase() ?: "standard",
                title                   = title,
                body                    = body,
                // bg_color/banner_url are the current composer field names;
                // accentColorHex/imageUrl kept as fallbacks for the same reason.
                accentColorHex          = (data["bg_color"] ?: data["accentColorHex"]).blankToNull(),
                imageUrl                = (data["banner_url"] ?: data["imageUrl"]).blankToNull(),
                // image_url used to be the branded large icon beside the text; branded no longer
                // has one — the composer now sends the rich image as image_url.
                richImageUrl            = data["image_url"].blankToNull(),
                textColor               = data["text_color"].blankToNull(),
                notificationTapType     = data["notification_tap_type"].blankToNull()?.lowercase(),
                notificationTapAction1  = data["notification_tap_action_1"].blankToNull(),
                notificationTapAction2  = data["notification_tap_action_2"].blankToNull(),
                campaignId              = data["campaign_id"].blankToNull(),
                campaignName            = data["campaign_name"].blankToNull(),
                notificationType        = data["notification_type"].blankToNull(),
                channel                 = data["channel"].blankToNull(),
                templateId              = data["template_id"].blankToNull(),
                actionId                = data["action_id"].blankToNull(),
                deepLink                = data["deep_link"].blankToNull(),
                slides                  = parseSlides(data["slides"].blankToNull()),
                timerEndAtMs            = parseTimerEndAt(
                    data["timer_end_at"].blankToNull(),
                    data["timer_minutes"].blankToNull(),
                    System.currentTimeMillis()
                ),
                timerColor              = data["timer_color"].blankToNull()
            )
        }
    }
}
