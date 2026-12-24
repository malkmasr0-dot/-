# مستعملك — Storefront v2

Fresh standalone storefront workspace. It does not read or migrate legacy listings or accounts.

## Stack
- React + TypeScript + Vite
- Firebase SDK integration point (new Firebase project credentials must be supplied separately)
- RTL Arabic responsive UI

## Run
```bash
npm install
npm run dev
```

## Build
```bash
npm run build
```

## Important
The current commit establishes the new frontend foundation only. Authentication, Firestore collections, Storage uploads, checkout/payment confirmation, PIN delivery confirmation, commission ledger, admin authorization, and automated integration tests must be implemented and verified before production launch. Demo cards are static UI examples and are not real listings.
