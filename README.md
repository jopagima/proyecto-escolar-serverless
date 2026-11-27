# school-serverless-platform

Serverless AWS migration of a Spring Boot + Spring Cloud microservices school
management system (originally built with Eureka, Zuul/Spring Cloud Gateway, Feign,
MySQL/MongoDB and Angular). This is a hands-on learning project to reinforce an AWS
Developer certification and progress toward a Senior Cloud Architect Serverless level,
rebuilding the core of that domain as a 100% serverless architecture with strict cost
control.

**Scope (revised 2026-11-22).** The system manages **students, courses, subjects,
enrollments and teacher announcements**. Exams, questions and answers from the original
course are **out of scope**. A student enrolls in a **course** and inherits that course's
subjects; a teacher can send mass announcements to everyone enrolled in a course or a
subject, through two channels (in-app and email).

> Educational proof-of-concept, not a production system. Every architectural decision
> below is made with a PoC cost profile in mind — see [Cost control](#cost-control).

## Architecture overview

One microservice per bounded context, each backed by its own DynamoDB table
(`PAY_PER_REQUEST` billing), fronted by API Gateway HTTP APIs and secured with Amazon
Cognito. No service runs 24/7; there are no provisioned/always-on resources. Deployments
are fully automated through a self-mutating CDK Pipeline — no manual `cdk deploy` to
production once the pipeline exists.

| Original course (Spring Cloud) | Serverless AWS equivalent |
|---|---|
| Eureka (service discovery) | Not needed — API Gateway routes directly to each Lambda |
| Zuul / Spring Cloud Gateway | Amazon API Gateway (HTTP API) |
| Spring Cloud Load Balancer | Not needed — Lambda scales automatically |
| Feign (sync inter-service HTTP) | SDK-to-SDK sync calls, or EventBridge/SQS/SNS async |
| MySQL / MariaDB / PostgreSQL | DynamoDB on-demand (Aurora Serverless v2 discarded: fixed base cost + VPC/NAT) |
| Blob/MultipartFile photo upload | S3 presigned URLs, direct upload from Angular |
| JPQL joins across services | Write-time denormalization (no distributed sync joins) |
| Curso-Alumno N:M relation (join table) | DynamoDB adjacency list pattern + GSI for the inverse query |
| Curso-Asignatura N:M relation | Same adjacency list pattern, with an inverse GSI (subject → courses) |
| Angular + Angular Material SPA | Unchanged, served from S3 + CloudFront |
| *(new, not in the course)* Mass announcements | Publish → SNS → SQS (+ DLQ) → worker Lambda → in-app store and SES email |

Out of scope after the revision: the exams, questions and answers services, and with
them the MongoDB/DocumentDB mapping and the AI-assisted grading idea.

Full mapping, rationale and cost trade-offs are tracked in
[`docs/memoria-progreso.md`](./docs/memoria-progreso.md).

## Tech stack

- **Language:** Java 17
- **Build:** Maven, multi-module
- **IaC:** AWS CDK 2.260.0 (Java), CDK Pipelines (self-mutating)
- **AWS SDK:** AWS SDK for Java v2, 2.25.0
- **Compute:** AWS Lambda, one function per operation, packaged as a shaded/uber jar
- **API layer:** Amazon API Gateway (HTTP API), Lambda proxy integration
- **CI/CD:** AWS CodePipeline + AWS CodeBuild, triggered on push via GitHub CodeStar Connection
- **Observability:** CloudWatch (log retention, EMF custom metrics, alarms) with SNS email notifications; AWS X-Ray tracing
- **Messaging (Phase 4):** Amazon SNS (filter policies), Amazon SQS with a dead-letter queue, Amazon SES
- **Generative AI (Phase 4B, planned):** Amazon Bedrock; Amazon Translate optional
- **Testing:** JUnit 5, Mockito, CDK `Template` assertions
- **Frontend (later phase):** Angular + Angular Material

## Module structure

```
school-serverless-platform/
├── infra/                  # CDK constructs, stacks and the pipeline — the only module aware of CloudFormation
├── commons/                # Shared Java utilities across services
├── students-service/       # Alumnos bounded context (active, deployed)
├── courses-service/        # Cursos bounded context (active — table modeled, domain pending HTTP endpoints)
├── subjects-service/       # Asignaturas bounded context (table deployed in Phase 3 Day 1; module and domain pending)
└── announcements-service/  # Avisos bounded context (created at Phase 4)
```

Each service module follows a hexagonal layout: `domain/entities` (autovalidated
entities), `domain/valueobjects` (e.g. `CourseCapacity`), `domain/repositories` (ports
+ InMemory implementations, one file each in the same package),
`domain/services` (pure Domain Services), `application` (Use Cases, single public
`execute(...)` entry point, primitive parameters), `infrastructure/adapters` (DynamoDB
repositories) and `infrastructure` (Lambda handlers). Both `courses-service` (Fase 2
Día 5) and `students-service` (Fase 2 Día 6) are migrated to this layout; see
[`openspec/specs/hexagonal-retrofit.md`](./openspec/specs/hexagonal-retrofit.md) for the
retrofit contract.

## Design conventions

- **One DynamoDB table per bounded context**, with `PK`/`SK` key overloading as a
  project-wide convention, even where a domain currently has a single item type. Four
  tables in total: students, courses, subjects, announcements.
- **N:M relationships use the adjacency list pattern**: the parent entity and its
  relation items share the same table/item collection (same PK) — e.g. a Course item
  (`PK=COURSE#<id>`, `SK=METADATA`) and its enrollment items
  (`PK=COURSE#<id>`, `SK=STUDENT#<studentId>`). A GSI answers the inverse query (e.g.
  "courses for a student") without a table scan, using `KEYS_ONLY` projection when full
  attribute duplication isn't needed. The course-subject relation follows the same
  pattern in the subjects table (`PK=COURSE#<id>`, `SK=SUBJECT#<id>`), with a sparse
  `KEYS_ONLY` inverse GSI (`SubjectCoursesIndex`, subject → courses).
- **School model for enrollment**: a student enrolls in a course and inherits its
  subjects. A student's subjects are derived by querying the courses they are enrolled
  in, never stored. Enrolling directly in individual subjects (an "academy" model) is
  out of scope and can be added later as a second form of enrollment.
- **Announcement recipients**: an announcement to a course reaches its enrolled students;
  an announcement to a subject reaches the students of every course that includes the
  subject, without duplicates. This resolution is a pure Domain Service developed with TDD.
- **Two delivery channels as output adapters**: in-app and email (SES) sit behind the same
  outbound port, so a channel can be added or removed without touching the use case.
- **AI proposes, a human confirms** (Phase 4B): generated drafts and classifications are
  never published without teacher review; tests never call Bedrock; every result stores
  `modelId` and `promptVersion`.
- **`PAY_PER_REQUEST` billing** everywhere — no fixed/hourly-cost resource is introduced
  without an explicit justification and cost estimate.
- **Identity as a Value Object**: `Id` (backed by a real UUID, in `commons`) with two
  factory methods — `create(...)`/`generateUniqueIdentifier()` for new entities (server
  generates the id, not the client) and `reconstitute(...)` for rebuilding an entity
  already read from persistence, without revalidating.
- **Two error types, not one**: `ValidationError` (format/invariant violations, always
  HTTP 422) and `DomainError` (`notFound`/`alreadyExists`/`other`, mapped per type) —
  Replaces per-entity exception classes.
- **TDD**, reinforced for any code touching the AWS SDK: business logic is unit-tested
  against mocked SDK clients (Mockito); every adapter has a dedicated contract test.
- **Domain purity:** entities and ports never import AWS SDK, Lambda, or JSON
  serialization types.
- **One Lambda per operation**, not a shared router.
- **Least-privilege IAM** via CDK `grant*` methods, never manually authored policies.
  One documented exception: the photo-upload function carries an explicit
  `s3:PutObject`-only statement, because `grantPut` also adds retention, legal-hold and
  multipart-abort actions it does not need; a test asserts the absence of read and
  delete actions.
- **Every Lambda handler ships a public no-arg constructor** wiring the real adapter
  (e.g. `DynamoDbClient.create()`), required by the Lambda Java runtime's reflection-based
  instantiation — the test constructor (accepting a mocked port) is separate.
- **Every service module configures `maven-shade-plugin` from creation**, not only when
  its first Lambda is implemented: the Lambda runtime has no access to the local Maven
  repository, so all runtime dependencies must be bundled into the deployed artifact.
- Code, comments, and identifiers are always in English; design rationale and daily
  session material are documented in Spanish (see `docs/memoria-progreso.md`).

## Cost control

This project substitutes AWS services only when a cheaper alternative delivers the same
functional/learning value (e.g. DynamoDB over Aurora Serverless v2/DocumentDB, API
Gateway HTTP API over REST API). Services with real but low cost are kept when they add
genuine architectural learning (e.g. Cognito, CDK Pipelines, SNS/SQS, SES,
CodePipeline/CodeBuild — the project's only fixed-cost service, ~$1/month, accepted
explicitly for its learning value). Any new resource with non-trivial cost is called out
explicitly, with an estimate, before being introduced. Two items to verify before use:
SES starts in sandbox mode (verified addresses only) and its per-email price, and Bedrock
is billed per token — an AWS Budgets alert, a small model and a cap on output tokens come
first.

## Roadmap

| Phase | Scope | Status |
|---|---|---|
| 0 | Setup & diagnosis | ✅ Closed |
| 1 | Students (CRUD, DynamoDB, Lambda, API Gateway, CI/CD pipeline) | ✅ Closed — deployed and verified end-to-end in production |
| 2 | Courses — hexagonal architecture | ✅ Closed (Día 9 of 9 verified — both services migrated to hexagonal; student photo upload via S3 presigned URL, Cognito authentication, observability and the denied-access alarm deployed and verified) |
| 3 | Subjects (course-subject relation, inverse GSI, parent/child hierarchy, cursor pagination) | 🔄 In progress — Day 1 done: subjects table and inverse GSI deployed and verified |
| 4 | Announcements (Cognito user ↔ student link, in-app + email delivery, SNS → SQS → worker with DLQ, SNS filters, DLQ alarm) | ⏳ Pending |
| 4B | Generative AI with Bedrock (announcement drafting, urgency classification; Translate optional) | 💡 Proposed — starts after Phase 4 |
| 5 | Angular frontend (hexagonal frontend activated) | ⏳ Pending |

The former Phases 3 (Exams/Questions), 4 (Answers) and 4B (AI-assisted answer grading)
were removed by the scope change of 2026-11-22; Subjects moved from Phase 5 to Phase 3
and the Angular frontend from Phase 6 to Phase 5.

Day-by-day progress, technical decisions and open questions are tracked in
[`docs/memoria-progreso.md`](./docs/memoria-progreso.md) — read it first when resuming work.

## Building and testing

```bash
# From the repository root — installs all modules to the local Maven repo,
# required for `infra`'s isolated (-f) invocation of cdk synth to resolve
# sibling service modules as provided dependencies
mvn clean install

# Run tests for a single module
mvn test -pl students-service
mvn test -pl courses-service
mvn test -pl infra
```

## Deploying

```bash
# One-time bootstrap per AWS account/region
cdk bootstrap aws://<account-id>/<region> --profile <your-profile>

# One-time manual deploy of the pipeline itself
cdk deploy SchoolServerlessPipelineStack --profile <your-profile>
```

From then on, every push to `main` triggers the pipeline automatically — no further
manual `cdk deploy` is needed for business stacks (`StudentsStack`, etc.).

## Status

**Phase 1 (Students) closed and verified in production.** `POST /students` is live on
API Gateway, backed by a Lambda (Java 17) writing to DynamoDB with an atomic conditional
write. The pipeline (Source → Synth → SelfMutate → Assets → Deploy) runs green
end-to-end.

**Phase 2 (Courses) closed — Día 9 of 9 verified in AWS.** Both `courses-service` and
`students-service` are fully migrated to the hexagonal layout, applied via the
`hexagonal-retrofit` Claude Code Skill (`.claude/skills/hexagonal-retrofit/`) —
`courses-service` in one batched commit
(no Lambda deployed yet, low risk), `students-service` with one approved commit per
verified step (Lambda already live). Two deliberate API contract changes shipped with
the `students-service` retrofit and verified against the live endpoint: `Id` is now a
real UUID generated server-side (`RegisterStudentRequest` no longer accepts a
client-supplied `id`; the `201` response body now returns the generated
`{"id": "<uuid>"}`), and validation failures now return **422** instead of 400, with no
exception — re-verified with `curl` against production
(`422 firstName cannot be blank`, `201 {"id":"<uuid>"}`). `courses-service` has no
Lambda handler yet — no HTTP endpoint deployed for that bounded context; a first
`findById` for `students-service` still needs `Student.reconstitute`/
`Email.reconstitute` and a decision on Phase-1-era non-UUID student ids already in the
table.

**Día 7 — student photo upload (deployed and verified).** A `PhotoStoragePort` with an
S3 presigned-PUT adapter, a use case that validates the student id and builds the object
key, and `RequestStudentPhotoUploadHandler` (200 with `uploadUrl`, 400 for a missing path
parameter, 422 for a malformed id; any other error propagates as a 500). In `infra/`, a
private photos bucket (all public access blocked), a second Lambda and the route
`GET /students/{studentId}/photo-upload-url`. The Lambda's role carries a single
`s3:PutObject` statement scoped to the `students/*` prefix (the one documented exception
to `grant*`). Verified against production after the pipeline deployed it: `GET` returns
`200` with a presigned URL, a `PUT` to that URL is accepted by S3 (`200`, the object
lands under `students/<uuid>/photo`), and a malformed id returns `422`. Known
limitations: the endpoint signs a URL for any well-formed UUID, whether or not that
student exists, and JSON responses are served as `text/plain`.

**Día 8 — authentication and authorization (deployed and verified).** A Cognito User Pool
where only an administrator creates users, three groups (`student`, `teacher`, `admin`),
one app client and a JWT authorizer on both routes. API Gateway validates the token before
the Lambda runs; the handlers then decide by group with an allow-list (`teacher` and
`admin`) and deny by default: no identity, an unknown group or a malformed claim all
return `403`. Requests without a token return `401`. Verified against production with test
users: no token and a forged token `401`, a student `403`, a teacher `200`/`201`. A small
`CallerGroups` class parses the `cognito:groups` claim strictly, and every access-control
test was checked by deliberately breaking the code. Known limitations: students cannot do
anything yet because there is no link between a Cognito user and a student record, so
"a student may only upload their own photo" is still open (it becomes the first task of
Phase 4, since students must be able to read their own announcements); the test client
uses `USER_PASSWORD_AUTH`, which the frontend must replace with SRP.

**Día 9 — observability (deployed and verified).** Every denied access is counted with a
custom CloudWatch metric (`SchoolPlatform/Access`, `AccessDenied`, dimensions `Operation` and
`Reason`) published through the Embedded Metric Format: the handler writes one JSON line to
standard output and CloudWatch turns it into a metric, with no extra permission. The
`Reason` classification lives in a single place (`CallerGroups.denialReason()`). Lambda logs
are kept for two weeks (`logRetention`, deprecated but kept on purpose because `logGroup`
would rename the groups and orphan the existing ones), and the S3 adapter no longer logs the
signed URL. `StudentsAlertsConstruct` adds one `Errors` alarm per Lambda (threshold 1 in 5
minutes, missing data not breaching) and a shared SNS topic; `StudentsStack` instantiates it
and `StudentsStackTest` asserts that the deployed stack really contains the alarms and the
topic. Verified against AWS: two alarms in `OK`, a forced `ALARM` produced an email, both
log groups show `2 weeks`, and three 403s per operation produced two `AccessDenied`
metrics each summing 3. X-Ray shows a Java cold start of 1.8 to 2.7 s against 7 to 10 ms
warm (measured on 403 rejections only), and the HTTP API does not appear in the traces.
The pipeline had been failing for seven days because the pinned CDK CLI could not read the
assembly of the newer CDK library; it now installs `aws-cdk@latest`. Known gap: it is not yet
known whether DynamoDB and S3 appear in the traces.

**Alarm on denied access (deployed and verified).** Each EMF dimension set creates a
separate CloudWatch series and an alarm watches exactly one, so the metric now also
publishes a total series through an empty dimension set. `AccessDeniedAlarmConstruct` alarms
when the 5-minute sum reaches 10 in 2 of the last 3 periods, treats missing data as not
breaching and notifies the shared SNS topic. Verified against AWS: two bursts of 12 denials
more than five minutes apart moved the alarm `OK → ALARM` with an email, and it returned to
`OK` about 19 minutes later; 13 denials split across two periods did not trigger it.

**Scope change (2026-11-22).** At the client's request the exams, questions and answers
domain was dropped; the system now manages students, courses, subjects, enrollments and
mass announcements from teachers. Nothing already built is affected: Phases 1 and 2 stay
as they are, and the existing `teacher` Cognito group is what will authorize publishing
announcements.

**Phase 3, Day 1 — subjects table (deployed and verified, 2026-11-27).**
`SubjectsTableConstruct` provisions `SubjectsTable` (on-demand, `PK`/`SK`) holding both the
subject items and the course-subject relation items (adjacency list), plus the sparse
`SubjectCoursesIndex` GSI (`GSI1PK`/`GSI1SK`, `KEYS_ONLY`) that answers "which courses include
this subject" without a scan. `SubjectsStack` composes it and `SchoolServerlessStage` now
deploys it next to `StudentsStack`; both are covered by tests on the real stack and on the
stage, so a construct that no stack instantiates cannot go unnoticed again (30 tests in
`infra`). Verified against AWS: the pipeline ran green and `describe-table` shows
`PAY_PER_REQUEST`, the `PK`/`SK` key schema and the index `ACTIVE` with `KEYS_ONLY`. Known
gap: the courses table (`CoursesTableConstruct`) is not yet instantiated in any stack, so it
has never been deployed; it is scheduled before Phase 4.

Next step: Phase 3, Day 2 (the `subjects-service` Maven module and the `Subject` domain).
