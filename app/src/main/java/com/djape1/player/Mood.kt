package com.djape1.player

import android.graphics.Color

/** Χρώματα ενός θέματος για σκοτεινό ή φωτεινό φόντο. */
class Palette(
    val page: Int, val card: Int, val field: Int, val line: Int, val fg: Int, val sub: Int,
    val accent: Int, val accent2: Int, val accentFg: Int, val link: Int, val warn: Int,
    val cardRadiusDp: Float, val cardStroke: Int
)

/** Θέματα εμπνευσμένα από είδη μουσικής. Οι ίδιες τιμές με τον player του browser. */
object Mood {
    val IDS = listOf("auto", "ape1", "neon", "jazz", "rock", "lofi", "retro", "studio", "synth", "vinyl", "gold", "terminal")
    val NAMES = mapOf(
        "auto" to "Auto", "ape1" to "Dj Ape1", "neon" to "Neon Club", "jazz" to "Jazz Lounge",
        "rock" to "Rock", "lofi" to "Lo-fi Chill", "retro" to "Retro Disco",
        "studio" to "Recording Studio", "synth" to "Synthwave", "vinyl" to "Vinyl", "gold" to "Gold Hip-Hop", "terminal" to "Terminal"
    )
    val ICONS = mapOf(
        "auto" to R.drawable.ic_sparkle, "ape1" to R.drawable.ic_radio, "neon" to R.drawable.ic_headphones,
        "jazz" to R.drawable.ic_coffee, "rock" to R.drawable.ic_fire, "lofi" to R.drawable.ic_moon, "retro" to R.drawable.ic_party,
        "studio" to R.drawable.ic_mic, "synth" to R.drawable.ic_wave, "vinyl" to R.drawable.ic_disc, "gold" to R.drawable.ic_crown, "terminal" to R.drawable.ic_cog
    )

    private val RULES = listOf(
        Regex("synthwave|vaporwave|new wave|outrun", RegexOption.IGNORE_CASE) to "synth",
        Regex("house|techno|trance|edm|electro|dance|club|progressive|dubstep|drum|bass|synth", RegexOption.IGNORE_CASE) to "neon",
        Regex("jazz|blues|soul|swing|bossa|lounge|r&b|rnb", RegexOption.IGNORE_CASE) to "jazz",
        Regex("rock|metal|punk|grunge|alternative|indie|hard", RegexOption.IGNORE_CASE) to "rock",
        Regex("lo-?fi|chill|ambient|downtempo|acoustic|folk|classical|piano", RegexOption.IGNORE_CASE) to "lofi",
        Regex("disco|funk|pop|80|70|oldies|retro|latin|reggae|ελλην|λαϊκ|έντεχν|rebetik", RegexOption.IGNORE_CASE) to "retro",
        Regex("hip.?hop|rap|trap|grime", RegexOption.IGNORE_CASE) to "gold",
        Regex("vinyl", RegexOption.IGNORE_CASE) to "vinyl"
    )

    /** Επιλέγει θέμα για το «Αυτόματο»: πρώτα της ζώνης, μετά από το είδος του κομματιού. */
    fun auto(zoneTheme: String?, genre: String?, zone: String?): String {
        if (!zoneTheme.isNullOrBlank() && zoneTheme in IDS) return zoneTheme
        val text = (genre ?: "") + " " + (zone ?: "")
        for ((re, id) in RULES) if (re.containsMatchIn(text)) return id
        return "ape1"
    }

    private val ZONE_LEVELS = listOf("anchor", "bell", "bulb", "clock", "cocktail", "diamond", "film", "flag", "gamepad", "gift", "leaf", "mountain", "news", "plane", "radio", "rocket", "snow", "sparkle", "speaker", "trophy", "tv", "umbrella")
    /** Επίπεδο στο drawable ic_zone_icons (0 = όχι από τα νέα εικονίδια) */
    fun zoneLevel(name: String?): Int = ZONE_LEVELS.indexOf(name) + 1

    fun iconFor(name: String?): Int = when (name) {
        "mic" -> R.drawable.ic_mic
        "headphones" -> R.drawable.ic_headphones
        "coffee" -> R.drawable.ic_coffee
        "sun" -> R.drawable.ic_sun
        "moon" -> R.drawable.ic_moon
        "fire" -> R.drawable.ic_fire
        "heart" -> R.drawable.ic_heart
        "star" -> R.drawable.ic_star
        "party" -> R.drawable.ic_party
        "car" -> R.drawable.ic_car
        "book" -> R.drawable.ic_book
        "guitar" -> R.drawable.ic_guitar
        "drum" -> R.drawable.ic_drum
        "piano" -> R.drawable.ic_piano
        "horn" -> R.drawable.ic_horn
        "wave" -> R.drawable.ic_wave
        "bolt" -> R.drawable.ic_bolt
        "globe" -> R.drawable.ic_globe
        "palm" -> R.drawable.ic_palm
        "cloud" -> R.drawable.ic_cloud
        "skull" -> R.drawable.ic_skull
        "crown" -> R.drawable.ic_crown
        "wine" -> R.drawable.ic_wine
        "dumbbell" -> R.drawable.ic_dumbbell
        "hat" -> R.drawable.ic_hat
        "disc" -> R.drawable.ic_disc
        else -> R.drawable.ic_music
    }

    private fun c(s: String) = Color.parseColor(s)

    fun palette(id: String, dark: Boolean): Palette {
        val warn = c(if (dark) "#FF8A80" else "#B3261E")
        return when (id) {
            "neon" -> if (dark) Palette(c("#0A0B1A"), c("#12142B"), c("#0C0E22"), c("#262A55"), c("#F6F6F8"), c("#9BA3D6"),
                c("#00E5FF"), c("#FF2BD6"), c("#06091A"), c("#5AF0FF"), warn, 18f, c("#00E5FF"))
            else Palette(c("#F1F0F5"), c("#FFFFFF"), c("#F4F3F8"), c("#DEDCE8"), c("#18181D"), c("#5D5B6B"),
                c("#00C2D6"), c("#FF2BD6"), c("#FFFFFF"), c("#00A3B8"), warn, 18f, c("#00C2D6"))
            "jazz" -> if (dark) Palette(c("#16110D"), c("#241B14"), c("#1A130E"), c("#3D2F22"), c("#F6F1EA"), c("#BFAE98"),
                c("#E0A84A"), c("#B5651D"), c("#1A1006"), c("#F0C274"), warn, 14f, c("#E0A84A"))
            else Palette(c("#F4EFE8"), c("#FFFFFF"), c("#F6F1EA"), c("#E2D6C4"), c("#1E1710"), c("#6A5C4A"),
                c("#B8741A"), c("#E0A84A"), c("#FFFFFF"), c("#9A5D10"), warn, 14f, c("#B8741A"))
            "rock" -> if (dark) Palette(c("#0F0B0B"), c("#1C1313"), c("#150E0E"), c("#3A2222"), c("#F6F1F1"), c("#B9A3A3"),
                c("#FF3B30"), c("#FF8A00"), c("#FFFFFF"), c("#FF8A80"), warn, 6f, c("#FF3B30"))
            else Palette(c("#F3EFEF"), c("#FFFFFF"), c("#F6F2F2"), c("#E2D3D3"), c("#1D1313"), c("#6B5757"),
                c("#D92B21"), c("#FF7A00"), c("#FFFFFF"), c("#B3261E"), warn, 6f, c("#D92B21"))
            "lofi" -> if (dark) Palette(c("#1B1A2B"), c("#26253B"), c("#1F1E32"), c("#38375A"), c("#F4F3FA"), c("#A9A7C9"),
                c("#F4A6C0"), c("#8ECAE6"), c("#2A1A24"), c("#8ECAE6"), warn, 26f, c("#38375A"))
            else Palette(c("#F3F1F8"), c("#FFFFFF"), c("#F5F3FA"), c("#E0DCEE"), c("#201E30"), c("#5E5B78"),
                c("#D46A96"), c("#6FA8CF"), c("#FFFFFF"), c("#4B86B3"), warn, 26f, c("#E0DCEE"))
            "retro" -> if (dark) Palette(c("#1D0F2E"), c("#2B1745"), c("#220F38"), c("#4A2A73"), c("#F8F2FC"), c("#C3A8E0"),
                c("#FF6B9D"), c("#FFB347"), c("#260A1C"), c("#FFC2E0"), warn, 20f, c("#4A2A73"))
            else Palette(c("#F6F0F8"), c("#FFFFFF"), c("#F8F2FA"), c("#E6D6EE"), c("#25132E"), c("#6B5380"),
                c("#E0457B"), c("#FF9E3D"), c("#FFFFFF"), c("#B93A8F"), warn, 20f, c("#E6D6EE"))
            "studio" -> if (dark) Palette(c("#111214"), c("#1D1F22"), c("#151719"), c("#2F3237"), c("#E8E9EB"), c("#9AA0A9"),
                c("#FFB020"), c("#FF6A3D"), c("#1A1200"), c("#FFC95A"), warn, 10f, c("#2F3237"))
            else Palette(c("#E4E5E8"), c("#F6F6F7"), c("#ECEDEF"), c("#C9CCD2"), c("#17181A"), c("#575C65"),
                c("#C97400"), c("#FFB020"), c("#FFFFFF"), c("#A65F00"), warn, 10f, c("#C9CCD2"))
            "synth" -> if (dark) Palette(c("#110924"), c("#1E1037"), c("#160B2B"), c("#4B2A80"), c("#F6ECFF"), c("#BBA0E0"),
                c("#FF2E97"), c("#00E5FF"), c("#1A0010"), c("#7DF3FF"), warn, 16f, c("#FF2E97"))
            else Palette(c("#F7EEFB"), c("#FFFFFF"), c("#FAF3FD"), c("#E4D0F0"), c("#26103A"), c("#6A4A8A"),
                c("#C8106F"), c("#7A2CFF"), c("#FFFFFF"), c("#A30F8A"), warn, 16f, c("#C8106F"))
            "vinyl" -> if (dark) Palette(c("#0C0C0C"), c("#191919"), c("#121212"), c("#333333"), c("#F2EDE3"), c("#A39B8C"),
                c("#E8602F"), c("#E8D9B0"), c("#FFFFFF"), c("#F0B48F"), warn, 6f, c("#333333"))
            else Palette(c("#EEE8DA"), c("#FBF7EE"), c("#F3EDDF"), c("#D8CFBC"), c("#1A1712"), c("#6B6354"),
                c("#C2410C"), c("#1A1712"), c("#FFFFFF"), c("#9A3412"), warn, 6f, c("#D8CFBC"))
            "gold" -> if (dark) Palette(c("#0A0A0A"), c("#171512"), c("#100F0D"), c("#3A3220"), c("#F7F1DD"), c("#B5A87F"),
                c("#F5C518"), c("#FFDF6B"), c("#1A1400"), c("#FFD84A"), warn, 10f, c("#F5C518"))
            else Palette(c("#F6F2E6"), c("#FFFFFF"), c("#FAF6EA"), c("#E3D9B8"), c("#1B1708"), c("#6F6338"),
                c("#A87A00"), c("#D4A017"), c("#FFFFFF"), c("#8A6400"), warn, 10f, c("#A87A00"))
            "terminal" -> if (dark) Palette(c("#030905"), c("#08130B"), c("#050E08"), c("#12341C"), c("#B8FFC9"), c("#5FAE74"),
                c("#2BFF6B"), c("#B8FFC9"), c("#02140A"), c("#7DFFA0"), warn, 3f, c("#2BFF6B"))
            else Palette(c("#E8F2EA"), c("#FFFFFF"), c("#F0F7F2"), c("#C4DCCA"), c("#0B2414"), c("#3F6B4D"),
                c("#0E8A3A"), c("#0B6B2D"), c("#FFFFFF"), c("#0B6B2D"), warn, 3f, c("#0E8A3A"))
            else -> if (dark) Palette(c("#17171A"), c("#26262C"), c("#1C1C21"), c("#33333B"), c("#F6F6F8"), c("#A9A7B6"),
                c("#9B5CFF"), c("#C08BFF"), c("#FFFFFF"), c("#42B8FF"), warn, 18f, c("#33333B"))
            else Palette(c("#F1F0F5"), c("#FFFFFF"), c("#F4F3F8"), c("#DEDCE8"), c("#18181D"), c("#5D5B6B"),
                c("#8A3FFC"), c("#C04BFF"), c("#FFFFFF"), c("#0A6FC2"), warn, 18f, c("#DEDCE8"))
        }
    }
}
