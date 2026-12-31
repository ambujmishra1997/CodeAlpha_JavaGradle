# Uptime budget calculator

**CodeAlpha · Task 3 · Java application using Gradle**  
Ambuj Mishra · Java 21 · Gradle 8.14.3 · JUnit 5 · GitHub Actions

In network operations, a useful question after an outage is how much downtime a service can still afford. This Java web application answers that question for a chosen time window and uptime target. It uses the JDK HTTP server, runs without a database and stores no incident data.

A 30-day period at 99.9% uptime allows 43.2 minutes of downtime. After a 12-minute outage, the service can afford another **31.2 minutes**.

[Download v1.0.0](https://github.com/ambujmishra1997/CodeAlpha_JavaGradle/releases/tag/v1.0.0) · [Build workflow](.github/workflows/gradle.yml) · [Evidence](#verification)

![Calculator showing 31.2 minutes remaining](docs/screenshots/07-application-preview.webp)

## Local architecture

```mermaid
flowchart TD
    A["Windows browser"] -->|"localhost:8081"| B["Vagrant port forwarding"]
    B --> C["Ubuntu VM port 8081"]
    C -->|"Standalone option"| D["Java 21 JAR"]
    C -->|"Compose option"| E["Docker port 8081"]
    E --> F["JRE 21 container · UID 10001"]
    G["JDK 21 build stage"] -->|"Gradle test and jar"| F
```

Choose one runtime at a time. Both use port 8081 in Ubuntu.

## Try it with Docker Compose

From the project directory on a machine with Docker and Compose, run

```bash
docker compose up -d --build
docker compose ps
sh smoke.sh
```

The builder downloads Gradle and JUnit, runs the unit tests and creates a JAR. The final image runs that JAR as a non-root user on port 8081. Internet access is needed for the first build. The HTTP checks require curl and a POSIX shell.

Open [the calculator](http://localhost:8081/) on the Docker host. My Vagrant setup forwards Windows localhost port 8081 to Ubuntu port 8081. This local demo uses plain HTTP. Compose publishes port 8081 on the host interfaces.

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

A successful main build provides the JAR under Actions → workflow run → Artifacts. Only a version tag push publishes a release. The release job downloads the artifact from the successful build in that same run and attaches the JAR to GitHub Releases. The workflow delivers a downloadable application. Docker deployment is a separate local step.

| Trigger | Build | Release | Total |
| --- | --- | --- | --- |
| [Run 1 · main](https://github.com/ambujmishra1997/CodeAlpha_JavaGradle/actions/runs/52974720888) | Passed in 19 s | Skipped | 27 s |
| [Run 2 · v1.0.0](https://github.com/ambujmishra1997/CodeAlpha_JavaGradle/actions/runs/52975871393) | Passed in 17 s | Passed in 12 s | 52 s |

Both runs used commit `555274f`. The tag selected the release job. The first run shows two warnings with their details collapsed.

![Tag-triggered workflow with both jobs successful](docs/screenshots/17-release-pipeline.webp)

## How I resolved a port conflict

Compose created the network but failed to bind host port 8081. I used the commands below to identify the listener.

```bash
sudo lsof -nP -iTCP:8081 -sTCP:LISTEN
sudo ss -ltnp 'sport = :8081'
```

In this run, `ps -fp 11675` showed the standalone process `java -jar build/libs/uptime-budget.jar`. Removing the Compose network left that process running. I sent SIGTERM to the Java process. The first check still showed the listener. Once the port was available, Compose started successfully and the five HTTP checks passed.

To repeat this safely, inspect the current PID and command before stopping anything. If the JAR is running in your terminal, press Ctrl+C there. Confirm the port is free before running `docker compose up -d`.

## Verification

Six unit tests exercised the calculation and input validation. The same five HTTP checks ran against both the standalone JAR and the container. The two browser captures show the result on either side of the downtime limit.

| Evidence | Observed result |
| --- | --- |
| [01 · Gradle Dependencies](docs/screenshots/01-gradle-dependencies.png) | JUnit Jupiter 5.11.4 and Platform 1.11.4 resolved. |
| [02 · Java Compilation](docs/screenshots/02-java-compilation.png) | The compiler generated Uptime and its nested Budget record. |
| [03 · Unit Tests](docs/screenshots/03-unit-tests.png) | All six test cases passed with no errors or skips. |
| [04 · JUnit Report](docs/screenshots/04-junit-report.webp) | The browser report shows 100% of tests passed. |
| [05 · Gradle Build](docs/screenshots/05-gradle-build.png) | Gradle generated uptime-budget.jar. |
| [06 · JAR Execution](docs/screenshots/06-jar-execution.png) | The standalone server listened on port 8081. |
| [07 · Application Preview](docs/screenshots/07-application-preview.webp) | 12 minutes used left 31.2 minutes available. |
| [08 · Budget Exceeded](docs/screenshots/08-budget-exceeded.webp) | 50 minutes used exceeded the budget by 6.8 minutes. |
| [09 · Smoke Testing](docs/screenshots/09-smoke-testing.png) | The standalone JAR passed all five HTTP checks. |
| [10 · Docker Build](docs/screenshots/10-docker-build.png) | The builder ran Gradle tests and copied the JAR to the runtime image. |
| [11 · Compose Deployment](docs/screenshots/11-compose-deployment.png) | Compose published port 8081 after the conflict was resolved. |
| [12 · Container Validation](docs/screenshots/12-container-validation.png) | The health endpoint returned UP and all five HTTP checks passed again. |
| [13 · Non Root Container](docs/screenshots/13-non-root-container.png) | Both UID and GID were 10001. |
| [14 · GitHub Actions Pipeline](docs/screenshots/14-github-actions-pipeline.webp) | The main branch build passed and skipped the release job. |
| [15 · CI Build Steps](docs/screenshots/15-ci-build-steps.webp) | The runner built the JAR, tested the web server and uploaded the artifact. |
| [16 · JAR Artifact](docs/screenshots/16-jar-artifact.webp) | The workflow stored the uptime-budget artifact. |
| [17 · Release Pipeline](docs/screenshots/17-release-pipeline.webp) | Both jobs passed on the v1.0.0 tag. |
| [18 · GitHub Release](docs/screenshots/18-github-release.webp) | GitHub Actions published the JAR alongside two source archives. |
