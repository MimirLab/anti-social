/* anti social, GPL-3.0-or-later. Decorative choices for the local reader. */
package app.antisocial.core

/** A presentation hint, never indexed or used to infer a menu, affiliation or event date. */
enum class LocalMotif {
    PLAIN, DINING, BURGER, PIZZA, TACO, NOODLES, SUSHI, CURRY, WRAP, SEAFOOD, GRILL, SANDWICH,
    SALAD, BREAKFAST, BREAD, DOUGHNUT, ICE_CREAM, CAKE, COFFEE, DRINK,
    BOOKS, SCHOOL, PETS, PLANT, TOOLS, HEALTH, STAY, CAR, BASKET, SHOP, SPORT, ART, MUSIC, FILM,
    HALLOWEEN, YULE, WINTER, FIREWORKS, HEART, EASTER, HARVEST;

    val food: Boolean get() = this >= DINING && this <= DRINK

    companion object {
        // Use the reader's conservative word splitter for category labels and names.
        // Prepare fixed aliases once. Keep spaces at the boundaries so "bar" cannot
        // match "barber". Do not run fuzzy queries or load the search vocabulary here.
        private fun terms(labels: String) = labels.split('|').map { " $it " }.toTypedArray()
        private fun String.matchesAny(labels: Array<String>): Boolean {
            for (label in labels) if (label in this) return true
            return false
        }
        private fun <T> group(motif: T, labels: String) = motif to terms(labels)
        private class Rules<T>(vararg val groups: Pair<T,Array<String>>) {
            fun exact(text: String): T? = groups.firstOrNull { text in it.second }?.first

            operator fun invoke(text: String): T? {
                if (text.isEmpty()) return null
                for ((motif,labels) in groups) if (text.matchesAny(labels)) return motif
                return null
            }
        }

        private val camel = Regex("([a-z])([A-Z])")
        private fun words(text: String): String {
            if (text.isBlank()) return ""
            val label = text.take(256)
            val spaced = if (camel.containsMatchIn(label)) label.replace(camel,"$1 $2") else label
            return SearchText.words(spaced, maxWords = 40).joinToString(" ", prefix = " ", postfix = " ")
        }

        private val dish = Rules(
            group(BURGER, "burger|burgers|hamburger|hamburgers|cheeseburger"),
            group(PIZZA, "pizza|pizzeria|pizzas"),
            group(TACO, "taco|tacos|taqueria|burrito|burritos"),
            group(SUSHI, "sushi|sashimi|nigiri"),
            group(NOODLES, "ramen|noodles|noodle|pho|dim sum|dumplings|wok"),
            group(CURRY, "curry|biryani|tandoori|masala|dosa"),
            group(WRAP, "falafel|shawarma|kebab|kebabs|gyro|gyros|pita|wraps"),
            group(SEAFOOD, "fish|seafood|oyster|oysters|lobster"),
            group(GRILL, "bbq|barbecue|barbeque|grill|steak|steakhouse|chicken|wings|smokehouse"),
            group(SANDWICH, "sandwich|sandwiches|subs|deli|panini|bagels|hot dog|hot dogs"),
            group(SALAD, "salad|salads|vegan|vegetarian|plant based"),
            group(BREAKFAST, "breakfast|brunch|waffles|pancakes"),
            group(DOUGHNUT, "donut|donuts|doughnut|doughnuts"),
            group(ICE_CREAM, "ice cream|gelato|icecream|frozen yogurt|gelateria"),
            group(BREAD, "bakery|bread|pastry|boulangerie|bakeries"),
            group(CAKE, "cake|cakes|cupcakes|dessert|desserts|confectionery|patisserie"),
            group(COFFEE, "coffee|coffeeshop|tea|tearoom|espresso"),
            group(DRINK, "brewery|cocktails|pub|juice|smoothie|wine|taproom|brewpub|beverages"),
        )

        // Match regional cues separately from the item on the tray. A Mexican
        // bakery, a French bakery and a Japanese bakery can all serve bread.
        private val cuisine = Rules(
            group(LocalHat.SOMBRERO, "mexican|tex mex|mexico|oaxacan|taqueria"),
            group(LocalHat.BOATER, "italian|neapolitan|sicilian|venetian|trattoria"),
            group(LocalHat.SAFA, "indian|punjabi|rajasthani|north indian|south indian|pakistani"),
            group(LocalHat.CONICAL, "chinese|east asian|southeast asian|japanese|thai|korean|vietnamese|taiwanese|sichuan|cantonese|malaysian|indonesian"),
            group(LocalHat.BERET, "french|parisian|boulangerie|patisserie|creperie"),
            group(LocalHat.SAILOR, "greek|aegean|cretan"),
            group(LocalHat.FEZ, "turkish|ottoman|moroccan"),
            group(LocalHat.WESTERN, "texas bbq|texas barbecue|texas steakhouse|smokehouse")
        )
        private val regionalFood = Rules(
            group(CURRY, "nepalese|bangladeshi|sri lankan|south asian"),
            group(WRAP, "mediterranean|lebanese|middle eastern"),
            group(NOODLES, "asian"),
            group(BURGER, "american diner|american restaurant|american food")
        )

        private val activity = Rules(
            group(BOOKS, "library|libraries|bookstore|books|bookshop|book club|storytime|story time|reading"),
            group(MUSIC, "music|concert|concerts|gig|jazz|orchestra|choir|symphony|karaoke|dance|recital|dj|open mic"),
            group(FILM, "cinema|theater|theatre|movie|movies|film|screening"),
            group(ART, "art|arts|gallery|museum|craft|crafts|painting|pottery|exhibit|exhibition|paint"),
            group(SPORT, "sports|sport|gym|fitness|stadium|soccer|football|basketball|baseball|yoga|marathon|5k|10k|tournament|trampoline|running|athletics"),
            group(PETS, "pets|pet|animal|animals|veterinary|veterinarian|dog|cat|dogs|cats|zoo"),
            group(PLANT, "park|garden|gardens|gardening|nursery|florist|flowers|nature|hike|hiking|trail|outdoors|campground|arboretum"),
            group(TOOLS, "repair|repairs|hardware|construction|plumber|electrician|makerspace|tools|diy|woodworking"),
            group(SCHOOL, "school|college|university|education|lecture|class|classes|course|workshop|training|graduation"),
        )

        private val premises = Rules(
            group(PETS, "pet|pets|veterinary|veterinarian|animal"),
            group(BASKET, "supermarket|groceries|grocery|greengrocer|marketplace|market|convenience"),
            group(CAR, "car|auto|automotive|garage|tyres|tires|fuel|parking"),
            group(STAY, "hotel|hostel|motel|lodging|inn|resort|guest house"),
            group(HEALTH, "clinic|medical|health|healthcare|hospital|pharmacy|dental|dentist|doctors|doctor|optician")
        )
        private val dining = terms("food|restaurant|restaurants|hot dog|diner|dining|eatery|cafe|bistro|bar|kitchen|canteen|catering|takeaway|grill|takeout|buffet|cuisine|noodle|bbq")
        private val generic = terms("local business|place|organization")
        private val retail = terms("shop|store|retail|clothes|clothing|boutique|shoes|mall")

        fun place(business: LocalBusiness): LocalMotif = look(business).motif

        fun look(business: LocalBusiness): LocalLook {
            val category = words(business.category)
            val isFood = category.matchesAny(dining)
            if (!isFood) (premises(category) ?: activity(category))?.let { return LocalLook(it) }

            // Older directory records keep the cuisine tag as a key/value in keywords.
            val tagged = business.evidence.firstOrNull { it.field == "cuisine" && it.value.isNotBlank() }?.value
                ?: business.keywords.indexOf("cuisine").takeIf { it >= 0 }?.let { business.keywords.getOrNull(it+1) }
            val label = tagged?.let(::words).orEmpty()
            val dishType = dish(label) ?: dish(category)
            val cuisineOnly = if (!isFood && tagged == null) cuisine.exact(category) else null
            val restaurant = isFood || tagged != null || dishType != null || cuisineOnly != null
            val name = if (restaurant || category.isEmpty() || category.matchesAny(generic))
                words(business.name) else ""
            val namedDish = dish(name)
            // Render a regional cue only in a food context, never from the address,
            // operator, search term or a similarly named non-food business.
            val hat = cuisine(label) ?: cuisineOnly ?: if (restaurant) cuisine(category) ?: cuisine(name) else null
            val fallback = hat?.typicalDish ?: regionalFood(label) ?: if (isFood) regionalFood(category) else null
            val serving = dishType?.takeUnless { it == GRILL && " grill " in category && label.isEmpty() }
                ?: namedDish?.takeUnless { it == GRILL }
            val motif = serving ?: fallback ?: dishType ?: namedDish ?: when {
                " cafe " in category -> COFFEE
                " bar " in category -> DRINK
                isFood || tagged != null -> DINING
                category.matchesAny(retail) -> SHOP
                else -> PLAIN
            }
            return LocalLook(motif, hat ?: LocalHat.forDish(motif))
        }

        private val festival = Rules(
            group(HALLOWEEN, "halloween|trick or treat|trunk or treat|haunted house|spooky|jack o lantern"),
            group(YULE, "christmas|xmas|x mas|yuletide|yule|santa claus|with santa|santa photos|noel|tree lighting|holiday lights|holiday market"),
            group(FIREWORKS, "fireworks|firework|new year s eve|new year s day|new years eve|new years day|new year celebration|lunar new year|nye|fourth of july|4th of july|july 4th|independence day"),
            group(HEART, "valentine|valentines|galentine|galentines"),
            group(EASTER, "easter|egg hunt"),
            group(HARVEST, "thanksgiving|harvest festival|pumpkin patch|fall festival|autumn festival"),
            group(WINTER, "winter|snow|snowman|ice skating"),
            group(BASKET, "market|marketplace|bazaar")
        )
        private val tasting = terms("food truck|food festival|food fair|cook off|tasting")

        // Use the actual announcement. A December meeting need not be a holiday party.
        fun event(title: String): LocalMotif {
            val s = words(title)
            if (s == " santa ") return YULE
            if (s == " new year " || s == " new years " || s == " new year s ") return FIREWORKS
            festival(s)?.let { return it }
            if (s.matchesAny(tasting)) return dish(s) ?: DINING
            return activity(s) ?: dish(s) ?: PLAIN
        }
    }
}

/** Restaurant styling only. Never written back to source records. */
enum class LocalHat {
    SOMBRERO, CONICAL, BOATER, SAFA, BERET, SAILOR, WESTERN, FEZ;

    val typicalDish: LocalMotif get() = when (this) {
        SOMBRERO -> LocalMotif.TACO
        CONICAL -> LocalMotif.NOODLES
        BOATER -> LocalMotif.PIZZA
        SAFA -> LocalMotif.CURRY
        BERET -> LocalMotif.BREAD
        SAILOR, FEZ -> LocalMotif.WRAP
        WESTERN -> LocalMotif.GRILL
    }

    companion object {
        fun forDish(dish: LocalMotif) = when (dish) {
            LocalMotif.TACO -> SOMBRERO
            LocalMotif.SUSHI, LocalMotif.NOODLES -> CONICAL
            LocalMotif.PIZZA -> BOATER
            LocalMotif.CURRY -> SAFA
            LocalMotif.BURGER, LocalMotif.GRILL -> WESTERN
            else -> null
        }
    }
}

data class LocalLook(val motif: LocalMotif, val hat: LocalHat? = LocalHat.forDish(motif))
