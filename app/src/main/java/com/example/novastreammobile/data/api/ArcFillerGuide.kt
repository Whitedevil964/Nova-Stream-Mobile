package com.example.novastreammobile.data.api

/**
 * Curated Arc Timeline & Canon/Filler Guide (#136 & #138).
 * Matches PC backend `arc_filler.py` for instant offline-ready arc chips and filler badges.
 */
data class AnimeArcInfo(
    val name: String,
    val startEp: Int,
    val endEp: Int
)

data class AnimeArcFillerGuide(
    val arcs: List<AnimeArcInfo> = emptyList(),
    val fillerEpisodes: Set<Int> = emptySet(),
    val mixedEpisodes: Set<Int> = emptySet()
) {
    val hasFillerData: Boolean get() = fillerEpisodes.isNotEmpty() || mixedEpisodes.isNotEmpty()
}

object ArcFillerGuide {

    private data class RawGuide(
        val malIds: Set<Int>,
        val aliases: List<String>,
        val arcs: List<Triple<String, Int, Int>>,
        val fillerRanges: List<IntRange>,
        val mixedRanges: List<IntRange>
    )

    private val guides = listOf(
        RawGuide(
            malIds = setOf(21),
            aliases = listOf("one piece"),
            arcs = listOf(
                Triple("East Blue", 1, 61),
                Triple("Alabasta", 62, 135),
                Triple("Sky Island", 136, 206),
                Triple("Water 7 / Enies Lobby", 207, 325),
                Triple("Thriller Bark", 326, 384),
                Triple("Summit War / Marineford", 385, 516),
                Triple("Fish-Man Island", 517, 574),
                Triple("Dressrosa", 575, 746),
                Triple("Whole Cake Island", 747, 889),
                Triple("Wano Country", 890, 1085),
                Triple("Egghead", 1086, 1300)
            ),
            fillerRanges = listOf(
                54..60, 98..99, 102..102, 131..143, 196..206, 220..225,
                279..283, 291..292, 303..303, 317..319, 326..336, 382..384,
                406..407, 426..429, 457..458, 492..492, 542..542, 575..578,
                590..590, 626..628, 747..750, 780..782, 895..896, 907..907,
                1029..1030
            ),
            mixedRanges = listOf(46..47, 50..51, 61..61, 101..101, 354..354, 421..421)
        ),
        RawGuide(
            malIds = setOf(20),
            aliases = listOf("naruto"),
            arcs = listOf(
                Triple("Land of Waves", 1, 19),
                Triple("Chunin Exams", 20, 67),
                Triple("Konoha Crush", 68, 80),
                Triple("Search for Tsunade", 81, 100),
                Triple("Sasuke Recovery", 107, 135),
                Triple("Filler Saga", 136, 220)
            ),
            fillerRanges = listOf(26..26, 97..97, 101..106, 136..219),
            mixedRanges = listOf(220..220)
        ),
        RawGuide(
            malIds = setOf(1735),
            aliases = listOf("naruto shippuden", "naruto: shippuden"),
            arcs = listOf(
                Triple("Kazekage Rescue", 1, 32),
                Triple("Tenchi Bridge", 33, 53),
                Triple("Akatsuki Suppression", 72, 88),
                Triple("Itachi Pursuit & Pain", 113, 175),
                Triple("Five Kage Summit", 197, 214),
                Triple("Fourth Shinobi War", 261, 479),
                Triple("Final Epilogue", 480, 500)
            ),
            fillerRanges = listOf(
                57..71, 91..112, 144..151, 170..171, 176..196, 223..242,
                257..260, 271..271, 279..281, 284..295, 303..320, 347..361,
                376..377, 388..390, 394..413, 416..417, 422..423, 427..450,
                464..469, 480..483
            ),
            mixedRanges = listOf(1..2, 27..28, 54..56, 90..90, 418..421, 451..458)
        ),
        RawGuide(
            malIds = setOf(34566),
            aliases = listOf("boruto"),
            arcs = listOf(
                Triple("Academy Entrance", 1, 15),
                Triple("Sarada Uchiha", 19, 24),
                Triple("Chunin Exams (Momoshiki)", 53, 66),
                Triple("Kara Actuation & Kawaki", 157, 220),
                Triple("Code's Assault", 287, 293)
            ),
            fillerRanges = listOf(16..17, 33..35, 40..49, 67..92, 96..119, 138..140, 152..156, 221..286),
            mixedRanges = listOf(1..15, 120..136, 141..151)
        ),
        RawGuide(
            malIds = setOf(269),
            aliases = listOf("bleach"),
            arcs = listOf(
                Triple("Agent of the Shinigami", 1, 20),
                Triple("Soul Society", 21, 63),
                Triple("The Bount (Filler)", 64, 109),
                Triple("Arrancar & Hueco Mundo", 110, 229),
                Triple("Fake Karakura Town", 266, 310),
                Triple("Lost Substitute Shinigami", 343, 366)
            ),
            fillerRanges = listOf(
                33..33, 50..50, 64..108, 128..137, 147..149, 168..189,
                204..205, 213..214, 227..265, 287..287, 298..299, 303..305,
                311..341, 355..355
            ),
            mixedRanges = listOf(109..109, 342..342)
        ),
        RawGuide(
            malIds = setOf(813),
            aliases = listOf("dragon ball z"),
            arcs = listOf(
                Triple("Saiyan Saga", 1, 35),
                Triple("Namek & Frieza", 36, 107),
                Triple("Garlic Jr. (Filler)", 108, 117),
                Triple("Androids & Cell", 118, 194),
                Triple("Majin Buu Saga", 195, 291)
            ),
            fillerRanges = listOf(9..16, 39..44, 108..117, 124..125, 170..171, 195..199, 202..204, 288..288),
            mixedRanges = listOf(1..8, 118..123)
        ),
        RawGuide(
            malIds = setOf(34572),
            aliases = listOf("black clover"),
            arcs = listOf(
                Triple("Magic Knights Entrance", 1, 19),
                Triple("Eye of the Midnight Sun", 20, 50),
                Triple("Royal Knights & Elf War", 73, 129),
                Triple("Heart Kingdom & Spade", 130, 170)
            ),
            fillerRanges = listOf(29..29, 66..66, 82..82, 102..102, 123..125, 131..135, 142..148),
            mixedRanges = listOf(130..130, 149..157)
        ),
        RawGuide(
            malIds = setOf(6702),
            aliases = listOf("fairy tail"),
            arcs = listOf(
                Triple("Phantom Lord & Tower", 21, 48),
                Triple("Oracion Seis & Edolas", 49, 95),
                Triple("Tenrou Island", 96, 122),
                Triple("Grand Magic Games", 151, 203)
            ),
            fillerRanges = listOf(9..9, 19..19, 49..50, 69..75, 125..150),
            mixedRanges = listOf(76..77)
        ),
        RawGuide(
            malIds = setOf(11061),
            aliases = listOf("hunter x hunter"),
            arcs = listOf(
                Triple("Hunter Exam", 1, 26),
                Triple("Heavens Arena", 27, 36),
                Triple("Yorknew City", 37, 58),
                Triple("Greed Island", 59, 75),
                Triple("Chimera Ant", 76, 136),
                Triple("Election Arc", 137, 148)
            ),
            fillerRanges = listOf(13..13, 26..26),
            mixedRanges = emptyList()
        ),
        RawGuide(
            malIds = setOf(38000),
            aliases = listOf("demon slayer", "kimetsu no yaiba"),
            arcs = listOf(
                Triple("Final Selection & Asakusa", 1, 14),
                Triple("Mount Natagumo", 15, 21),
                Triple("Rehabilitation Training", 22, 26)
            ),
            fillerRanges = emptyList(),
            mixedRanges = emptyList()
        ),
        RawGuide(
            malIds = setOf(40748),
            aliases = listOf("jujutsu kaisen"),
            arcs = listOf(
                Triple("Cursed Womb & Vs. Mahito", 1, 13),
                Triple("Kyoto Goodwill Event", 14, 21),
                Triple("Death Painting", 22, 24)
            ),
            fillerRanges = emptyList(),
            mixedRanges = emptyList()
        ),
        RawGuide(
            malIds = setOf(16498),
            aliases = listOf("attack on titan", "shingeki no kyojin"),
            arcs = listOf(
                Triple("Fall of Shiganshina & Trost", 1, 13),
                Triple("57th Expedition & Female Titan", 14, 25)
            ),
            fillerRanges = emptyList(),
            mixedRanges = emptyList()
        )
    )

    fun getGuide(malId: Int?, title: String): AnimeArcFillerGuide {
        val norm = title.lowercase().replace(Regex("\\s+"), " ").trim()
        val match = (if (malId != null) guides.firstOrNull { malId in it.malIds } else null)
            ?: guides.firstOrNull { g ->
                g.aliases.any { a -> norm == a || norm.startsWith("$a ") || norm.startsWith("$a:") }
            }
            ?: return AnimeArcFillerGuide()

        val fillerSet = buildSet {
            match.fillerRanges.forEach { range -> range.forEach { add(it) } }
        }
        val mixedSet = buildSet {
            match.mixedRanges.forEach { range -> range.forEach { add(it) } }
        }
        return AnimeArcFillerGuide(
            arcs = match.arcs.map { AnimeArcInfo(it.first, it.second, it.third) },
            fillerEpisodes = fillerSet,
            mixedEpisodes = mixedSet
        )
    }
}
