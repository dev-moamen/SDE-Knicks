package schoolProject.Knicks;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import javafx.concurrent.Task;
import org.springframework.util.StringUtils;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Runs the standalone scanner in {@code src/main/plate-recog-py} and exposes
 * its first confirmed plate to the JavaFX screens.
 *
 * <p>The script keeps its own virtualenv and dependencies; Java only starts
 * it with {@code --json --once} and reads the JSON result from stdout.</p>
 */
public final class PlateScanner {

    private static final String SCRIPT_NAME = "live_plate_reader.py";
    private static final String SCRIPT_DIRECTORY = "plate-recog-py";
    private static final ObjectMapper JSON = new ObjectMapper();
    private static final long FIRST_RUN_TIMEOUT_SECONDS = 10 * 60;
    private static final long SCAN_TIMEOUT_SECONDS = 2 * 60;

    private static final AtomicReference<Process> ACTIVE_PROCESS = new AtomicReference<>();

    private PlateScanner() {
    }

    public record Result(String plate, String text, double confidence) {
    }

    public static final class ScanException extends Exception {
        public ScanException(String message) {
            super(message);
        }
    }

    public static ScanTask createTask() {
        return new ScanTask();
    }

    /** Normalizes stored and OCR-read plates for comparison. */
    public static String normalizePlate(String plate) {
        return plate == null
                ? ""
                : plate.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
    }

    /** Stops a scanner started by the app, e.g. when the main window closes. */
    public static void shutdown() {
        Process process = ACTIVE_PROCESS.getAndSet(null);
        if (process != null) {
            process.destroyForcibly();
        }
    }

    /**
     * Starts the local scanner and blocks until it reads one plate or times out.
     *
     * @param status receives human-readable progress messages
     */
    public static Result scanOnce(Consumer<String> status) throws ScanException, InterruptedException {
        Path directory = findScriptDirectory();
        Path script = directory.resolve(SCRIPT_NAME);
        boolean firstRun = !Files.isDirectory(directory.resolve(".venv"));

        status.accept(firstRun
                ? "Preparing the scanner for first use. This can take a few minutes..."
                : "Starting the camera...");

        Path logFile;
        try {
            logFile = Files.createTempFile("parkify-plate-scan-", ".log");
        } catch (IOException exception) {
            throw new ScanException("Could not create a scanner log file: " + exception.getMessage());
        }
        Process process = null;
        try {
            process = startProcess(directory, script, logFile);
            ACTIVE_PROCESS.set(process);

            status.accept("Looking for a license plate. The camera preview opens in its own window.");
            boolean finished = process.waitFor(timeoutSeconds(firstRun), TimeUnit.SECONDS);
            if (!finished) {
                process.destroyForcibly();
                throw new ScanException("No license plate was found before the scan timed out.");
            }

            List<String> lines = readLog(logFile);
            Result result = parseResult(lines);
            if (result != null) {
                return result;
            }
            throw new ScanException(failureMessage(lines));
        } finally {
            if (process != null) {
                if (process.isAlive()) {
                    process.destroyForcibly();
                }
                ACTIVE_PROCESS.compareAndSet(process, null);
            }
            try {
                Files.deleteIfExists(logFile);
            } catch (IOException ignored) {
                // The temp log is best-effort cleanup.
            }
        }
    }

    public static class ScanTask extends Task<Result> {

        @Override
        protected Result call() throws Exception {
            return scanOnce(this::updateMessage);
        }

        @Override
        public boolean cancel(boolean mayInterruptIfRunning) {
            shutdown();
            return super.cancel(mayInterruptIfRunning);
        }
    }

    private static Process startProcess(Path directory, Path script, Path logFile) throws ScanException {
        for (List<String> launcher : pythonLaunchers(directory)) {
            ProcessBuilder builder = new ProcessBuilder(command(launcher, script));
            builder.directory(directory.toFile());
            builder.redirectErrorStream(true);
            builder.redirectOutput(logFile.toFile());
            builder.environment().put("PYTHONUNBUFFERED", "1");
            builder.environment().put("PYTHONIOENCODING", "utf-8");
            try {
                return builder.start();
            } catch (IOException ignored) {
                // Try the next Python launcher.
            }
        }
        throw new ScanException("Python 3.10+ could not be started. Set PLATE_RECOG_PYTHON to a Python executable.");
    }

    private static List<String> command(List<String> launcher, Path script) {
        List<String> command = new ArrayList<>(launcher);
        command.add(script.toString());
        command.add("--json");
        command.add("--once");

        String camera = setting("plate.recog.camera", "PLATE_RECOG_CAMERA");
        if (camera != null) {
            command.add("--camera");
            command.add(camera);
        }
        return command;
    }

    private static List<List<String>> pythonLaunchers(Path directory) {
        String override = setting("plate.recog.python", "PLATE_RECOG_PYTHON");
        if (override != null) {
            return List.of(List.of(override));
        }

        List<List<String>> launchers = new ArrayList<>();
        for (String relative : List.of(".venv/bin/python", ".venv/Scripts/python.exe")) {
            Path candidate = directory.resolve(relative);
            if (Files.isRegularFile(candidate)) {
                launchers.add(List.of(candidate.toString()));
            }
        }
        launchers.add(List.of("python3"));
        launchers.add(List.of("python"));
        launchers.add(List.of("py"));
        return launchers;
    }

    private static Path findScriptDirectory() throws ScanException {
        String override = setting("plate.recog.dir", "PLATE_RECOG_DIR");
        if (override != null) {
            Path path = Path.of(override).toAbsolutePath().normalize();
            if (Files.isRegularFile(path.resolve(SCRIPT_NAME))) {
                return path;
            }
            throw new ScanException("The scanner folder does not contain " + SCRIPT_NAME + ": " + path);
        }

        Path workingDirectory = Path.of(System.getProperty("user.dir", "."))
                .toAbsolutePath()
                .normalize();
        for (Path current = workingDirectory; current != null; current = current.getParent()) {
            Path inSourceTree = current.resolve("src/main/" + SCRIPT_DIRECTORY);
            if (Files.isRegularFile(inSourceTree.resolve(SCRIPT_NAME))) {
                return inSourceTree;
            }
            Path besideProject = current.resolve(SCRIPT_DIRECTORY);
            if (Files.isRegularFile(besideProject.resolve(SCRIPT_NAME))) {
                return besideProject;
            }
        }

        throw new ScanException("Could not find src/main/" + SCRIPT_DIRECTORY
                + ". Start the app from the project folder or set PLATE_RECOG_DIR.");
    }

    private static List<String> readLog(Path logFile) {
        try {
            return Files.readString(logFile, StandardCharsets.UTF_8).lines().toList();
        } catch (IOException exception) {
            return List.of();
        }
    }

    private static Result parseResult(List<String> lines) {
        for (String line : lines) {
            String trimmed = line.trim();
            if (!trimmed.startsWith("{")) {
                continue;
            }
            try {
                JsonNode node = JSON.readTree(trimmed);
                String plate = node.path("plate").asText("");
                if (!plate.isBlank()) {
                    String text = node.path("text").asText(plate);
                    return new Result(plate, text, node.path("confidence").asDouble(0.0));
                }
            } catch (JacksonException ignored) {
                // Not a result line; keep looking.
            }
        }
        return null;
    }

    private static String failureMessage(List<String> lines) {
        for (int index = lines.size() - 1; index >= 0; index--) {
            String line = lines.get(index).replace('\r', ' ').trim();
            if (line.isEmpty()
                    || line.startsWith("{")
                    || line.startsWith("Stopped after")
                    || line.contains("Downloading")
                    || line.contains("%|")) {
                continue;
            }
            return line.length() > 300 ? line.substring(0, 300) + "..." : line;
        }
        return "No license plate was recognized. Check the camera and try again.";
    }

    private static long timeoutSeconds(boolean firstRun) {
        String override = setting("plate.recog.timeoutSeconds", "PLATE_RECOG_TIMEOUT_SECONDS");
        if (override != null) {
            try {
                long seconds = Long.parseLong(override);
                if (seconds > 0) {
                    return seconds;
                }
            } catch (NumberFormatException ignored) {
                // Fall through to the defaults for an invalid override.
            }
        }
        return firstRun ? FIRST_RUN_TIMEOUT_SECONDS : SCAN_TIMEOUT_SECONDS;
    }

    private static String setting(String property, String environmentVariable) {
        String value = System.getProperty(property);
        if (value == null || value.isBlank()) {
            value = System.getenv(environmentVariable);
        }
        return StringUtils.hasText(value) ? value.trim() : null;
    }

}
