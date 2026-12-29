package com.gmail.nossr50.util.skills;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.gmail.nossr50.config.GeneralConfig;
import com.gmail.nossr50.datatypes.skills.PrimarySkillType;
import com.gmail.nossr50.datatypes.skills.SubSkillType;
import com.gmail.nossr50.datatypes.skills.SuperAbilityType;
import com.gmail.nossr50.datatypes.skills.ToolType;
import com.gmail.nossr50.locale.LocaleLoader;
import com.gmail.nossr50.mcMMO;
import com.gmail.nossr50.util.LogUtils;
import com.gmail.nossr50.util.platform.MinecraftGameVersion;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.jetbrains.annotations.NotNull;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestInstance.Lifecycle;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

@TestInstance(Lifecycle.PER_CLASS)
class SkillToolsTest {

    private static final @NotNull Logger logger = Logger.getLogger(Logger.GLOBAL_LOGGER_NAME);

    private static MockedStatic<mcMMO> mockedMcMMO;
    private static MockedStatic<LocaleLoader> mockedLocaleLoader;
    private GeneralConfig generalConfig;

    @BeforeAll
    void setUpAll() {
        // Static mcMMO + LocaleLoader mocks
        mockedMcMMO = Mockito.mockStatic(mcMMO.class);
        mockedLocaleLoader = Mockito.mockStatic(LocaleLoader.class);

        // Plugin instance
        mcMMO.p = mock(mcMMO.class);
        when(mcMMO.p.getLogger()).thenReturn(logger);

        // General config
        generalConfig = mock(GeneralConfig.class);
        when(mcMMO.p.getGeneralConfig()).thenReturn(generalConfig);
        when(generalConfig.getLocale()).thenReturn("en_US");

        // LocaleLoader – just echo key back to keep things simple/deterministic
        mockedLocaleLoader.when(() -> LocaleLoader.getString(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @AfterAll
    void tearDownAll() {
        mockedLocaleLoader.close();
        mockedMcMMO.close();
    }

    private SkillTools newSkillToolsForVersion(int major, int minor, int patch) throws Exception {
        var mockGameVersion = mock(MinecraftGameVersion.class);
        when(mockGameVersion.isAtLeast(major, minor, patch))
                .thenReturn(true);
        when(mcMMO.getMinecraftGameVersion()).thenReturn(mockGameVersion);
        return new SkillTools(mcMMO.p);
    }

    // ------------------------------------------------------------------------
    // NON_CHILD_SKILLS / isChildSkill / CHILD_SKILLS
    // ------------------------------------------------------------------------

    @Test
    void nonChildSkillsShouldContainAllPrimarySkillsExceptSalvageAndSmelting() {
        List<PrimarySkillType> expected = Arrays.stream(PrimarySkillType.values())
                .filter(t -> t != PrimarySkillType.SALVAGE && t != PrimarySkillType.SMELTING)
                .collect(Collectors.toList());

        assertThat(SkillTools.NON_CHILD_SKILLS)
                .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void isChildSkillShouldReturnTrueOnlyForSalvageAndSmelting() {
        for (PrimarySkillType type : PrimarySkillType.values()) {
            boolean isChild = SkillTools.isChildSkill(type);

            if (type == PrimarySkillType.SALVAGE || type == PrimarySkillType.SMELTING) {
                assertThat(isChild)
                        .as("%s should be considered a child skill", type)
                        .isTrue();
            } else {
                assertThat(isChild)
                        .as("%s should NOT be considered a child skill", type)
                        .isFalse();
            }
        }
    }

    @Test
    void childSkillsListShouldMatchIsChildSkillClassification() throws Exception {
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

        List<PrimarySkillType> expectedChildren = Arrays.stream(PrimarySkillType.values())
                .filter(SkillTools::isChildSkill)
                .collect(Collectors.toList());

        assertThat(skillTools.getChildSkills())
                .containsExactlyInAnyOrderElementsOf(expectedChildren);
    }

    // ------------------------------------------------------------------------
    // Child skill parents (SALVAGE_PARENTS / SMELTING_PARENTS / getChildSkillParents)
    // ------------------------------------------------------------------------

    @Test
    void childSkillParentsShouldMatchStaticParentLists() throws Exception {
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

        assertThat(skillTools.getChildSkillParents(PrimarySkillType.SALVAGE))
                .as("SALVAGE parents")
                .containsExactlyElementsOf(SkillTools.SALVAGE_PARENTS);

        assertThat(skillTools.getChildSkillParents(PrimarySkillType.SMELTING))
                .as("SMELTING parents")
                .containsExactlyElementsOf(SkillTools.SMELTING_PARENTS);
    }

    @Test
    void getChildSkillParentsShouldThrowForNonChildSkill() throws Exception {
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

        assertThatThrownBy(() -> skillTools.getChildSkillParents(PrimarySkillType.MINING))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("is not a child skill");
    }

    // ------------------------------------------------------------------------
    // Super ability ↔ primary skill relationships
    // ------------------------------------------------------------------------

    @Test
    void superAbilityParentMappingShouldMatchDefinedSwitch() throws Exception {
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.BERSERK))
                .isEqualTo(PrimarySkillType.UNARMED);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.GREEN_TERRA))
                .isEqualTo(PrimarySkillType.HERBALISM);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.TREE_FELLER))
                .isEqualTo(PrimarySkillType.WOODCUTTING);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.SUPER_BREAKER))
                .isEqualTo(PrimarySkillType.MINING);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.BLAST_MINING))
                .isEqualTo(PrimarySkillType.MINING);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.SKULL_SPLITTER))
                .isEqualTo(PrimarySkillType.AXES);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.SERRATED_STRIKES))
                .isEqualTo(PrimarySkillType.SWORDS);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.GIGA_DRILL_BREAKER))
                .isEqualTo(PrimarySkillType.EXCAVATION);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.SUPER_SHOTGUN))
                .isEqualTo(PrimarySkillType.CROSSBOWS);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.TRIDENTS_SUPER_ABILITY))
                .isEqualTo(PrimarySkillType.TRIDENTS);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.EXPLOSIVE_SHOT))
                .isEqualTo(PrimarySkillType.ARCHERY);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.MACES_SUPER_ABILITY))
                .isEqualTo(PrimarySkillType.MACES);
        assertThat(skillTools.getPrimarySkillBySuperAbility(SuperAbilityType.SPEARS_SUPER_ABILITY))
                .isEqualTo(PrimarySkillType.SPEARS);
    }

    @Test
    void mainActivatedAbilityChildMapShouldOmitBlastMiningAndMapOthersBackToAbility() throws Exception {
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

        // All super abilities EXCEPT BLAST_MINING should be discoverable via getSuperAbility()
        assertThat(skillTools.getSuperAbility(PrimarySkillType.MINING))
                .as("MINING should not expose BLAST_MINING as the 'main' tool-readied ability")
                .isEqualTo(SuperAbilityType.SUPER_BREAKER);

        assertThat(skillTools.getSuperAbility(PrimarySkillType.UNARMED))
                .isEqualTo(SuperAbilityType.BERSERK);
        assertThat(skillTools.getSuperAbility(PrimarySkillType.HERBALISM))
                .isEqualTo(SuperAbilityType.GREEN_TERRA);
        assertThat(skillTools.getSuperAbility(PrimarySkillType.WOODCUTTING))
                .isEqualTo(SuperAbilityType.TREE_FELLER);
        assertThat(skillTools.getSuperAbility(PrimarySkillType.AXES))
                .isEqualTo(SuperAbilityType.SKULL_SPLITTER);
        assertThat(skillTools.getSuperAbility(PrimarySkillType.SWORDS))
                .isEqualTo(SuperAbilityType.SERRATED_STRIKES);
        assertThat(skillTools.getSuperAbility(PrimarySkillType.EXCAVATION))
                .isEqualTo(SuperAbilityType.GIGA_DRILL_BREAKER);
        assertThat(skillTools.getSuperAbility(PrimarySkillType.CROSSBOWS))
                .isEqualTo(SuperAbilityType.SUPER_SHOTGUN);
        assertThat(skillTools.getSuperAbility(PrimarySkillType.TRIDENTS))
                .isEqualTo(SuperAbilityType.TRIDENTS_SUPER_ABILITY);
        assertThat(skillTools.getSuperAbility(PrimarySkillType.ARCHERY))
                .isEqualTo(SuperAbilityType.EXPLOSIVE_SHOT);
        assertThat(skillTools.getSuperAbility(PrimarySkillType.MACES))
                .isEqualTo(SuperAbilityType.MACES_SUPER_ABILITY);
        assertThat(skillTools.getSuperAbility(PrimarySkillType.SPEARS))
                .isEqualTo(SuperAbilityType.SPEARS_SUPER_ABILITY);

        // Skills without a main activated ability should return null
        assertThat(skillTools.getSuperAbility(PrimarySkillType.REPAIR)).isNull();
        assertThat(skillTools.getSuperAbility(PrimarySkillType.FISHING)).isNull();
    }

    // ------------------------------------------------------------------------
    // Sub-skill → primary-skill mapping (name prefix convention)
    // ------------------------------------------------------------------------

    @Test
    void primarySkillBySubSkillShouldFollowNamePrefixConvention() throws Exception {
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

        for (SubSkillType sub : SubSkillType.values()) {
            PrimarySkillType parent = skillTools.getPrimarySkillBySubSkill(sub);

            assertThat(parent)
                    .as("SubSkill %s should have a parent PrimarySkillType", sub)
                    .isNotNull();

            String subName = sub.name().toUpperCase(Locale.ENGLISH);
            String parentPrefix = parent.name().toUpperCase(Locale.ENGLISH);

            assertThat(subName.startsWith(parentPrefix))
                    .as("SubSkill %s should start with its parent skill name %s", subName, parentPrefix)
                    .isTrue();
        }
    }

    // ------------------------------------------------------------------------
    // primarySkillToolMap
    // ------------------------------------------------------------------------

    @Test
    void primarySkillToolTypeMappingShouldMatchDefinition() throws Exception {
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

        assertThat(skillTools.getPrimarySkillToolType(PrimarySkillType.AXES))
                .isEqualTo(ToolType.AXE);
        assertThat(skillTools.getPrimarySkillToolType(PrimarySkillType.WOODCUTTING))
                .isEqualTo(ToolType.AXE);
        assertThat(skillTools.getPrimarySkillToolType(PrimarySkillType.UNARMED))
                .isEqualTo(ToolType.FISTS);
        assertThat(skillTools.getPrimarySkillToolType(PrimarySkillType.SWORDS))
                .isEqualTo(ToolType.SWORD);
        assertThat(skillTools.getPrimarySkillToolType(PrimarySkillType.EXCAVATION))
                .isEqualTo(ToolType.SHOVEL);
        assertThat(skillTools.getPrimarySkillToolType(PrimarySkillType.HERBALISM))
                .isEqualTo(ToolType.HOE);
        assertThat(skillTools.getPrimarySkillToolType(PrimarySkillType.MINING))
                .isEqualTo(ToolType.PICKAXE);

        // And any skill not explicitly mapped should currently return null
        assertThat(skillTools.getPrimarySkillToolType(PrimarySkillType.FISHING)).isNull();
        assertThat(skillTools.getPrimarySkillToolType(PrimarySkillType.TAMING)).isNull();
    }

    // ------------------------------------------------------------------------
    // Combat / Gathering / Misc groupings by Minecraft version
    // ------------------------------------------------------------------------

    @Test
    void combatGatheringMiscGroupingsShouldMatchDefinitionForModernSpearsAndMacesVersion()
            throws Exception {
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

        assertThat(skillTools.getCombatSkills())
                .containsExactly(
                        PrimarySkillType.ARCHERY,
                        PrimarySkillType.AXES,
                        PrimarySkillType.CROSSBOWS,
                        PrimarySkillType.MACES,
                        PrimarySkillType.SWORDS,
                        PrimarySkillType.SPEARS,
                        PrimarySkillType.TAMING,
                        PrimarySkillType.TRIDENTS,
                        PrimarySkillType.UNARMED
                );

        assertThat(skillTools.getGatheringSkills())
                .containsExactly(
                        PrimarySkillType.EXCAVATION,
                        PrimarySkillType.FISHING,
                        PrimarySkillType.HERBALISM,
                        PrimarySkillType.MINING,
                        PrimarySkillType.WOODCUTTING
                );

        assertThat(skillTools.getMiscSkills())
                .containsExactly(
                        PrimarySkillType.ACROBATICS,
                        PrimarySkillType.ALCHEMY,
                        PrimarySkillType.REPAIR,
                        PrimarySkillType.SALVAGE,
                        PrimarySkillType.SMELTING
                );
    }

    @Test
    void combatSkillsShouldMatchDefinitionForVersionWithMacesButWithoutSpears() throws Exception {
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 0);

        assertThat(skillTools.getCombatSkills())
                .containsExactly(
                        PrimarySkillType.ARCHERY,
                        PrimarySkillType.AXES,
                        PrimarySkillType.CROSSBOWS,
                        PrimarySkillType.MACES,
                        PrimarySkillType.SWORDS,
                        PrimarySkillType.TAMING,
                        PrimarySkillType.TRIDENTS,
                        PrimarySkillType.UNARMED
                );
    }

    // ------------------------------------------------------------------------
    // LOCALIZED_SKILL_NAMES basic sanity (size + uniqueness, not content)
    // ------------------------------------------------------------------------

    @Test
    void localizedSkillNamesShouldContainOneEntryPerPrimarySkillAndBeSorted() throws Exception {
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

        List<String> names = new ArrayList<>(skillTools.LOCALIZED_SKILL_NAMES);

        // One per PrimarySkillType
        assertThat(names).hasSize(PrimarySkillType.values().length);

        // No duplicates
        assertThat(new HashSet<>(names)).hasSize(names.size());

        // Sorted ascending
        List<String> sorted = new ArrayList<>(names);
        Collections.sort(sorted);
        assertThat(names).isEqualTo(sorted);
    }

    // ------------------------------------------------------------------------
    // matchSkill logging behavior
    // ------------------------------------------------------------------------

    /**
     * Other plugins validate arbitrary strings through the API (ExperienceAPI.isValidSkillType
     * and friends), which lands in matchSkill. A non-matching name must not write to the
     * console at default log levels, otherwise API users spam server logs on every lookup.
     * Debug-prefixed output is fine; LogFilter hides it unless Verbose_Logging is enabled.
     */
    @Test
    void matchSkillShouldStayQuietOnConsoleWhenNameDoesNotMatch() throws Exception {
        // Given - a SkillTools and a plugin logger we can observe
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);
        Logger observedLogger = mock(Logger.class);
        when(mcMMO.p.getLogger()).thenReturn(observedLogger);

        try {
            // When - an unknown skill name is looked up, as API validation does
            PrimarySkillType match = skillTools.matchSkill("notARealSkill");

            // Then - no skill matches and nothing reaches the console at default levels
            assertThat(match).isNull();
            verify(observedLogger, never()).warning(anyString());
            verify(observedLogger, never()).info(argThat((String message) ->
                    !message.startsWith(LogUtils.DEBUG_STR)));
        } finally {
            when(mcMMO.p.getLogger()).thenReturn(logger);
        }
    }

    /** Restores the shared static locale stubs this class sets up in {@code setUpAll}. */
    private void restoreLocaleDefaults() {
        when(generalConfig.getLocale()).thenReturn("en_US");
        mockedLocaleLoader.when(LocaleLoader::getLocaleGeneration).thenReturn(0);
        mockedLocaleLoader.when(() -> LocaleLoader.getString(anyString()))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void matchSkillShouldAcceptCustomCompletionsInTheDefaultLocale() throws Exception {
        try {
            when(generalConfig.getLocale()).thenReturn("en_US");
            mockedLocaleLoader.when(() -> LocaleLoader.getString("Mining.SkillName")).thenReturn("Bergbau");
            final SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

            assertThat(skillTools.LOCALIZED_SKILL_NAMES).contains("bergbau");
            assertThat(skillTools.matchSkill("bergbau")).isEqualTo(PrimarySkillType.MINING);
            assertThat(skillTools.matchSkill("mining")).isEqualTo(PrimarySkillType.MINING);
        } finally {
            restoreLocaleDefaults();
        }
    }

    /**
     * matchSkill caches successful lookups per locale generation. Until a locale reload
     * bumps the generation, repeated lookups are served from the cache even if the
     * underlying locale strings change, which is what makes the per-skill locale scans a
     * one-time cost.
     */
    @Test
    void matchSkillShouldServeRepeatedLookupsFromCacheUntilLocaleReload() throws Exception {
        try {
            // Given - a non-English locale where Mining is localized as "Bergbau"
            when(generalConfig.getLocale()).thenReturn("de_DE");
            mockedLocaleLoader.when(LocaleLoader::getLocaleGeneration).thenReturn(5);
            mockedLocaleLoader.when(() -> LocaleLoader.getString("Mining.SkillName"))
                    .thenReturn("Bergbau");
            final SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

            // And - the localized name resolved once and is cached
            assertThat(skillTools.matchSkill("Bergbau")).isEqualTo(PrimarySkillType.MINING);

            // When - the locale string changes without a locale reload
            mockedLocaleLoader.when(() -> LocaleLoader.getString("Mining.SkillName"))
                    .thenReturn("Mineracao");

            // Then - the cached match still resolves the previously matched name
            assertThat(skillTools.matchSkill("Bergbau")).isEqualTo(PrimarySkillType.MINING);
        } finally {
            restoreLocaleDefaults();
        }
    }

    /**
     * A locale reload bumps the locale generation; matchSkill must then drop every cached
     * match and resolve names against the reloaded locale only.
     */
    @Test
    void matchSkillShouldDropCachedMatchesWhenLocaleGenerationChanges() throws Exception {
        try {
            // Given - "Bergbau" cached as the Mining match under locale generation 5
            when(generalConfig.getLocale()).thenReturn("de_DE");
            mockedLocaleLoader.when(LocaleLoader::getLocaleGeneration).thenReturn(5);
            mockedLocaleLoader.when(() -> LocaleLoader.getString("Mining.SkillName"))
                    .thenReturn("Bergbau");
            final SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);
            assertThat(skillTools.matchSkill("Bergbau")).isEqualTo(PrimarySkillType.MINING);

            // When - the locale reloads with a new localized name and a new generation
            mockedLocaleLoader.when(() -> LocaleLoader.getString("Mining.SkillName"))
                    .thenReturn("Mineracao");
            mockedLocaleLoader.when(LocaleLoader::getLocaleGeneration).thenReturn(6);

            // Then - the old name no longer matches and the reloaded name resolves
            assertThat(skillTools.matchSkill("Bergbau")).isNull();
            assertThat(skillTools.matchSkill("Mineracao")).isEqualTo(PrimarySkillType.MINING);
        } finally {
            restoreLocaleDefaults();
        }
    }

    /**
     * Failed lookups must not be cached: other plugins probe arbitrary names through the
     * API, so caching misses would grow the map without bound, and a name that begins to
     * match within the same generation must resolve without waiting for a reload.
     */
    @Test
    void matchSkillShouldNotCacheFailedLookups() throws Exception {
        try {
            // Given - a non-English locale where "Bergbau" does not resolve to anything
            when(generalConfig.getLocale()).thenReturn("de_DE");
            mockedLocaleLoader.when(LocaleLoader::getLocaleGeneration).thenReturn(5);
            final SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);
            assertThat(skillTools.matchSkill("Bergbau")).isNull();

            // When - the locale now localizes Mining as "Bergbau", same generation
            mockedLocaleLoader.when(() -> LocaleLoader.getString("Mining.SkillName"))
                    .thenReturn("Bergbau");

            // Then - the lookup resolves immediately instead of serving a cached miss
            assertThat(skillTools.matchSkill("Bergbau")).isEqualTo(PrimarySkillType.MINING);
        } finally {
            restoreLocaleDefaults();
        }
    }

    /**
     * The list feeds tab completion across commands, where lowercase suggestions read like
     * the other completion keywords instead of shouting the en_US all-caps skill names.
     */
    @Test
    void localizedSkillNamesShouldBeLowercase() throws Exception {
        // Given - a SkillTools built against the current game version
        SkillTools skillTools = newSkillToolsForVersion(1, 21, 11);

        // When - the localized skill name list is inspected
        // Then - every entry is fully lowercase
        assertThat(skillTools.LOCALIZED_SKILL_NAMES).allSatisfy(name ->
                assertThat(name).isEqualTo(name.toLowerCase(Locale.ENGLISH)));
    }
}
