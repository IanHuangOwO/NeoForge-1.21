package com.mamechin.enchantmod.balance;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import com.mamechin.enchantmod.multiblock.altar.AltarStructure;

class BalanceTest {
    @Test
    void copiesMergeKeyByKey() {
        String merged = Balance.merge(List.of(
                "{ \"rarities\": { \"common\": 1, \"rare\": 4 }, \"enchantments\": { \"mending\": \"rare\" }, \"spin\": { \"ramp_up_ticks\": 60 } }",
                "not json",
                "{ \"rarities\": { \"rare\": 5 }, \"spin\": { \"ramp_down_ticks\": 10 } }"), message -> {});
        List<String> warnings = new ArrayList<>();
        PedestalBalance pedestal = Balance.parse(Map.of("pedestal", merged), warnings::add).pedestal();
        assertEquals(5, pedestal.weight("minecraft:mending"), "bare id means minecraft; the later weight wins");
        assertEquals(60, pedestal.rampUp(), "kept from the first copy");
        assertEquals(10, pedestal.rampDown(), "added by the second copy");
        assertTrue(warnings.isEmpty(), warnings.toString());
    }

    @Test
    void transmutations() {
        List<String> warnings = new ArrayList<>();
        PedestalBalance pedestal = Balance.parse(Map.of("pedestal", "{ \"transmutations\": {"
                + " \"minecraft:copper_block\": { \"cube\": \"enchantmod:enchant_cube_tier0\", \"result\": \"enchantmod:orichalcum_block\", \"power\": 20 },"
                + " \"minecraft:iron_block\": { \"cube\": \"enchantmod:enchant_cube_tier0\", \"power\": 5 },"
                + " \"minecraft:gold_block\": { \"cube\": \"enchantmod:enchant_cube_tier0\", \"result\": \"x:y\", \"power\": 0 } } }"), warnings::add).pedestal();
        assertEquals(Map.of("minecraft:copper_block", new PedestalBalance.Transmutation("enchantmod:enchant_cube_tier0", "enchantmod:orichalcum_block", 20)),
                pedestal.transmutations(), "only the complete one with a power of 1 or more is kept");
        assertEquals(3, warnings.size(), warnings.toString()); // no result; power 0 (the number, then the entry)
    }

    @Test
    void missingFilesKeepTheDefaults() {
        Balance b = Balance.parse(Map.of(), message -> {});
        assertEquals(PedestalBalance.DEFAULT, b.pedestal());
        assertEquals(20, b.press().ticksPerTemplate());
        assertEquals(new CubeBalance(3, 10), b.cube("enchantmod:enchant_cube_tier1", new CubeBalance(3, 10)));
        assertEquals(1, b.pedestal().weight("minecraft:sharpness"), "no rarities: every level worth 1");
        assertEquals(new Balance.Area(32, -17, 17), b.altar().tier(5).scan(), "a higher tier uses the last");
        assertEquals(AltarBalance.DEFAULT, b.altar());
    }

    @Test
    void altarTiers() {
        List<String> warnings = new ArrayList<>();
        AltarBalance s = Balance.parse(Map.of("altar", "{ \"max_allays\": 2, \"tiers\": [ { \"scan\": { \"radius\": 40, \"min_y\": -2, \"max_y\": 2 } } ] }",
                "altar_tier1", "{ \"key\": { \"@\": \"core\", \".\": \"air\", \"G\": { \"block\": \"tinted_glass\", \"part\": \"shell\" } }, \"layers\": [ [ \"G@.\" ] ] }"),
                warnings::add).altar();
        assertTrue(warnings.isEmpty(), warnings.toString());
        assertEquals(2, s.maxAllays());
        assertEquals(new Balance.Area(32, -2, 2), s.tier(2).scan(), "radius capped at 32; a tier past the scans uses the last");
        assertEquals(List.of(new AltarStructure.Cell(-1, 0, 0, AltarStructure.Kind.SHELL, "minecraft:tinted_glass"), new AltarStructure.Cell(1, 0, 0, AltarStructure.Kind.AIR, "")),
                s.tier(1).structure().cells(), "offsets from the core; bare id means minecraft");
        assertEquals(AltarBalance.DEFAULT.tier(0).structure(), s.tier(0).structure(), "a missing pattern file keeps the shipped one");
        for (String bad : List.of("{ \"tiers\": [] }", "{ \"tiers\": [ { } ] }")) {
            warnings.clear();
            assertEquals(AltarBalance.DEFAULT.tier(0).scan(), Balance.parse(Map.of("altar", bad), warnings::add).altar().tier(0).scan(), bad);
            assertEquals(1, warnings.size(), bad);
        }
        warnings.clear();
        assertEquals(AltarBalance.DEFAULT.tier(2).structure(), Balance.parse(Map.of("altar_tier2", "{ \"key\": {}, \"layers\": [] }"), warnings::add).altar().tier(2).structure());
        assertEquals(1, warnings.size(), "a wrong pattern keeps the shipped one, with a warning");
    }

    @Test
    void costGrowsExponentiallyWithTheLevel() {
        PedestalBalance pedestal = PedestalBalance.DEFAULT; // every weight 1, like Efficiency
        assertEquals(0, pedestal.cost("minecraft:efficiency", 0));
        assertEquals(2, pedestal.cost("minecraft:efficiency", 1));
        assertEquals(21, pedestal.cost("minecraft:efficiency", 5));
        assertEquals(96, pedestal.cost("minecraft:efficiency", 10));
        assertEquals(1091, pedestal.cost("minecraft:efficiency", 20));
        assertEquals(3252, pedestal.cost("minecraft:efficiency", 25));
        assertEquals(10_000_000, pedestal.cost("minecraft:efficiency", 255), "capped, never overflows");
        List<String> warnings = new ArrayList<>();
        PedestalBalance flat = Balance.parse(Map.of("pedestal", "{ \"cost\": { \"level_growth\": 1 } }"), warnings::add).pedestal();
        assertEquals(10, flat.cost("minecraft:efficiency", 5), "growth 1 is linear");
        assertTrue(warnings.isEmpty(), warnings.toString());
        assertEquals(1.19, Balance.parse(Map.of("pedestal", "{ \"cost\": { \"level_growth\": 0.5 } }"), warnings::add).pedestal().levelGrowth());
        assertEquals(1, warnings.size(), "a growth below 1 is refused");
    }

    @Test
    void heatSourcesByBlockId() {
        List<String> warnings = new ArrayList<>();
        Balance b = Balance.parse(Map.of("heat", "{ \"torch\": { \"tier\": 1 }, \"minecraft:campfire\": { \"tier\": 2, \"requires_lit\": true }, \"minecraft:dirt\": { } }"), warnings::add);
        assertEquals(new HeatBalance(1, false), b.heat().get("minecraft:torch"), "bare id means minecraft");
        assertEquals(new HeatBalance(2, true), b.heat().get("minecraft:campfire"));
        assertTrue(!b.heat().containsKey("minecraft:dirt"));
        assertEquals(1, warnings.size(), warnings.toString());
    }

    @Test
    void badValuesAreDroppedWithAWarning() {
        List<String> warnings = new ArrayList<>();
        Balance b = Balance.parse(Map.of(
                "pedestal", "{ \"spin\": { \"ramp_up_ticks\": 0 }, \"altar_search\": { \"radius\": 3 }, \"rarities\": { \"common\": 2, \"neg\": -1 }, \"default_rarity\": \"common\", \"enchantments\": { \"mending\": \"mythic\" } }",
                "cubes", "{ \"enchantmod:enchant_cube_tier0\": { \"capacity\": 9, \"max_level\": 7 }, \"enchantmod:bad\": { \"capacity\": 1 } }",
                "quills", "{ \"enchantmod:quill_tier0\": { \"xp_levels_per_book\": 2, \"rarity_odds\": [1, 2, 3, 4] }, \"enchantmod:quill_tier1\": { \"xp_levels_per_book\": 2, \"rarity_odds\": [0, 0, 0, 0] } }",
                "inkwells", "{ \"enchantmod:inkwell_tier0\": { \"ml_per_book\": 80 }, \"enchantmod:inkwell_tier1\": { \"ml_per_book\": -5 } }",
                "press", "{ \"ticks_per_template\": \"slow\" }"), warnings::add);
        assertEquals(60, b.pedestal().rampUp());
        assertEquals(PedestalBalance.DEFAULT.altarSearch(), b.pedestal().altarSearch());
        assertEquals(2, b.pedestal().weight("minecraft:mending"), "unknown rarity falls back to the default");
        assertEquals(new CubeBalance(6, 7), b.cubes().get("enchantmod:enchant_cube_tier0"), "capacity capped at the press's six slots");
        assertTrue(!b.cubes().containsKey("enchantmod:bad"));
        assertEquals(new QuillBalance(2, List.of(1, 2, 3, 4)), b.quills().get("enchantmod:quill_tier0"));
        assertTrue(!b.quills().containsKey("enchantmod:quill_tier1"), "all-zero odds are refused");
        assertEquals(new InkwellBalance(80), b.inkwells().get("enchantmod:inkwell_tier0"));
        assertTrue(!b.inkwells().containsKey("enchantmod:inkwell_tier1"));
        assertEquals(20, b.press().ticksPerTemplate());
        assertEquals(10, warnings.size(), warnings.toString());
    }

    @Test
    void bookCapsPerTierAndTheSwitch() {
        Balance d = Balance.parse(Map.of(), message -> {});
        assertEquals(2, d.books().cap(0));
        assertEquals(16, d.books().cap(7), "a higher tier uses the last cap");
        List<String> warnings = new ArrayList<>();
        Balance off = Balance.parse(Map.of("books", "{ \"limit_enabled\": false, \"max_levels\": [ 3, 0 ] }"), warnings::add);
        assertEquals(-1, off.books().cap(0), "switched off");
        assertEquals(BooksBalance.DEFAULT.maxLevels(), off.books().maxLevels(), "a cap below 1 drops the list");
        assertEquals(1, warnings.size());
    }

    @Test
    void yggdrasilStagesByAge() {
        YggdrasilBalance y = Balance.parse(Map.of(), m -> {}).yggdrasil();
        assertEquals("seed", y.stage(0).name());
        assertEquals("seed", y.stage(9).name());
        assertEquals("sprout", y.stage(10).name());
        assertEquals("yggdrasil", y.stage(5000).name());
        List<String> warnings = new ArrayList<>();
        YggdrasilBalance bad = Balance.parse(Map.of("yggdrasil", "{ \"stages\": [ { \"name\": \"a\", \"age\": 5, \"year_cost\": 1, \"xp_per_power\": 1, \"check_seconds\": 1 } ] }"), warnings::add).yggdrasil();
        assertEquals(YggdrasilBalance.DEFAULT, bad, "a first stage not at age 0 is refused");
        assertEquals(1, warnings.size());
    }
}
