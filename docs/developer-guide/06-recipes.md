# Recipes

Each recipe lists the files in the order you touch them. Open a similar existing feature first and copy its shape.

## Add a column to an existing table
1. `V<next>__add_<thing>.sql` with `ALTER TABLE <schema>.<table> ADD COLUMN ...` (constraint in SQL).
2. The entity in `<module>/domain`.
3. The service that reads or writes it, then the controller record.
4. A flow test; run `mvn verify`.
5. Frontend: the type in `features/<name>/types.ts`, then the screen.
6. `docs/01-STATUS.md` in the same commit.

## Add an endpoint
1. Decide the module that owns the data. Never read another module's table.
2. Method in the module's `application` service (transaction and authorization of the action here).
3. Controller method in `web/` with a small `record` for input and output. Validate input only.
4. If it must be public or owner-only, add it to `SecurityConfig`; otherwise it is "signed in" by default.
5. Answer 404, not 403, when the caller must not learn that the thing exists.
6. Flow test that covers the allowed case and at least one refusal.

## Call another module
Call its `application` service. If that would create a cycle in the dependency graph
([02-backend.md](02-backend.md#modules-and-who-may-call-whom)), define a port in the lower module and
implement it in the higher one.

## Add a screen
1. `features/<name>/<Screen>.tsx`, data with `useLoad`, writes with `send`.
2. Route in `App.tsx` (lazy if heavy); sidebar entry in `shared/AppShell.tsx` (or `adminMenu.ts` for admin).
3. Texts through `tr('فارسی', 'English')`. Colors from tokens. Layout with grid/flex.
4. Every "add" gets a "remove", and the user stays on the page (modal or inline), never an unneeded navigation.
5. A Vitest test next to it.

## Add a payment gateway
Implement `PaymentGateway` in `paymentfinance/infrastructure`, select it with `msi.payment.gateway`. The
callback must be verified server-side with the bank before any money or access changes.

## Add a module
Package `ir.msi.<name>` with `web`, `application`, `domain`, `infrastructure`; its own schema in a migration;
a `package-info.java`; no foreign keys out. Record it in `docs/02-ARCHITECTURE.md` and the diagram in
[02-backend.md](02-backend.md).

## Before you push
`mvn verify` (or CI if you have no Java), `npm test`, `npm run build`, update `docs/01-STATUS.md`, small commits.
