# UPI Payments in RippleChat — the "declined for security reasons" problem

> **TL;DR**
> The error *"Your payment has been declined for security reasons. Please try using a
> mobile number, UPI ID or QR code"* is **not** a bug in how the money is sent — it is
> the UPI app (Google Pay / PhonePe / Paytm) **refusing a person‑to‑person payment that
> was started from a third‑party app via a `upi://pay` intent**. UPI deep links are
> designed for *merchant* payments; P2P intents are only tolerated "ad‑hoc" and are
> increasingly blocked by the apps' fraud engines.
>
> We **did** also have a real bug: the deep link was built by string concatenation
> without URL‑encoding, so any payee name with a space produced a malformed link — a
> well‑known trigger for this exact decline. That is now fixed (see
> [What we changed](#what-we-changed)). But the encoding fix alone will **not**
> guarantee P2P intents succeed — for reliable payments use a **standard UPI QR** or a
> **payment‑gateway SDK** (see [Recommended solutions](#recommended-solutions)).
>
> **Mobile number does not help.** You cannot pay to a bare phone number through a UPI
> intent — the payee field (`pa`) must be a VPA (UPI ID). Saving the number is fine for
> contact/display, but it cannot be used as the payment target. See
> [Does the mobile number help?](#does-saving-the-mobile-number-help).

---

## 1. The symptom

- Paying a UPI ID **manually inside Google Pay / PhonePe works** (even ₹1).
- Paying the **same UPI ID, same amount, from RippleChat's "Pay" button fails** with
  *"declined for security reasons … try a mobile number, UPI ID or QR code."*

Because the only thing that changed is *who started the payment* (our app vs. the UPI
app itself), the problem is in **the payment hand‑off (the `upi://pay` intent)**, not in
the recipient, the amount, or the user's bank account.

## 2. Why it happens (root cause)

There are two independent contributors. Both were verified against the NPCI spec and
community reports (see [Sources](#sources)).

### 2a. Malformed deep link (our bug — now fixed)
The deep link was built like this:

```kotlin
// ❌ before
Uri.parse("upi://pay?pa=$scannedVpa&pn=$scannedName&cu=INR")   // DashboardScreen
```

`scannedName` was inserted **without URL‑encoding**. The NPCI spec requires every value
to be percent‑encoded per RFC 3986 — a space must become `%20`. So a payee named
`"John Doe"` produced:

```
upi://pay?pa=john@okbank&pn=John Doe&cu=INR
```

The raw space breaks the query string. When a UPI app receives a parameter it can't parse
cleanly, it falls back to a **security/limit rejection** rather than risk a tampered
transaction. (The Profile screen encoded the *name* but not the *VPA*, so it had the same
class of bug.)

### 2b. Third‑party P2P intents are restricted by design (platform policy)
From NPCI's linking specification and the wider developer community:

> "UPI deep linking … is for **merchant payments** by design, though individual‑to‑
> individual payments are supported by several apps on an ad‑hoc basis. Payment apps do
> strict checks on the authenticity of payments … issues are more related to the **lack
> of a merchant signature** in current versions."

In other words, Google Pay/PhonePe **trust their own flows and trusted merchants**, but
treat an arbitrary third‑party app sending a P2P `upi://pay` intent as risky. There is
**no way for a plain chat app to fully bypass this** — there is no "merchant signature"
to attach without proper PSP/merchant onboarding. This is why a perfectly‑formatted intent
can *still* be declined.

## 3. The UPI deep‑link format (reference)

`upi://pay?<key>=<value>&<key>=<value>…` — values **must be percent‑encoded**.

| Param  | Meaning | Required | Notes |
|--------|---------|----------|-------|
| `pa`   | Payee VPA / UPI ID (`name@bank`) | **Yes** | Must be a VPA — *not* a phone number |
| `pn`   | Payee name | **Yes** | Encode spaces as `%20` |
| `cu`   | Currency | Recommended | Only `INR` is supported |
| `am`   | Amount (decimal, e.g. `49.50`) | Optional | If omitted, the payer types the amount in their UPI app |
| `tn`   | Transaction note | Optional | Short description, e.g. `Payment via RippleChat` |
| `mc`   | Merchant category code | Merchant only | Do **not** send for P2P |
| `tr`   | Transaction reference id | Merchant: **Yes** | Must be unique; a missing/duplicate `tr` on a merchant txn is flagged |
| `tid`  | PSP transaction id | Optional | Set by the PSP |
| `mam`  | Minimum amount | Optional | |
| `url`  | Transaction details URL | Optional | Must relate to the transaction |
| `sign` | Signed intent | Merchant | Requires PSP keys |

We send a **P2P** link: `pa`, `pn`, `cu`, and an optional `tn`. We deliberately do **not**
send `mc`/`tr`/`sign`, because sending merchant fields without real merchant onboarding
makes apps flag the payment as an invalid merchant transaction.

## 4. What we changed

A single shared, correctly‑encoded builder now constructs and launches the intent:
`core/ui/.../payment/UpiPayment.kt`.

```kotlin
// ✅ after — Uri.Builder percent-encodes every value automatically
Uri.Builder()
    .scheme("upi").authority("pay")
    .appendQueryParameter("pa", payeeVpa.trim())
    .appendQueryParameter("pn", payeeName.trim())
    .appendQueryParameter("cu", "INR")
    .apply { if (!note.isNullOrBlank()) appendQueryParameter("tn", note) }
    .build()
```

- **`DashboardScreen`** (scan‑to‑pay) and **`ProfileScreen`** (scan page → Pay) both call
  `UpiPayment.launch(...)` instead of hand‑building the URI.
- Launch uses a chooser + `try/catch` (not `resolveActivity()`, which returns `null` on
  Android 11+ without a `<queries>` entry and would falsely report "no UPI app").

**Effect:** this removes the malformed‑link cause (2a). It is necessary and correct, but
because of (2b) it is **not sufficient** on its own for guaranteed P2P success.

## 5. Does saving the mobile number help?

**No — not for the payment itself.** The UPI intent's payee field `pa` must be a **VPA**.
There is no NPCI deep‑link parameter that takes a bare mobile number as the payee. When
Google Pay shows a phone number during a manual payment, that is GPay's *internal*
phone→VPA resolution — a proprietary feature that is **not available to deep links**.

So: you *can* save the user's mobile number (useful for contacts, display, future
phone‑based invite/login), but it will **not** make `upi://pay` payments succeed, and it
cannot replace the UPI ID as the payment target.

## 6. How do Swiggy / Zomato do it?

They are **registered merchants**, not a P2P app. Concretely:

1. They onboard with a **PSP** (payment service provider) and use a **certified payment‑
   gateway SDK** — Razorpay, Cashfree, PhonePe PG, Paytm PG, etc.
2. Those SDKs build a **merchant** intent with `mc` (merchant code), a **unique `tr`**,
   often `tid`, and a cryptographic **`sign`**, and the merchant is **allow‑listed/trusted**
   by the UPI apps.
3. The SDK manages the secure hand‑off, the callback/verification, and shows the order
   amount + merchant name that the UPI app has *verified*.

A plain chat app sending money **between two individuals** cannot reproduce that trust —
there is no merchant, no signature, and the apps treat it as P2P.

## 7. Recommended solutions

In order of reliability for RippleChat:

1. **Standard UPI QR (recommended, low effort).** QR payments are the path the error
   message itself suggests, and scanning a QR *inside* the UPI app is trusted (no
   third‑party‑intent restriction). Show the **payee's** UPI QR encoding
   `upi://pay?pa=…&pn=…&cu=INR`, and let the payer scan it in GPay/PhonePe.
   > ⚠️ **Note:** RippleChat's current QR encodes **custom JSON** (`{uid, name, vpa}`) for
   > in‑app *contact add*, **not** a `upi://pay` string — so it cannot be scanned by GPay to
   > pay. Adding a *second*, standard UPI QR (or a "Show UPI QR to pay" screen) is the
   > single most effective fix. The `UpiPayment.buildUri(...)` helper already produces the
   > exact string to encode.
2. **Payment‑gateway SDK (most reliable, more effort/compliance).** Integrate Razorpay /
   Cashfree / PhonePe PG for merchant‑grade success rates, callbacks, and reconciliation.
   Requires a business entity + KYC.
3. **The fixed intent (best‑effort).** Keep `UpiPayment.launch(...)` as the in‑app "Pay"
   button — it now sends a clean link and will work wherever the UPI app permits P2P
   intents, but expect occasional "security" declines that are outside our control.

## 8. How to test

1. Pay a UPI ID whose **name contains a space** (e.g. `"John Doe"`). Before the fix the
   link was malformed; after the fix the chooser opens with a correctly‑parsed payee.
2. Compare: pay the **same VPA manually** inside the UPI app. If manual succeeds but the
   intent still declines, you've hit cause **2b** (platform restriction) — use the QR/PG
   path; no client code change can fix it.
3. First payment to a brand‑new payee can be blocked regardless; a tiny ₹1 establishes
   trust on some apps.

## Sources

- [NPCI UPI Linking Specifications (deep linking, parameters & encoding)](https://www.labnol.org/files/linking.pdf)
- [NPCI UPI — Specifications for Deep Linking (parameter reference)](https://github.com/bgagan911/RandomDocs/wiki/NPCI-UPI---Specifications-for-Deep-Linking)
- [upi_pay — "Merchant payments / issues with major payment apps" (P2P vs merchant, missing merchant signature)](https://github.com/drenther/upi_pay/issues/38)
- [Fixing UPI "Limit Exceeded"/declines in deep links (encoding & `tr`/`mc` requirements)](https://www.technetexperts.com/fix-upi-limit-exceeded-error/)
- [Why is UPI blocked for security reasons (Paytm FAQ)](https://paytm.com/faqs/upi/why-is-upi-blocked-due-to-security-reasons)
- [upi-deeplink-builder (reference builder: `pa`, `pn`, `am`, `tn`, `tr`)](https://github.com/vivekkushwaha66/upi-deeplink-builder)
