# 14. SMS verification (sms.ir)

Status: **live on the production server** (owner confirmed a real SMS arrives, 2026-12-27). Code: `ir.msi.identity`.

## What it does
Registration needs a phone number and a five-digit code sent by SMS. Only a hash of the code is stored.
Login does not use SMS. **Password recovery is not built.**

## Flow
1. `POST /api/auth/register/code {phone}` → `PhoneVerificationService.request`.
   - 200 `{retryAfterSeconds}`; 429 `{reason: COOLDOWN|LIMIT, retryAfterSeconds}`; 409 phone already registered; 503 sender failed.
   - An advisory lock per phone serialises concurrent requests. A failed send rolls back, so it does not use up an attempt.
2. `POST /api/auth/register {phone, password, code, …}` → `consume`. Wrong code: 422. The account gets `phone_verified_at`.
3. Frontend: `features/auth/AuthPanel.tsx` (two steps, countdown) and `OtpInput.tsx` (five joined boxes,
   `autocomplete="one-time-code"`, paste/autofill spreads over the boxes, Backspace goes to the previous box,
   WebOTP on Android).

## Limits (per phone number, all configurable)
| Rule | Env | Default |
|---|---|---|
| Codes allowed in the window | `MSI_SMS_MAX_REQUESTS` | 2 |
| Window | `MSI_SMS_WINDOW` | 10m (was 12h; owner, 2026-12-27: 12h hurt the sales funnel) |
| Minimum gap between two codes | `MSI_SMS_COOLDOWN` | 120s |
| Code lifetime | `MSI_SMS_CODE_TTL` | 5m |
| Wrong tries before the code dies | `MSI_SMS_MAX_ATTEMPTS` | 5 |
| Registration without a code (dev/tests only) | `MSI_SMS_REQUIRED` | true |

Not built: limit per IP address. Values other than the 2 codes / 120 s of the owner's first request are model assumptions.

## Tables (V31)
- `identity.phone_verification`: `phone`, `code_hash` (SHA-256 hex), `created_at`, `expires_at`, `failed_attempts`, `used_at`.
- `identity.sms_text`: `VERIFY` text with `{code}` and `{domain}`; edited at `/admin/sms` (OWNER only).

## Senders
`SmsSender` has `send(phone, text)` and `sendVerification(phone, code, renderedText)`. `MSI_SMS_PROVIDER` picks one:
- `smsir` → `SmsirSender`.
- `fake` → `FakeSmsSender` (development; tests use it and read the code from it).

### sms.ir Verify API (`SmsirSender`)
- `POST https://api.sms.ir/v1/send/verify`, header `X-API-KEY`, body
  `{"mobile":"09…","templateId":<id>,"parameters":[{"name":"OTP","value":"12345"}]}`.
- The text is **the approved template in the sms.ir panel**, not our `sms_text` row. The row only matters for other
  providers. `/admin/sms` says so when the provider is `smsir`.
- Answer: `{"status":1,"message":…,"data":{…}}`. Any other status is a refusal. HTTP 4xx bodies carry the same JSON.
  sms.ir answers `text/plain`, so the body is read as a string and parsed with Jackson 3 (`tools.jackson.*`).
- The code is never logged. The log and the `SmsException` carry sms.ir's `http`/`status`/`message`.
- Status codes seen in the docs: 116 a parameter name is missing or wrong, 113 template not found, 124 only OTP-category
  templates, 117 template text not approved, 123 line needs activation, 102 not enough credit, 104 bad mobile number.

### Settings (server `.env.prod`, passed on by `compose.prod.yaml`)
| Env | Meaning |
|---|---|
| `MSI_SMS_PROVIDER` | `smsir` (default) or `fake` |
| `SMSIR_API_KEY` | key of kind **Production** (a **Sandbox** key accepts requests but sends nothing) |
| `SMSIR_TEMPLATE_ID` | approved template id (default 137648, the test template) |
| `SMSIR_OTP_PARAM` | variable name in the template without `#` (default `OTP`) |
| `SMSIR_BASE_URL` | only for tests |

The key is read from the environment only. Never commit it, post it in chat, or log it.

## Template
The template needs exactly the variables the sender sends. Today that is only `#OTP#`. A template with another
variable (`#PHONE#`, `#DATE#`) makes sms.ir answer status 116 until the sender sends it too
(`SmsirSender.sendVerification`, the `parameters` list).

**Before real users:** template 137648 is sms.ir's test template ("this is a test message and has no validity").
Request a production template in the sms.ir panel, wait for approval, then set `SMSIR_TEMPLATE_ID`.
sms.ir support asked for the phrase «جهت تست است» at the start of a test text.

## Check that it works
1. `/admin/sms` (OWNER) → "test SMS" with your own number. A refusal shows sms.ir's status and message.
2. `docker compose --env-file .env.prod -f compose.prod.yaml logs --tail=200 backend | grep sms.ir`
3. Register with a new number on the site.

## Tests
`SmsRegistrationFlowTest` (flow, limits, cooldown, wrong codes, WebOTP line), `SmsirSenderTest` (a JDK `HttpServer`
plays sms.ir), `AuthPanel.test.tsx`, `OtpInput` tests, `SmsText.test.tsx`. They run with `msi.sms.provider=fake`.
No automated test reaches the real sms.ir.

## Open
Password recovery by SMS; limit per IP; notifications by SMS (the platform only has in-site notifications);
a template for every other message kind.
