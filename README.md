# Church Gathering Voting System

A standalone, offline-capable digital voting application for use at national church gatherings. The app runs locally on a laptop, serves a browser-based interface to registered voters over a local Wi-Fi network, and displays live results on a projector — no internet connection required during the gathering.

## Tech Stack

- **Language:** Java 21
- **Framework:** Spring Boot
- **Database:** H2 (embedded, file-persisted)
- **Packaging:** Self-contained executable JAR

## Prerequisites

- Java 21 or later
- Maven 3.9 or later

## Running the Application

```bash
mvn spring-boot:run
```

Or build and run the fat JAR:

```bash
mvn clean package
java -jar target/voting-system.jar
```

The application starts on port `80` by default (configurable). Once running, the admin interface is available at `http://localhost` and the voter interface is accessible to any device on the same local network at `http://<server-ip>`.

## Configuration

Application settings are in `src/main/resources/application.properties`. For local overrides (credentials, port, database path), create an `application-local.properties` file in the same directory — it is gitignored and will never be committed.

## Documentation

For full design details, architecture decisions, data model, and development roadmap, see [DESIGN.md](./DESIGN.md).
