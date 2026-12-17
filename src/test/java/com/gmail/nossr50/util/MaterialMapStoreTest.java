package com.gmail.nossr50.util;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.util.Set;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class MaterialMapStoreTest {

    @Nested
    class PickaxeTargets {
        /**
         * Super Breaker only speeds through blocks registered as pickaxe targets, and these are
         * newer than the compile API, so nothing but their key strings can register them.
         */
        @ParameterizedTest
        @ValueSource(strings = {
                "brittle_ice",
                "icicle",
                "ice_crystal",
                "packed_ice_bricks",
                "packed_ice_brick_stairs",
                "packed_ice_brick_slab",
                "packed_ice_brick_wall",
                "chiseled_packed_ice",
                "calcite_pillar",
                "calcite_stairs",
                "calcite_slab",
                "calcite_wall",
                "polished_calcite",
                "polished_calcite_stairs",
                "polished_calcite_slab",
                "polished_calcite_wall",
                "polished_calcite_bricks",
                "polished_calcite_brick_stairs",
                "polished_calcite_brick_slab",
                "polished_calcite_brick_wall",
                "chiseled_soulshale"
        })
        void deepFreezeBlocksShouldBePickaxeTargets(final String blockKey) {
            // Given - a fully populated material map store
            final MaterialMapStore store = new MaterialMapStore();

            // When - a block added in Minecraft 26.4 is looked up
            // Then - it is a pickaxe target
            assertThat(store.isIntendedToolPickaxe(blockKey)).isTrue();
        }

        /** Chains became iron chains in newer versions, and both versions are supported. */
        @ParameterizedTest
        @ValueSource(strings = {"chain", "iron_chain", "end_stone_bricks"})
        void chainsAndEndStoneBricksShouldBePickaxeTargets(final String blockKey) {
            // Given - a fully populated material map store
            final MaterialMapStore store = new MaterialMapStore();

            // When - the block is looked up
            // Then - it is a pickaxe target
            assertThat(store.isIntendedToolPickaxe(blockKey)).isTrue();
        }

        @Test
        void amethystBlockShouldBePickaxeTarget() {
            // Given - a fully populated material map store
            final MaterialMapStore store = new MaterialMapStore();

            // When - an amethyst block is looked up by its game name, not its display name
            // Then - it is a pickaxe target
            assertThat(store.isIntendedToolPickaxe("amethyst_block")).isTrue();
        }

        /** Snow bricks need a shovel, so they must stay out of the pickaxe register. */
        @ParameterizedTest
        @ValueSource(strings = {
                "snow_bricks",
                "snow_brick_stairs",
                "snow_brick_slab",
                "snow_brick_wall"
        })
        void snowBricksShouldNotBePickaxeTargets(final String blockKey) {
            // Given - a fully populated material map store
            final MaterialMapStore store = new MaterialMapStore();

            // When - a snow brick block is looked up
            // Then - it is not a pickaxe target
            assertThat(store.isIntendedToolPickaxe(blockKey)).isFalse();
        }
    }

    @Nested
    class TreeFellerRegisters {
        /**
         * A shelf mushroom grows on a log and vanilla pops it when that log goes, so Tree Feller
         * has to both break it and hand over its drop instead of putting it on the leaf roll.
         */
        @Test
        void shelfMushroomShouldBeDestructibleAndGuaranteedDrop() {
            // Given - a fully populated material map store
            final MaterialMapStore store = new MaterialMapStore();

            // When - shelf mushroom is looked up in both Tree Feller registers
            // Then - it is destructible and its drop is guaranteed
            assertThat(store.isTreeFellerDestructible("shelf_mushroom")).isTrue();
            assertThat(store.isTreeFellerGuaranteedDrop("shelf_mushroom")).isTrue();
        }

        /**
         * The guaranteed drop register is a narrow carve out; leaves must keep rolling for their
         * drop or Tree Feller would bury the player in leaf blocks.
         */
        @Test
        void leavesShouldNotBeGuaranteedDrop() {
            // Given - a fully populated material map store
            final MaterialMapStore store = new MaterialMapStore();

            // When - oak leaves are looked up in both Tree Feller registers
            // Then - they are destructible but stay on the drop roll
            assertThat(store.isTreeFellerGuaranteedDrop("oak_leaves")).isFalse();
            assertThat(store.isTreeFellerDestructible("oak_leaves")).isTrue();
        }

        /**
         * Tree Feller only consults the guaranteed drop register inside its non-wood branch,
         * which a block reaches only after passing the destructible check. An entry that is
         * guaranteed but not destructible would never be looked at, so the registers have to
         * stay in step.
         */
        @Test
        void guaranteedDropEntriesShouldAllBeDestructible()
                throws NoSuchFieldException, IllegalAccessException {
            // Given - a fully populated material map store
            final MaterialMapStore store = new MaterialMapStore();

            // When - the guaranteed drop register is read directly
            final Field guaranteedDropField = MaterialMapStore.class
                    .getDeclaredField("treeFellerGuaranteedDropWhiteList");
            guaranteedDropField.setAccessible(true);
            @SuppressWarnings("unchecked")
            final Set<String> guaranteedDrops = (Set<String>) guaranteedDropField.get(store);

            // Then - the register carries entries and each one is destructible as well
            assertThat(guaranteedDrops).isNotEmpty();
            assertThat(guaranteedDrops).allSatisfy(entry ->
                    assertThat(store.isTreeFellerDestructible(entry))
                            .as("%s must also be Tree Feller destructible", entry).isTrue());
        }
    }
}
