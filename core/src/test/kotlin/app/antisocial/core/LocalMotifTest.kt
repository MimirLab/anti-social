/* anti social, GPL-3.0-or-later. */
package app.antisocial.core

import app.antisocial.core.LocalMotif.*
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
        assertEquals(SANDWICH, LocalMotif.place(place("hot_dog")))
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
        assertEquals(PLAIN,LocalMotif.place(place("Thai Massage")))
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
            "Jazz night" to MUSIC, "Farmers’ market" to BASKET, "Open-air film" to FILM,
            "Pottery class" to ART, "5k" to SPORT).forEach { (title,expected) ->
            assertEquals(expected, LocalMotif.event(title), title)
        }
    }
}
