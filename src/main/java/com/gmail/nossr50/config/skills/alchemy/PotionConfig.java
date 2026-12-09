package com.gmail.nossr50.config.skills.alchemy;

import static com.gmail.nossr50.util.ItemUtils.customName;
import static com.gmail.nossr50.util.PotionUtil.matchPotionType;
import static com.gmail.nossr50.util.PotionUtil.setBasePotionType;

import com.gmail.nossr50.config.LegacyConfigLoader;
import com.gmail.nossr50.datatypes.database.UpgradeType;
import com.gmail.nossr50.datatypes.skills.alchemy.AlchemyPotion;
import com.gmail.nossr50.mcMMO;
import com.gmail.nossr50.util.ItemUtils;
import com.gmail.nossr50.util.LogUtils;
import com.gmail.nossr50.util.PotionUtil;
import com.gmail.nossr50.util.platform.MinecraftGameVersion;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.TextComponent;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.ChatColor;
import org.bukkit.Color;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.inventory.meta.PotionMeta;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionType;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.VisibleForTesting;

public class PotionConfig extends LegacyConfigLoader {
    private static final String BREEZE_ROD_STR = "BREEZE_ROD";
    private static final String INFESTED_EFFECT_STR = "INFESTED";
    private static final String WEAVING_EFFECT_STR = "WEAVING";
    private static final String OOZING_EFFECT_STR = "OOZING";
    private static final String WIND_CHARGED_EFFECT_STR = "WIND_CHARGED";
    private static final String SLIME_BLOCK_STR = "SLIME_BLOCK";
    private static final String COBWEB_STR = "COBWEB";
    private static final String STONE_STR = "STONE";
    private static final String ICE_BALL_STR = "ICE_BALL";
    private static final String FREEZING_POTION_TYPE_STR = "FREEZING";

    // The four Tricky Trials splash potion YAML keys shipped with incorrect duration 2500 ticks;
    // the correct value is 3600 (matching the base potion duration).
    @VisibleForTesting
    static final List<String> TRICKY_TRIALS_SPLASH_POTION_KEYS = List.of(
            "SPLASH_POTION_OF_INFESTATION",
            "SPLASH_POTION_OF_WEAVING",
            "SPLASH_POTION_OF_WIND_CHARGING",
            "SPLASH_POTION_OF_OOZING");
    @VisibleForTesting
    static final int TRICKY_TRIALS_SPLASH_INCORRECT_DURATION = 2500;
    @VisibleForTesting
    static final int TRICKY_TRIALS_SPLASH_CORRECT_DURATION = 3600;

    // The four Tricky Trials lingering potion YAML keys shipped with incorrect duration 3000 ticks;
    // the correct value is 900 (1/4 of the base 3600 tick duration per vanilla rules).
    @VisibleForTesting
    static final List<String> TRICKY_TRIALS_LINGERING_POTION_KEYS = List.of(
            "LINGERING_POTION_OF_INFESTATION",
            "LINGERING_POTION_OF_WEAVING",
            "LINGERING_POTION_WIND_CHARGING",
            "LINGERING_POTION_OF_OOZING");
    @VisibleForTesting
    static final int TRICKY_TRIALS_LINGERING_INCORRECT_DURATION = 3000;
    @VisibleForTesting
    static final int TRICKY_TRIALS_LINGERING_CORRECT_DURATION = 900;

    private final List<ItemStack> concoctionsIngredientsTierOne = new ArrayList<>();
    private final List<ItemStack> concoctionsIngredientsTierTwo = new ArrayList<>();
    private final List<ItemStack> concoctionsIngredientsTierThree = new ArrayList<>();
    private final List<ItemStack> concoctionsIngredientsTierFour = new ArrayList<>();
    private final List<ItemStack> concoctionsIngredientsTierFive = new ArrayList<>();
    private final List<ItemStack> concoctionsIngredientsTierSix = new ArrayList<>();
    private final List<ItemStack> concoctionsIngredientsTierSeven = new ArrayList<>();
    private final List<ItemStack> concoctionsIngredientsTierEight = new ArrayList<>();
    private final AlchemyPotionConfigResult ERROR_POTION_RESULT = new AlchemyPotionConfigResult(
            null,
            AlchemyPotionConfigResultType.ERROR);
    private final AlchemyPotionConfigResult INCOMPATIBLE_POTION_RESULT =
            new AlchemyPotionConfigResult(null, AlchemyPotionConfigResultType.INCOMPATIBLE);

    record AlchemyPotionConfigResult(AlchemyPotion alchemyPotion,
                                     AlchemyPotionConfigResultType resultType) {
    }

    enum AlchemyPotionConfigResultType {
        LOADED,
        INCOMPATIBLE,
        ERROR
    }

    /**
     * Map of potion names to AlchemyPotion objects.
     */
    private final Map<String, AlchemyPotion> alchemyPotions = new HashMap<>();

    public PotionConfig() {
        super("potions.yml");
    }

    @VisibleForTesting
    PotionConfig(File file) {
        super(file);
    }

    @Override
    protected void loadKeys() {
    }

    public void loadPotions() {
        if (mcMMO.getUpgradeManager().shouldUpgrade(
                UpgradeType.FIX_TRICKY_TRIALS_SPLASH_POTION_DURATIONS)) {
            mcMMO.p.getLogger().log(Level.INFO,
                    "Fixing incorrect potion durations for Tricky Trials potions,"
                            + " this will only run once...");
            final boolean patched = fixTrickyTrialsPotionDurations(config, mcMMO.p.getLogger());
            if (patched) {
                try {
                    config.save(getFile());
                    mcMMO.getUpgradeManager().setUpgradeCompleted(
                            UpgradeType.FIX_TRICKY_TRIALS_SPLASH_POTION_DURATIONS);
                } catch (IOException e) {
                    mcMMO.p.getLogger().log(Level.SEVERE,
                            "Failed to save potions.yml after patching Tricky Trials potion"
                                    + " durations. You may manually fix the Effects durations:"
                                    + " splash potions should be 3600, lingering potions should"
                                    + " be 900, for INFESTATION, WEAVING, WIND_CHARGING, and"
                                    + " OOZING.", e);
                }
            } else {
                // Nothing to patch (keys absent or already correct) — mark complete so we
                // don't check again on the next server startup.
                mcMMO.getUpgradeManager().setUpgradeCompleted(
                        UpgradeType.FIX_TRICKY_TRIALS_SPLASH_POTION_DURATIONS);
            }
        }
        loadConcoctions();
        loadPotionMap();
    }

    /**
     * Patches the Tricky Trials potion Effects durations in the supplied config:
     * <ul>
     *   <li>Splash potions: incorrect 2500 → correct 3600 ticks</li>
     *   <li>Lingering potions: incorrect 3000 → correct 900 ticks</li>
     * </ul>
     * Only modifies entries that exactly match the known-bad values — user-customized durations
     * are preserved unchanged. Silently skips potion keys that are absent in the config;
     * a customized potions.yml may legitimately omit any of them.
     *
     * @param configuration the loaded YAML configuration to patch in-memory
     * @param logger        logger used to report which potions were patched
     * @return true if at least one entry was patched, false otherwise
     */
    @VisibleForTesting
    static boolean fixTrickyTrialsPotionDurations(
            final YamlConfiguration configuration,
            final Logger logger) {
        final ConfigurationSection potionsSection =
                configuration.getConfigurationSection("Potions");
        if (potionsSection == null) {
            return false;
        }

        boolean anyPatched = false;
        anyPatched |= patchTrickyTrialsDurations(
                potionsSection,
                TRICKY_TRIALS_SPLASH_POTION_KEYS,
                TRICKY_TRIALS_SPLASH_INCORRECT_DURATION,
                TRICKY_TRIALS_SPLASH_CORRECT_DURATION,
                logger);
        anyPatched |= patchTrickyTrialsDurations(
                potionsSection,
                TRICKY_TRIALS_LINGERING_POTION_KEYS,
                TRICKY_TRIALS_LINGERING_INCORRECT_DURATION,
                TRICKY_TRIALS_LINGERING_CORRECT_DURATION,
                logger);
        return anyPatched;
    }

    private static boolean patchTrickyTrialsDurations(
            final ConfigurationSection potionsSection,
            final List<String> potionKeys,
            final int incorrectDuration,
            final int correctDuration,
            final Logger logger) {
        boolean anyPatched = false;

        for (final String potionKey : potionKeys) {
            final ConfigurationSection potionSection =
                    potionsSection.getConfigurationSection(potionKey);
            if (potionSection == null) {
                // Not present — the user may have customized potions.yml to omit this entry.
                continue;
            }

            final List<String> originalEffects = potionSection.getStringList("Effects");
            if (originalEffects.isEmpty()) {
                continue;
            }

            final List<String> patchedEffects = new ArrayList<>(originalEffects.size());
            boolean potionPatched = false;

            for (final String effectEntry : originalEffects) {
                final String[] parts = effectEntry.trim().split("\\s+");
                if (parts.length == 3 && isTrickyTrialsPotionEffect(parts[0])) {
                    try {
                        final int duration = Integer.parseInt(parts[2]);
                        if (duration == incorrectDuration) {
                            patchedEffects.add(
                                    parts[0] + " " + parts[1] + " " + correctDuration);
                            potionPatched = true;
                            continue;
                        }
                    } catch (NumberFormatException ignored) {
                        // Malformed duration field — leave the entry unchanged.
                    }
                }
                patchedEffects.add(effectEntry);
            }

            if (potionPatched) {
                potionSection.set("Effects", patchedEffects);
                anyPatched = true;
                logger.info("Patched Tricky Trials potion duration for " + potionKey
                        + " from " + incorrectDuration + " to " + correctDuration + " ticks.");
            }
        }

        return anyPatched;
    }

    @VisibleForTesting
    void loadConcoctions() {
        final ConfigurationSection concoctionSection = config.getConfigurationSection(
                "Concoctions");

        // Load the ingredients for each tier
        loadConcoctionsTier(concoctionsIngredientsTierOne,
                concoctionSection.getStringList("Tier_One_Ingredients"));
        loadConcoctionsTier(concoctionsIngredientsTierTwo,
                concoctionSection.getStringList("Tier_Two_Ingredients"));
        loadConcoctionsTier(concoctionsIngredientsTierThree,
                concoctionSection.getStringList("Tier_Three_Ingredients"));
        loadConcoctionsTier(concoctionsIngredientsTierFour,
                concoctionSection.getStringList("Tier_Four_Ingredients"));
        loadConcoctionsTier(concoctionsIngredientsTierFive,
                concoctionSection.getStringList("Tier_Five_Ingredients"));
        loadConcoctionsTier(concoctionsIngredientsTierSix,
                concoctionSection.getStringList("Tier_Six_Ingredients"));
        loadConcoctionsTier(concoctionsIngredientsTierSeven,
                concoctionSection.getStringList("Tier_Seven_Ingredients"));
        loadConcoctionsTier(concoctionsIngredientsTierEight,
                concoctionSection.getStringList("Tier_Eight_Ingredients"));

        concoctionsIngredientsTierTwo.addAll(concoctionsIngredientsTierOne);
        concoctionsIngredientsTierThree.addAll(concoctionsIngredientsTierTwo);
        concoctionsIngredientsTierFour.addAll(concoctionsIngredientsTierThree);
        concoctionsIngredientsTierFive.addAll(concoctionsIngredientsTierFour);
        concoctionsIngredientsTierSix.addAll(concoctionsIngredientsTierFive);
        concoctionsIngredientsTierSeven.addAll(concoctionsIngredientsTierSix);
        concoctionsIngredientsTierEight.addAll(concoctionsIngredientsTierSeven);
    }

    private void loadConcoctionsTier(List<ItemStack> ingredientList,
            List<String> ingredientStrings) {
        if (ingredientStrings != null && !ingredientStrings.isEmpty()) {
            for (String ingredientString : ingredientStrings) {
                ItemStack ingredient = loadIngredient(ingredientString);

                if (ingredient != null) {
                    ingredientList.add(ingredient);
                }
            }
        }
    }

    /**
     * Find the Potions configuration section and load all defined potions.
     */
    int loadPotionMap() {
        ConfigurationSection potionSection = config.getConfigurationSection("Potions");
        int potionsLoaded = 0;
        int incompatible = 0;
        int failures = 0;

        for (String potionName : potionSection.getKeys(false)) {
            AlchemyPotionConfigResult alchemyPotionConfigResult = loadPotion(
                    potionSection.getConfigurationSection(potionName));
            AlchemyPotion potion = alchemyPotionConfigResult.alchemyPotion;

            if (potion != null) {
                alchemyPotions.put(potionName, potion);
                potionsLoaded++;
            } else {
                if (alchemyPotionConfigResult.resultType
                        == AlchemyPotionConfigResultType.INCOMPATIBLE) {
                    incompatible++;
                } else {
                    failures++;
                }
            }
        }

        int totalPotions = potionsLoaded + failures;

        mcMMO.p.getLogger()
                .info("Loaded " + potionsLoaded + " of " + totalPotions + " Alchemy potions.");

        if (incompatible > 0) {
            mcMMO.p.getLogger().info(
                    "Skipped " + incompatible + " Alchemy potions that require a newer"
                            + " Minecraft game version.");
        }
        if (failures > 0) {
            mcMMO.p.getLogger().info(
                    "Failed to load " + failures
                            + " Alchemy potions that encountered errors while loading.");
        }
        return potionsLoaded;
    }

    private @NotNull AlchemyPotionConfigResult loadPotion(ConfigurationSection potion_section) {
        try {
            final String key = potion_section.getName();

            final ConfigurationSection potionData = potion_section.getConfigurationSection(
                    "PotionData");
            boolean extended = false;
            boolean upgraded = false;

            if (potionData != null) {
                extended = potionData.getBoolean("Extended", false);
                upgraded = potionData.getBoolean("Upgraded", false);
            }

            Material material;
            final String materialString = potion_section.getString("Material", null);
            if (materialString != null) {
                material = ItemUtils.exhaustiveMaterialLookup(materialString);
                if (material == null) {
                    mcMMO.p.getLogger().warning(
                            "PotionConfig: Failed to parse material for potion " + key + ": "
                                    + materialString);
                    mcMMO.p.getLogger().warning("PotionConfig: Defaulting to POTION");
                    material = Material.POTION;
                }
            } else {
                mcMMO.p.getLogger().warning(
                        "PotionConfig: Missing Material config entry for potion " + key + ","
                                + " from configuration section: " + potion_section
                                + ", defaulting to POTION");
                material = Material.POTION;
            }

            final ItemStack itemStack = new ItemStack(material, 1);
            final PotionMeta potionMeta = (PotionMeta) itemStack.getItemMeta();

            if (potionMeta == null) {
                mcMMO.p.getLogger().severe(
                        "PotionConfig: Failed to get PotionMeta for " + key
                                + ", from configuration section:" + " " + potion_section);
                return ERROR_POTION_RESULT;
            }

            // extended and upgraded seem to be mutually exclusive
            if (extended && upgraded) {
                mcMMO.p.getLogger().warning(
                        "Potion " + key + " has both Extended and Upgraded set to true,"
                                + " defaulting to Extended.");
                upgraded = false;
            }

            String potionTypeStr = potionData.getString("PotionType", null);
            if (potionTypeStr == null) {
                mcMMO.p.getLogger().severe(
                        "PotionConfig: Missing PotionType for " + key
                                + ", from configuration section:" + " " + potion_section);
                return ERROR_POTION_RESULT;
            }

            if (isPotionTypeFromNewerVersion(potionTypeStr, mcMMO.getMinecraftGameVersion())) {
                LogUtils.debug(mcMMO.p.getLogger(), "Skipping potion " + key + " because potion"
                        + " type " + potionTypeStr + " does not exist in this Minecraft version");
                return INCOMPATIBLE_POTION_RESULT;
            }

            // This works via side effects
            // TODO: Redesign later, side effects are stupid
            if (!setPotionType(potionMeta, potionTypeStr, upgraded, extended)) {
                mcMMO.p.getLogger().severe(
                        "PotionConfig: Failed to set parameters of potion for " + key + ": "
                                + potionTypeStr);
                return ERROR_POTION_RESULT;
            }

            final List<String> lore = new ArrayList<>();
            if (potion_section.contains("Lore")) {
                for (String line : potion_section.getStringList("Lore")) {
                    lore.add(ChatColor.translateAlternateColorCodes('&', line));
                }
            }
            potionMeta.setLore(lore);

            if (potion_section.contains("Effects")) {
                for (String effect : potion_section.getStringList("Effects")) {
                    String[] parts = effect.split(" ");
//                    if (isTrickyTrialsPotionEffect(parts[0]) && !mcMMO.getCompatibilityManager()
//                            .minecraftGameVersion()
//                            .isAtLeast(1, 21, 0)) {
//                        LogUtils.debug(
//                                mcMMO.p.getLogger(),
//                                "Skipping potion effect " + effect + " because it is not"
//                                        + " compatible with the current Minecraft game version.");
//                        return INCOMPATIBLE_POTION_RESULT;
//                    }

                    PotionEffectType type =
                            parts.length > 0 ? PotionEffectType.getByName(parts[0]) : null;
                    int amplifier = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
                    int duration = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;

                    if (type != null) {
                        potionMeta.addCustomEffect(new PotionEffect(type, duration, amplifier),
                                true);
                    } else {
                        mcMMO.p.getLogger().severe(
                                "PotionConfig: Failed to parse effect for potion " + key + ": "
                                        + effect);
                    }
                }
            }

            Color color;
            if (potion_section.contains("Color")) {
                color = Color.fromRGB(potion_section.getInt("Color"));
            } else {
                color = this.generateColor(potionMeta.getCustomEffects());
            }
            potionMeta.setColor(color);

            final Map<ItemStack, String> children = new HashMap<>();
            if (potion_section.contains("Children")) {
                for (String childIngredient : potion_section.getConfigurationSection("Children")
                        .getKeys(false)) {
                    if (isIngredientFromNewerVersion(childIngredient,
                            mcMMO.getMinecraftGameVersion())) {
                        continue;
                    }
                    ItemStack ingredient = loadIngredient(childIngredient);
                    if (ingredient != null) {
                        children.put(
                                ingredient,
                                potion_section.getConfigurationSection("Children")
                                        .getString(childIngredient));
                    } else {
                        mcMMO.p.getLogger().severe(
                                "PotionConfig: Failed to parse child for potion " + key + ": "
                                        + childIngredient);
                    }
                }
            }
            // Set the name of the potion
            setPotionDisplayName(potion_section, potionMeta);

            // TODO: Might not need to .setItemMeta
            itemStack.setItemMeta(potionMeta);
            return new AlchemyPotionConfigResult(
                    new AlchemyPotion(potion_section.getName(), itemStack, children),
                    AlchemyPotionConfigResultType.LOADED);
        } catch (Exception e) {
            mcMMO.p.getLogger().warning(
                    "PotionConfig: Failed to load Alchemy potion: " + potion_section.getName());
            e.printStackTrace();
            return ERROR_POTION_RESULT;
        }
    }

    /**
     * Whether an ingredient in the default potions.yml only exists in a Minecraft version newer
     * than the one running, so its recipes are left out instead of reported as errors.
     *
     * @param ingredientStr the ingredient's material name
     * @param gameVersion the running Minecraft version
     * @return true if the ingredient does not exist yet in the running version
     */
    @VisibleForTesting
    static boolean isIngredientFromNewerVersion(@NotNull String ingredientStr,
            @NotNull MinecraftGameVersion gameVersion) {
        // Breeze Rod was only for potions after 1.21.0
        if (isTrickyTrialsIngredient(ingredientStr)) {
            return !gameVersion.isAtLeast(1, 21, 0);
        }

        // Ice Balls were added in 26.4
        return ingredientStr.equalsIgnoreCase(ICE_BALL_STR) && !gameVersion.isAtLeast(26, 4, 0);
    }

    /**
     * Whether a potion type in the default potions.yml only exists in a Minecraft version newer
     * than the one running, so its potions are skipped instead of reported as errors.
     *
     * @param potionTypeStr the potion type from potions.yml, with or without a LONG_ or STRONG_
     * prefix
     * @param gameVersion the running Minecraft version
     * @return true if the potion type does not exist yet in the running version
     */
    @VisibleForTesting
    static boolean isPotionTypeFromNewerVersion(@NotNull String potionTypeStr,
            @NotNull MinecraftGameVersion gameVersion) {
        String baseName = potionTypeStr.toUpperCase(Locale.ENGLISH);
        if (baseName.startsWith(PotionUtil.LONG + "_")) {
            baseName = baseName.substring(PotionUtil.LONG.length() + 1);
        } else if (baseName.startsWith(PotionUtil.STRONG + "_")) {
            baseName = baseName.substring(PotionUtil.STRONG.length() + 1);
        }

        // The Freezing potions were added in 26.4
        return baseName.equals(FREEZING_POTION_TYPE_STR) && !gameVersion.isAtLeast(26, 4, 0);
    }

    private static boolean isTrickyTrialsIngredient(String ingredientStr) {
        return ingredientStr.equalsIgnoreCase(BREEZE_ROD_STR) || ingredientStr.equalsIgnoreCase(
                SLIME_BLOCK_STR) || ingredientStr.equalsIgnoreCase(COBWEB_STR)
                || ingredientStr.equalsIgnoreCase(
                STONE_STR);
    }

    private static boolean isTrickyTrialsPotionEffect(String effectStr) {
        return effectStr.equalsIgnoreCase(INFESTED_EFFECT_STR) || effectStr.equalsIgnoreCase(
                WEAVING_EFFECT_STR) || effectStr.equalsIgnoreCase(OOZING_EFFECT_STR)
                || effectStr.equalsIgnoreCase(
                WIND_CHARGED_EFFECT_STR);
    }

    private boolean setPotionType(PotionMeta potionMeta, String potionTypeStr, boolean upgraded,
            boolean extended) {
        final PotionType potionType = matchPotionType(potionTypeStr, upgraded, extended);

        if (potionType == null) {
            mcMMO.p.getLogger()
                    .severe("PotionConfig: Failed to parse potion type for: " + potionTypeStr);
            return false;
        }

        // set base
        setBasePotionType(potionMeta, potionType, extended, upgraded);

        return true;
    }

    private void setPotionDisplayName(ConfigurationSection section, PotionMeta potionMeta) {
        // If a potion doesn't have any custom effects, there is no reason to override the vanilla name
        if (potionMeta.getCustomEffects().isEmpty()) {
            return;
        }

        final String configuredName = section.getString("Name", null);
        if (configuredName != null) {
            final TextComponent textComponent = Component.text(configuredName)
                    .decoration(TextDecoration.ITALIC, false);
            customName(potionMeta, textComponent, configuredName);
        }
    }

    /**
     * Parse a string representation of an ingredient. Format: '&lt;MATERIAL&gt;[:data]' Returns
     * null if input cannot be parsed.
     *
     * @param ingredient String representing an ingredient.
     * @return Parsed ingredient.
     */
    private ItemStack loadIngredient(String ingredient) {
        if (ingredient == null || ingredient.isEmpty()) {
            return null;
        }

        Material material = Material.getMaterial(ingredient);

        if (material != null) {
            return new ItemStack(material, 1);
        }

        return null;
    }

    /**
     * Get the ingredients for the given tier.
     *
     * @param tier Tier to get ingredients for.
     * @return List of ingredients for the given tier.
     */
    public List<ItemStack> getIngredients(int tier) {
        return switch (tier) {
            case 8 -> concoctionsIngredientsTierEight;
            case 7 -> concoctionsIngredientsTierSeven;
            case 6 -> concoctionsIngredientsTierSix;
            case 5 -> concoctionsIngredientsTierFive;
            case 4 -> concoctionsIngredientsTierFour;
            case 3 -> concoctionsIngredientsTierThree;
            case 2 -> concoctionsIngredientsTierTwo;
            default -> concoctionsIngredientsTierOne;
        };
    }

    /**
     * Check if the given ItemStack is a valid potion.
     *
     * @param item ItemStack to be checked.
     * @return True if the given ItemStack is a valid potion, false otherwise.
     */
    public boolean isValidPotion(ItemStack item) {
        return getPotion(item) != null;
    }

    /**
     * Get the AlchemyPotion that corresponds to the given name.
     *
     * @param name Name of the potion to be checked.
     * @return AlchemyPotion that corresponds to the given name.
     */
    public AlchemyPotion getPotion(String name) {
        return alchemyPotions.get(name);
    }

    /**
     * Get the AlchemyPotion that corresponds to the given ItemStack.
     *
     * @param item ItemStack to be checked.
     * @return AlchemyPotion that corresponds to the given ItemStack.
     */
    public AlchemyPotion getPotion(ItemStack item) {
        // Fast return if the item does not have any item meta to avoid initializing an unnecessary ItemMeta instance
        if (!item.hasItemMeta()) {
            return null;
        }

        ItemMeta itemMeta = item.getItemMeta();
        final List<AlchemyPotion> potionList = alchemyPotions.values().stream().filter(
                potion -> potion.isSimilarPotion(item, itemMeta)).toList();

        return potionList.isEmpty() ? null : potionList.get(0);
    }

    public Color generateColor(List<PotionEffect> effects) {
        if (effects != null && !effects.isEmpty()) {
            List<Color> colors = new ArrayList<>();
            for (PotionEffect effect : effects) {
                if (effect.getType().getColor() != null) {
                    colors.add(effect.getType().getColor());
                }
            }
            if (!colors.isEmpty()) {
                if (colors.size() > 1) {
                    return calculateAverageColor(colors);
                }
                return colors.get(0);
            }
        }
        return null;
    }

    public Color calculateAverageColor(List<Color> colors) {
        int red = 0;
        int green = 0;
        int blue = 0;
        for (Color color : colors) {
            red += color.getRed();
            green += color.getGreen();
            blue += color.getBlue();
        }
        return Color.fromRGB(red / colors.size(), green / colors.size(), blue / colors.size());
    }
}
