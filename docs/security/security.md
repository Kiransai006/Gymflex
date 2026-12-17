# Security

## Implemented in code (verify after first build)

| Control | How |
|---|---|
| Passwords | BCrypt cost 12; 12 characters to 72 bytes |
| Brute force | Lock 15 minutes after 5 failures; gateway rate limit on /api/auth |
| Tokens | 15-minute RS256 access token; 7-day rotating refresh token stored hashed; reuse revokes the family |
| Authorization | Role rules at gateway and service; ownership checked in queries (IDOR) |
| CSRF | Bearer tokens for APIs; cookie endpoints need SameSite=Strict and a custom header |
| CORS, headers | Single allowed origin; CSP and framing headers |
| Injection and XSS | Bound parameters; React escaping; map popups built with DOM text |
| Input | Bean Validation and database constraints |
| Secrets | Environment only; generated `.env`, git-ignored |
| Exposure | Only frontend and gateway published, on localhost; management ports separate |
| Isolation | One database login per service (verified) |
| Audit | Gym decisions and city changes; commission rows keep who and when |

## Gaps before any public launch

- HTTPS and `COOKIE_SECURE=true`; disable demo data, ephemeral key and Swagger
- Managed signing key with rotation; replace shared internal token
- Email and phone verification, password reset, admin MFA
- Account lockout can be abused to lock out a victim; add CAPTCHA or per-IP throttling
- Registration reveals whether an email exists
- Audit logging for logins and refunds; user suspension
- Dependency, image, secret and SAST scans; penetration test
- Privacy policy and data retention (India DPDP Act): legal review
- Redis and PostgreSQL authentication and TLS in non-local environments
