\
# Spring Boot 4 Enterprise Logging Demo

A small, IntelliJ-ready Maven project demonstrating enterprise application logging with Java 21.

## Technology

- Java 21
- Spring Boot 4.0.10
- Maven
- SLF4J API + Logback implementation (default)
- Lombok `@Slf4j`
- Optional Log4j 2 configuration
- Docker Compose: Grafana, Loki and Grafana Alloy

> The default project uses Logback. SLF4J is the logging API/facade; Logback is the actual logging implementation. Your application code uses SLF4J and does not need to know which backend is active.

## 1. Prerequisites

Install:

1. JDK 21
2. IntelliJ IDEA
3. Docker Desktop with Docker Compose

Check Java and Maven:

```powershell
java -version
mvn -version
docker --version
docker compose version
```

Maven 3.6.3+ is supported by Spring Boot 4.0.10.

## 2. Open in IntelliJ IDEA

1. Extract the ZIP file.
2. IntelliJ IDEA → **File → Open**.
3. Select the extracted `spring-boot-enterprise-logging` folder.
4. Open `pom.xml` as a Maven project and allow Maven to download dependencies.
5. Set **Project SDK** and **Maven runner JRE** to JDK 21.
6. Open `EnterpriseLoggingApplication.java` and click the green Run icon.

The application starts at `http://localhost:8080`.

## 3. Try the API endpoints

Use a browser, IntelliJ HTTP Client, Postman, or curl.

```http
GET http://localhost:8080/api/health
GET http://localhost:8080/api/logging/levels
GET http://localhost:8080/api/orders/ORD-1001
GET http://localhost:8080/api/demo/error
```

Send your own request ID:

```http
GET http://localhost:8080/api/orders/ORD-1002
X-Request-ID: classroom-request-001
```

The response also contains the `X-Request-ID` response header. If the supplied value is missing or invalid, the filter creates a UUID.

Generate a business event:

```http
POST http://localhost:8080/api/demo/business-event
Content-Type: application/json

{
  "eventType": "ORDER_CREATED"
}
```

The `/api/logging/levels` endpoint writes one message at each level. The project sets TRACE for its own package so you can see all five levels in the demo.

### Windows PowerShell examples

```powershell
Invoke-RestMethod http://localhost:8080/api/health
Invoke-RestMethod http://localhost:8080/api/logging/levels
Invoke-RestMethod http://localhost:8080/api/orders/ORD-1001
Invoke-RestMethod http://localhost:8080/api/demo/error
```

The last call intentionally returns HTTP 500. The response contains a safe message and request ID; the stack trace remains in the server log.

## 4. Understand the log output

The default configuration writes to both:

- IntelliJ Run console
- `logs/enterprise-logging.log`

Example shape:

```text
2026-12-06 12:00:00.123 INFO  [http-nio-8080-exec-1] [requestId=classroom-request-001] ... - Looking up orderId=ORD-1001
```

The important pieces:

- Timestamp: when the event occurred
- Level: TRACE / DEBUG / INFO / WARN / ERROR
- Thread: request-processing thread
- `requestId`: ties messages from the same HTTP request together
- Logger: class/package that wrote the message
- Message: the event description

### Log levels

| Level | Use |
|---|---|
| TRACE | Very detailed execution diagnostics |
| DEBUG | Developer troubleshooting information |
| INFO | Normal business/application events |
| WARN | Unexpected but recoverable situations |
| ERROR | Failed operation requiring attention |

A level includes itself and more severe levels. For example, INFO displays INFO, WARN and ERROR, but not DEBUG or TRACE.

Change levels in `application.properties`:

```properties
logging.level.root=INFO
logging.level.com.example.logging=DEBUG
```

Avoid TRACE/DEBUG for sensitive or high-volume production workloads unless temporarily needed.

## 5. File rotation and retention

`logback-spring.xml` writes the active log to:

```text
logs/enterprise-logging.log
```

The rolling policy is configured to:

- Roll when a file reaches 10 MB or the date changes.
- Compress archived logs as `.gz`.
- Keep up to 14 days of history.
- Cap archived log storage at 1 GB.

The active file is what Alloy tails. Logback manages local archives separately; Loki receives the live log stream as the application writes it.

## 6. Request ID tracking

`RequestIdFilter` runs once per HTTP request:

1. Reads `X-Request-ID`.
2. Accepts it only if it contains 1–64 safe characters.
3. Otherwise creates a UUID.
4. Adds it to SLF4J MDC under the key `requestId`.
5. Returns it in the response header.
6. Removes it from MDC in `finally`.

The Logback and Log4j2 patterns print the MDC value. This makes it easier to find every log line associated with one request.

For asynchronous work, thread pools, or message consumers, explicitly propagate the request/correlation ID; MDC is thread-local and does not automatically cross every async boundary.

## 7. Exception logging and global handling

Call:

```http
GET http://localhost:8080/api/demo/error
```

`DemoService` logs the original exception with its stack trace and throws a service exception. `GlobalExceptionHandler` logs the unhandled failure and returns a generic HTTP 500 JSON response.

Do not return stack traces, SQL errors, internal hostnames, or raw exception messages to clients.

## 8. Grafana + Loki + Alloy: start the stack

### What each component does

- **Application / Logback:** creates the log file.
- **Grafana Alloy:** watches the log file and forwards new lines to Loki.
- **Loki:** stores and indexes log streams.
- **Grafana:** provides the web UI to search and explore the logs.

Alloy is the collector/agent. Loki is the log store. Grafana is the user interface. Grafana does not itself collect application log files.

### Start containers

First, run the Spring Boot application at least once so the `logs` directory and log file exist. Keep the app running.

Open a terminal in the project root (the folder containing `docker-compose.yml`):

```powershell
docker compose up -d
```

Check status:

```powershell
docker compose ps
docker compose logs -f loki
docker compose logs -f alloy
docker compose logs -f grafana
```

Readiness checks:

- Loki: `http://localhost:3100/ready`
- Alloy UI: `http://localhost:12345`
- Grafana: `http://localhost:3000`

Grafana credentials for this local demo:

- Username: `admin`
- Password: `admin`

Change the demo password before using this beyond a private local machine.

### How logs travel

```text
Spring Boot
    |
    | Logback writes logs/enterprise-logging.log
    v
Grafana Alloy (file tail)
    |
    | HTTP push
    v
Loki (http://loki:3100 inside Docker network)
    |
    | LogQL query
    v
Grafana Explore
```

### Open Grafana and find logs

1. Open `http://localhost:3000`.
2. Sign in with `admin` / `admin`.
3. The Loki data source is provisioned automatically from `grafana/provisioning/datasources/loki.yml`.
4. Open **Explore** from the left navigation.
5. Select the **Loki** data source.
6. Enter this LogQL query:

```logql
{job="spring-boot"}
```

7. Choose a time range such as **Last 15 minutes**.
8. Click **Run query**.

If the stream is empty:

- Confirm the app is running and `logs/enterprise-logging.log` is growing.
- Run `docker compose logs -f alloy` and check for file permission/path errors.
- Confirm Docker Compose was started from the project root.
- Generate new logs by calling `/api/logging/levels`.
- Refresh the Grafana query and widen the time range.

### Useful LogQL queries

All application logs:

```logql
{job="spring-boot"}
```

Only errors:

```logql
{job="spring-boot"} |= "ERROR"
```

Search for one request ID:

```logql
{job="spring-boot"} |= "classroom-request-001"
```

Find order-related events:

```logql
{job="spring-boot"} |= "orderId"
```

Warnings or errors:

```logql
{job="spring-boot"} |~ "WARN|ERROR"
```

Count matching log lines over five minutes:

```logql
count_over_time({job="spring-boot"}[5m])
```

### Stop and restart the observability stack

Stop containers but keep stored data:

```powershell
docker compose down
```

Start again:

```powershell
docker compose up -d
```

Delete containers **and all Loki/Grafana stored data**:

```powershell
docker compose down -v
```

Use `down -v` only when you intentionally want to reset the local demo.

## 9. Switch to Log4j 2 (alternative)

Do not run Logback and Log4j2 as competing logging implementations in the same application.

This project includes a separate Maven descriptor and `log4j2-spring.xml`.

From the project root, run:

```powershell
mvn -f pom-log4j2.xml clean spring-boot:run
```

Or package it:

```powershell
mvn -f pom-log4j2.xml clean package
```

The same Java source code and Lombok `@Slf4j` annotations work unchanged because they use the SLF4J API. The alternative Maven descriptor excludes Spring Boot's default logging starter and adds `spring-boot-starter-log4j2`.

To go back to Logback, use the normal `pom.xml`:

```powershell
mvn clean spring-boot:run
```

## 10. Lombok `@Slf4j`

This:

```java
@Slf4j
public class ExampleService {
    public void run() {
        log.info("Hello {}", "world");
    }
}
```

is conceptually equivalent to declaring an SLF4J logger manually:

```java
private static final org.slf4j.Logger log =
        org.slf4j.LoggerFactory.getLogger(ExampleService.class);
```

If IntelliJ shows Lombok annotation errors:

1. Install/enable the **Lombok** IntelliJ plugin.
2. Settings → Build, Execution, Deployment → Compiler → Annotation Processors.
3. Enable **Annotation processing**.
4. Reload Maven.

## 11. Security and sensitive-data rules

This demo intentionally avoids logging full request bodies, authorization headers, cookies, passwords, tokens, or query strings.

Follow these rules in real applications:

- Never log passwords, access tokens, refresh tokens, API keys, session IDs, private keys, or full payment-card data.
- Avoid logging full request/response bodies by default.
- Mask or remove personal data unless there is a documented operational need.
- Validate externally supplied values before putting them into log messages.
- Prefer parameterized logging: `log.info("Order id={}", orderId)`.
- Do not concatenate untrusted input into multi-line log messages; protect against log injection.
- Restrict access to log files, Grafana, and Loki.
- Use TLS and authentication when exposing services beyond a trusted local network.
- Define retention and deletion rules that match organizational policy.
- Keep secrets out of source control and Docker Compose files.

**Important:** This Compose stack is for local learning/development. Loki is configured without authentication, and the Grafana password is intentionally simple. Do not expose these ports to the public internet. For production, use authenticated access, TLS, secret management, durable/object storage, backups, resource limits, and an appropriate Loki deployment mode.

## 12. Project structure

```text
spring-boot-enterprise-logging/
├── pom.xml
├── pom-log4j2.xml
├── docker-compose.yml
├── README.md
├── logs/
│   └── .gitkeep
├── grafana/
│   ├── loki-config.yaml
│   ├── config.alloy
│   └── provisioning/
│       └── datasources/
│           └── loki.yml
└── src/
    └── main/
        ├── java/com/example/logging/
        │   ├── EnterpriseLoggingApplication.java
        │   ├── controller/LoggingController.java
        │   ├── exception/GlobalExceptionHandler.java
        │   ├── filter/RequestIdFilter.java
        │   └── service/DemoService.java
        └── resources/
            ├── application.properties
            ├── logback-spring.xml
            └── log4j2-spring.xml
```

## Official documentation

- Spring Boot logging: https://docs.spring.io/spring-boot/4.0/reference/features/logging.html
- Spring Boot system requirements: https://docs.spring.io/spring-boot/4.0/system-requirements.html
- Grafana Loki Docker installation: https://grafana.com/docs/loki/latest/setup/install/docker/
- Grafana Loki quick start: https://grafana.com/docs/loki/latest/get-started/quick-start/quick-start/
- Configure Loki data source in Grafana: https://grafana.com/docs/grafana/latest/datasources/loki/configure/
- Grafana Alloy: https://grafana.com/docs/alloy/latest/
