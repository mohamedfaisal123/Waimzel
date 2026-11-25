# Server-authoritative balances (design, not deployed)

Status: design only. This build has no backend (`CloudConfig.ENDPOINT` is empty), so nothing is saved to a cloud. The phone keeps an outbox of events (`CloudSync`) that a future backend would consume.

## Rules
1. The phone never sends a balance. It sends events: `{seq, txId, kind, delta, evidence}`. The server computes `coins`, `diamonds`, `xp` itself.
2. Each `txId` is applied once per account (unique key). A replay returns the stored result and changes nothing.
3. Events apply in `seq` order per device. A gap or a lower seq is rejected and the device resyncs from the server balance (the server wins on conflict).
4. A debit that would go below zero is rejected.
5. Credits are checked against rules the server knows, not the amount the phone claims:
   - match rewards: bounded per match and per day, and only for a match id the server can tie to the account (online matches: the server saw the game; offline matches: capped daily because a hacked client can fake them).
   - rewarded ads: only through ad server-side verification callbacks; a client claim alone grants nothing in production.
   - purchases (later, separate approval): only after Play purchase verification on the server.
6. Per-account and per-IP rate limits; daily credit caps; every applied event is stored in an append-only ledger so a balance can be audited and rebuilt.
7. Sessions use unguessable per-session tokens bound to the account on the server; room codes are never authorization.
8. Limit that remains for any design: offline-earned coins on a modified phone cannot be proven honest. The server caps them; it cannot stop all cheating.

## Candidate backends (no account created, nothing approved)
- Cloudflare Worker + D1: Workers Free 5M rows read/day, 100k rows written/day, 5 GB, 10 databases (https://developers.cloudflare.com/d1/platform/pricing/). Needs a sign-in method built by us.
- Firebase Spark: Auth 50K MAU; Firestore free 1 GiB, 50k reads, 20k writes per day, one free database per project (https://firebase.google.com/docs/firestore/quotas). Email link sign-in on Android needs Firebase Hosting links, Android App Links, SDK 23.2.0+ (https://firebase.google.com/docs/auth/android/email-link-auth). Security rules alone cannot enforce rule 5, so a Cloud Function or Worker still has to validate events.
