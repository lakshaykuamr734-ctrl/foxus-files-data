package com.example.domain.tree

import androidx.compose.ui.graphics.Color

/**
 * Tree growth stage identifiers
 */
enum class GrowthStage(val title: String, val minProgress: Float, val maxProgress: Float) {
    SEED("Seed", 0.0f, 0.10f),
    SPROUT("Sprout", 0.10f, 0.30f),
    YOUNG_PLANT("Young Plant", 0.30f, 0.60f),
    GROWING_TREE("Growing Tree", 0.60f, 0.90f),
    MATURE("Mature Tree", 0.90f, 1.0f);

    companion object {
        fun fromProgress(progress: Float): GrowthStage {
            val p = progress.coerceIn(0f, 1f)
            return when {
                p >= 0.90f -> MATURE
                p >= 0.60f -> GROWING_TREE
                p >= 0.30f -> YOUNG_PLANT
                p >= 0.10f -> SPROUT
                else -> SEED
            }
        }
    }
}

/**
 * Withered stage based on interrupted session progress
 */
enum class WitherStage(val title: String) {
    WITHERED_SPROUT("Wilted Sprout"),
    WITHERED_YOUNG_PLANT("Wilted Young Plant"),
    WITHERED_GROWING_TREE("Partially Withered Tree"),
    WITHERED_MATURE("Damaged Near-Mature Tree");

    companion object {
        fun fromProgress(progress: Float): WitherStage {
            val p = progress.coerceIn(0f, 1f)
            return when {
                p >= 0.75f -> WITHERED_MATURE
                p >= 0.50f -> WITHERED_GROWING_TREE
                p >= 0.25f -> WITHERED_YOUNG_PLANT
                else -> WITHERED_SPROUT
            }
        }
    }
}

/**
 * Distinct visual theme definition for each tree in the FocusForest universe.
 */
data class TreeVisualPalette(
    val primaryFoliage: Color,
    val secondaryFoliage: Color,
    val foliageHighlight: Color,
    val barkTone: Color,
    val barkTender: Color,
    val seedColor: Color,
    val seedGlow: Color,
    val auraColor: Color,
    val witherFoliage: Color,
    val witherBark: Color,
    val isBlossom: Boolean = false,
    val isGlowing: Boolean = false,
    val customParticleColor: Color? = null
)

/**
 * Model representing a species in the Tree Collection.
 */
data class TreeCatalogItem(
    val id: String,
    val name: String,
    val titleDescription: String,
    val poeticDescription: String,
    val unlockMethod: String, // "FREE", "CODE"
    val codePrefix: String,
    val palette: TreeVisualPalette
) {
    /**
     * Common short species noun (e.g. "Sakura", "Golden", "Love")
     */
    val speciesBaseName: String
        get() = when (id) {
            "tree_love" -> "Love"
            "tree_default" -> "Emerald Oak"
            "tree_sakura" -> "Sakura"
            "tree_golden" -> "Golden"
            "tree_autumn" -> "Autumn"
            "tree_moonlight" -> "Moonlight"
            "tree_mystic" -> "Wisteria"
            "tree_blossom" -> "Crystal"
            "tree_birch" -> "Silver Birch"
            "tree_scarlet" -> "Scarlet"
            "tree_spirit" -> "Guardian"
            "tree_peacock" -> "Peacock Celestia"
            else -> if (name.endsWith(" Tree", ignoreCase = true)) name.removeSuffix(" Tree").trim() else name
        }

    /**
     * Specific stage title for this tree species (e.g. "Sakura Seed", "Sakura Sprout", etc.)
     */
    fun getStageTitle(progress: Float): String {
        val stage = GrowthStage.fromProgress(progress)
        return when (stage) {
            GrowthStage.SEED -> "$speciesBaseName Seed"
            GrowthStage.SPROUT -> "$speciesBaseName Sprout"
            GrowthStage.YOUNG_PLANT -> if (id == "tree_love") "Twin Heart Sapling" else "$speciesBaseName Young Plant"
            GrowthStage.GROWING_TREE -> if (id == "tree_love") "Growing Heart Tree" else "$speciesBaseName Growing Tree"
            GrowthStage.MATURE -> when (id) {
                "tree_sakura" -> "Mature Sakura Tree"
                else -> "Mature $name"
            }
        }
    }

    /**
     * Botanical description tailored to this species and current progress
     */
    fun getStageDescription(progress: Float): String {
        val stage = GrowthStage.fromProgress(progress)
        return when (stage) {
            GrowthStage.SEED -> when (id) {
                "tree_love" -> "Heart seed settling into fertile soil"
                "tree_sakura" -> "Cherry blossom seed resting in soil"
                "tree_golden" -> "Luminous solar acorn absorbing earth nutrients"
                "tree_autumn" -> "Winged maple seed settled in rich soil"
                "tree_moonlight" -> "Silvery willow seed waking in quiet night"
                "tree_mystic" -> "Violet wisteria pod pulsing with calm energy"
                "tree_blossom" -> "Luminous crystal seed drawing vitality"
                "tree_birch" -> "Slender silver-birch seed rooting in moss"
                "tree_scarlet" -> "Ember-red flame seed warming in soil"
                "tree_spirit" -> "Ancient guardian acorn stirring in deep earth"
                "tree_peacock" -> "Iridescent sapphire-gold seed humming softly in starlit soil"
                else -> "Resilient emerald acorn settling into fertile soil"
            }
            GrowthStage.SPROUT -> when (id) {
                "tree_love" -> "Twin heart shoots arching toward each other"
                "tree_sakura" -> "Tender pink cherry shoot and bud emerging"
                "tree_golden" -> "Golden-amber shoot reaching toward warm light"
                "tree_autumn" -> "Red-tipped maple cotyledons unfurling"
                "tree_moonlight" -> "Ethereal cool-blue willow shoot emerging"
                "tree_mystic" -> "Violet shoot unfolding delicate wisteria leaves"
                "tree_blossom" -> "Translucent cyan-mint shoot catching starlight"
                "tree_birch" -> "Slender pale-barked shoot unfurling silver leaves"
                "tree_scarlet" -> "Fiery crimson shoot rising with ember tips"
                "tree_spirit" -> "Sturdy ancient shoot rising from emerald moss"
                "tree_peacock" -> "Teal-gold crested shoot shimmering with peacock iridescence"
                else -> "Sturdy emerald oak shoot unfurling fresh leaves"
            }
            GrowthStage.YOUNG_PLANT -> when (id) {
                "tree_love" -> "Heart boughs forming with first rose clusters"
                "tree_sakura" -> "Curved cherry boughs with soft pink buds"
                "tree_golden" -> "Warm golden branches bathed in sunlight"
                "tree_autumn" -> "Angular branches with fiery amber maple leaves"
                "tree_moonlight" -> "Arched willow trunk with cascading blue strands"
                "tree_mystic" -> "Sculpted boughs sprouting hanging violet clusters"
                "tree_blossom" -> "Slender crystalline limbs glowing softly"
                "tree_birch" -> "Slender silver-white trunk with airy sage leaves"
                "tree_scarlet" -> "Sweeping boughs layered with scarlet plumes"
                "tree_spirit" -> "Gnarled ancient limbs with mossy bark ridges"
                "tree_peacock" -> "Indigo boughs gilded with sap veins and shimmering turquoise buds"
                else -> "Broad oak sapling forming layered green tiers"
            }
            GrowthStage.GROWING_TREE -> when (id) {
                "tree_love" -> "Unmistakable heart crown blossoming with roses"
                "tree_sakura" -> "Graceful cherry boughs laden with pink blossom clouds"
                "tree_golden" -> "Broad golden canopy shimmering in warm light"
                "tree_autumn" -> "Vibrant autumn canopy ablaze with crimson and amber"
                "tree_moonlight" -> "Cascading weeping willow draped in cool blue fronds"
                "tree_mystic" -> "Spreading canopy draped in hanging violet wisteria"
                "tree_blossom" -> "Luminous fantasy crown shimmering with crystal blooms"
                "tree_birch" -> "Graceful silver birch swaying with airy foliage"
                "tree_scarlet" -> "Wind-swept scarlet flame crown glowing with warmth"
                "tree_spirit" -> "Majestic guardian tree with intricate spreading boughs"
                "tree_peacock" -> "Iridescent feather-fan fronds blooming around an arched imperial perch"
                else -> "Broad, dense layered green oak canopy flourishing"
            }
            GrowthStage.MATURE -> when (id) {
                "tree_love" -> "Mature Tree of LOVE • Magnificent Heart"
                "tree_sakura" -> "Mature Sakura Blossom • Full Cherry Canopy"
                "tree_golden" -> "Mature Golden Sunlight • Radiant Dawn"
                "tree_autumn" -> "Mature Autumn Maple • Amber & Crimson"
                "tree_moonlight" -> "Mature Moonlight Willow • Cool Serenity"
                "tree_mystic" -> "Mature Mystic Wisteria • Hanging Violet Blooms"
                "tree_blossom" -> "Mature Crystal Bloom • Luminous Grace"
                "tree_birch" -> "Mature Silver Birch • Slender Elegance"
                "tree_scarlet" -> "Mature Scarlet Flame • Living Embers"
                "tree_spirit" -> "Mature Ancient Guardian • Elder Sanctuary"
                "tree_peacock" -> "Mature Royal Peacock Celestia • Crowned Sanctuary"
                else -> "Mature Emerald Oak • Broad Layered Canopy"
            }
        }
    }

    /**
     * Wither title preserving the specific tree identity (e.g. "Wilted Sakura Sprout", "Partially Withered Tree of LOVE")
     */
    fun getWitherTitle(progress: Float): String {
        val stage = WitherStage.fromProgress(progress)
        return when (stage) {
            WitherStage.WITHERED_SPROUT -> "Wilted $speciesBaseName Sprout"
            WitherStage.WITHERED_YOUNG_PLANT -> if (id == "tree_love") "Wilted Heart Plant" else "Wilted $speciesBaseName Plant"
            WitherStage.WITHERED_GROWING_TREE -> if (id == "tree_sakura") "Withered Sakura Tree" else "Withered $name"
            WitherStage.WITHERED_MATURE -> if (id == "tree_sakura") "Damaged Sakura Tree" else "Damaged $name"
        }
    }
}

/**
 * Centralized Tree Catalog containing 10 genuinely distinct tree species (plus VIP Tree of LOVE).
 */
object TreeCatalog {
    const val DEFAULT_TREE_ID = "tree_default"

    val EMERALD_OAK = TreeCatalogItem(
        id = DEFAULT_TREE_ID,
        name = "Emerald Oak",
        titleDescription = "Broad Layered Green Canopy",
        poeticDescription = "A grounded, broad-crowned emerald oak with dense layered foliage that embodies steady, patient concentration.",
        unlockMethod = "FREE",
        codePrefix = "NONE",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFF1E6B3A),
            secondaryFoliage = Color(0xFF339652),
            foliageHighlight = Color(0xFF8DEB75),
            barkTone = Color(0xFF4E3629),
            barkTender = Color(0xFF6B4C3B),
            seedColor = Color(0xFF7D5A3C),
            seedGlow = Color(0x668DEB75),
            auraColor = Color(0x3347C757),
            witherFoliage = Color(0xFF795548),
            witherBark = Color(0xFF3E2723)
        )
    )

    // Backwards-compatible alias
    val DEFAULT_TREE = EMERALD_OAK

    val SAKURA_TREE = TreeCatalogItem(
        id = "tree_sakura",
        name = "Sakura Blossom",
        titleDescription = "Curved Boughs & Pink Blossoms",
        poeticDescription = "Gracefully curved cherry boughs draped in layered pink blossoms. Brings a tranquil, mindful atmosphere to every session.",
        unlockMethod = "CODE",
        codePrefix = "SAKU",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFFD84B7E),
            secondaryFoliage = Color(0xFFF078A2),
            foliageHighlight = Color(0xFFFFD6E5),
            barkTone = Color(0xFF462B2B),
            barkTender = Color(0xFF6A4545),
            seedColor = Color(0xFFAD1457),
            seedGlow = Color(0x88F8BBD0),
            auraColor = Color(0x44F06292),
            witherFoliage = Color(0xFF8D6E63),
            witherBark = Color(0xFF3E2723),
            isBlossom = true,
            customParticleColor = Color(0xCCFFD6E5)
        )
    )

    val GOLDEN_TREE = TreeCatalogItem(
        id = "tree_golden",
        name = "Golden Sunlight",
        titleDescription = "Golden Leaves & Warm Highlights",
        poeticDescription = "Broad radiant foliage bathed in warm dawn sunlight. Symbolizes deep focus and golden hours of achievement.",
        unlockMethod = "CODE",
        codePrefix = "GOLD",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFFD98200),
            secondaryFoliage = Color(0xFFFFB820),
            foliageHighlight = Color(0xFFFFF3A8),
            barkTone = Color(0xFF5D3F2E),
            barkTender = Color(0xFF855E42),
            seedColor = Color(0xFFE68A00),
            seedGlow = Color(0x88FFE082),
            auraColor = Color(0x44FFCA28),
            witherFoliage = Color(0xFF8D6E63),
            witherBark = Color(0xFF422F29),
            customParticleColor = Color(0xDDFFF3A8)
        )
    )

    val AUTUMN_TREE = TreeCatalogItem(
        id = "tree_autumn",
        name = "Autumn Maple",
        titleDescription = "Amber, Orange & Red Foliage",
        poeticDescription = "Crisp maple leaves layered in rich crimson, burnt orange, and warm amber. Built for focused seasonal afternoons.",
        unlockMethod = "CODE",
        codePrefix = "AUTO",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFFC63614),
            secondaryFoliage = Color(0xFFEF6C1A),
            foliageHighlight = Color(0xFFFFC266),
            barkTone = Color(0xFF472E25),
            barkTender = Color(0xFF6A4738),
            seedColor = Color(0xFFBF360C),
            seedGlow = Color(0x88FFAB91),
            auraColor = Color(0x44FF7043),
            witherFoliage = Color(0xFF5D4037),
            witherBark = Color(0xFF3E2723),
            customParticleColor = Color(0xCCFFC266)
        )
    )

    val MOONLIGHT_TREE = TreeCatalogItem(
        id = "tree_moonlight",
        name = "Moonlight Willow",
        titleDescription = "Flowing Boughs & Cool Blue Foliage",
        poeticDescription = "Flowing weeping willow strands draped in cool nocturnal moonlight blue. Ideal for calm, late-night study.",
        unlockMethod = "CODE",
        codePrefix = "MOON",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFF28558A),
            secondaryFoliage = Color(0xFF4F8CC9),
            foliageHighlight = Color(0xFFC4E4FF),
            barkTone = Color(0xFF2A3642),
            barkTender = Color(0xFF465A6E),
            seedColor = Color(0xFF1F4270),
            seedGlow = Color(0x88B8E1FF),
            auraColor = Color(0x444F8CC9),
            witherFoliage = Color(0xFF455A64),
            witherBark = Color(0xFF212121),
            isGlowing = true,
            customParticleColor = Color(0xCCC4E4FF)
        )
    )

    val MYSTIC_TREE = TreeCatalogItem(
        id = "tree_mystic",
        name = "Mystic Wisteria",
        titleDescription = "Hanging Violet Flower Clusters",
        poeticDescription = "Sculptural twilight boughs draped in cascading violet wisteria racemes with subtle luminous blooms.",
        unlockMethod = "CODE",
        codePrefix = "MYST",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFF5A2B9C),
            secondaryFoliage = Color(0xFF8C54D6),
            foliageHighlight = Color(0xFFE9D2FF),
            barkTone = Color(0xFF362447),
            barkTender = Color(0xFF583D73),
            seedColor = Color(0xFF4A148C),
            seedGlow = Color(0x88E1BEE7),
            auraColor = Color(0x448E24AA),
            witherFoliage = Color(0xFF4E342E),
            witherBark = Color(0xFF1A0033),
            isGlowing = true,
            customParticleColor = Color(0xCCE9D2FF)
        )
    )

    val CRYSTAL_BLOOM_TREE = TreeCatalogItem(
        id = "tree_blossom",
        name = "Crystal Bloom",
        titleDescription = "Luminous Fantasy Foliage",
        poeticDescription = "Delicate iridescent crystal-petal blooms shimmering softly over silver-jade boughs in a quiet ethereal glow.",
        unlockMethod = "CODE",
        codePrefix = "BLOS",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFF1A9E96),
            secondaryFoliage = Color(0xFF5EE8DA),
            foliageHighlight = Color(0xFFE4FFF9),
            barkTone = Color(0xFF2B4749),
            barkTender = Color(0xFF4B7578),
            seedColor = Color(0xFF15857E),
            seedGlow = Color(0x8899FFF2),
            auraColor = Color(0x445EE8DA),
            witherFoliage = Color(0xFF546E7A),
            witherBark = Color(0xFF263238),
            isBlossom = true,
            isGlowing = true,
            customParticleColor = Color(0xCCAEFFF4)
        )
    )

    // Backwards-compatible alias
    val BLOSSOM_TREE = CRYSTAL_BLOOM_TREE

    val SILVER_BIRCH_TREE = TreeCatalogItem(
        id = "tree_birch",
        name = "Silver Birch",
        titleDescription = "Slender Trunk & Silver-Green Foliage",
        poeticDescription = "Graceful slender chalk-silver trunks with delicate dark striations and airy silver-green spring leaf clusters.",
        unlockMethod = "CODE",
        codePrefix = "BIRC",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFF4A8B63),
            secondaryFoliage = Color(0xFF7EC98F),
            foliageHighlight = Color(0xFFD6F7D8),
            barkTone = Color(0xFFD6DDD8),
            barkTender = Color(0xFF9AA79E),
            seedColor = Color(0xFF6A8A73),
            seedGlow = Color(0x77C8F5CF),
            auraColor = Color(0x337EC98F),
            witherFoliage = Color(0xFF7D7B68),
            witherBark = Color(0xFF8C8F8B),
            customParticleColor = Color(0xCCD6F7D8)
        )
    )

    val SCARLET_FLAME_TREE = TreeCatalogItem(
        id = "tree_scarlet",
        name = "Scarlet Flame",
        titleDescription = "Red-Orange Layered Canopy",
        poeticDescription = "Wind-sculpted sweeping limbs crowned in layered scarlet and ember-orange plumes that radiate creative intensity.",
        unlockMethod = "CODE",
        codePrefix = "SCAR",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFFB51E1E),
            secondaryFoliage = Color(0xFFF2542D),
            foliageHighlight = Color(0xFFFFB76B),
            barkTone = Color(0xFF3A2422),
            barkTender = Color(0xFF5E3934),
            seedColor = Color(0xFF9E1616),
            seedGlow = Color(0x88FF8A50),
            auraColor = Color(0x44F2542D),
            witherFoliage = Color(0xFF5D4037),
            witherBark = Color(0xFF2B1D1B),
            customParticleColor = Color(0xCCFFB76B)
        )
    )

    val ANCIENT_GUARDIAN_TREE = TreeCatalogItem(
        id = "tree_spirit",
        name = "Ancient Guardian",
        titleDescription = "Broad Canopy & Intricate Branches",
        poeticDescription = "A monumental elder sanctuary tree with gnarled buttress roots, intricate twisting limbs, and glowing mossy foliage.",
        unlockMethod = "CODE",
        codePrefix = "SPIR",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFF0E5C48),
            secondaryFoliage = Color(0xFF22946E),
            foliageHighlight = Color(0xFF8DEB75),
            barkTone = Color(0xFF2D3B2C),
            barkTender = Color(0xFF4B6648),
            seedColor = Color(0xFF0A4A3A),
            seedGlow = Color(0x888DEB75),
            auraColor = Color(0x4422946E),
            witherFoliage = Color(0xFF37474F),
            witherBark = Color(0xFF212121),
            isGlowing = true,
            customParticleColor = Color(0xCCB4F5A4)
        )
    )

    // Backwards-compatible alias
    val FOREST_SPIRIT_TREE = ANCIENT_GUARDIAN_TREE

    val TREE_OF_LOVE = TreeCatalogItem(
        id = "tree_love",
        name = "Tree of LOVE",
        titleDescription = "Grand Heart-Shaped Crown of Blossoms",
        poeticDescription = "A magnificent living tree whose organic branches and lush rose-pink blossoms grow into a large, unmistakable heart. A romantic celebration of deep concentration and devotion.",
        unlockMethod = "CODE",
        codePrefix = "LOVE",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFFE91E63),     // Radiant romantic rose
            secondaryFoliage = Color(0xFFF06292),   // Soft blush pink
            foliageHighlight = Color(0xFFFF80AB),   // Glowing blossom highlight
            barkTone = Color(0xFF4E342E),           // Rich warm cocoa/espresso wood
            barkTender = Color(0xFF8D6E63),         // Warm caramel sapling wood
            seedColor = Color(0xFFAD1457),          // Deep ruby love seed
            seedGlow = Color(0xAAFF4081),           // Radiant romantic pink glow
            auraColor = Color(0x44E91E63),          // Warm heart halo
            witherFoliage = Color(0xFF8D6E63),      // Wilted rose dried foliage
            witherBark = Color(0xFF3E2723),         // Dry weathered bark
            isBlossom = true,
            isGlowing = true,
            customParticleColor = Color(0xDDFF4081) // Floating glowing heart petals
        )
    )

    val ROYAL_PEACOCK_TREE = TreeCatalogItem(
        id = "tree_peacock",
        name = "Royal Peacock Celestia",
        titleDescription = "Iridescent Sapphire-Gold Canopy & Perched Peacock",
        poeticDescription = "A regal iridescent sanctuary of sapphire, peacock teal, and spun imperial gold—graced by a royal peacock resting serenely on its gilded branch. Unlocks automatically after completing any 2-hour focus session, or via exclusive royal code.",
        unlockMethod = "CODE",
        codePrefix = "PCK2H",
        palette = TreeVisualPalette(
            primaryFoliage = Color(0xFF0A6B78),     // Imperial peacock sapphire-teal
            secondaryFoliage = Color(0xFF17D4C9),   // Iridescent turquoise sheen
            foliageHighlight = Color(0xFFFFD86B),   // Sunburst royal gold accent
            barkTone = Color(0xFF231E3E),           // Deep twilight velvet-indigo bark
            barkTender = Color(0xFF56478A),         // Iridescent plum-amethyst bark ridge
            seedColor = Color(0xFF0E8899),          // Iridescent teal jewel seed
            seedGlow = Color(0xAA17D4C9),           // Radiant cyan-gold glow
            auraColor = Color(0x5517D4C9),          // Celestial peacock aura
            witherFoliage = Color(0xFF4E5B66),      // Faded slate-teal foliage
            witherBark = Color(0xFF1E1B29),         // Darkened indigo bark
            isBlossom = true,
            isGlowing = true,
            customParticleColor = Color(0xDDFFD86B) // Floating imperial gold & cyan motes
        )
    )

    val ALL_TREES: List<TreeCatalogItem> = listOf(
        EMERALD_OAK,
        SAKURA_TREE,
        GOLDEN_TREE,
        AUTUMN_TREE,
        MOONLIGHT_TREE,
        MYSTIC_TREE,
        CRYSTAL_BLOOM_TREE,
        SILVER_BIRCH_TREE,
        SCARLET_FLAME_TREE,
        ANCIENT_GUARDIAN_TREE,
        TREE_OF_LOVE,
        ROYAL_PEACOCK_TREE
    )

    private val treeMap = ALL_TREES.associateBy { it.id }

    fun findById(id: String?): TreeCatalogItem {
        return treeMap[id] ?: EMERALD_OAK
    }

    fun findBySpeciesOrId(speciesOrId: String?): TreeCatalogItem {
        if (speciesOrId == null) return EMERALD_OAK
        treeMap[speciesOrId]?.let { return it }
        val normalized = speciesOrId.uppercase()
        return when {
            normalized.contains("LOVE") -> TREE_OF_LOVE
            normalized.contains("SAKURA") -> SAKURA_TREE
            normalized.contains("GOLD") -> GOLDEN_TREE
            normalized.contains("AUTUMN") || normalized.contains("MAPLE") -> AUTUMN_TREE
            normalized.contains("MOON") || normalized.contains("WILLOW") -> MOONLIGHT_TREE
            normalized.contains("MYSTIC") || normalized.contains("WISTERIA") -> MYSTIC_TREE
            normalized.contains("CRYSTAL") || normalized.contains("BLOSSOM") -> CRYSTAL_BLOOM_TREE
            normalized.contains("BIRCH") -> SILVER_BIRCH_TREE
            normalized.contains("SCARLET") || normalized.contains("FLAME") -> SCARLET_FLAME_TREE
            normalized.contains("GUARDIAN") || normalized.contains("ANCIENT") || normalized.contains("SPIRIT") -> ANCIENT_GUARDIAN_TREE
            normalized.contains("PEACOCK") || normalized.contains("CELESTIA") || normalized.contains("ROYAL") -> ROYAL_PEACOCK_TREE
            else -> EMERALD_OAK
        }
    }
}
