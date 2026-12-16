# دولاب مصر — Data & Revenue Foundation

## What's implemented in this change
- A deterministic analytics engine over existing listing records: inventory status, price range/average/median, category and condition distribution, probable duplicate listings, category-relative price outliers, and required-field completeness.
- A commission quote calculator matching the current cash-on-delivery split: platform fee, broker share, seller net, and buyer payable after discount.
- Unit tests for aggregation, duplicate detection, empty data, and commission arithmetic.

## Important data integrity boundary
The app currently creates cash-on-delivery orders directly from the Android client and computes the commission in client code. A client-side amount is not authoritative: a modified app could submit a different fee. The calculator added here is for preview and deterministic testing only. Before real money settlement, move order creation and all fee calculations to a trusted Firebase Cloud Function / backend transaction. The backend must:
1. Read the listing and commission policy from Firestore itself (never trust client-supplied price, seller ID, fee, broker percentage, or discount).
2. Atomically reserve the listing, create the order, and write one immutable ledger entry with a unique order ID/idempotency key.
3. Verify delivery/payment status from trusted server events; never release seller balances based only on a client status change.
4. Write compensating reversal entries for refunds/cancellations; never edit historical ledger entries.
5. Verify payment gateway webhooks server-side and never collect/store card numbers or CVVs in this app.

## Recommended Firestore collections for the next backend phase
- `platform_config/settings`: commission defaults, featured-listing prices, and policy version.
- `commission_ledger/{orderId}`: immutable gross, discount, platform fee, broker share, seller net, status, currency, policy version, timestamps.
- `merchant_plans/{merchantId}`: plan, limits, active state, billing period.
- `promotions/{promotionId}`: merchant, listing, budget, start/end, impression/click counters (only after real events are instrumented).
- `analytics_daily/{date}`: server-aggregated counts and sums; avoid storing personal or contact data.
- `market_events/{eventId}`: minimal, pseudonymous events such as listing_view, favorite, search, and contact_click with consent and retention limits.

All writes to financial ledgers and aggregate analytics must be server-only. Admin dashboards should read aggregates rather than expose every user's personal data.

## Revenue rollout
1. Current low-friction launch: cash on delivery, a clearly disclosed platform commission, paid featured listings, and broker referrals. Reconcile COD orders manually until a delivery partner / collection workflow exists.
2. Merchant subscriptions and sponsored placements after merchant tools and campaign reporting exist.
3. Online checkout only after selecting and onboarding an Egyptian payment provider and implementing verified webhooks, refunds, chargebacks, merchant KYC, and payout reconciliation.

## Metrics this version can honestly show
It can show listing inventory, category mix, listed-price distribution, duplicates, and price anomalies. It cannot truthfully show views, conversion rates, trending products, or sales forecasts until those events and sufficient historical observations are collected.
