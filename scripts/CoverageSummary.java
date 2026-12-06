import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;

/**
 * Prints the JaCoCo bundle totals from the CSV report.
 *
 * <p>This is run by the {@code coverage-summary} execution of
 * {@code exec-maven-plugin} after {@code jacoco:report}, so the build log shows
 * the same totals as {@code target/site/jacoco/index.html}.</p>
 */
public final class CoverageSummary {

    private CoverageSummary() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length != 1) {
            throw new IllegalArgumentException("Usage: CoverageSummary <jacoco.csv>");
        }

        long instructionMissed = 0;
        long instructionCovered = 0;
        long branchMissed = 0;
        long branchCovered = 0;
        long lineMissed = 0;
        long lineCovered = 0;

        List<String> rows = Files.readAllLines(Path.of(args[0]));
        for (int i = 1; i < rows.size(); i++) {
            String[] columns = rows.get(i).split(",", -1);
            instructionMissed += Long.parseLong(columns[3]);
            instructionCovered += Long.parseLong(columns[4]);
            branchMissed += Long.parseLong(columns[5]);
            branchCovered += Long.parseLong(columns[6]);
            lineMissed += Long.parseLong(columns[7]);
            lineCovered += Long.parseLong(columns[8]);
        }

        System.out.printf(Locale.ROOT,
                "JaCoCo: instructions %s, branches %s, lines %s%n",
                format(instructionCovered, instructionMissed),
                format(branchCovered, branchMissed),
                format(lineCovered, lineMissed));
    }

    private static String format(long covered, long missed) {
        long total = covered + missed;
        double percent = total == 0 ? 100.0 : covered * 100.0 / total;
        return String.format(Locale.ROOT, "%d/%d (%.2f%%)", covered, total, percent);
    }
}
