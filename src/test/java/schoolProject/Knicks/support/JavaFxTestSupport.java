package schoolProject.Knicks.support;

import java.lang.reflect.Field;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import javafx.application.Platform;
import javafx.scene.Scene;
import org.springframework.context.ConfigurableApplicationContext;

/** Starts the JavaFX toolkit once for the whole test JVM and runs work on its thread. */
public final class JavaFxTestSupport {

    private static final AtomicBoolean STARTED = new AtomicBoolean();
    private static final CountDownLatch STARTED_LATCH = new CountDownLatch(1);

    private JavaFxTestSupport() {
    }

    public static void ensureStarted() {
        if (STARTED.compareAndSet(false, true)) {
            try {
                Platform.startup(STARTED_LATCH::countDown);
                Platform.setImplicitExit(false);
            } catch (IllegalStateException alreadyStarted) {
                STARTED_LATCH.countDown();
            }
        }
        try {
            if (!STARTED_LATCH.await(30, TimeUnit.SECONDS)) {
                throw new IllegalStateException("JavaFX toolkit did not start");
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while starting JavaFX", e);
        }
    }

    public static <T> T call(Callable<T> action) {
        ensureStarted();
        if (Platform.isFxApplicationThread()) {
            try {
                return action.call();
            } catch (RuntimeException | Error e) {
                throw e;
            } catch (Exception e) {
                throw new RuntimeException(e);
            }
        }
        FutureTask<T> task = new FutureTask<>(action::call);
        Platform.runLater(task);
        try {
            return task.get(30, TimeUnit.SECONDS);
        } catch (Exception e) {
            Throwable cause = e.getCause() == null ? e : e.getCause();
            if (cause instanceof RuntimeException runtime) throw runtime;
            if (cause instanceof Error error) throw error;
            throw new RuntimeException(cause);
        }
    }

    public static void run(Runnable action) {
        call(() -> {
            action.run();
            return null;
        });
    }

    public static void setSpringContext(ConfigurableApplicationContext context) {
        try {
            Field field = Class.forName("schoolProject.Knicks.JavaFX")
                    .getDeclaredField("springContext");
            field.setAccessible(true);
            field.set(null, context);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static ConfigurableApplicationContext getSpringContext() {
        try {
            Field field = Class.forName("schoolProject.Knicks.JavaFX")
                    .getDeclaredField("springContext");
            field.setAccessible(true);
            return (ConfigurableApplicationContext) field.get(null);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public static void setScene(Scene scene) {
        try {
            Field field = Class.forName("schoolProject.Knicks.JavaFX")
                    .getDeclaredField("scene");
            field.setAccessible(true);
            field.set(null, scene);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    public interface Callable<T> {
        T call() throws Exception;
    }
}
