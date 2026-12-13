# NFC Pay (Android + Stripe Terminal Tap to Pay)

Accepts credit/debit cards and NFC wallets by tapping on the phone.

## Run
1. `cd backend && npm i && STRIPE_SECRET_KEY=sk_test_... npm start`
2. Open this folder in Android Studio, run on an NFC-enabled Android device
   (emulator: set `simulated = true` in `MainActivity`).
   For a physical device change `BACKEND_URL` in `app/build.gradle.kts`.
3. Enter an amount, tap **Charge**, then tap a card on the phone.

## Notes
- Tap to Pay requires a real device (Android 11+, NFC, not rooted, no debugger in production), and Stripe Terminal Tap to Pay enabled on your account.
- Never put the Stripe secret key in the app; only the backend holds it.
- Use HTTPS and add auth to the backend before going live. Remove `usesCleartextTraffic`.
- Not compiled here; SDK API signatures may need small tweaks for your SDK version.
