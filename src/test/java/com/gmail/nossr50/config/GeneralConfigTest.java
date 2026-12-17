package com.gmail.nossr50.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.gmail.nossr50.MMOTestEnvironment;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import com.gmail.nossr50.mcMMO;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.Logger;
import org.bukkit.Material;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class GeneralConfigTest extends MMOTestEnvironment {

    private static final Logger LOGGER = Logger.getLogger(GeneralConfigTest.class.getName());

    @TempDir
    File configFolder;

    @BeforeEach
    void setUp() {
        mockBaseEnvironment(LOGGER);
        when(mcMMO.p.getResource("config.yml")).thenAnswer(invocation -> shippedConfig());
    }

    @AfterEach
    void tearDown() {
        cleanUpStaticMocks();
    }

    /** Opens the config.yml bundled with the plugin jar. */
    private static InputStream shippedConfig() {
        final InputStream resource =
                GeneralConfig.class.getClassLoader().getResourceAsStream("config.yml");
        assertThat(resource).as("bundled config.yml resource").isNotNull();
        return resource;
    }

    /** Loads a server's existing config.yml the way startup does, filling in missing defaults. */
    private GeneralConfig loadWithExistingFile(final String existingYaml) throws IOException {
        final Path configFile = configFolder.toPath().resolve("config.yml");
        Files.writeString(configFile, existingYaml);
        return new GeneralConfig(configFolder);
    }

    /**
     * Bonus drops are looked up by the {@link Material} name, so a shipped key spelled any other
     * way is never read and the block never gets bonus drops.
     */
    @Nested
    class AmethystBlockBonusDrops {

        @Test
        void shouldBeEnabledByTheShippedDefaults() throws IOException {
            // Given - a config with nothing set, so every value comes from the shipped defaults
            final GeneralConfig generalConfig = loadWithExistingFile("");

            // When - the Mining bonus drop setting is looked up for an amethyst block
            final boolean enabled = generalConfig.getDoubleDropsEnabled(PrimarySkillType.MINING,
                    Material.AMETHYST_BLOCK);

            // Then
            assertThat(enabled).isTrue();
        }

        @Test
        void shouldStayDisabledWhenTheAdminTurnsThemOff() throws IOException {
            // Given - an admin turned amethyst block bonus drops off
            final GeneralConfig generalConfig = loadWithExistingFile("""
                    Bonus_Drops:
                        Mining:
                            Amethyst_Block: false
                    """);

            // When - the Mining bonus drop setting is looked up for an amethyst block
            final boolean enabled = generalConfig.getDoubleDropsEnabled(PrimarySkillType.MINING,
                    Material.AMETHYST_BLOCK);

            // Then - filling in the missing defaults leaves that choice alone
            assertThat(enabled).isFalse();
        }
    }
}
