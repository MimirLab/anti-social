/* anti social, GPL-3.0-or-later. Optional cues for local card illustrations. */
package app.antisocial.core

import app.antisocial.core.LocalMotif.*

/** Map base code points so skin tones, presentation selectors and joiners
 * don't create more triggers. Skip generic reactions, arrows and map pins. */
internal object LocalSymbols {
    private val signs = buildMap<Int, LocalMotif> {
        fun add(motif: LocalMotif, icons: String) {
            var i = 0
            while (i < icons.length) {
                val point = icons.codePointAt(i)
                if (point != 0xfe0f) put(point, motif)
                i += Character.charCount(point)
            }
        }
        add(BURGER,"🍔"); add(PIZZA,"🍕"); add(TACO,"🌮🌯🫔"); add(NOODLES,"🍜"); add(DUMPLING,"🥟")
        add(SUSHI,"🍣🍙"); add(CURRY,"🍛"); add(WRAP,"🥙🧆"); add(SEAFOOD,"🍤🦞🦪")
        add(GRILL,"🥩🍖🍗"); add(SANDWICH,"🥪🥯"); add(SALAD,"🥗🥬"); add(BREAKFAST,"🥞🧇🍳")
        add(BREAD,"🥐🥖🍞🥨"); add(DOUGHNUT,"🍩"); add(ICE_CREAM,"🍦🍨🍧"); add(CAKE,"🎂🍰🧁🥧"); add(COOKIE,"🍪"); add(FRIES,"🍟")
        add(COFFEE,"☕🫖🍵"); add(DRINK,"🍹🍸🥤🥃"); add(JUICE,"🧃"); add(BOBA,"🧋"); add(BREW,"🍻🍺")
        add(VINE,"🍷🍇🥂"); add(PASTA,"🍝"); add(CANDY,"🍬🍭🍫"); add(HOT_DOG,"🌭")
        add(BOOKS,"📖📚📕📗📘📙"); add(SCHOOL,"🎓🏫"); add(PETS,"🐾🦮🐶🐱🐕🐈🐴")
        add(PLANT,"🌱🪴🌿🌳🪻"); add(TOOLS,"🛠🔨🔧🪚"); add(HEALTH,"💊🏥🩺")
        add(STAY,"🏨🛎"); add(CAR,"🚗🚙🏎🚘"); add(BASKET,"🛒"); add(SPORT,"🏈🏐🏒🥊🏆🛹"); add(BASKETBALL,"🏀"); add(SKATES,"🛼⛸")
        add(ART,"🎨🖌🖼"); add(MUSIC,"🎸🎶🎵🎼🎹🎷💃🕺🎧🎻🥁🎤🎺🪕🪇"); add(FILM,"🎬🍿🎞📽🎥")
        add(BANK,"🏦"); add(LEGAL,"⚖"); add(WORK,"💼"); add(PARCEL,"📦📬")
        add(HOME,"🏠🏡"); add(TRAVEL,"✈🛫🧳"); add(BIKE,"🚴🚵🚲"); add(TECH,"💻🖥")
        add(BEAUTY,"💇💅💄💈"); add(FASHION,"👗👚👕"); add(JEWEL,"💍💎"); add(GIFT,"🎁")
        add(DENTAL,"🦷"); add(FLOWERS,"💐🌷🌻🌺🌸🌹"); add(PHOTO,"📷📸")
        add(CAMP,"⛺🏕"); add(HIKE,"🥾🏔⛰"); add(BIRDS,"🐦🦉🦜🦅🦆🦩"); add(BEACH,"🏖🏝🏄🌴")
        add(SWIM,"🏊🤿"); add(BOAT,"⛵🛶🚣🚤⚓"); add(AQUARIUM,"🐠🐟🐬🐋🪸🦈")
        add(GOLF,"⛳🏌"); add(TENNIS,"🎾🏸"); add(RUN,"🏃👟"); add(FITNESS,"🏋💪")
        add(YOGA,"🧘"); add(SOCCER,"⚽"); add(BASEBALL,"⚾🥎"); add(BOWLING,"🎳"); add(GAMES,"🕹🎮")
        add(CHESS,"♟"); add(FAIR,"🎡🎢🎠🎪"); add(KIDS,"🧸🪁"); add(FESTIVAL,"🎈🎉🎊🥳")
        add(VOLUNTEER,"🤝"); add(STAGE,"🎭🩰"); add(TRIVIA,"🧠"); add(SCIENCE,"🔬🧪⚗🧬")
        add(SPACE,"🔭🪐🚀🛸🌌"); add(MAKER,"🤖🧰"); add(MARKET,"🧺"); add(CARDS,"🎲🃏")
        add(FISHING,"🎣"); add(YARN,"🧶🧵🪡"); add(POTTERY,"🏺"); add(VINYL,"📀💿")
        add(DISCO,"🪩"); add(MAGIC,"🪄"); add(DINO,"🦕🦖"); add(CANDLE,"🕯")
        add(BUTTERFLY,"🦋"); add(BEES,"🐝🍯"); add(PLANT,"🌲🌵🌾")
        add(HALLOWEEN,"🎃👻🦇🧙"); add(YULE,"🎄🎅🤶"); add(WINTER,"☃⛄❄🎿⛷🏂")
        add(FIREWORKS,"🎆🎇"); add(HEART,"💘💝"); add(HARVEST,"🍂🦃"); add(CLOVER,"☘🍀")
    }

    fun holiday(text: String): LocalMotif? {
        var fallback: LocalMotif? = null
        scan(text.take(512)) {
            if (it == WINTER) fallback = it
            else if (it >= HALLOWEEN) return it
        }
        return fallback
    }

    internal inline fun scan(text: String, onSymbol: (LocalMotif) -> Unit) {
        var i = 0
        while (i < text.length) {
            val point = text.codePointAt(i)
            if (point in 0x2300..0x2bff || point in 0x1f000..0x1faff) signs[point]?.let(onSymbol)
            i += Character.charCount(point)
        }
    }
}
