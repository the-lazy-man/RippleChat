package com.example.ripplechat.core.ui.payment

import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Helpers for launching a UPI (NPCI deep link) person-to-person payment.
 *
 * Why a shared builder: the deep link MUST be percent-encoded per RFC 3986
 * (e.g. a space in the payee name has to become `%20`). Hand-built strings like
 * `"upi://pay?pa=$vpa&pn=$name&cu=INR"` break the moment the name contains a
 * space or `&`/`#`, and a malformed parameter makes some UPI apps reject the
 * transaction with a generic *"declined for security reasons"* dialog. Building
 * the [Uri] with [Uri.Builder] guarantees correct encoding.
 *
 * Scope: this is a **P2P** link (`pa`, `pn`, `cu`, optional `tn`/`am`). It does
 * NOT include merchant fields (`mc`, `tr`, `sign`) — those require real PSP /
 * merchant onboarding. See `docs/upi_payment_intent.md` for the full rationale
 * and the limits of intent-based P2P payments.
 */
object UpiPayment {

    /**
     * Build a spec-compliant `upi://pay` [Uri]. [amount] is omitted by default so
     * the payer types it in their UPI app; pass it only for a fixed-amount request.
     */
    fun buildUri(
        payeeVpa: String,
        payeeName: String,
        note: String? = null,
        amount: String? = null,
    ): Uri = Uri.Builder()
        .scheme("upi")
        .authority("pay")
        .appendQueryParameter("pa", payeeVpa.trim())
        .appendQueryParameter("pn", payeeName.trim())
        .appendQueryParameter("cu", "INR")
        .apply {
            if (!amount.isNullOrBlank()) appendQueryParameter("am", amount.trim())
            if (!note.isNullOrBlank()) appendQueryParameter("tn", note.trim())
        }
        .build()

    /**
     * Launch a UPI app to pay [payeeVpa]. Shows the system chooser so the user
     * can pick GPay/PhonePe/Paytm/etc.
     *
     * @return `true` if a UPI app was launched, `false` if none is installed
     *   (caller should surface a message in that case).
     */
    fun launch(
        context: Context,
        payeeVpa: String,
        payeeName: String,
        note: String? = null,
        amount: String? = null,
    ): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, buildUri(payeeVpa, payeeName, note, amount))
        // Use a chooser + try/catch rather than resolveActivity(): on Android 11+
        // package-visibility filtering makes resolveActivity() return null even when
        // UPI apps are installed (we don't declare <queries>), which would falsely
        // report "no UPI app". startActivity on an implicit intent still resolves fine.
        return try {
            context.startActivity(Intent.createChooser(intent, "Pay via UPI"))
            true
        } catch (e: android.content.ActivityNotFoundException) {
            false
        }
    }
}
