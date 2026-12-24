# Resilient Microservices with Spring Boot 4: companion code

## Prerequisites
Java 25, Docker (for the database, Kafka and network tests). Maven comes with the wrapper.

## Run all tests
    ./mvnw test

## Run the system
    docker compose up -d
    ./mvnw package -DskipTests
    java -jar faulty-dependency/target/faulty-dependency-1.0.0.jar   # port 8090
    java -jar payment-service/target/payment-service-1.0.0.jar       # 8081
    java -jar inventory-service/target/inventory-service-1.0.0.jar   # 8082
    java -jar catalog-service/target/catalog-service-1.0.0.jar       # 8083
    java -jar order-service/target/order-service-1.0.0.jar           # 8080
    java -jar gateway/target/gateway-1.0.0.jar                       # 8000

Place an order:

    curl -X POST localhost:8080/orders -H 'Content-Type: application/json' \
         -H 'Idempotency-Key: demo-1' -d '{"sku":"A1","quantity":2}'

Break something: start the order service with
`SHOP_INVENTORY_URL=http://localhost:8090`, then

    curl -X PUT localhost:8090/fault -H 'Content-Type: application/json' \
         -d '{"latencyMillis":2000,"errorRate":0,"status":503}'

## Load test
    docker run --rm --network host -v "$PWD/load-tests:/s" grafana/k6 run /s/orders.js
(On macOS and Windows, drop `--network host` and add `-e BASE=http://host.docker.internal:8080`.)

## Chapters and modules
| Chapter | Where |
|---|---|
| 2 | faulty-dependency, compose.yaml |
| 3 | order-service `config/HttpClients`, `TimeoutTests` |
| 4 | order-service `deadline`, `DeadlineTests` |
| 5-6 | order-service `payment`, `retry`; payment-service; `RetryTests`, `RetryBudgetTests`, `ReactiveTests`, `IdempotencyTests` |
| 7 | order-service `report`, `ConcurrencyLimitTests` |
| 8-10, 12-13 | order-service `inventory`, `shipping`, `catalog`, `reactive`; `CircuitBreakerTests` |
| 11 | order-service `shedding`, `web`; `LoadSheddingTests`, `ProtectionWebTests` |
| 14-15 | inventory-service and its tests |
| 16 | gateway |
| 17 | order-service `application.yaml`, `MetricsTests` |
| 18 | all `*Tests` using WireMock |
| 19 | chaos-tests |
| 20 | catalog-service, profile `chaos-monkey`, `ChaosTests` |
| 21 | load-tests |
