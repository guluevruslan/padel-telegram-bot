package padel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.jar.JarFile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;

class ExecutableJarTest {
    static final String JAR_PROPERTY = "padel.executableJar";

    @TempDir
    Path workDir;

    private Path jarPath() {
        String property = System.getProperty(JAR_PROPERTY);
        assertThat(property).as("property %s is set by Gradle", JAR_PROPERTY).isNotNull();
        return Path.of(property);
    }

    @Test
    void withoutTokenExitsWithOneAndExplains() throws Exception {
        Path jar = jarPath();
        assertThat(jar).exists();

        var command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                "-jar",
                jar.toAbsolutePath().toString()));
        var builder = new ProcessBuilder(command);
        builder.directory(workDir.toFile());
        builder.environment().remove("PADEL_BOT_TOKEN");

        Process process = builder.start();
        boolean finished = process.waitFor(30, TimeUnit.SECONDS);
        if (!finished) {
            process.destroyForcibly();
            fail("java -jar did not finish within 30 s");
        }

        String stderr = new String(process.getErrorStream().readAllBytes(), StandardCharsets.UTF_8);
        assertThat(process.exitValue()).isEqualTo(1);
        assertThat(stderr).contains("PADEL_BOT_TOKEN");
    }

    @Test
    void containsManifestServicesAndFontsButNoModuleInfoOrSignatures() throws IOException {
        try (var archive = new JarFile(jarPath().toFile())) {
            var attributes = archive.getManifest().getMainAttributes();
            assertThat(attributes.getValue("Main-Class")).isEqualTo("padel.Main");
            assertThat(attributes.getValue("Multi-Release")).isEqualTo("true");
            assertThat(attributes.getValue("Enable-Native-Access")).isEqualTo("ALL-UNNAMED");

            var entries = new HashSet<String>();
            archive.stream().forEach(entry -> entries.add(entry.getName()));

            assertThat(entries)
                    .contains("META-INF/services/java.sql.Driver")
                    .contains("META-INF/services/org.slf4j.spi.SLF4JServiceProvider")
                    .contains("fonts/LiberationSans-Regular.ttf")
                    .contains("fonts/LiberationSans-Bold.ttf")
                    .contains("i18n/messages_ru.properties")
                    .contains("i18n/messages_en.properties")
                    .contains("i18n/messages_es.properties");

            assertThat(entries)
                    .noneMatch(name -> name.equals("module-info.class") || name.endsWith("/module-info.class"))
                    .noneMatch(name -> name.startsWith("META-INF/")
                            && (name.endsWith(".SF") || name.endsWith(".RSA") || name.endsWith(".DSA")));
        }
    }
}
