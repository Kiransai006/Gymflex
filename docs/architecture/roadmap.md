# Phased implementation plan

| Phase | Scope | Exit criteria |
|---|---|---|
| 1 MVP | Auth, locations, listings, approval, booking, simulated payment | `mvn verify` and `scripts/smoke-test.sh` pass (**not yet met**) |
| 1.1 Hardening | Fix first-build issues, reconciliation job, API integration tests for authorization | Coverage report reviewed |
| 2 Business | Razorpay test mode and webhooks, QR check-in, notifications, reviews, owner and admin dashboards, photos | No real money; webhook replay tests pass |
| 3 Reliability | Outbox, SQS/SNS (LocalStack-compatible substitute), DLQs, caching, OTel export, k6, failure simulation | SLOs measured under load |
| 4 Deployment | Jenkins, SonarQube, Trivy, Gitleaks, SBOM, Cosign, ECR, Terraform, EKS, Helm, ArgoCD, Checkov, Kyverno | Guided, separate repositories, explicit approval before any paid resource |
| 5 AIOps | FastAPI service, anomaly detection, RAG over runbooks, human-approved remediation | Read-only access by default |

## Geographic expansion

Bhimavaram is only a data row (`is_default`). To open a city: add or enable it and its PIN codes through the admin API. No code change.
