# Uptime budget calculator

**CodeAlpha · Task 3 · Java application using Gradle**  
Ambuj Mishra · Java 21 · Gradle 8.14.3 · JUnit 5 · GitHub Actions

In network operations, a useful question after an outage is how much downtime a service can still afford. This Java web application answers that question for a chosen time window and uptime target. It uses the JDK HTTP server, runs without a database and stores no incident data.

## Try it with Docker Compose

From the project directory on a machine with Docker and Compose, run

```bash
docker compose up -d --build
docker compose ps
sh smoke.sh
```

The builder downloads Gradle and JUnit, runs the unit tests and creates a JAR. The final image runs that JAR as a non-root user on port 8081. Internet access is needed for the first build. The HTTP checks require curl and a POSIX shell.

Open [the calculator](http://localhost:8081/) on the Docker host. From Windows, use the Ubuntu VM's reachable IP and port 8081. For example, my lab uses `http://192.168.56.82:8081/`. This local demo uses plain HTTP. Compose publishes port 8081 on the host interfaces.

```bash
docker compose logs --tail 20
docker compose down
```

## Build directly with Gradle

Use JDK 21. The wrapper selects the Gradle version. No separate Gradle installation is needed. Stop the Compose service first if it occupies 8081.

```bash
java -version
sh gradlew clean build
java -jar build/libs/uptime-budget.jar
```

On Windows PowerShell use `.\gradlew.bat clean build` in place of the shell wrapper. In another terminal run `sh smoke.sh` from Git Bash or Ubuntu. Stop the Java process with Ctrl+C.

| Gradle task | Purpose |
| --- | --- |
| `sh gradlew dependencies --configuration testRuntimeClasspath` | Inspect JUnit and transitive dependencies |
| `sh gradlew test` | Run six unit tests and write the HTML report to `build/reports/tests/test/index.html` |
| `sh gradlew jar` | Package the executable JAR without running tests |
| `sh gradlew clean build` | Remove previous outputs, compile, package and test |
| `sh gradlew run` | Start the application directly through Gradle |

The application plugin provides the run task and distribution archives. The JAR manifest identifies `lab.Uptime` as the main class. The JUnit BOM aligns test dependency versions from Maven Central. The application itself uses only JDK classes.

## Check the calculation

Allowed downtime in minutes = days × 1,440 × (1 − target percentage ÷ 100). Subtract the recorded downtime to obtain the remaining budget. A negative balance is displayed as the amount over budget. The model assumes continuous service, with no maintenance exclusions. It uses decimal arithmetic.

| Period | Target | Used | Expected display |
| --- | --- | --- | --- |
| 30 days | 99.9% | 12 min | 31.2 min remaining |
| 30 days | 99.9% | 43.2 min | 0 min remaining |
| 30 days | 99.9% | 50 min | 6.8 min over budget |

```bash
curl http://localhost:8081/health
curl -s 'http://localhost:8081/?days=30&target=99.9&used=50' | grep 'Over budget'
```

The health endpoint returns UP. Invalid input such as zero days returns HTTP 400. Unknown paths return 404. The smoke script checks these responses and both sides of the downtime limit.

## Continuous integration and delivery

The [workflow](.github/workflows/gradle.yml) runs on pull requests to main, pushes to main, manual dispatch and version tags beginning with v.

```mermaid
flowchart TD
    A[Checkout and set up Java 21] --> B[Gradle clean build]
    B --> C[Run packaged JAR]
    C --> D[Five HTTP checks]
    D --> E[Upload tested JAR]
    E --> F{Version tag push?}
    F -->|Yes| G[Publish GitHub Release]
    F -->|No| H[Keep workflow artifact]
```

A successful main build provides the JAR under Actions → workflow run → Artifacts. Only a version tag push publishes a release. For a first release, after verifying main, use `git tag v1.0.0` followed by `git push origin v1.0.0`. The release job needs repository contents write permission. The pipeline delivers a downloadable JAR. Running it on a server is a separate deployment step.

## Troubleshooting

- **Port in use** — Check `docker ps` and `ss -ltn | grep 8081`. Run the JAR or the Compose service one at a time.
- **Build download fails** — Check access to the Gradle distribution and Maven Central. Review the first failing task with `sh gradlew build --stacktrace`.
- **Browser cannot connect** — Test the health endpoint inside Ubuntu first, then confirm the VM address with `ip -br addr`.
