# ShramShield — submission summary

## Project

**ShramShield** is a local synthetic-data demonstration for documenting possible income loss when winter pollution restrictions interrupt construction shifts. It helps workers review estimates and track an assistance request; coordinators can review the same case, record receipt evidence, and verify a correction without replacing the original case identity.

## Problem

Daily-wage workers may face income uncertainty when construction work is interrupted. Reconciling affected shifts, expected wages, assistance decisions, receipts and later payment corrections can be difficult. ShramShield explores a traceable, bilingual workflow for those records. It makes no claim about real beneficiary counts, government partnerships, financial impact or statutory entitlement.

## Solution and users

Workers use the dashboard, shift breakdown, request tracking and correction history. NGO-style coordinators use an assigned-case queue and case detail to review requests, confirm synthetic receipts and verify corrections. The current demo runs two loopback backend listeners in one Spring Boot process and shares one in-memory repository.

## AWS integration

Amazon Corretto 21.0.13.1.2 was downloaded from an official Amazon endpoint, checked against Amazon’s published SHA-256, and used for the backend build, tests and running local application. The Maven build also declares AWS SDK for Java v2 DynamoDB 2.61.4, and a DynamoDB Local distribution is present in the ignored local directory. However, the application does not call DynamoDB: the repository, idempotency records and audit history remain in process memory. There is no AWS cloud table, Cognito, Lambda, API Gateway, SAM deployment or paid resource.

## Technical challenges and innovation

The backend merges half-open restriction intervals before intersecting them with cancelled shift time. It prorates wages using exact rational arithmetic and integer paise. Case and correction mutations use idempotency fingerprints and ETags, and the demo verifies that acceptance alone does not count as receipt. A verified payment correction creates a second calculation revision while preserving the original case ID. These mechanisms protect state within the running demo process; they are not distributed persistence guarantees.

## Social impact

The product concept aims to make income-loss evidence and assistance status easier to understand, including in English and Hindi. No field deployment, user study, partnership or measured social impact is claimed. Real use would require validated policy sources, trusted identity, durable and secure storage, accessibility review and stakeholder governance.

## AI tools

ChatGPT and OpenAI Codex were used by the team for planning, implementation assistance, debugging, review and testing assistance. This implementation session also used Copilot SDK in VS Code. Human review and verification remain necessary.

## Known limitations

- Demo data and identities are synthetic; server state resets when the process restarts.
- No production authentication, Cognito integration, live restriction feed or NGO integration.
- No DynamoDB repository adapter or persistence/restart proof for application cases.
- No cloud deployment, payment integration or 100-client concurrency result.
- No `LICENSE` file is present; the repository does not currently state reuse terms.

## Team

**Menix · AWS Winter Hacks 2026**  
**Implementation lead:** Mensi Borad
