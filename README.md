# Knicks Spring Boot Application

A small Spring Boot application for managing customers, cars, and payments with Spring Data JPA and an in-memory H2 database.

## Requirements

- Java 25
- Maven 3.10 or newer
- Python 3.10+ for the optional license-plate scanner (its packages are installed automatically on first use)

## Run the application

```bash
mvn spring-boot:run
```

The application starts on port 8085:

http://localhost:8085

## Database console

The H2 console is available at:

http://localhost:8085/h2-console

Use these connection settings:

- JDBC URL: `jdbc:h2:mem:parkifydb`
- User: `sa`
- Password: leave blank

The database is in memory, so its data is deleted when the application stops.

## Test

```bash
mvn test
```

## Project structure

- `SpringInit` — application entry point and startup runner
- `Models/Customer` — customer JPA entity
- `Models/Car` — car JPA entity
- `Models/Payment` — payment JPA entity
- `*Repo` — Spring Data JPA repositories
- `*Manager` — startup data-management services

## License-plate scanning

The admin **Scan plate →** screen starts the local scanner in `src/main/plate-recog-py`. On its first run the scanner creates a `.venv` next to the script and installs fast-alpr and OpenCV automatically, so no Python path or package setup is required. The first run needs internet access and can take a few minutes; later runs reuse the environment and cached models.

The camera preview opens in its own window and scanning stops after the first confirmed plate, which is matched against the registered vehicles.

The camera defaults to `0`. Optional overrides:

| Setting | Environment variable | Purpose |
| --- | --- | --- |
| `plate.recog.camera` | `PLATE_RECOG_CAMERA` | Camera index or video file |
| `plate.recog.python` | `PLATE_RECOG_PYTHON` | Python executable |
| `plate.recog.dir` | `PLATE_RECOG_DIR` | Folder containing `live_plate_reader.py` |
| `plate.recog.timeoutSeconds` | `PLATE_RECOG_TIMEOUT_SECONDS` | Maximum scan time |

For example, `PLATE_RECOG_CAMERA=/path/to/clip.mp4 mvn javafx:run` scans a video instead of a webcam. Tests set `plate.recog.autostart=false` so they never open the camera.

The application uses Spring Boot, Spring Data JPA, Hibernate, H2, Lombok, and Maven.
