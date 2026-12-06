# Parkify

Parkify is a native desktop parking companion built with JavaFX and Spring Boot. Drivers can see live bay availability, reserve a spot, and manage their vehicles, payment cards, and reservations. Staff can sign in to look up customer records or scan a license plate and jump straight to the matching customer.

Everything runs locally. The UI is native JavaFX, and application data is stored in an H2 file database.

## Team

Moamen Fahmy · Omar Khodir · Matyas Grof-Tisza

Presentation: https://docs.google.com/presentation/d/1So5CiXQYMqnAjftVlgz54Bj4hPUUhgB21UuGJfG1-zg/
Presentation: https://docs.google.com/presentation/d/145QJ0awnj5NyNQ9vxqPss45f4JPbQPg5KphNmTMCbUY/

## Features

### Driver app

- **Sign in or self-register.** Customers sign in with email and password. New drivers can create an account from the sign-in screen with a name, email, and password of at least 8 characters. Duplicate emails are rejected case-insensitively.
- **Live parking map.** Four floors and 50 bays with free, in-use, and maintenance-closed states, bay types, and hourly rates.
- **Reservations.** Choose a floor, select an available bay, pick a car and time window, and see the estimated total before confirming. Overlapping reservations are rejected. A bay that is in use right now can still be booked for a later, non-overlapping window.
- **My reservations.** Review past and upcoming bookings with arrival, departure, spot, license plate, and cost.
- **My cars.** Add a vehicle and review the cars saved to the account.
- **Payment information.** Add a card and review saved cards. Card numbers are masked in the list, and CVV is never displayed.
- **My account.** Open vehicles and billing, or sign out.

### Staff console

- **Admin sign-in** with a separate staff account.
- **Customer lookup** across the customer database.
- **Customer record** with the selected driver's vehicles, masked payment methods, and transaction history.
- **License-plate scanning** using the optional local Python scanner. A confirmed plate is matched to a registered vehicle, and the result can open the owner's customer record.

## Tech stack

| Layer | Technology |
| --- | --- |
| UI | JavaFX 26, FXML, JavaFX CSS |
| Application | Java 25, Spring Boot 4.1.2 |
| Data | Spring Data JPA, Hibernate, H2 file database |
| Authentication | BCrypt via Spring Security Crypto |
| Build | Maven 3.9+ |
| Tests | JUnit 5, Mockito, JaCoCo |
| Scanner (optional) | Python 3.10+, fast-alpr, OpenCV |

## Requirements

- Java 25
- Maven 3.9 or newer, or use the included Maven wrapper
- Python 3.10+ only if you want to use the license-plate scanner

## Run the app

From the project root:

```bash
./mvnw javafx:run
```

If Maven is installed, this also works:

```bash
mvn javafx:run
```

Run from the project root so the database is created under `./data`.

On first launch the app creates the schema and seeds the demo data: a customer account, two vehicles (a Volkswagen Golf and a BMW M3), one payment card, four floors with 50 bays, and one active demo reservation on `G-01`.

## Demo accounts

| App | Login | Password |
| --- | --- | --- |
| Customer (driver) | `lajos@parkify.local` | `parkify123` |
| Admin / staff | `admin` | `admin123` |

Both demo passwords are stored as BCrypt hashes. New drivers can create their own account from the customer sign-in screen. Customers sign out from **My Profile**.

## Database

Parkify uses a local H2 file database at `./data/parkifydb`. Data persists between launches.

While the app is running, the H2 console is available at:

```text
http://localhost:8085/h2-console
```

Connection settings:

- **JDBC URL:** `jdbc:h2:file:./data/parkifydb`
- **User:** `sa`
- **Password:** leave blank

To reset the demo data, stop the app, delete `./data/parkifydb.mv.db` and `./data/parkifydb.trace.db`, then launch again. The next start recreates the schema and seeds demo data.

## License-plate scanning

The admin **Scan plate →** screen starts the local scanner in `src/main/plate-recog-py`. On first run the scanner creates a `.venv` next to the script and installs `fast-alpr` and OpenCV automatically. The first run needs internet access and can take a few minutes; later runs reuse the environment and cached models.

The camera preview opens in its own window. Scanning stops after the first confirmed plate, which is matched against registered vehicles. From the result you can open the matching customer record.

The camera defaults to `0`. Optional overrides:

| Setting | Environment variable | Purpose |
| --- | --- | --- |
| `plate.recog.camera` | `PLATE_RECOG_CAMERA` | Camera index or video file |
| `plate.recog.python` | `PLATE_RECOG_PYTHON` | Python executable |
| `plate.recog.dir` | `PLATE_RECOG_DIR` | Folder containing `live_plate_reader.py` |
| `plate.recog.timeoutSeconds` | `PLATE_RECOG_TIMEOUT_SECONDS` | Maximum scan time |

Example:

```bash
PLATE_RECOG_CAMERA=/path/to/clip.mp4 ./mvnw javafx:run
```

Tests set `plate.recog.autostart=false`, so the test suite never opens a camera or starts the Python scanner.

## Tests and coverage

Run the tests:

```bash
./mvnw test
```

Run the full build with coverage enforcement:

```bash
./mvnw verify
```

`verify` runs the full suite (currently 168 tests) and enforces **100% JaCoCo line and branch coverage**. The build log prints the totals, and the full HTML report is written to `target/site/jacoco/index.html`. Tests use an in-memory H2 database and a JavaFX test harness.

## Project structure

```text
src/main/java/schoolProject/Knicks/
├── Init.java                  JavaFX launcher
├── SpringInit.java            Spring Boot entry point and startup seeding
├── Controllers/               one controller per FXML screen
├── Models/                    JPA entities, repositories, managers, auth
├── JavaFX.java                JavaFX/Spring bridge
├── H2DB.java                  application bean container
├── UiDialogs.java             styled dialogs
├── PlateScanner.java          Python scanner process
└── PlateScanSession.java      scanner session state
src/main/resources/
├── application.properties
└── javafxml/                  FXML screens, app.css, fonts, images
src/main/plate-recog-py/       optional Python license-plate scanner
src/test/java/                 JUnit 5 / Mockito test suite
```

## Data model

- `Customer` has one `CustomerAccount` with an email and BCrypt password hash.
- `Customer` owns many `Car`, `Payment`, and `Reservation` rows.
- `Reservation` links a customer, car, and `ParkingSpot`, and records arrival, departure, cost, and a `Transaction`.
- `ParkingFloor` has many `ParkingSpot` rows; spots carry a type, hourly rate, and availability state.
- Reservations for the same spot cannot overlap.

## Notes and limitations

- This is a local demo app: there is no real payment processing and no external parking or payment service.
- Card numbers are masked in the UI and CVV is hidden, but the demo database still stores the full card number and CVV. A future security pass would store only `last4` plus a token.
- The app models one parking lot; it does not support multiple lots.
- The license-plate scanner is optional and runs locally. It requires a camera or video file, and internet access on first setup.
- The H2 console and scanner are intended for local development and demo use.

## Built with

JavaFX · Spring Boot · Spring Data JPA · Hibernate · H2 · Lombok · Spring Security Crypto · Maven · fast-alpr · OpenCV
