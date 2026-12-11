package com.example.data.embedded

import com.example.data.remote.RemoteConnectionsCategory
import com.example.data.remote.RemoteConnectionsGame

object EmbeddedConnectionsData {
    val PUZZLES = listOf(
        RemoteConnectionsGame(
            id = 380,
            date = "2026-07-29",
            answers = listOf(
                RemoteConnectionsCategory(
                    category = "KINDS OF TIME",
                    members = listOf("FACE", "PAST", "PRIME", "SPARE"),
                    level = 0
                ),
                RemoteConnectionsCategory(
                    category = "THINGS THAT ARE SHARP",
                    members = listOf("CHEDDAR", "MIND", "NEEDLE", "TACK"),
                    level = 1
                ),
                RemoteConnectionsCategory(
                    category = "SOUNDS OF APPROVAL",
                    members = listOf("BRAVO", "CHEER", "CLAP", "HOORAY"),
                    level = 2
                ),
                RemoteConnectionsCategory(
                    category = "WORDS ENDING IN NUMBERS",
                    members = listOf("CANINE", "FORTH", "OFTEN", "WEIGHT"),
                    level = 3
                )
            )
        ),
        RemoteConnectionsGame(
            id = 379,
            date = "2026-07-28",
            answers = listOf(
                RemoteConnectionsCategory(
                    category = "TYPES OF CLOCKS",
                    members = listOf("ALARM", "CUCKOO", "DIGITAL", "SUNDIAL"),
                    level = 0
                ),
                RemoteConnectionsCategory(
                    category = "UNIT OF MEASUREMENT",
                    members = listOf("FOOT", "INCH", "MILE", "YARD"),
                    level = 1
                ),
                RemoteConnectionsCategory(
                    category = "CARD GAMES",
                    members = listOf("BRIDGE", "HEARTS", "POKER", "WAR"),
                    level = 2
                ),
                RemoteConnectionsCategory(
                    category = "HOMOPHONES OF FABRICS",
                    members = listOf("CELL", "CORD", "FLEAS", "SATIN"),
                    level = 3
                )
            )
        ),
        RemoteConnectionsGame(
            id = 378,
            date = "2026-07-27",
            answers = listOf(
                RemoteConnectionsCategory(
                    category = "FASTENING DEVICES",
                    members = listOf("BOLT", "CLIP", "LATCH", "SCREW"),
                    level = 0
                ),
                RemoteConnectionsCategory(
                    category = "FRUITS THAT ARE RED",
                    members = listOf("APPLE", "CHERRY", "RASPBERRY", "STRAWBERRY"),
                    level = 1
                ),
                RemoteConnectionsCategory(
                    category = "PARTS OF A CAR",
                    members = listOf("ENGINE", "HOOD", "TRUNK", "WHEEL"),
                    level = 2
                ),
                RemoteConnectionsCategory(
                    category = "WORDS BEFORE 'PARK'",
                    members = listOf("AMUSEMENT", "DOG", "NATIONAL", "THEME"),
                    level = 3
                )
            )
        ),
        RemoteConnectionsGame(
            id = 377,
            date = "2026-07-26",
            answers = listOf(
                RemoteConnectionsCategory(
                    category = "DESSERTS",
                    members = listOf("CAKE", "COOKIE", "PIE", "TART"),
                    level = 0
                ),
                RemoteConnectionsCategory(
                    category = "WEATHER OCCURRENCES",
                    members = listOf("HAIL", "RAIN", "SLEET", "SNOW"),
                    level = 1
                ),
                RemoteConnectionsCategory(
                    category = "PIECES IN CHESS",
                    members = listOf("BISHOP", "KING", "KNIGHT", "ROOK"),
                    level = 2
                ),
                RemoteConnectionsCategory(
                    category = "WORDS WITH THREE DOUBLE LETTERS",
                    members = listOf("BOOKKEEPER", "COMMITTEE", "TATTOOEE", "WOOLLEN"),
                    level = 3
                )
            )
        )
    )
}
