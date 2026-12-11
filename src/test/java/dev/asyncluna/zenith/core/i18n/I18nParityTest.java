package dev.asyncluna.zenith.core.i18n;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

class I18nParityTest {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{(\\d+)}");
    private static final Pattern LOCALIZE_CALL = Pattern.compile("localize\\(\"([A-Za-z0-9_.]+)\"");

    @Test
    void polishBundleHasSameKeysAndPlaceholdersAsEnglish() throws Exception {
        Map<String, String> english = readBundle("messages.properties");
        Map<String, String> polish = readBundle("messages_pl.properties");

        assertThat(polish.keySet()).describedAs("keys missing in Polish bundle").containsAll(english.keySet());
        assertThat(english.keySet())
                .describedAs("keys missing in English bundle")
                .containsAll(polish.keySet());

        for (String key : english.keySet()) {
            assertThat(placeholdersOf(polish.get(key)))
                    .describedAs("placeholder mismatch for key %s", key)
                    .isEqualTo(placeholdersOf(english.get(key)));
        }
    }

    @Test
    void everyDirectlyLocalizedKeyExistsInEnglishBundle() throws Exception {
        Map<String, String> english = readBundle("messages.properties");
        Set<String> usedKeys = new TreeSet<>();

        try (Stream<Path> files = Files.walk(Path.of("src/main/java"))) {
            for (Path file :
                    files.filter(path -> path.toString().endsWith(".java")).toList()) {
                Matcher matcher = LOCALIZE_CALL.matcher(Files.readString(file, StandardCharsets.UTF_8));
                while (matcher.find()) {
                    String key = matcher.group(1);
                    // Dynamic prefixes such as localize("top_heroes.stat." + path) are not complete keys.
                    if (!key.endsWith(".")) {
                        usedKeys.add(key);
                    }
                }
            }
        }

        assertThat(usedKeys)
                .describedAs("localization keys used in code but missing from messages.properties")
                .allSatisfy(key -> assertThat(english).containsKey(key));
    }

    private Map<String, String> readBundle(String filename) throws Exception {
        Properties properties = new Properties();
        try (Reader reader =
                Files.newBufferedReader(Path.of("src/main/resources").resolve(filename), StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        Map<String, String> values = new TreeMap<>();
        properties.stringPropertyNames().forEach(key -> values.put(key, properties.getProperty(key)));
        return values;
    }

    private Set<String> placeholdersOf(String value) {
        Set<String> placeholders = new TreeSet<>();
        Matcher matcher = PLACEHOLDER.matcher(value);
        while (matcher.find()) {
            placeholders.add(matcher.group(1));
        }
        return placeholders;
    }
}
