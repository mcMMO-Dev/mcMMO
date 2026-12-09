package com.gmail.nossr50.config.skills.alchemy;

import static org.assertj.core.api.Assertions.assertThat;

import com.gmail.nossr50.util.PotionUtil;
import com.gmail.nossr50.util.platform.MinecraftGameVersion;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.logging.Logger;
import java.util.stream.Stream;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

class PotionConfigTest {

    private static final Logger LOGGER = Logger.getLogger(PotionConfigTest.class.getName());

    // ---------------------------------------------------------------------------
    // YAML helpers
    // ---------------------------------------------------------------------------

    /**
     * Builds a minimal potions YAML with the four Tricky Trials splash potions at the given
     * duration, and the four lingering potions at a separate given duration.
     */
    private static String allEightTrickyTrialsPotionsYaml(
            final int splashDuration, final int lingeringDuration) {
        return "Potions:\n"
                + "  SPLASH_POTION_OF_INFESTATION:\n"
                + "    Effects:\n"
                + "      - \"INFESTED 0 " + splashDuration + "\"\n"
                + "  SPLASH_POTION_OF_WEAVING:\n"
                + "    Effects:\n"
                + "      - \"WEAVING 0 " + splashDuration + "\"\n"
                + "  SPLASH_POTION_OF_WIND_CHARGING:\n"
                + "    Effects:\n"
                + "      - \"WIND_CHARGED 0 " + splashDuration + "\"\n"
                + "  SPLASH_POTION_OF_OOZING:\n"
                + "    Effects:\n"
                + "      - \"OOZING 0 " + splashDuration + "\"\n"
                + "  LINGERING_POTION_OF_INFESTATION:\n"
                + "    Effects:\n"
                + "      - \"INFESTED 0 " + lingeringDuration + "\"\n"
                + "  LINGERING_POTION_OF_WEAVING:\n"
                + "    Effects:\n"
                + "      - \"WEAVING 0 " + lingeringDuration + "\"\n"
                + "  LINGERING_POTION_WIND_CHARGING:\n"
                + "    Effects:\n"
                + "      - \"WIND_CHARGED 0 " + lingeringDuration + "\"\n"
                + "  LINGERING_POTION_OF_OOZING:\n"
                + "    Effects:\n"
                + "      - \"OOZING 0 " + lingeringDuration + "\"\n";
    }

    /** Parses a YAML string into a {@link YamlConfiguration} without touching the file system. */
    private static YamlConfiguration loadYaml(final String yaml) {
        return YamlConfiguration.loadConfiguration(new StringReader(yaml));
    }

    /**
     * Extracts the integer duration from the first Effects entry of the named potion,
     * splitting the {@code "EFFECT AMPLIFIER DURATION"} string by whitespace.
     */
    private static int parseDurationFromFirstEffect(
            final YamlConfiguration config, final String potionKey) {
        final ConfigurationSection potionSection =
                config.getConfigurationSection("Potions." + potionKey);
        assertThat(potionSection)
                .as("Config section for potion key '%s' should exist", potionKey)
                .isNotNull();
        final List<String> effects = potionSection.getStringList("Effects");
        assertThat(effects)
                .as("Effects list for '%s' should not be empty", potionKey)
                .isNotEmpty();
        final String[] parts = effects.get(0).trim().split("\\s+");
        return Integer.parseInt(parts[2]);
    }

    // ---------------------------------------------------------------------------
    // Migration tests
    // ---------------------------------------------------------------------------

    @Nested
    class TrickyTrialsPotionDurationMigration {

        @Test
        void patchesAllEightPotionsWhenDurationsAreIncorrect() {
            /*
             * Intent: verifies end-to-end that fixTrickyTrialsPotionDurations correctly patches
             * all four splash potions (2500 -> 3600) and all four lingering potions (3000 -> 900).
             * The original mcMMO defaults shipped wrong values before the Warriorrrr fix; this
             * migration corrects existing user installs that still have the old values.
             */

            // Given: config with all eight potions at their respective incorrect durations
            final YamlConfiguration configWithBadDurations = loadYaml(
                    allEightTrickyTrialsPotionsYaml(
                            PotionConfig.TRICKY_TRIALS_SPLASH_INCORRECT_DURATION,
                            PotionConfig.TRICKY_TRIALS_LINGERING_INCORRECT_DURATION));

            // When: migration runs
            final boolean patched = PotionConfig.fixTrickyTrialsPotionDurations(
                    configWithBadDurations, LOGGER);

            // Then: method reports that patches were applied
            assertThat(patched).isTrue();

            // Then: all four splash potions have the correct 3600-tick duration
            for (final String splashKey : PotionConfig.TRICKY_TRIALS_SPLASH_POTION_KEYS) {
                assertThat(parseDurationFromFirstEffect(configWithBadDurations, splashKey))
                        .as("Splash potion '%s' should be patched to %d ticks",
                                splashKey, PotionConfig.TRICKY_TRIALS_SPLASH_CORRECT_DURATION)
                        .isEqualTo(PotionConfig.TRICKY_TRIALS_SPLASH_CORRECT_DURATION);
            }

            // Then: all four lingering potions have the correct 900-tick duration
            for (final String lingeringKey : PotionConfig.TRICKY_TRIALS_LINGERING_POTION_KEYS) {
                assertThat(parseDurationFromFirstEffect(configWithBadDurations, lingeringKey))
                        .as("Lingering potion '%s' should be patched to %d ticks",
                                lingeringKey, PotionConfig.TRICKY_TRIALS_LINGERING_CORRECT_DURATION)
                        .isEqualTo(PotionConfig.TRICKY_TRIALS_LINGERING_CORRECT_DURATION);
            }
        }

        @Test
        void returnsFalseAndLeavesValuesUnchangedWhenAllDurationsAreAlreadyCorrect() {
            // Given: config where all eight potions already have the correct durations
            final YamlConfiguration configWithCorrectDurations = loadYaml(
                    allEightTrickyTrialsPotionsYaml(
                            PotionConfig.TRICKY_TRIALS_SPLASH_CORRECT_DURATION,
                            PotionConfig.TRICKY_TRIALS_LINGERING_CORRECT_DURATION));

            // When: migration runs
            final boolean patched = PotionConfig.fixTrickyTrialsPotionDurations(
                    configWithCorrectDurations, LOGGER);

            // Then: no patches were applied
            assertThat(patched).isFalse();

            // Then: values are unchanged
            for (final String splashKey : PotionConfig.TRICKY_TRIALS_SPLASH_POTION_KEYS) {
                assertThat(parseDurationFromFirstEffect(configWithCorrectDurations, splashKey))
                        .isEqualTo(PotionConfig.TRICKY_TRIALS_SPLASH_CORRECT_DURATION);
            }
            for (final String lingeringKey : PotionConfig.TRICKY_TRIALS_LINGERING_POTION_KEYS) {
                assertThat(parseDurationFromFirstEffect(configWithCorrectDurations, lingeringKey))
                        .isEqualTo(PotionConfig.TRICKY_TRIALS_LINGERING_CORRECT_DURATION);
            }
        }

        @ParameterizedTest(name = "custom splash duration {0} is preserved unchanged")
        @ValueSource(ints = {1200, 1800, 4000, 7200})
        void doesNotModifyUserCustomizedSplashDurations(final int customDuration) {
            // Given: a user has set a custom splash duration (not the bad default 2500)
            final YamlConfiguration config = loadYaml(
                    allEightTrickyTrialsPotionsYaml(
                            customDuration,
                            PotionConfig.TRICKY_TRIALS_LINGERING_CORRECT_DURATION));

            // When
            final boolean patched = PotionConfig.fixTrickyTrialsPotionDurations(config, LOGGER);

            // Then: custom splash values are untouched
            assertThat(patched).isFalse();
            for (final String splashKey : PotionConfig.TRICKY_TRIALS_SPLASH_POTION_KEYS) {
                assertThat(parseDurationFromFirstEffect(config, splashKey))
                        .as("Custom splash duration %d for '%s' should not be modified",
                                customDuration, splashKey)
                        .isEqualTo(customDuration);
            }
        }

        @ParameterizedTest(name = "custom lingering duration {0} is preserved unchanged")
        @ValueSource(ints = {300, 600, 1200, 2000})
        void doesNotModifyUserCustomizedLingeringDurations(final int customDuration) {
            // Given: a user has set a custom lingering duration (not the bad default 3000)
            final YamlConfiguration config = loadYaml(
                    allEightTrickyTrialsPotionsYaml(
                            PotionConfig.TRICKY_TRIALS_SPLASH_CORRECT_DURATION,
                            customDuration));

            // When
            final boolean patched = PotionConfig.fixTrickyTrialsPotionDurations(config, LOGGER);

            // Then: custom lingering values are untouched
            assertThat(patched).isFalse();
            for (final String lingeringKey : PotionConfig.TRICKY_TRIALS_LINGERING_POTION_KEYS) {
                assertThat(parseDurationFromFirstEffect(config, lingeringKey))
                        .as("Custom lingering duration %d for '%s' should not be modified",
                                customDuration, lingeringKey)
                        .isEqualTo(customDuration);
            }
        }

        @Test
        void silentlySkipsMissingPotionKeysAndPatchesPresentOnes() {
            /*
             * Intent: users who have customized potions.yml may have removed some or all of the
             * Tricky Trials potions. The migration must not log warnings or errors for absent
             * keys — it should silently skip them and only patch the keys that are present.
             */

            // Given: only two of the eight Tricky Trials potions are defined, both at bad values
            final String yamlWithTwoPotions = "Potions:\n"
                    + "  SPLASH_POTION_OF_INFESTATION:\n"
                    + "    Effects:\n"
                    + "      - \"INFESTED 0 " + PotionConfig.TRICKY_TRIALS_SPLASH_INCORRECT_DURATION + "\"\n"
                    + "  LINGERING_POTION_OF_OOZING:\n"
                    + "    Effects:\n"
                    + "      - \"OOZING 0 " + PotionConfig.TRICKY_TRIALS_LINGERING_INCORRECT_DURATION + "\"\n";
            final YamlConfiguration partialConfig = loadYaml(yamlWithTwoPotions);

            // When
            final boolean patched = PotionConfig.fixTrickyTrialsPotionDurations(
                    partialConfig, LOGGER);

            // Then: the two present potions are patched
            assertThat(patched).isTrue();
            assertThat(parseDurationFromFirstEffect(partialConfig, "SPLASH_POTION_OF_INFESTATION"))
                    .isEqualTo(PotionConfig.TRICKY_TRIALS_SPLASH_CORRECT_DURATION);
            assertThat(parseDurationFromFirstEffect(partialConfig, "LINGERING_POTION_OF_OOZING"))
                    .isEqualTo(PotionConfig.TRICKY_TRIALS_LINGERING_CORRECT_DURATION);

            // Then: the absent potions were silently skipped (still null)
            assertThat(partialConfig.getConfigurationSection(
                    "Potions.SPLASH_POTION_OF_OOZING")).isNull();
            assertThat(partialConfig.getConfigurationSection(
                    "Potions.LINGERING_POTION_OF_INFESTATION")).isNull();
        }

        @Test
        void returnsFalseWhenNoPotionsSectionExistsInConfig() {
            // Given: a completely empty config with no Potions section
            final YamlConfiguration emptyConfig = loadYaml("SomeOtherSection:\n  key: value\n");

            // When
            final boolean patched =
                    PotionConfig.fixTrickyTrialsPotionDurations(emptyConfig, LOGGER);

            // Then: nothing is patched, method returns false without throwing
            assertThat(patched).isFalse();
        }

        @Test
        void returnsFalseWhenAllTrickyTrialsKeysAreAbsent() {
            // Given: a config with unrelated potions only
            final String yamlWithUnrelatedPotions = "Potions:\n"
                    + "  POTION_OF_WATER_BREATHING:\n"
                    + "    Effects:\n"
                    + "      - \"WATER_BREATHING 0 3600\"\n";
            final YamlConfiguration configWithOnlyUnrelatedPotions =
                    loadYaml(yamlWithUnrelatedPotions);

            // When
            final boolean patched = PotionConfig.fixTrickyTrialsPotionDurations(
                    configWithOnlyUnrelatedPotions, LOGGER);

            // Then
            assertThat(patched).isFalse();
        }
    }

    /**
     * The default potions.yml carries recipes for every supported Minecraft version at once, so
     * the loader has to tell "this server is too old for it" apart from a broken entry.
     */
    @Nested
    class NewerVersionGating {

        static Stream<Arguments> ingredientCases() {
            return Stream.of(
                    Arguments.of("ICE_BALL", new MinecraftGameVersion(1, 20, 5), true),
                    Arguments.of("ICE_BALL", new MinecraftGameVersion(1, 21, 11), true),
                    Arguments.of("ICE_BALL", new MinecraftGameVersion(26, 3, 0), true),
                    Arguments.of("ice_ball", new MinecraftGameVersion(26, 3, 0), true),
                    Arguments.of("ICE_BALL", new MinecraftGameVersion(26, 4, 0), false),
                    Arguments.of("ICE_BALL", new MinecraftGameVersion(26, 4, 1), false),
                    Arguments.of("ICE_BALL", new MinecraftGameVersion(27, 1, 0), false),
                    Arguments.of("BREEZE_ROD", new MinecraftGameVersion(1, 20, 6), true),
                    Arguments.of("BREEZE_ROD", new MinecraftGameVersion(1, 21, 0), false),
                    Arguments.of("STONE", new MinecraftGameVersion(1, 20, 5), true),
                    Arguments.of("STONE", new MinecraftGameVersion(26, 4, 0), false),
                    Arguments.of("SUGAR", new MinecraftGameVersion(1, 20, 5), false),
                    Arguments.of("REDSTONE", new MinecraftGameVersion(26, 3, 0), false));
        }

        @ParameterizedTest
        @MethodSource("ingredientCases")
        void ingredientShouldCountAsNewerOnlyBelowTheVersionThatAddedIt(final String ingredient,
                final MinecraftGameVersion gameVersion, final boolean expected) {
            // Given - an ingredient name from potions.yml and a running game version
            // When - the loader asks whether the ingredient is from a newer version
            final boolean fromNewerVersion =
                    PotionConfig.isIngredientFromNewerVersion(ingredient, gameVersion);

            // Then - only ingredients the running version lacks are reported
            assertThat(fromNewerVersion).isEqualTo(expected);
        }

        static Stream<Arguments> potionTypeCases() {
            return Stream.of(
                    Arguments.of("FREEZING", new MinecraftGameVersion(1, 20, 5), true),
                    Arguments.of("FREEZING", new MinecraftGameVersion(26, 3, 0), true),
                    Arguments.of("freezing", new MinecraftGameVersion(26, 3, 0), true),
                    Arguments.of("LONG_FREEZING", new MinecraftGameVersion(26, 3, 0), true),
                    Arguments.of("STRONG_FREEZING", new MinecraftGameVersion(26, 3, 0), true),
                    Arguments.of("FREEZING", new MinecraftGameVersion(26, 4, 0), false),
                    Arguments.of("LONG_FREEZING", new MinecraftGameVersion(26, 4, 0), false),
                    Arguments.of("FREEZING", new MinecraftGameVersion(27, 1, 0), false),
                    Arguments.of("SLOW_FALLING", new MinecraftGameVersion(1, 20, 5), false),
                    Arguments.of("UNCRAFTABLE", new MinecraftGameVersion(1, 20, 5), false),
                    // A typo has to stay an error on every version, never a quiet skip
                    Arguments.of("FREEZIN", new MinecraftGameVersion(1, 20, 5), false));
        }

        @ParameterizedTest
        @MethodSource("potionTypeCases")
        void potionTypeShouldCountAsNewerOnlyBelowTheVersionThatAddedIt(final String potionType,
                final MinecraftGameVersion gameVersion, final boolean expected) {
            // Given - a potion type from potions.yml and a running game version
            // When - the loader asks whether the potion type is from a newer version
            final boolean fromNewerVersion =
                    PotionConfig.isPotionTypeFromNewerVersion(potionType, gameVersion);

            // Then - only potion types the running version lacks are reported
            assertThat(fromNewerVersion).isEqualTo(expected);
        }
    }

    /**
     * Checks the potions.yml that ships in the jar. The test API is the oldest supported
     * Minecraft version, so anything it cannot resolve must be something the loader skips there.
     */
    @Nested
    class DefaultPotionsFile {

        private static final MinecraftGameVersion OLDEST_SUPPORTED_VERSION =
                new MinecraftGameVersion(1, 20, 5);

        private YamlConfiguration loadDefaultPotions() throws IOException {
            try (InputStream stream = PotionConfigTest.class.getClassLoader()
                    .getResourceAsStream("potions.yml")) {
                assertThat(stream).as("potions.yml should be on the classpath").isNotNull();
                try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
                    return YamlConfiguration.loadConfiguration(reader);
                }
            }
        }

        @Test
        void everyChildShouldPointAtADefinedPotion() throws IOException {
            // Given - the default potions.yml
            final ConfigurationSection potions =
                    loadDefaultPotions().getConfigurationSection("Potions");

            // When - every recipe result is looked up
            for (final String potionName : potions.getKeys(false)) {
                final ConfigurationSection children =
                        potions.getConfigurationSection(potionName + ".Children");
                if (children == null) {
                    continue;
                }

                for (final String ingredient : children.getKeys(false)) {
                    // Then - the result is itself a potion in the file
                    assertThat(potions.contains(children.getString(ingredient)))
                            .as("%s + %s should brew into a defined potion", potionName,
                                    ingredient)
                            .isTrue();
                }
            }
        }

        @ParameterizedTest
        @CsvSource({
                "POTION_OF_AWKWARD, ICE_BALL, POTION_OF_FREEZING",
                "SPLASH_POTION_OF_AWKWARD, ICE_BALL, SPLASH_POTION_OF_FREEZING",
                "LINGERING_POTION_OF_AWKWARD, ICE_BALL, LINGERING_POTION_OF_FREEZING",
                "POTION_OF_FREEZING, REDSTONE, POTION_OF_FREEZING_EXTENDED",
                "POTION_OF_FREEZING, GUNPOWDER, SPLASH_POTION_OF_FREEZING",
                "POTION_OF_FREEZING_EXTENDED, GUNPOWDER, SPLASH_POTION_OF_FREEZING_EXTENDED",
                "SPLASH_POTION_OF_FREEZING, REDSTONE, SPLASH_POTION_OF_FREEZING_EXTENDED",
                "SPLASH_POTION_OF_FREEZING, DRAGON_BREATH, LINGERING_POTION_OF_FREEZING",
                "SPLASH_POTION_OF_FREEZING_EXTENDED, DRAGON_BREATH,"
                        + " LINGERING_POTION_OF_FREEZING_EXTENDED",
                "LINGERING_POTION_OF_FREEZING, REDSTONE, LINGERING_POTION_OF_FREEZING_EXTENDED"
        })
        void freezingPotionsShouldFollowTheVanillaBrewingChain(final String parent,
                final String ingredient, final String child) throws IOException {
            // Given - the default potions.yml
            final YamlConfiguration config = loadDefaultPotions();

            // When - the recipe is looked up
            final String result = config.getString("Potions." + parent + ".Children." + ingredient);

            // Then - it brews the same potion vanilla does
            assertThat(result).isEqualTo(child);
        }

        @ParameterizedTest
        @CsvSource({
                "POTION_OF_FREEZING, POTION, false",
                "POTION_OF_FREEZING_EXTENDED, POTION, true",
                "SPLASH_POTION_OF_FREEZING, SPLASH_POTION, false",
                "SPLASH_POTION_OF_FREEZING_EXTENDED, SPLASH_POTION, true",
                "LINGERING_POTION_OF_FREEZING, LINGERING_POTION, false",
                "LINGERING_POTION_OF_FREEZING_EXTENDED, LINGERING_POTION, true"
        })
        void freezingPotionsShouldUseTheVanillaPotionTypeWithoutCustomEffects(
                final String potionName, final String material, final boolean extended)
                throws IOException {
            /*
             * A potion brewed by vanilla and one brewed by mcMMO only stack, and only keep
             * brewing, when both are the plain FREEZING potion type. Custom effects, lore or a
             * custom name would make them two different items.
             */

            // Given - the default potions.yml
            final ConfigurationSection potion = loadDefaultPotions()
                    .getConfigurationSection("Potions." + potionName);

            // When - the entry is read
            // Then - it is the vanilla potion type in the right bottle and nothing else
            assertThat(potion).isNotNull();
            assertThat(potion.getString("Material")).isEqualTo(material);
            assertThat(potion.getString("PotionData.PotionType")).isEqualTo("FREEZING");
            assertThat(potion.getBoolean("PotionData.Extended", false)).isEqualTo(extended);
            assertThat(potion.getBoolean("PotionData.Upgraded", false)).isFalse();
            assertThat(potion.contains("Effects")).isFalse();
            assertThat(potion.contains("Lore")).isFalse();
            assertThat(potion.contains("Name")).isFalse();
        }

        @Test
        void iceBallShouldBeATierOneIngredient() throws IOException {
            // Given - the default potions.yml
            final YamlConfiguration config = loadDefaultPotions();

            // When - the first Concoctions tier is read
            final List<String> tierOne = config.getStringList("Concoctions.Tier_One_Ingredients");

            // Then - Ice Balls are usable from the first Alchemy rank, like vanilla ingredients
            assertThat(tierOne).contains("ICE_BALL");
        }

        @Test
        void onlyIngredientsKnownToBeNewerShouldBeMissingOnTheOldestSupportedVersion()
                throws IOException {
            // Given - the default potions.yml and the oldest supported Minecraft version
            final ConfigurationSection potions =
                    loadDefaultPotions().getConfigurationSection("Potions");

            // When - every recipe ingredient is resolved as the loader resolves it
            for (final String potionName : potions.getKeys(false)) {
                final ConfigurationSection children =
                        potions.getConfigurationSection(potionName + ".Children");
                if (children == null) {
                    continue;
                }

                for (final String ingredient : children.getKeys(false)) {
                    final boolean loadable = Material.getMaterial(ingredient) != null;
                    final boolean skipped = PotionConfig.isIngredientFromNewerVersion(ingredient,
                            OLDEST_SUPPORTED_VERSION);

                    // Then - it exists, or the loader leaves it out without logging an error
                    assertThat(loadable || skipped)
                            .as("%s under %s should load or be skipped on old versions",
                                    ingredient, potionName)
                            .isTrue();
                }
            }
        }

        @Test
        void onlyPotionTypesKnownToBeNewerShouldBeMissingOnTheOldestSupportedVersion()
                throws IOException {
            // Given - the default potions.yml and the oldest supported Minecraft version
            final ConfigurationSection potions =
                    loadDefaultPotions().getConfigurationSection("Potions");

            // When - every potion type is resolved as the loader resolves it
            for (final String potionName : potions.getKeys(false)) {
                final ConfigurationSection potionData =
                        potions.getConfigurationSection(potionName + ".PotionData");
                assertThat(potionData).as("%s should have PotionData", potionName).isNotNull();

                final String potionType = potionData.getString("PotionType");
                assertThat(potionType).as("%s should have a PotionType", potionName).isNotNull();

                final boolean loadable = PotionUtil.matchPotionType(potionType,
                        potionData.getBoolean("Upgraded", false),
                        potionData.getBoolean("Extended", false)) != null;
                final boolean skipped = PotionConfig.isPotionTypeFromNewerVersion(potionType,
                        OLDEST_SUPPORTED_VERSION);

                // Then - it exists, or the loader skips the potion without logging an error
                assertThat(loadable || skipped)
                        .as("%s (%s) should load or be skipped on old versions", potionName,
                                potionType)
                        .isTrue();
            }
        }
    }
}
