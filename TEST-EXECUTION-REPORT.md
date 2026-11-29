# MEDORA backend test execution report

## Scope

Executed the Maven test suites for all ten backend modules: auth, patient,
practitioner, appointment, prescription, laboratory, payment, pharmacy, API
gateway, and Eureka discovery server. The suites include unit, controller,
security, and service/database integration tests where present.

## Commands

Run the applicable command from each module directory:

```powershell
.\mvnw.cmd -B test
```

The `pharmacy-service` directory's wrapper is named `mvnw`, so run:

```powershell
.\mvnw -B test
```

## Results

| Module | Tests | Failures | Errors | Skipped |
|---|---:|---:|---:|---:|
| auth-service | 2 | 0 | 0 | 0 |
| patient-service | 16 | 0 | 0 | 0 |
| practitioner-service | 14 | 0 | 0 | 0 |
| appointment-service | 11 | 0 | 0 | 0 |
| prescription-service | 10 | 0 | 0 | 0 |
| laboratory-service | 6 | 0 | 0 | 0 |
| payment-service | 12 | 0 | 0 | 0 |
| pharmacy-service | 7 | 0 | 0 | 0 |
| api-gateway | 1 | 0 | 0 | 0 |
| discovery-server | 1 | 0 | 0 | 0 |
| **Total** | **80** | **0** | **0** | **0** |

All ten Maven commands exited successfully. Counts reflect the Maven Surefire
summaries from the executed runs; stale reports left by older or removed test
classes were not counted.

## Test environment and limitations

- Database integration tests use in-memory H2; they do not verify connectivity
  to the configured PostgreSQL databases.
- Payment tests use test credentials/test doubles; no live Razorpay transaction
  was performed.
- SMTP is not required by these test runs; mail configuration remains disabled
  in the local auth-service properties.
- These are backend tests only. Frontend build/workflow tests and deployed
  end-to-end acceptance tests were not run as part of this execution.
- A green test suite does not establish full feature coverage. Add tests for
  uncovered business paths as those features are completed.
