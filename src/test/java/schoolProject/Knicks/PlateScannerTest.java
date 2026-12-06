package schoolProject.Knicks;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeFalse;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mockStatic;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import schoolProject.Knicks.support.JavaFxTestSupport;

class PlateScannerTest {

    @TempDir
    Path tempDir;

    @AfterEach
    void clearOverrides() {
        System.clearProperty("plate.recog.dir");
        System.clearProperty("plate.recog.python");
        System.clearProperty("plate.recog.camera");
        System.clearProperty("plate.recog.timeoutSeconds");
    }

    @Test
    void normalizesStoredAndRecognizedPlates() {
        assertEquals("", PlateScanner.normalizePlate(null));
        assertEquals("", PlateScanner.normalizePlate(" - "));
        assertEquals("1ABC123", PlateScanner.normalizePlate("1-abc 123"));
    }

    @Test
    void readsOnePlateFromTheConfiguredCamera() throws Exception {
        Path directory = scannerDirectory("""
                case "$*" in
                  *"--camera /tmp/camera with space"*) ;;
                  *) echo "missing camera argument" >&2; exit 9 ;;
                esac
                echo '{"plate":"5AU5341","text":"5AU-5341","confidence":0.875}'
                """);
        Path python = directory.resolve("fake-python.sh");
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.python", python.toString());
        System.setProperty("plate.recog.camera", "/tmp/camera with space");
        System.setProperty("plate.recog.timeoutSeconds", "10");

        List<String> messages = new java.util.ArrayList<>();
        PlateScanner.Result result = PlateScanner.scanOnce(messages::add);

        assertEquals("5AU5341", result.plate());
        assertEquals("5AU-5341", result.text());
        assertEquals(0.875, result.confidence());
        assertTrue(messages.contains("Preparing the scanner for first use. This can take a few minutes..."));
        assertTrue(messages.contains("Looking for a license plate. The camera preview opens in its own window."));
    }

    @Test
    void usesTheFirstRunTimeoutWhenNoOverrideIsConfigured() throws Exception {
        Path directory = scannerDirectory("""
                echo '{"plate":"FIRST123","text":"FIRST-123","confidence":0.5}'
                """);
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.python", directory.resolve("fake-python.sh").toString());

        assertEquals("FIRST123", PlateScanner.scanOnce(message -> {
        }).plate());
    }

    @Test
    void reportsWhenTheScanLogCannotBeCreated() throws Exception {
        Path directory = scannerDirectory("echo unexpected");
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.python", directory.resolve("fake-python.sh").toString());

        try (MockedStatic<Files> files = mockStatic(Files.class, CALLS_REAL_METHODS)) {
            files.when(() -> Files.createTempFile("parkify-plate-scan-", ".log"))
                    .thenThrow(new IOException("disk full"));

            PlateScanner.ScanException failure = assertThrows(PlateScanner.ScanException.class,
                    () -> PlateScanner.scanOnce(message -> {
                    }));

            assertEquals("Could not create a scanner log file: disk full", failure.getMessage());
        }
    }

    @Test
    void shutdownWithoutAnActiveScannerIsSafe() {
        PlateScanner.shutdown();
    }

    @Test
    void usesTheLocalVirtualEnvironmentWhenItExists() throws Exception {
        assumeFalse(System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win"));
        Path directory = scannerDirectory("echo unexpected");
        Path venvPython = directory.resolve(".venv/bin/python");
        Files.createDirectories(venvPython.getParent());
        Files.writeString(venvPython, """
                #!/bin/sh
                echo '{"plate":"LOCAL123","text":"LOCAL-123","confidence":0.7}'
                """, StandardCharsets.UTF_8);
        assertTrue(venvPython.toFile().setExecutable(true));
        System.setProperty("plate.recog.dir", directory.toString());

        PlateScanner.Result result = PlateScanner.scanOnce(message -> {
        });

        assertEquals("LOCAL123", result.plate());
    }

    @Test
    void reportsTheLastUsefulLineWhenTheScannerFails() throws Exception {
        Path directory = scannerDirectory("");
        Path python = executable("failing-python", """
                echo 'Camera stopped returning frames.' >&2
                echo '{"box": []}'
                echo '{not-json'
                echo 'Stopped after 3 frame(s); reported 0 unique plate(s).'
                echo 'Downloading model...'
                echo ' 25%|###'
                echo ''
                exit 1
                """);
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.python", python.toString());
        System.setProperty("plate.recog.timeoutSeconds", "10");

        PlateScanner.ScanException failure = assertThrows(PlateScanner.ScanException.class,
                () -> PlateScanner.scanOnce(message -> {
                }));

        assertEquals("Camera stopped returning frames.", failure.getMessage());
    }

    @Test
    void truncatesALongFailureLineAndFallsBackWhenEverythingIsNoise() throws Exception {
        Path directory = scannerDirectory("");
        Path python = executable("noisy-python", """
                printf '%s\n' '1234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890123456789012345678901234567890'
                exit 1
                """);
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.python", python.toString());
        System.setProperty("plate.recog.timeoutSeconds", "10");

        PlateScanner.ScanException failure = assertThrows(PlateScanner.ScanException.class,
                () -> PlateScanner.scanOnce(message -> {
                }));
        assertTrue(failure.getMessage().endsWith("..."));
        assertEquals(303, failure.getMessage().length());

        Files.writeString(python, """
                #!/bin/sh
                echo '{"no":"plate"}'
                echo 'Stopped after 1 frame(s).'
                echo 'Downloading model...'
                echo ' 25%|###'
                echo ''
                exit 1
                """, StandardCharsets.UTF_8);
        assertTrue(python.toFile().setExecutable(true));

        PlateScanner.ScanException noiseOnly = assertThrows(PlateScanner.ScanException.class,
                () -> PlateScanner.scanOnce(message -> {
                }));
        assertEquals("No license plate was recognized. Check the camera and try again.",
                noiseOnly.getMessage());
    }

    @Test
    void timesOutWhenTheScannerKeepsRunning() throws Exception {
        Path directory = scannerDirectory("");
        Path python = executable("slow-python", """
                sleep 5
                echo '{"plate":"LATE123","text":"LATE-123","confidence":0.5}'
                """);
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.python", python.toString());
        System.setProperty("plate.recog.timeoutSeconds", "1");

        PlateScanner.ScanException failure = assertThrows(PlateScanner.ScanException.class,
                () -> PlateScanner.scanOnce(message -> {
                }));

        assertEquals("No license plate was found before the scan timed out.", failure.getMessage());
    }

    @Test
    void stopsWaitingWhenTheCallingThreadIsInterrupted() throws Exception {
        Path directory = scannerDirectory("");
        Path python = executable("sleeping-python", "sleep 5");
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.python", python.toString());
        System.setProperty("plate.recog.timeoutSeconds", "10");

        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread scanner = new Thread(() -> {
            try {
                PlateScanner.scanOnce(message -> {
                });
            } catch (Throwable throwable) {
                failure.set(throwable);
            }
        });
        scanner.start();
        Thread.sleep(300);
        scanner.interrupt();
        scanner.join(5_000);

        assertFalse(scanner.isAlive());
        assertTrue(failure.get() instanceof InterruptedException);
    }

    @Test
    void reportsMissingScannerDirectoryAndPythonExecutable() throws Exception {
        Path empty = tempDir.resolve("empty");
        assertTrue(empty.toFile().mkdirs());
        System.setProperty("plate.recog.dir", empty.toString());

        PlateScanner.ScanException missingScript = assertThrows(PlateScanner.ScanException.class,
                () -> PlateScanner.scanOnce(message -> {
                }));
        assertTrue(missingScript.getMessage().contains("does not contain live_plate_reader.py"));

        Path directory = scannerDirectory("");
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.python", tempDir.resolve("missing-python").toString());

        PlateScanner.ScanException missingPython = assertThrows(PlateScanner.ScanException.class,
                () -> PlateScanner.scanOnce(message -> {
                }));
        assertTrue(missingPython.getMessage().contains("Python 3.10+ could not be started"));
    }

    @Test
    void fallsBackToTheNextPythonLauncherWhenTheVirtualEnvironmentIsBroken() throws Exception {
        assumeFalse(System.getProperty("os.name", "").toLowerCase(Locale.ROOT).contains("win"));
        Path directory = Files.createDirectory(tempDir.resolve("fallback-scanner"));
        Files.writeString(directory.resolve("live_plate_reader.py"), """
                print('{"plate":"FALLBACK1","text":"FALL-1","confidence":0.6}')
                """, StandardCharsets.UTF_8);
        Path brokenVenv = directory.resolve(".venv/bin/python");
        Files.createDirectories(brokenVenv.getParent());
        Files.writeString(brokenVenv, "not executable\n", StandardCharsets.UTF_8);
        assertFalse(brokenVenv.toFile().canExecute());
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.timeoutSeconds", "20");

        PlateScanner.Result result = PlateScanner.scanOnce(message -> {
        });

        assertEquals("FALLBACK1", result.plate());
    }

    @Test
    void findsTheScannerFromTheWorkingDirectoryOrItsParents() throws Exception {
        String previousUserDir = System.getProperty("user.dir");
        Path sourceTreeRoot = Files.createDirectories(tempDir.resolve("source-tree"));
        Path sourceTreeScript = sourceTreeRoot.resolve("src/main/plate-recog-py/live_plate_reader.py");
        Files.createDirectories(sourceTreeScript.getParent());
        Files.writeString(sourceTreeScript, "# stand-in\n");
        Path besideProjectRoot = Files.createDirectories(tempDir.resolve("beside-project"));
        Path besideProjectScript = besideProjectRoot.resolve("plate-recog-py/live_plate_reader.py");
        Files.createDirectories(besideProjectScript.getParent());
        Files.writeString(besideProjectScript, "# stand-in\n");
        Path emptyRoot = Files.createDirectories(tempDir.resolve("empty-project"));
        Path python = executable("search-python", """
                echo '{"plate":"SEARCH1","text":"SEARCH-1","confidence":0.9}'
                """);
        System.setProperty("plate.recog.python", python.toString());
        System.setProperty("plate.recog.timeoutSeconds", "10");

        try {
            System.setProperty("user.dir", sourceTreeRoot.toString());
            assertEquals("SEARCH1", PlateScanner.scanOnce(message -> {
            }).plate());

            System.setProperty("user.dir", besideProjectRoot.toString());
            assertEquals("SEARCH1", PlateScanner.scanOnce(message -> {
            }).plate());

            System.setProperty("user.dir", emptyRoot.toString());
            PlateScanner.ScanException missing = assertThrows(PlateScanner.ScanException.class,
                    () -> PlateScanner.scanOnce(message -> {
                    }));
            assertTrue(missing.getMessage().contains("Could not find src/main/plate-recog-py"));
        } finally {
            System.setProperty("user.dir", previousUserDir);
        }
    }

    @Test
    void omitsBlankCameraArgumentsAndAcceptsInvalidTimeoutOverrides() throws Exception {
        Path directory = scannerDirectory("""
                case "$*" in
                  *"--camera"*) echo "unexpected camera argument" >&2; exit 9 ;;
                esac
                echo '{"plate":"NOCAM1","text":"NO-CAM-1","confidence":0.4}'
                """);
        Path python = directory.resolve("fake-python.sh");
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.python", python.toString());
        System.setProperty("plate.recog.camera", "   ");

        System.setProperty("plate.recog.timeoutSeconds", "not-a-number");
        assertEquals("NOCAM1", PlateScanner.scanOnce(message -> {
        }).plate());

        System.setProperty("plate.recog.timeoutSeconds", "0");
        assertEquals("NOCAM1", PlateScanner.scanOnce(message -> {
        }).plate());

        System.setProperty("plate.recog.timeoutSeconds", "   ");
        assertEquals("NOCAM1", PlateScanner.scanOnce(message -> {
        }).plate());
    }

    @Test
    void continuesWhenTheLogFileIsReplacedByADirectory() throws Exception {
        Path directory = scannerDirectory("""
                for f in /tmp/parkify-plate-scan-*.log; do
                  rm -f "$f" 2>/dev/null
                  mkdir "$f" 2>/dev/null
                  touch "$f/keep" 2>/dev/null
                done
                exit 1
                """);
        Path python = directory.resolve("fake-python.sh");
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.python", python.toString());
        System.setProperty("plate.recog.timeoutSeconds", "10");

        PlateScanner.ScanException failure = assertThrows(PlateScanner.ScanException.class,
                () -> PlateScanner.scanOnce(message -> {
                }));

        assertEquals("No license plate was recognized. Check the camera and try again.",
                failure.getMessage());
    }

    @Test
    void runsTheJavaFxScanTaskAndStopsAnActiveScanner() throws Exception {
        JavaFxTestSupport.ensureStarted();
        Path directory = scannerDirectory("""
                echo '{"plate":"TASK123","text":"TASK-123","confidence":0.8}'
                """);
        Path python = directory.resolve("fake-python.sh");
        System.setProperty("plate.recog.dir", directory.toString());
        System.setProperty("plate.recog.python", python.toString());
        System.setProperty("plate.recog.timeoutSeconds", "10");

        PlateScanner.ScanTask task = PlateScanner.createTask();
        JavaFxTestSupport.run(task::run);
        assertEquals("TASK123", JavaFxTestSupport.call(() -> task.get(5, TimeUnit.SECONDS)).plate());
        task.cancel(true);

        Path slowDirectory = Files.createDirectory(tempDir.resolve("slow-scanner"));
        Files.writeString(slowDirectory.resolve("live_plate_reader.py"), "# stand-in\n");
        Path slowPython = slowDirectory.resolve("slow-python.sh");
        Files.writeString(slowPython, "#!/bin/sh\nsleep 5\n", StandardCharsets.UTF_8);
        assertTrue(slowPython.toFile().setExecutable(true));
        System.setProperty("plate.recog.dir", slowDirectory.toString());
        System.setProperty("plate.recog.python", slowPython.toString());

        AtomicReference<Throwable> failure = new AtomicReference<>();
        Thread scanner = new Thread(() -> {
            try {
                PlateScanner.scanOnce(message -> {
                });
            } catch (Throwable throwable) {
                failure.set(throwable);
            }
        });
        scanner.start();
        Thread.sleep(300);
        PlateScanner.shutdown();
        scanner.join(5_000);

        assertFalse(scanner.isAlive());
        assertTrue(failure.get() instanceof PlateScanner.ScanException);
    }

    private Path scannerDirectory(String pythonBody) throws IOException {
        Path directory = Files.createDirectory(tempDir.resolve("scanner-" + System.nanoTime()));
        Files.writeString(directory.resolve("live_plate_reader.py"), "# test stand-in\n");
        Path python = directory.resolve("fake-python.sh");
        Files.writeString(python, "#!/bin/sh\n" + pythonBody + "\n", StandardCharsets.UTF_8);
        assertTrue(python.toFile().setExecutable(true));
        return directory;
    }

    private Path executable(String name, String body) throws IOException {
        Path script = tempDir.resolve(name + ".sh");
        Files.writeString(script, "#!/bin/sh\n" + body + "\n", StandardCharsets.UTF_8);
        assertTrue(script.toFile().setExecutable(true));
        return script;
    }
}
