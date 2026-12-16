/* anti social, GPL-3.0-or-later. */
package app.antisocial.core

import app.antisocial.core.LocalMotif.*
import com.google.gson.JsonParser
import org.junit.Test
import kotlin.test.assertEquals

class LocalMotifTest {
    private fun place(type: String, name: String = "Copper Cup") = LocalBusiness("fixture", name, category=type)
    private fun cuisine(value: String) = LocalFieldEvidence("cuisine", value, "https://fixture.invalid/", 1, LocalEvidenceKind.PUBLISHER)

    @Test fun stylesFollowTheListingThroughEnrichment() {
        val shop = place("FastFoodRestaurant")
        assertEquals(DINING, LocalMotif.place(shop))
        assertEquals(BURGER, LocalMotif.place(shop.copy(keywords=listOf("organic","yes","cuisine","american;burger"))))
        assertEquals(TACO, LocalMotif.place(shop.copy(evidence=listOf(cuisine("Mexican")))))
        assertEquals(SUSHI, LocalMotif.place(shop.copy(name="Little Sushi",evidence=listOf(cuisine("Japanese")))))
        assertEquals(CURRY, LocalMotif.place(shop.copy(name="An Indian Kitchen")))
        assertEquals(PIZZA, LocalMotif.place(place("ItalianRestaurant","Corner Pizzeria")))
        assertEquals(COFFEE, LocalMotif.place(place("CafeOrCoffeeShop")))
        assertEquals(TACO, LocalMotif.place(place("Mexican Grill")))
        assertEquals(NOODLES, LocalMotif.place(place("ThaiRestaurant")))
        assertEquals(ICE_CREAM, LocalMotif.place(place("ice_cream")))
        assertEquals(HOT_DOG, LocalMotif.place(place("hot_dog")))
    }

    @Test fun regionalStylesAndDishesAreIndependent() {
        fun kitchen(label: String) = LocalMotif.look(place("restaurant").copy(evidence=listOf(cuisine(label))))
        assertEquals(LocalLook(BURGER,LocalHat.WESTERN), kitchen("burger"))
        assertEquals(LocalLook(BURGER,LocalHat.WESTERN), kitchen("american;burger"))
        assertEquals(LocalLook(BURGER,LocalHat.WESTERN), LocalMotif.look(place("Burger Restaurant")))
        assertEquals(LocalLook(BURGER,LocalHat.SOMBRERO), kitchen("mexican;burger"))
        assertEquals(LocalLook(CURRY,LocalHat.CONICAL), kitchen("Thai curry"))
        assertEquals(LocalLook(CURRY,LocalHat.SAFA), kitchen("Indian curry"))
        assertEquals(LocalLook(SUSHI,LocalHat.CONICAL), kitchen("Japanese sushi"))
        assertEquals(LocalLook(BREAD,LocalHat.CONICAL), LocalMotif.look(place("Japanese Bakery")))
        assertEquals(LocalLook(BREAD,LocalHat.BERET), LocalMotif.look(place("French Bakery")))
        assertEquals(LocalLook(BREAD,LocalHat.SOMBRERO), LocalMotif.look(place("Mexican Bakery")))
        assertEquals(LocalLook(TACO,LocalHat.SOMBRERO), LocalMotif.look(place("Mexican")))
        assertEquals(LocalLook(PIZZA,LocalHat.BOATER), kitchen("Italian"))
        assertEquals(LocalLook(WRAP,LocalHat.SAILOR), kitchen("Greek"))
        assertEquals(LocalLook(WRAP,LocalHat.FEZ), kitchen("Turkish"))
        assertEquals(LocalLook(GRILL,LocalHat.WESTERN), kitchen("Texas BBQ"))
        assertEquals(LocalLook(DINING,null),LocalMotif.look(place("restaurant").copy(address="8 French Lane")))
        assertEquals(LocalLook(SCHOOL,null),LocalMotif.look(place("Japanese language school")))
    }

    @Test fun artworkUsesNeitherAnAddressNorUnrelatedText() {
        val ordinary = place("LocalBusiness","Studio 8").copy(address="23 Burger Lane",description="Coffee around the corner",
            keywords=listOf("operator","pizza"),menus=listOf(LocalMenu("https://fixture.invalid/menu","Burger",checkedAt=1)))
        assertEquals(PLAIN,LocalMotif.place(ordinary))
        assertEquals(BOOKS,LocalMotif.place(place("Library","Taco Books")))
        assertEquals(BASKET,LocalMotif.place(place("Indian Grocery Store")))
        assertEquals(CAR,LocalMotif.place(place("car_repair","Pizza Automotive")))
        assertEquals(PETS,LocalMotif.place(place("veterinary clinic")))
        assertEquals(LocalLook(BEAUTY,null),LocalMotif.look(place("Thai Massage")))
        assertEquals(PLAIN,LocalMotif.place(place("LocalBusiness","Parksdale")))
        assertEquals(MUSIC,LocalMotif.event("Santa Cruz Jazz Festival"))
        assertEquals(YULE,LocalMotif.event("Photos with Santa"))
        assertEquals(PLAIN,LocalMotif.event("Board meeting at Evergreen"))
        assertEquals(PLAIN,LocalMotif.event("Annual planning for the new year"))
    }

    @Test fun holidayTakesPrecedenceOverActivityButDoesNotDependOnDate() {
        mapOf("Trick-or-treat concert" to HALLOWEEN, "Yule market" to YULE, "Christmas coffee" to YULE,
            "Winter workshop" to WINTER, "New Year’s Eve concert" to FIREWORKS, "Fireworks display" to FIREWORKS,
            "Egg hunt" to EASTER, "Valentine’s Day" to HEART, "Harvest festival" to HARVEST,
            "Jazz night" to MUSIC, "Farmers’ market" to MARKET, "Open-air film" to FILM,
            "Pottery class" to ART, "5k" to RUN).forEach { (title,expected) ->
            assertEquals(expected, LocalMotif.event(title), title)
        }
    }
    @Test fun publisherAndDirectoryLabelsSelectTheirOwnPicture() {
        mapOf("AmusementPark" to FAIR, "bed_and_breakfast" to STAY, "HealthClub" to FITNESS,
            "GolfCourse" to GOLF, "performing_arts_theater" to STAGE, "MovieTheater" to FILM,
            "BowlingAlley" to BOWLING, "bicycle_repair_station" to BIKE, "BankOrCreditUnion" to BANK,
            "SwimmingPool" to SWIM, "HairSalon" to BEAUTY, "ComputerStore" to TECH,
            "ChildCare" to KIDS, "food_truck" to FOOD_TRUCK, "Aquarium" to AQUARIUM,
            "HealthAndBeautyBusiness" to BEAUTY, "Dentist" to DENTAL, "camera" to PHOTO,
            "BookStore" to BOOKS, "RealEstateAgent" to HOME, "FitnessCentre" to FITNESS,
            "bubble_tea" to BOBA, "ice_cream" to ICE_CREAM, "NightClub" to MUSIC,
            "trampoline_park" to SPORT, "dog_park" to PETS, "camp_site" to CAMP,
            "Lawyer" to LEGAL, "dry_cleaning" to LAUNDRY, "travel_agency" to TRAVEL,
            "electronics" to TECH, "ToyStore" to KIDS, "amusement_arcade" to GAMES,
            "stadium" to SPORT, "flower_shop" to FLOWERS, "post_office" to PARCEL,
            "bar_or_pub" to BREW, "shoe_store" to FASHION, "GiftShop" to GIFT, "jewelry" to JEWEL
        ).forEach { (category,expected) -> assertEquals(expected,LocalMotif.place(place(category)),category) }
        assertEquals(BOWLING,LocalMotif.place(place("LocalBusiness","Southside Bowling Alley")))
        assertEquals(BANK,LocalMotif.place(place("bank","Market Garden")))
        assertEquals(VOLUNTEER,LocalMotif.place(place("food_bank")))
        assertEquals(TECH,LocalMotif.place(place("computer_repair")))
        assertEquals(PLAIN, LocalMotif.place(place("","Network Arcadeology")))
    }

    @Test fun titlesRouteActivitiesBeforeHostsAndKeepCalendarContext() {
        val start = LocalEventTime("2031-05-01",allDay = true)
        fun outing(label: String) = LocalMotif.look(LocalEvent("fixture",label,start))
        mapOf("Trivia at the brewery" to TRIVIA, "Paint and sip" to ART,
            "Open air concert in the park" to MUSIC, "Teen coding workshop" to MAKER,
            "Outdoor movie night" to FILM, "Outdoor jazz concert" to MUSIC,
            "Jazz at the Aquarium" to MUSIC, "Evening at the Aquarium" to AQUARIUM,
            "Happy hour" to DRINK, "Soccer games" to SOCCER, "Service day at the park" to VOLUNTEER,
            "Jam session" to MUSIC, "Family board games" to CARDS, "Story hour" to BOOKS,
            "Yoga on the beach" to YOGA, "Kids science lab" to SCIENCE,
            "Kayaking for beginners" to BOAT, "Nature walk" to HIKE, "Bird walk" to BIRDS,
            "Farmers’ Market with live music" to MARKET, "Pub Quiz" to TRIVIA,
            "5K run and walk" to RUN, "Meteor shower" to SPACE, "Chess club" to CHESS,
            "Kids' playtime" to KIDS, "Food truck rally" to FOOD_TRUCK, "Community cleanup" to VOLUNTEER,
            "Spring festival" to FESTIVAL, "Career fair" to WORK, "Wine tasting" to VINE,
            "Tennis tournament" to TENNIS, "Soccer practice" to SOCCER, "Baseball clinic" to BASEBALL,
            "Board game night" to CARDS, "Arcade Night" to GAMES, "Comedy night" to COMEDY, "St. Patrick’s Day" to CLOVER,
            "Book club" to BOOKS, "Workshop" to SCHOOL, "Summer camp" to CAMP,
            "Ballet recital" to STAGE, "Beach day" to BEACH, "Family movie night" to FILM
        ).forEach { (title, expected) -> assertEquals(expected, outing(title).motif, title) }
        assertEquals(LocalLook(MUSIC,occasion=YULE),outing("Christmas jazz concert"))
        assertEquals(LocalLook(RUN,occasion=HALLOWEEN),outing("Halloween 5K"))
        assertEquals(LocalLook(HALLOWEEN),outing("Halloween parade"))
        val vague = LocalEvent("fixture","Sunset",start,venue="Gym")
        assertEquals(LocalLook(PLAIN),LocalMotif.look(vague))
        assertEquals(MUSIC,LocalMotif.look(vague.copy(description="Come for music and drinks")).motif)
    }

    @Test fun aSingleWordOrSymbolCanDressAnOutingWithoutReplacingItsMainProp() {
        val plain = LocalEvent("fixture","Friday night",LocalEventTime("2032-05-10",allDay=true))
        fun show(text: String, title: String = plain.title) = LocalMotif.look(plain.copy(title=title,description=text))
        assertEquals(BOAT,show("Bring your kayak!").motif)
        for (title in listOf("Clay night at the studio", "Screen printing workshop", "Quilting circle",
            "Watercolour for beginners", "Jewelry making", "Block printing")) {
            assertEquals(LocalLook(ART), show("Tools provided",title), title)
        }
        assertEquals(ART,show("Clay and tools provided").motif)
        assertEquals(TOOLS,show("Tools provided","Woodworking basics").motif)
        assertEquals(ART,show("🎨").motif)
        assertEquals(RUN,show("🏃🏽‍♀️").motif)
        assertEquals(MUSIC,LocalMotif.event("🎶"))
        assertEquals(MUSIC,LocalMotif.event("🎉✨💃"))
        assertEquals(LocalLook(ART),show("🎉🎉📣✨📍🎨🎨🥳"))
        assertEquals(LocalLook(FESTIVAL),show("🎉🥳"))
        assertEquals(LocalLook(MUSIC),show("🎊 #Jazz ✨🎉"))
        assertEquals(LocalLook(RUN,occasion=HALLOWEEN),show("","🎃 5K"))
        assertEquals(LocalLook(BOOKS,occasion=YULE),show("","🎄 Storytime"))
        assertEquals(LocalLook(MUSIC,extras=listOf(PIZZA)),show("Pizza after the show 🍕🍕","Jazz concert"))
        assertEquals(LocalLook(RUN,occasion=HALLOWEEN,extras=listOf(PETS)),show("🐾","Halloween 5K"))
        assertEquals(listOf(MUSIC,BOAT),show("🎸🎸🛶📷","Yoga class").extras)
        assertEquals(PLAIN,show("See https://example.org/pizza or https://example.org/music").motif)
        assertEquals(PLAIN,show("x".repeat(512)+"🎸").motif)
        assertEquals(PLAIN,show("📍 Looking forward to it! ✨").motif)
        assertEquals(HOT_DOG,show("Hot dog night").motif)
        assertEquals(emptyList(),show("Hot dog night").extras)

        val slice=place("restaurant","Corner Pizza")
        for (cue in listOf("🎸","Live music","Piano","🎵 music 🎶","Friday #jazz")) {
            val enriched = slice.copy(description=cue)
            assertEquals(LocalLook(PIZZA,extras=listOf(MUSIC)),LocalMotif.look(enriched))
            assertEquals(LocalLook(PIZZA),LocalMotif.look(enriched,details=false))
        }
        val cafe=place("restaurant").copy(description="🍕 and beer")
        assertEquals(PIZZA,LocalMotif.place(cafe))
        assertEquals(LocalLook(PIZZA,extras=listOf(BREW)),LocalMotif.look(cafe))
        assertEquals(LocalLook(BOOKS,extras=listOf(COFFEE,BREAD)),
            LocalMotif.look(place("bookstore").copy(description="Coffee ☕🥐")))
    }

    @Test fun everyIllustrationHasAPathFromAListingOrEvent() {
        // Exercise actual directory values plus publisher categories and ordinary
        // event headlines. Passing an enum directly to the renderer proves less.
        val reached = mutableSetOf<LocalMotif>()
        val tags = setOf("shop", "amenity", "tourism", "leisure", "office", "craft", "healthcare")
        val directory = requireNotNull(javaClass.getResourceAsStream("/place-search.json"))
            .bufferedReader().use { JsonParser.parseReader(it).asJsonObject }
        for (concept in directory.getAsJsonArray("concepts")) {
            for (group in concept.asJsonObject.getAsJsonArray("tags")) {
                for ((field, value) in group.asJsonObject.entrySet()) {
                    if (field in tags) reached += LocalMotif.place(place(value.asString.replace('_',' ')))
                    if (field == "cuisine") {
                        reached += LocalMotif.place(place("restaurant").copy(keywords = listOf(field,value.asString)))
                    }
                }
            }
        }
        for (type in listOf("FoodTruck", "TennisComplex", "ComedyClub", "Store", "Restaurant", "LocalBusiness")) {
            reached += LocalMotif.place(place(type))
        }
        val date = LocalEventTime("2032-01-01", allDay = true)
        for (title in listOf("St Patrick’s Day", "Fun run", "Pub quiz", "Halloween parade", "Yoga class",
            "Egg hunt", "Christmas tree lighting", "Soccer match", "Farmers’ market", "Harvest festival",
            "Chess night", "Baseball game", "Valentine’s Day", "Summer fireworks", "Pancake breakfast",
            "Salad workshop")) {
            reached += LocalMotif.look(LocalEvent("fixture", title, date)).motif
        }
        assertEquals(emptySet(), LocalMotif.entries.toSet() - reached, "Unreachable illustrations")
    }

    @Test fun realAdaptersCarrySpecificTypesThroughToTheIllustration() {
        val at=java.time.Instant.parse("2030-01-04T00:00:00Z").toEpochMilli()
        val area=LocalArea("fixture","Sampleton","Sampleton",LocalPoint(41.0,-100.0),10,"UTC")
        val source="https://fixture.invalid/calendar"
        val html="""<script type="application/ld+json">
            [{"@type":["Event","MusicEvent"],"name":"The Blue Hour","startDate":"2030-01-07","location":"Studio 4"},
             {"@type":"Restaurant","name":"Counter 7","servesCuisine":"bubble tea","url":"https://fixture.invalid/shop"}]
        </script>"""
        val directory=LocalStructuredData.html(html,source,at,area)
        assertEquals(BOBA,LocalMotif.place(directory.businesses.single()))
        assertEquals(MUSIC,LocalMotif.look(directory.events.single()).motif)
        val ics="""BEGIN:VCALENDAR
            VERSION:2.0
            BEGIN:VEVENT
            UID:sample-1
            SUMMARY:The Blue Hour
            DTSTART:20300108T100000Z
            CATEGORIES:Adults,Astronomy
            END:VEVENT
            END:VCALENDAR""".replace("\n            ","\r\n")+"\r\n"
        val event=LocalCalendars.parse(ics,source,at,area).events.single()
        assertEquals(SPACE, LocalMotif.look(event).motif)
        assertEquals(BOOKS, LocalMotif.look(event.copy(title="Library story time")).motif)
    }
}
