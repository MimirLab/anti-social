/* anti social, GPL-3.0-or-later. Decorative choices for the local reader. */
package app.antisocial.core

/** A presentation hint, never indexed or used to infer a menu, affiliation or event date. */
enum class LocalMotif {
    PLAIN, DINING, BURGER, PIZZA, TACO, NOODLES, SUSHI, CURRY, WRAP, SEAFOOD, GRILL, SANDWICH,
    SALAD, BREAKFAST, BREAD, DOUGHNUT, ICE_CREAM, CAKE, COFFEE, DRINK,
    BOBA, BREW, VINE, PASTA, CANDY, HOT_DOG, DUMPLING, MATCHA, JUICE, COOKIE, FRIES,
    BOOKS, SCHOOL, PETS, PLANT, TOOLS, HEALTH, STAY, CAR, BASKET, SHOP, SPORT, ART, MUSIC, FILM,
    FOOD_TRUCK, BANK, LEGAL, WORK, PARCEL, HOME, TRAVEL, BIKE, TECH, BEAUTY, FASHION, JEWEL, GIFT,
    LAUNDRY, DENTAL, FLOWERS, PHOTO, CAMP, HIKE, BIRDS, BEACH, SWIM, BOAT, AQUARIUM, GOLF, TENNIS,
    RUN, FITNESS, YOGA, SOCCER, BASEBALL, BOWLING, GAMES, CHESS, FAIR, KIDS, FESTIVAL, VOLUNTEER,
    COMEDY, STAGE, TRIVIA, SCIENCE, SPACE, MAKER, MARKET, CARDS, COMMUNITY,
    VINYL, DISCO, YARN, POTTERY, SKATES, BASKETBALL, FISHING, BEES, BUTTERFLY, DINO, MAGIC, PINBALL, PICNIC, CANDLE,
    HALLOWEEN, YULE, WINTER, FIREWORKS, HEART, EASTER, HARVEST, CLOVER;

    val food: Boolean get() = this >= DINING && this <= FRIES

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
            private val exactLabels = buildMap {
                for ((value, labels) in groups.reversed()) for (label in labels) put(label,value)
            }
            fun exact(text: String): T? = exactLabels[text]

            operator fun invoke(text: String): T? {
                if (text.isEmpty()) return null
                exact(text)?.let { return it }
                // A single padded word cannot contain a shorter whole-word alias.
                if (text.indexOf(' ', 1) == text.lastIndex) return null
                for ((motif,labels) in groups) if (text.matchesAny(labels)) return motif
                return null
            }
        }

        private val camel = Regex("([a-z])([A-Z])")
        private fun words(text: String, limit: Int = 256): String {
            val raw = text.take(limit)
            val label = if ('#' in raw) splitTags(raw) else raw
            if (label.isBlank()) return ""
            if (label.length <= 64 && label.all { it in 'a'..'z' }) return " $label "
            val spaced = if (camel.containsMatchIn(label)) label.replace(camel,"$1 $2") else label
            val result = SearchText.words(spaced, maxWords = if (limit > 256) 80 else 40)
                .joinToString(" ", prefix = " ", postfix = " ")
            // Keep the food phrase from contributing a pet at the same time.
            return if (" hot dog" in result) result.replace(" hot dog ", " hotdog ").replace(" hot dogs ", " hotdogs ") else result
        }

        private val dish = Rules(
            group(DUMPLING, "dumpling|dumplings|dim sum|dimsum|gyoza|potstickers|pot stickers|wontons|bao|bao buns|xiaolongbao|momos"),
            group(MATCHA, "matcha|matcha latte|matcha bar"),
            group(JUICE, "juice|juices|smoothie|smoothies|juice bar|juicery|fresh squeezed|acai bowl|acai bowls|fruit smoothie"),
            group(COOKIE, "cookie|cookies|gingerbread|cookie swap|biscotti|snickerdoodles"),
            group(BOBA, "bubble tea|boba|milk tea"),
            group(HOT_DOG, "hot dog|hot dogs|hotdog|hotdogs"),
            group(BURGER, "burger|burgers|hamburger|hamburgers|cheeseburger"),
            group(FRIES, "fries|frites|poutine|french fries|loaded fries"),
            group(PIZZA, "pizza|pizzeria|pizzas"),
            group(TACO, "taco|tacos|taqueria|burrito|burritos"),
            group(PASTA, "pasta|spaghetti|ravioli|lasagna"),
            group(SUSHI, "sushi|sashimi|nigiri"),
            group(NOODLES, "hotpot|hot pot|ramen|noodles|noodle|pho|wok"),
            group(CURRY, "curry|biryani|tandoori|masala|dosa"),
            group(WRAP, "falafel|shawarma|kebab|kebabs|gyro|gyros|pita|wraps"),
            group(SEAFOOD, "fish|seafood|oyster|oysters|lobster"),
            group(GRILL, "bbq|barbecue|barbeque|grill|steak|steakhouse|steak house|chicken|wings|smokehouse"),
            group(SANDWICH, "sandwich|sandwiches|subs|deli|panini|bagel|bagels"),
            group(SALAD, "salad|salads|vegan|vegetarian|plant based"),
            group(BREAKFAST, "breakfast|brunch|waffles|pancake|pancakes"),
            group(DOUGHNUT, "donut|donuts|doughnut|doughnuts"),
            group(ICE_CREAM, "ice cream|gelato|icecream|frozen yogurt|gelateria"),
            group(BREAD, "baking oven|bakery|bread|pastry|boulangerie|bakeries"),
            group(CANDY, "candy|chocolate|chocolatier|sweets"),
            group(BREW, "beer|biergarten|brewery|brewpub|taproom|pub|brewing"),
            group(VINE, "winery|wine|vineyard|wine bar"),
            group(FOOD_TRUCK, "food truck|food trucks"),
            group(CAKE, "cake|cakes|cupcakes|dessert|desserts|confectionery|patisserie"),
            group(COFFEE, "coffee|coffeeshop|tea|tearoom|espresso|roastery|coffeehouse|coffee roasters|cappuccino|latte|barista|cold brew"),
            group(DRINK, "happy hour|cocktail|cocktails|mixology|beverages|liquor|alcohol|distillery"),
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
            group(BURGER, "american|american diner|american restaurant|american food")
        )

        // Specific destinations come before ingredients like "breakfast" or "park".
        // Keep service terms out of the event rules. A meeting at a bank is not banking.
        private val premises = Rules(
            group(VOLUNTEER, "food pantry|food bank|charity|ngo|give box|social facility|blood donation|foundation"),
            group(COMMUNITY, "community center|community centre|social centre|church|place of worship|monastery|synagogue|mosque|temple|chapel"),
            group(CARDS, "casino|card room"),
            group(STAY, "bed and breakfast|bed breakfast|hotel|hostel|motel|lodging|inn|resort|guest house|chalet|apartment"),
            group(BEAUTY, "hairdresser|barber|barbers|barbershop|beauty|salon|cosmetics|nails|spa|sauna|massage|tattoo|piercing|perfumery|wigs"),
            group(DENTAL, "dentist|dentists|dental|dentistry|orthodontist"),
            group(HEALTH, "birthing centre|podiatrist|psychotherapist|clinic|medical|hospital|pharmacy|doctors|doctor|physician|optician|optometrist|chemist|audiologist|physiotherapist|rehabilitation|healthcare|therapist|counselling|hearing aids|midwife|dialysis"),
            group(BANK, "money lender|payment centre|atm|bank|banking|financial|finance|credit union|accountant|accounting|insurance|money transfer|bureau de change|payment terminal|tax advisor"),
            group(LEGAL, "legal|attorney|lawyer|law firm|courthouse|notary"),
            group(PARCEL, "post office|post box|letter box|parcel|post depot|courier|shipping|moving company|storage rental"),
            group(HOME, "bed|curtain|doors|interior decoration|tiles|estate agent|real estate|property management|furniture|home goods|houseware|interior design|architect|household|flooring|carpet|appliance|lighting|fireplace|bathroom furnishing|home furnishings"),
            group(WORK, "conference centre|conference center|coworking|company|office|consulting|employment agency|professional service|advertising agency|engineer|government|townhall|civic structure"),
            group(LAUNDRY, "laundry|dry cleaning|laundromat|cleaners|lavoir"),
            group(FASHION, "clothing|clothes|fashion|shoes|shoe|apparel|boutique|tailor|sewing|fabric|leather|dressmaker|shoemaker|bag"),
            group(JEWEL, "jewelry|jewellery|watches|watchmaker|clockmaker"),
            group(GIFT, "gift|gifts|souvenir|souvenirs|antiques|stationery|party supplies"),
            group(TECH, "telecom|computer repair|phone repair|computer|computers|electronics|mobile phone|cell phone|telecommunication|telephone|hifi|printer ink|copyshop|device charging station"),
            group(TRAVEL, "travel|tourist|tourism|viewpoint|attraction|luggage locker|visitor center|visitor centre"),
            group(BASKET, "supermarket|groceries|grocery|greengrocer|marketplace|market|convenience|farm|agrarian|butcher|dairy|cheese|frozen food|health food|country store|spices"),
            group(CAR, "car repair|auto repair|car|auto|automotive|garage|tyres|tires|fuel|gas station|parking|motorcycle|taxi|charging station|vehicle inspection"),
            group(BOOKS, "book store|bookcase|bookbinder|newsagent|newspaper"),
            group(TOOLS, "floorer|painter|cleaning|doityourself|general contractor|contractor|locksmith|roofing|roofer|hvac|hvacbusiness|carpenter|blacksmith|construction|plumber|electrician|electrical|insulation|joiner|tool hire|key cutter|plasterer|stonemason|welder|tiler|sawmill"),
            group(FESTIVAL, "entertainment business|events venue|party")
        )

        // Shared by places and calendar titles. Order expresses specificity. A
        // bird walk beats a walk, and a comedy night beats the name of the pub.
        private val activity = Rules(
            group(WINTER, "ski resort|ice rink"),
            group(MARKET, "farm stand|farm shop|makers fair|farmers market|farmer s market|farmers markets|artisan market|craft fair|flea market|night market|makers market|holiday bazaar|street market|vendor market|craft market"),
            group(MAGIC, "magic show|magician|magicians|magic tricks|close up magic|illusionist|magic workshop|magic shop"),
            group(SKATES, "roller disco|skating|ice skate|ice skates|roller skate|roller skates|roller rink|roller derby|skate night|rollerblading|rollerblades|skate rental|skating rink"),
            group(DISCO, "disco|silent disco|dance party|dance floor|dance night|dance club|rave|disco party|dj night|electronic dance music|edm|dancehall|salsa night"),
            group(VINYL, "vinyl records|vinyl night|vinyl lounge|vinyl shop|vinyl store|record store|record shop|record fair|record swap|record sale|record spinning|listening party|listening bar|turntable|turntables|record store day"),
            group(PINBALL, "pinball|pinball league|pinball arcade"),
            group(BASKETBALL, "basketball|hoops league|shoot hoops|slam dunk|march madness|3x3 basketball"),
            group(YARN, "yarn|knitting|knitters|knit|crochet|crocheting|stitch and sip|stitch n sip|stitch club|fiber arts|fibre arts|yarn shop|knitwear|needlework"),
            group(POTTERY, "pottery|ceramic|ceramics|wheel throwing|handbuilding|hand building|paint a pot|pottery wheel|clay studio|clay workshop|clay class|clay sculpting|kiln"),
            group(CANDLE, "candle|candles|candle making|candle pouring|wick bar|candle shop"),
            group(DINO, "dinosaur|dinosaurs|dino|dinos|t rex|jurassic|fossil dig|fossil hunt|paleontology|palaeontology"),
            group(BUTTERFLY, "butterfly|butterflies|butterfly garden|monarch migration|caterpillars"),
            group(BEES, "bees|bee keeping|beekeeping|bee keeper|beekeeper|beekeepers|apiary|honey bee|honey bees|honeybee|pollinator|pollinators|honey tasting|honey farm|bee garden|bee hive|beehive"),
            group(FISHING, "fishing|angling|anglers|bait shop|bait and tackle|tackle shop|fly tying|fishing derby"),
            group(PICNIC, "picnic|picnics|picnic area|picnic site|picnic basket|picnic in the park"),
            group(SPACE, "planetarium|observatory|astronomy|stargazing|star gazing|star party|meteor shower|rocket launch|spaceflight|eclipse|telescope|astronaut|night sky"),
            group(TRIVIA, "trivia|quiz|quizzo|pubquiz|brain games"),
            group(COMEDY, "comedy|comedian|improv|stand up comedy|open mic"),
            group(CHESS, "chess|chessboard"),
            group(CARDS, "card game|card games|bridge club|poker|board game|board games|bingo|tabletop|dungeons and dragons|mahjong|cards night|casino night"),
            group(GAMES, "retro games|esport|gaming|video game|video games|esports|amusement arcade|arcade|escape room|escape game"),
            group(BOWLING, "bowling|bowlathon"),
            group(GOLF, "golf|golfing|putt putt|driving range"),
            group(TENNIS, "tennis|badminton|pickleball|racquetball|padel"),
            group(BASEBALL, "baseball|softball|little league"),
            group(SOCCER, "soccer|futsal"),
            group(YOGA, "yoga|pilates|meditation|mindfulness|sound bath|breathwork|tai chi"),
            group(BIKE, "bike|bikes|bicycle|bicycles|cycling|bikepacking|cyclist|bikeathon|bmx"),
            group(RUN, "marathon|half marathon|5k|10k|15k|5 km|10 km|running|fun run|run club|trail run|turkey trot|color run|triathlon|road race|track and field"),
            group(FITNESS, "gym|fitness|workout|zumba|crossfit|aerobics|health club|weightlifting|bootcamp|strength training|gymnastics"),
            group(SPORT, "watch party|sports|sport|sporting goods|stadium|soccer field|football|volleyball|tournament|trampoline|athletics|dojo|martial arts|skateboard|hockey"),
            group(GAMES, "game night|games night|games"),
            group(FAIR, "fairground|fairgrounds|amusement park|theme park|state fair|county fair|carnival|funfair|midway rides|circus"),
            group(AQUARIUM, "aquarium|aquariums|dolphin|dolphins|whale watching|marine life|sharks|coral reef"),
            group(SWIM, "swimming|swim|water park|waterpark|aquatics|aquatic center|splash pad|snorkeling|scuba|diving|dive centre|bathing place|pool party"),
            group(BOAT, "boat|boats|boating|sailing|sailboat|marina|kayak|kayaking|canoe|canoeing|paddleboard|paddling|cruise|regatta|boatbuilder"),
            group(BEACH, "beach|surf|surfing|beachfront|seaside|surfboard"),
            group(BIRDS, "birds|bird|birding|birdwatching|birdwatch|owl prowl|wildlife walk|binoculars"),
            group(CAMP, "camp pitch|caravan|campground|camping|camp site|campsite|summer camp|campfire|firepit|caravan site|alpine hut|wilderness hut"),
            group(HIKE, "hike|hikes|hiking|trail|trails|nature walk|nature walks|walking tour|wildlife|nature reserve|ranger station|guided walk"),
            group(FLOWERS, "florist|flowers|flower|floral|bouquet|flower arranging"),
            group(PETS, "pet|pets|veterinary|veterinarian|animal|animals|dog|cat|dogs|cats|zoo|puppy|kittens|adoption day|horse riding"),
            group(PHOTO, "photo|photos|pictures|portraits|photo booth|selfies|camera|photography|photowalk|photographer|photographic laboratory"),
            group(SCIENCE, "research|science|scientists|chemistry|biology|physics|stem|steam lab|laboratory|science fair|research institute"),
            group(MAKER, "maker|makerspace|hackerspace|maker faire|robotics|coding|programming|hackathon|3d printing|lego club|lego lab|lego challenge|code club|tech workshop"),
            group(FILM, "cinema|movie|movies|film|film screening|drive in movie|screening event|outdoor screening"),
            group(STAGE, "theater|theatre|musical|ballet|opera|performing arts|drama|audition|stage show|puppet|puppets|puppetry"),
            group(ART, "art|arts|artwork|artwalk|gallery|museum|craft|crafts|crafting|painting|clay|sculpture|sculpting|glazing|exhibit|exhibition|paint|drawing|sketching|watercolor|watercolour|acrylic|mosaic|origami|printmaking|print making|screen printing|block printing|linocut|collage|calligraphy|jewelry making|beading|quilting|sewing|embroidery|weaving|handicraft|sculptor|graphic design"),
            group(MUSIC, "busking|jazzfest|open jam|songwriters|music|concert|concerts|gig|gigs|jazz|orchestra|choir|symphony|karaoke|dance|dancing|recital|dj|nightclub|night club|live band|live performance|live set|acoustic|guitar|piano|saxophone|violin|live bands|jam session|songwriter|singer songwriter|tribute band|battle of the bands|blues|bandstand|musical instrument|bluegrass|salsa dancing|symphonic|music festival"),
            group(CANDLE, "candlelight|candlelit"),
            group(BOOKS, "book swap|book launch|book lovers|book discussion|bookseller|library|libraries|bookstore|books|bookshop|book club|book sale|book signing|book fair|storytime|story time|storytimes|storytelling|story hour|read aloud|literary|reading|poetry|author talk"),
            group(TOOLS, "repair|repairs|repairing|fixing|hardware|fix it|tools|diy|woodworking|woodturning"),
            group(HIKE, "outdoors|outdoor"),
            group(PLANT, "groundskeeping|park|parks|garden|gardens|gardening|gardener|nursery|nature|ecology|environment|arboretum|forestry|botanical|plant swap|earth day|conservation"),
            group(KIDS, "kids|kid|children|childrens|child|family fun|families|family day|playground|playdate|playtime|indoor play|toys|toy|preschool|toddler|toddlers|baby|childcare|child care|daycare"),
            group(SCHOOL, "school|college|university|education|educational|lecture|class|classes|course|workshop|workshops|training|graduation|lesson|lessons|schoolyard")
        )

        private val dining = terms("food|restaurant|restaurants|hot dog|diner|dining|eatery|cafe|bistro|bar|kitchen|canteen|catering|caterer|takeaway|grill|takeout|buffet|cuisine|noodle|bbq|bakery|taqueria|pizzeria")
        private val generic = terms("local business|place|organization|establishment")
        private val retail = terms("shop|store|retail|clothes|clothing|boutique|shoes|mall|shopping center|wholesale|kiosk|second hand")

        fun place(business: LocalBusiness): LocalMotif = look(business, details = false).motif

        fun look(business: LocalBusiness, details: Boolean = true): LocalLook =
            decorate(businessLook(business), business.name, business.description, details, isPlace = true, business.evidence, business.category, business.keywords)

        private fun businessLook(business: LocalBusiness): LocalLook {
            val category = words(business.category)
            val isFood = category.matchesAny(dining)
            premises.exact(category)?.let { return LocalLook(it) }
            if (!isFood && category.isNotEmpty()) {
                // Exact categories are both cheaper and stronger than their individual words.
                val known = activity(category) ?: premises(category)
                if (known != null && !known.food) return LocalLook(known)
            }
            // Older directory records keep the cuisine tag as a key/value in keywords.
            val tagged = business.evidence.firstOrNull { it.field == "cuisine" && it.value.isNotBlank() }?.value
                ?: business.keywords.indexOf("cuisine").takeIf { it >= 0 }?.let { business.keywords.getOrNull(it+1) }
            val label = tagged?.let(::words).orEmpty()
            val dishType = dish(label) ?: dish(category)
            val cuisineOnly = if (!isFood && tagged == null) cuisine.exact(category) else null
            val restaurant = isFood || tagged != null || dishType != null || cuisineOnly != null
            val vague = category.isEmpty() || category.matchesAny(generic) || category.matchesAny(retail)
            if (!restaurant && !vague) return LocalLook(PLAIN)
            val name = words(business.name)
            val namedDish = dish(name)
            if (!restaurant && namedDish == null) {
                // No category. Prefer explicit activity and trade phrases over ambiguous words.
                val named = activity(name) ?: premises(name)
                return LocalLook(named ?: if (category.matchesAny(retail)) SHOP else PLAIN)
            }
            // Render a regional cue only in a food context, never from the address,
            // operator, search term or a similarly named non-food business.
            // A menu item such as French fries is not a regional style declaration.
            fun regional(text: String) = cuisine(text.replace(" french fries ", " fries "))
            val hat = regional(label) ?: cuisineOnly ?: regional(category) ?: regional(name)
            val fallback = hat?.typicalDish ?: regionalFood(label) ?: if (isFood) regionalFood(category) else null
            val serving = dishType?.takeUnless { it == GRILL && " grill " in category && label.isEmpty() }
                ?: namedDish?.takeUnless { it == GRILL }
            val motif = serving ?: fallback ?: dishType ?: namedDish ?: when {
                " cafe " in category -> COFFEE
                " bar " in category -> DRINK
                else -> DINING
            }
            return LocalLook(motif, hat ?: LocalHat.forDish(motif))
        }

        private val festival = Rules(
            group(HALLOWEEN, "halloween|hallowe en|trick or treat|trick or treating|trunk or treat|haunted house|haunted trail|fright night|spooky|jack o lantern|pumpkin carving|costume parade"),
            group(YULE, "christmas|xmas|x mas|yuletide|yule|santa|santas|santacon|santa claus|santa paws|santa fest|santa photos|photos with santa|secret santa|st nick|saint nick|kris kringle|mrs claus|father christmas|noel|tree lighting|holiday lights|holiday market|holiday bazaar|holiday parade|holiday concert|holiday craft fair|holiday party|festival of lights|winter wonderland|caroling|carolling|christmas carols|carols by candlelight"),
            group(FIREWORKS, "fireworks|firework|new year s eve|new year s day|new years eve|new years day|new year celebration|new year countdown|lunar new year|chinese new year|nye|fourth of july|4th of july|july fourth|july 4|july 4th|independence day|firework show|fireworks show"),
            group(HEART, "valentine|valentines|galentine|galentines"),
            group(CLOVER, "st patrick s day|saint patrick s day|st patricks day|st paddy s day|st paddys day|shamrock run|shamrock shuffle"),
            group(EASTER, "easter|egg hunt|egg hunts|eggstravaganza|bunny hop|easter bunny"),
            group(HARVEST, "thanksgiving|friendsgiving|turkey trot|harvest festival|pumpkin patch|fall festival|fall fest|autumn festival|corn maze"),
            group(WINTER, "winter|snow|snowy|snowman|snow day|ice skating|ice rink|ski resort|snowflake|snowflakes")
        )
        private val occasion = Rules(
            group(VOLUNTEER, "volunteer|volunteers|volunteering|clean up|cleanup|service day|food drive|blood drive|toy drive|fundraiser|fundraising|benefit gala|charity|donation drive"),
            group(MARKET, "market|markets|marketplace|sale event|bazaar|yard sale|garage sale|swap meet|vendor fair|pop up shop|rummage sale"),
            group(WORK, "conference|seminar|networking|business event|career fair|job fair|meetup|town hall|council meeting"),
            group(FESTIVAL, "festival|festivals|fest|parade|party|celebration|block party|fair|grand opening|anniversary|family night"),
            group(KIDS, "family|youth|teen|teens|babies|preschoolers"),
            group(HIKE, "walk|walks|walking|trailhead"),
            group(COMMUNITY, "social event|meet and greet|community day|community gathering|community meeting|community night|open house|worship service|fellowship|church service"),
            group(HEALTH, "health|wellness|screening|blood donation|clinic|cpr")
        )
        private val catering = Rules(
            group(FOOD_TRUCK, "food truck|food trucks"),
            group(BREW, "beer festival|beer tasting|oktoberfest|brewfest|brew fest|beer garden|brewery tour"),
            group(VINE, "wine tasting|wine festival|wine walk|winery tour"),
            group(DINING, "food festival|food fair|food event|cook off|tasting|cooking|dinner|luncheon|potluck")
        )

        // Recognize the actual subject ahead of generic words ("night", "class")
        // or hosts ("trivia at the brewery"). Never use the current date or area.
        // Unpack joined hashtags using only whole phrases we already recognize.
        // This keeps #TrickOrTreat and #trickortreat2028 on the same path without
        // substring matches inside people's names. Build the index on first use.
        private val tagWords by lazy {
            buildMap {
                for (rules in listOf(festival, activity, dish, occasion, catering, premises, lighting)) {
                    for ((_, labels) in rules.groups) for (padded in labels) {
                        val label = padded.trim()
                        putIfAbsent(label.replace(" ", ""), label)
                    }
                }
            }
        }
        private val tagPattern = Regex("""#([A-Za-z0-9]+)""")
        private val yearSuffix = Regex("20[0-9]{2}$")
        private val tagEndings = setOf("day","night","week","weekend","tour","show","fair","time","meetup")
        private fun unpack(tag: String): String {
            val key = tag.lowercase()
            tagWords[key]?.let { return it }
            // Allow just one split. Both halves must be known, e.g. boardgame + night.
            if (key.length in 5..40) for (cut in key.length-2 downTo 3) {
                val first = tagWords[key.substring(0,cut)] ?: continue
                val rest = key.substring(cut)
                val last = tagWords[rest] ?: rest.takeIf(tagEndings::contains) ?: continue
                return "$first $last"
            }
            return tag
        }
        private fun splitTags(text: String) = tagPattern.replace(text) { match ->
            " " + unpack(match.groupValues[1].replace(yearSuffix, "")) + " "
        }

        // Santa can be the subject or part of a place name. Mask only the
        // geographic phrase so a second, genuine Santa mention still counts.
        private val santaPlaces = Regex("""\bsanta (?:cruz|fe|ana|rosa|clara|monica|barbara|maria|paula|catalina|clarita|ynez|margarita|lucia|teresa|isabel|susana|elena)\b""")
        private fun seasonal(s: String): LocalMotif? = when (s) {
            " new year ", " new years " -> FIREWORKS
            else -> festival(if (" santa " in s) s.replace(santaPlaces, " ") else s)
        }

        private fun subject(s: String): LocalMotif? {
            if (s.isBlank()) return null
            val topic = activity(s)
            if (topic == TRIVIA || topic == COMEDY || topic == MARKET) return topic
            val meal = catering(s)
            if (meal != null) return if (meal == DINING) dish(s) ?: meal else meal
            if (topic == null || topic == SCHOOL || topic == PLANT || topic == KIDS) {
                (dish(s) ?: occasion(s))?.let { return it }
            }
            return topic
        }

        // Hosts often contain stronger keywords than the activity itself.
        // "Jazz at the Aquarium" should get music. "Evening at the Aquarium"
        // still gets the fish. Check one short prefix, never recurse into a title.
        private fun activityTitle(text: String): LocalMotif? {
            val split = text.indexOf(" at ")
            if (split > 1) {
                val lead = subject(text.substring(0, split + 1))
                if (lead != null && lead != KIDS && lead != SCHOOL && lead != FESTIVAL) return lead
            }
            return subject(text)
        }

        fun event(title: String): LocalMotif = eventLook(title, "", emptyList()).occasion

        // The result tile and open pass make the same primary choice. Only
        // the open pass needs to find and position the extra stickers.
        fun stamp(event: LocalEvent): LocalMotif =
            eventLook(event.title, event.description, event.evidence).occasion

        fun look(event: LocalEvent): LocalLook =
            decorate(eventLook(event.title, event.description, event.evidence),
                event.title, event.description, details = true, isPlace = false, event.evidence)

        private fun holiday(raw: String, text: String): LocalMotif? {
            val declared = seasonal(text)
            if (declared != null && declared != WINTER) return declared
            return LocalSymbols.holiday(raw) ?: declared
        }

        private fun symbol(raw: String): LocalMotif? {
            var fallback: LocalMotif? = null
            LocalSymbols.scan(raw) {
                if (it == FESTIVAL) fallback = it
                else if (it < HALLOWEEN) return it
            }
            return fallback
        }

        private fun eventLook(title: String, description: String, evidence: List<LocalFieldEvidence>): LocalLook {
            val headline = snippet(title, 400)
            val text = words(headline, 400)
            var season = holiday(headline, text)
            var topic = activityTitle(text)
            // Activity and occasion are independent. A MusicEvent can still
            // be a Christmas concert, even if only the description says so.
            fun genericTopic() = topic == null || topic == KIDS || topic == SCHOOL || topic == FESTIVAL
            fun consider(raw: String, category: Boolean = false) {
                if (raw.isBlank()) return
                val normalized = words(raw, 512)
                if (!category && normalized.matchesAny(nearby)) return
                if (season == null || season == WINTER) holiday(raw, normalized)?.let { season = it }
                if (genericTopic()) {
                    val candidate = activityTitle(normalized) ?: symbol(raw)
                    if (candidate != null && (topic == null || category ||
                        (candidate != KIDS && candidate != SCHOOL && candidate != FESTIVAL))) topic = candidate
                }
            }
            var labels = 0
            for (index in 0 until minOf(96, evidence.size)) {
                if (!genericTopic() && season != null && season != WINTER) break
                val field = evidence[index]
                if (field.field != "event category" && field.field != "event type") continue
                consider(snippet(field.value, 256), category = true)
                if (++labels == 4) break
            }
            val icon = if (genericTopic()) symbol(headline) else null
            if (icon != null && icon != FESTIVAL) topic = icon
            if (genericTopic() || season == null || season == WINTER) consider(snippet(description, 512))
            val theme = topic ?: icon
            val festive = season ?: return LocalLook(theme ?: PLAIN)
            // A specific activity stays on the tray. Generic words like
            // "party" and "workshop" leave the holiday prop in place.
            return when (theme) {
                null, PLAIN, FESTIVAL, SCHOOL, KIDS, COMMUNITY, DINING, MARKET, WORK, PLANT -> LocalLook(festive)
                else -> LocalLook(theme, hat = null, occasion = festive)
            }
        }

        private val links = Regex("""(?i)(?:https?://|www\.)\S+""")
        private fun snippet(text: String, limit: Int): String {
            val sample = text.take(limit)
            return if ("//" in sample || sample.contains("www.", ignoreCase = true)) sample.replace(links, " ") else sample
        }
        private val nearby = terms("next door|nearby|across from|around the corner|next to")

        // Light comes from the listing itself, never the device clock. A card
        // keeps its colors after a refresh, in the library and on a return visit.
        private val lighting = Rules(
            group(LocalLight.NEON, "neon|glow party|glow run|glow night|blacklight|black light|glow in the dark|silent disco|roller disco"),
            group(LocalLight.SUNRISE, "sunrise|at dawn|early bird|morning yoga|morning market|morning walk|daybreak|first light"),
            group(LocalLight.SUNSET, "sunset|sundown|twilight|golden hour|at dusk|dusk"),
            group(LocalLight.MOON, "after dark|moonlight|moonlit|full moon|midnight|starlight|under the stars|night market|night hike|night swim|night ride|night walk|late night|nighttime|after hours")
        )
        private fun lighting(raw: String, text: String): LocalLight? = lighting(text) ?: when {
            "🌅" in raw || "🌄" in raw -> LocalLight.SUNRISE
            "🌇" in raw || "🌆" in raw -> LocalLight.SUNSET
            "🌙" in raw || "🌃" in raw || "🌕" in raw || "🌛" in raw -> LocalLight.MOON
            "🪩" in raw -> LocalLight.NEON
            else -> null
        }

        // Additional clues only dress the card. They never become tags, search
        // terms, dietary claims or business facts. Keep the result row cheap.
        private fun decorate(
            base: LocalLook, headline: String, description: String, details: Boolean, isPlace: Boolean,
            evidence: List<LocalFieldEvidence>, category: String = "", keywords: List<String> = emptyList()
        ): LocalLook {
            val generic = base.motif == PLAIN || base.motif == SHOP || base.motif == DINING
            if (!details && !generic) return base
            val title = snippet(headline, if (isPlace) 256 else 400)
            val body = snippet(description, 512)
            var look = base
            var light: LocalLight? = null
            var confetti = false
            var first: LocalMotif? = null
            var second: LocalMotif? = null
            fun note(item: LocalMotif) {
                if (item == look.motif || item == look.occasion || item == first || second != null) return
                if (look.motif == PLAIN || look.motif == SHOP ||
                    (look.motif == DINING && (item.food || item == FOOD_TRUCK))) {
                    look = LocalLook(item)
                } else if (details) {
                    if (first == null) first = item else second = item
                }
            }
            fun clues(raw: String, isTitle: Boolean) {
                if (raw.isEmpty()) return
                val s = if (isTitle && !details) "" else words(raw, limit = 512)
                if (!isTitle && s.matchesAny(nearby)) return
                if (details && light == null) light = lighting(raw,s)
                LocalSymbols.scan(raw) {
                    // Party punctuation is common on otherwise unrelated announcements.
                    if (it == FESTIVAL) confetti = true else note(it)
                }
                // The primary place selector already examined the name. No need
                // to tokenize it again to draw a result row.
                if (isTitle && !details) return
                if (second != null || (!details && look.motif != base.motif)) return
                if (isPlace && !isTitle && generic) (dish(s) ?: activity(s) ?: premises(s))?.let(::note)
                if (isPlace && details && !isTitle) seasonal(s)?.let(::note)
                // Avoid generic hosts and amenities as extra props. A single
                // recognizable word is enough, even when it follows a hashtag.
                if (!details && look.motif != DINING) return
                for ((item, labels) in dish.groups) {
                    if (item != GRILL && s.matchesAny(labels)) note(item)
                    if (second != null) return
                }
                if (!details) return
                for ((item, labels) in activity.groups) {
                    if (item == KIDS || item == PLANT || item == SCHOOL || item == SPORT || item == TOOLS) continue
                    if (item == ART && look.motif == POTTERY && " clay " in s) continue
                    if (s.matchesAny(labels)) note(item)
                    if (second != null) return
                }
            }
            clues(title, true)
            if (details) {
                // Only fields that describe the subject. Neither a host's name
                // nor an address, account, shop link or search query is a cue.
                if (isPlace) clues(snippet(category,256),true)
                var used=0
                var outdoor=false
                for (i in 0 until minOf(96,evidence.size)) {
                    if (second != null && light != null) break
                    val field=evidence[i]
                    if (isPlace && field.field == "visit notes" && field.value.substringBefore(" · ") == "Outdoor seating") outdoor=true
                    val subject = if (isPlace) field.field == "cuisine" || field.field == "also listed as"
                        else field.field == "event category" || field.field == "event type"
                    if (!subject) continue
                    clues(snippet(field.value,256),true)
                    if (++used == 4) break
                }
                // A scenery cue only. Keep the actual food and the regional hat.
                if (outdoor && look.motif.food) note(PICNIC)
                // Some older saved places only have a tagged cuisine pair.
                if (isPlace && used == 0 && second == null) {
                    val key = keywords.indexOf("cuisine")
                    if (key >= 0) keywords.getOrNull(key+1)?.let { clues(snippet(it,256),true) }
                }
            }
            if ((second == null || details && light == null) && (details || look == base)) clues(body, false)
            if (confetti && look.motif == PLAIN) note(FESTIVAL)
            val tint = if (look.motif != PLAIN && look.occasion < HALLOWEEN) light else null
            return if (first == null && tint == null) look
                else look.copy(extras = listOfNotNull(first, second), light = tint)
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
            LocalMotif.SUSHI, LocalMotif.NOODLES, LocalMotif.DUMPLING, LocalMotif.MATCHA -> CONICAL
            LocalMotif.PIZZA, LocalMotif.PASTA -> BOATER
            LocalMotif.CURRY -> SAFA
            LocalMotif.BURGER, LocalMotif.GRILL, LocalMotif.HOT_DOG -> WESTERN
            else -> null
        }
    }
}

enum class LocalLight { SUNRISE, SUNSET, MOON, NEON }

data class LocalLook(
    val motif: LocalMotif,
    val hat: LocalHat? = LocalHat.forDish(motif),
    val occasion: LocalMotif = motif,
    val extras: List<LocalMotif> = emptyList(),
    val light: LocalLight? = null
)
