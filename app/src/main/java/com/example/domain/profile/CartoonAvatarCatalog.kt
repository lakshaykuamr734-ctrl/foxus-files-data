package com.example.domain.profile

import kotlin.math.absoluteValue

data class CartoonAvatarCharacter(
    val id: String,
    val label: String,
    val tagline: String,
    val skinColorArgb: Long,
    val hairColorArgb: Long,
    val outfitColorArgb: Long,
    val detailColorArgb: Long
)

data class CartoonAvatarBackdrop(
    val id: String,
    val label: String,
    val topColorArgb: Long,
    val bottomColorArgb: Long,
    val ringColorArgb: Long
)

data class ParsedCartoonAvatar(
    val character: CartoonAvatarCharacter,
    val backdrop: CartoonAvatarBackdrop
)

object CartoonAvatarCatalog {
    const val CARTOON_PREFIX = "cartoon:"
    const val GOOGLE_PHOTO_MODE = "photo"
    const val INITIAL_MODE = "initial"
    const val DEFAULT_CHARACTER_ID = "cool_shades"
    const val DEFAULT_BACKDROP_ID = "sunny_yellow"

    val BACKDROPS: List<CartoonAvatarBackdrop> = listOf(
        CartoonAvatarBackdrop(
            id = "sunny_yellow",
            label = "Sunny Gold",
            topColorArgb = 0xFFF7D63E,
            bottomColorArgb = 0xFFEBC01A,
            ringColorArgb = 0xFF141816
        ),
        CartoonAvatarBackdrop(
            id = "emerald",
            label = "Emerald",
            topColorArgb = 0xFF28B86A,
            bottomColorArgb = 0xFF136B3B,
            ringColorArgb = 0xFF8DEB75
        ),
        CartoonAvatarBackdrop(
            id = "mint",
            label = "Mint",
            topColorArgb = 0xFF5AE8AE,
            bottomColorArgb = 0xFF219E6E,
            ringColorArgb = 0xFF141816
        ),
        CartoonAvatarBackdrop(
            id = "sky",
            label = "Sky Blue",
            topColorArgb = 0xFF5DC4FF,
            bottomColorArgb = 0xFF2786D9,
            ringColorArgb = 0xFF141816
        ),
        CartoonAvatarBackdrop(
            id = "coral",
            label = "Coral",
            topColorArgb = 0xFFFF8364,
            bottomColorArgb = 0xFFD94D30,
            ringColorArgb = 0xFF141816
        ),
        CartoonAvatarBackdrop(
            id = "obsidian",
            label = "Obsidian",
            topColorArgb = 0xFF2B3730,
            bottomColorArgb = 0xFF121815,
            ringColorArgb = 0xFFA5F0B2
        )
    )

    val CHARACTERS: List<CartoonAvatarCharacter> = listOf(
        CartoonAvatarCharacter(
            id = "cool_shades",
            label = "Cool Shades",
            tagline = "Locked-in & unbothered",
            skinColorArgb = 0xFFE9BA94,
            hairColorArgb = 0xFF121417,
            outfitColorArgb = 0xFF111315,
            detailColorArgb = 0xFFF7D63E
        ),
        CartoonAvatarCharacter(
            id = "focus_girl",
            label = "Study Ace",
            tagline = "Deep session champion",
            skinColorArgb = 0xFFF0C4A0,
            hairColorArgb = 0xFF15161A,
            outfitColorArgb = 0xFF195E40,
            detailColorArgb = 0xFF8DEB75
        ),
        CartoonAvatarCharacter(
            id = "hoodie_coder",
            label = "Hoodie Dev",
            tagline = "Late-night builder",
            skinColorArgb = 0xFFDCA67E,
            hairColorArgb = 0xFF16181C,
            outfitColorArgb = 0xFF1D4ED8,
            detailColorArgb = 0xFF60A5FA
        ),
        CartoonAvatarCharacter(
            id = "scholar_glasses",
            label = "Scholar",
            tagline = "Sharp focus strategist",
            skinColorArgb = 0xFFF2C9A8,
            hairColorArgb = 0xFF271B15,
            outfitColorArgb = 0xFF151817,
            detailColorArgb = 0xFFFFD56B
        ),
        CartoonAvatarCharacter(
            id = "cap_sprinter",
            label = "Cap Kid",
            tagline = "Streak defender",
            skinColorArgb = 0xFFD1966C,
            hairColorArgb = 0xFF141518,
            outfitColorArgb = 0xFF1E7B4E,
            detailColorArgb = 0xFF8DEB75
        ),
        CartoonAvatarCharacter(
            id = "zen_monk",
            label = "Zen Focus",
            tagline = "Calm mind master",
            skinColorArgb = 0xFFE7B690,
            hairColorArgb = 0xFF181A1D,
            outfitColorArgb = 0xFF1B3A2C,
            detailColorArgb = 0xFF5FE3B8
        ),
        CartoonAvatarCharacter(
            id = "beanie_artist",
            label = "Beanie Chill",
            tagline = "Lo-Fi study vibes",
            skinColorArgb = 0xFFECBE9A,
            hairColorArgb = 0xFF241C18,
            outfitColorArgb = 0xFF16171B,
            detailColorArgb = 0xFFFF8364
        ),
        CartoonAvatarCharacter(
            id = "cyber_ace",
            label = "Ekuu Pilot",
            tagline = "AI-assisted scholar",
            skinColorArgb = 0xFFE2B08A,
            hairColorArgb = 0xFF101815,
            outfitColorArgb = 0xFF121614,
            detailColorArgb = 0xFF8DEB75
        )
    )

    fun encode(
        characterId: String = DEFAULT_CHARACTER_ID,
        backdropId: String = DEFAULT_BACKDROP_ID
    ): String {
        val safeChar = findCharacter(characterId).id
        val safeBackdrop = findBackdrop(backdropId).id
        return "$CARTOON_PREFIX$safeChar:$safeBackdrop"
    }

    fun isCartoonAvatarId(raw: String): Boolean = raw.startsWith(CARTOON_PREFIX)

    fun parse(raw: String): ParsedCartoonAvatar? {
        if (!raw.startsWith(CARTOON_PREFIX)) return null
        val payload = raw.removePrefix(CARTOON_PREFIX)
        val parts = payload.split(':')
        val character = findCharacter(parts.getOrNull(0).orEmpty())
        val backdrop = findBackdrop(parts.getOrNull(1).orEmpty())
        return ParsedCartoonAvatar(character = character, backdrop = backdrop)
    }

    fun resolveOrDefault(raw: String, seed: String? = null): ParsedCartoonAvatar {
        parse(raw)?.let { return it }
        if (!seed.isNullOrBlank()) {
            val idx = seed.hashCode().absoluteValue % CHARACTERS.size
            val char = if (idx == 0) CHARACTERS[0] else CHARACTERS[idx]
            return ParsedCartoonAvatar(char, findBackdrop(DEFAULT_BACKDROP_ID))
        }
        return ParsedCartoonAvatar(
            character = findCharacter(DEFAULT_CHARACTER_ID),
            backdrop = findBackdrop(DEFAULT_BACKDROP_ID)
        )
    }

    fun findCharacter(id: String): CartoonAvatarCharacter {
        return when (id) {
            // Backward compatibility map for earlier IDs
            "fox_scholar" -> CHARACTERS[0]
            "owl_sage" -> CHARACTERS[3]
            "sprout_sprite" -> CHARACTERS[4]
            "panda_zen" -> CHARACTERS[5]
            "cat_coder" -> CHARACTERS[2]
            "koala_calm" -> CHARACTERS[6]
            "shiba_focus" -> CHARACTERS[1]
            "bot_ekuu" -> CHARACTERS[7]
            else -> CHARACTERS.firstOrNull { it.id == id } ?: CHARACTERS.first()
        }
    }

    fun findBackdrop(id: String): CartoonAvatarBackdrop {
        return BACKDROPS.firstOrNull { it.id == id } ?: BACKDROPS.first()
    }
}
