# Architecture views (C4 style)

Four levels, from outside in. Mermaid flowcharts, so they render on GitHub.

## Level 1: system context

```mermaid
flowchart TB
  student(["Student / teacher<br/>(any signed-in user)"])
  staff(["Admin / Owner"])
  msi["<b>MSI</b><br/>marketplace for music and audio courses"]
  bank["Saman payment gateway<br/>(Shaparak)"]
  arvan["ArvanCloud VOD<br/>video hosting and playback links"]
  student -->|"browse, buy, watch, teach"| msi
  staff -->|"review, finance, settings"| msi
  msi -->|"payment token, verify"| bank
  bank -->|"return callback"| msi
  msi -->|"upload, signed playback links, delete"| arvan
  student -.->|"plays MP4 directly"| arvan
```

## Level 2: containers

```mermaid
flowchart LR
  subgraph Browser
    spa["React SPA + PWA<br/>(Vite build, static files)"]
  end
  subgraph Server["One server"]
    proxy["Reverse proxy (nginx)<br/>TLS, serves SPA, forwards /api"]
    api["Spring Boot app<br/>modular monolith, :8080"]
    db[("PostgreSQL<br/>7 schemas")]
    disk[("Local storage dir<br/>covers (dev: videos)")]
  end
  spa -->|"HTTPS /api, cookie + CSRF"| proxy --> api
  api --> db
  api --> disk
  api -->|"HTTPS"| arvan["ArvanCloud VOD"]
  api -->|"HTTPS"| bank["Saman gateway"]
```

The proxy must pass the client address (`MSI_FORWARD_HEADERS=native`) or the video IP lock sees the proxy.
Production hardware, TLS and backups are the owner's decision and are not in the repository yet.

## Level 3: components of the backend

```mermaid
flowchart TB
  subgraph identity
    AuthC[AuthController] --> Reg[RegistrationService]
    ProfC[ProfileController] --> Prof[ProfileService]
    Sec[SecurityConfig + ActiveAccountFilter]
    UAdm[UserAdministrationService]
  end
  subgraph education
    CourseC[CourseController] --> CourseS[CourseService]
    LessonC[LessonController] --> LessonS[LessonService]
    CourseS --> Life[CourseLifecycleService]
    LessonS --> VH{{VideoHost port}}
    VH --> Arv[ArvanVideoHost / FakeArvanApi]
    Prog[ProgressService]
    Cover[CoverService] --> FS[(FileStorage)]
  end
  subgraph marketplace
    CatC[CatalogController] --> Cat[CatalogService]
    RevC[ReviewController] --> Rev[ReviewService]
    PlC[PlaylistController] --> Pl[PlaylistService]
    PrC[PricingController] --> Pr[PricingService]
    Lst[MarketplaceCourseListingLifecycle]
    RatC[RatingController] --> Rat[RatingService]
  end
  subgraph entitlement
    LearnC[LearnController] --> Learn[LearningService]
    Grant[GrantService]
    PA[PurchaseAccess]
  end
  subgraph commerce
    ChkC[CheckoutController] --> Chk[CheckoutService]
    FinC[FinanceController] --> Ref[RefundService]
    RepC[FinanceReportController] --> Rep[FinanceReportService]
  end
  subgraph communication
    NotC[NotificationController] --> Not[NotificationService]
  end
  subgraph paymentfinance
    Wal[WalletService] --- Top[TopupService]
    Pay[PaymentService] --> GW{{PaymentGateway port}}
    GW --> Sep[SepGateway / MockSepGateway]
    Store[MoneyStore]
    Rpt[FinanceReports]
  end
  Chk --> Wal & PA & Pr & Cat
  Chk -.-> Not
  Rev -.-> Not
  Rat -.-> Not
  Rep --> Rpt
  Learn --> Prog & LessonS & Cat
  Life -. port .-> Lst
  Pl -. port .-> Learn
```

Solid arrows are calls, dotted arrows are ports (an interface in the lower module, implemented above it).

## Level 4: code

See [09-domain-model.md](09-domain-model.md) for the classes of each module and [04-flows.md](04-flows.md) for the
call sequences. Package layout per module: `web`, `application`, `domain`, `infrastructure` ([02-backend.md](02-backend.md)).

## Deployment view

```mermaid
flowchart LR
  dev["Developer<br/>docker compose: PostgreSQL :5433<br/>mvn spring-boot:run :8080<br/>npm run dev :5173"]
  ci["GitHub Actions<br/>mvn verify + npm test + build"]
  prod["Production (not decided)<br/>nginx + JAR + PostgreSQL"]
  dev -->|"push branch"| ci
  ci -->|"green + owner merges to main"| prod
```

Only the owner merges to `main` (`AGENTS.md`).
