import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

/** Installs only the demo model and photo settings in the selected debug app's no-backup directory. */
class RecommendationConfig {
    private static final List<String> SETTINGS = List.of(
        "TYPESAFE_API_KEY", "TYPESAFE_MODEL", "ANTHROPIC_API_KEY", "ANTHROPIC_MODEL", "TOUR_API_KEY"
    );
    private static final String APP = "dev.klyves.pleos.gildongi";

    public static void main(String[] args) throws Exception {
        if (args.length != 2 || !args[0].matches("[0-9]+")) {
            System.err.println("Usage: java RecommendationConfig.java <Android user ID> <local.properties|--clear>");
            System.exit(2);
        }
        if (args[1].equals("--clear")) {
            install(args[0], "rm -f no_backup/recommendation.properties", null);
            System.out.println("Removed the demo recommendation settings.");
            return;
        }

        var source = new Properties();
        try (var input = Files.newInputStream(Path.of(args[1]))) {
            source.load(input);
        }
        var selected = new Properties();
        for (String name : SETTINGS) {
            String value = source.getProperty(name, "").strip();
            if (!value.isEmpty()) selected.setProperty(name, value);
        }
        if (!selected.containsKey("TYPESAFE_API_KEY")) {
            throw new IOException("TYPESAFE_API_KEY is missing from the local properties file");
        }
        install(args[0], """
            umask 077
            mkdir -p no_backup &&
                cat > no_backup/recommendation.properties.new &&
                mv no_backup/recommendation.properties.new no_backup/recommendation.properties
            """, selected);
        System.out.println("Installed demo recommendation settings for Android user " + args[0] + ".");
    }

    private static void install(String user, String command, Properties settings) throws Exception {
        var process = new ProcessBuilder(
            "adb", "shell", "-T", "run-as", APP, "--user", user, "sh", "-c", "'" + command + "'"
        ).inheritIO().redirectInput(ProcessBuilder.Redirect.PIPE).start();
        try (var input = process.getOutputStream()) {
            if (settings != null) settings.store(input, null);
        }
        if (process.waitFor() != 0) throw new IOException("Could not update app-private settings");
    }
}
