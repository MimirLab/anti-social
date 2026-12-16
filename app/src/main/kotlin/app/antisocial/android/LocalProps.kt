/* anti social, GPL-3.0-or-later. Original miniature illustrations for local discovery. */
package app.antisocial.android

import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import app.antisocial.core.LocalLook
import app.antisocial.core.LocalHat
import app.antisocial.core.LocalMotif
import app.antisocial.core.LocalMotif.*

private val Gold = Color(0xFFFFCA55)
private val Orange = Color(0xFFFF9249)
private val Plum = Color(0xFFAC97FF)
private val Pink = Color(0xFFFF99BC)
private val Sky = Color(0xFF85D7FF)
private val Leaf = Color(0xFF46C58A)
private val Toast = Color(0xFFB56440)
private val Red = Color(0xFFFF6059)

// Paths in this file are authored at 40 × 40. The contact line is y=36.
// Only the selected drawing is parsed, once at composition. No publisher SVG,
// font, bitmap, file access or parsing in the animation callback.
internal class LocalProps private constructor(look: LocalLook) {
    private val motif = look.motif
    val western = look.hat == LocalHat.WESTERN
    val bowTie = when (motif) {
        MAGIC, BOOKS, COMEDY, STAGE, CANDLE, TRIVIA, VINYL -> Coral
        DISCO, PINBALL, GAMES, MUSIC, SKATES -> Sky
        COOKIE, COFFEE, MATCHA, BOBA, DUMPLING, JUICE -> Gold
        else -> null
    }
    companion object {
        // Rows often share a category. Reuse the finished, read-only paths,
        // never retaining a business, user query or Android context.
        private val illustrations = android.util.LruCache<LocalLook, LocalProps>(8)
        fun forLook(look: LocalLook): LocalProps = illustrations.get(look)
            ?: LocalProps(look).also { illustrations.put(look, it) }
    }

    val accent = when (motif) {
        DISCO, POTTERY, BEES, COOKIE, FRIES, CAMP, FOOD_TRUCK, TRAVEL, BEAUTY, TENNIS, FESTIVAL, DENTAL, SPACE, JEWEL, GAMES, MAKER, BURGER, PIZZA, BREAD, TACO, BREAKFAST, WRAP, SPORT, BASKET, ART -> BrandMint
        DINO, VINYL, PINBALL, SKATES, BUTTERFLY, BANK, BOBA, FASHION, KIDS, HOME, VINE, BOWLING, MARKET, BIKE, CARDS, TRIVIA, SWIM, PHOTO, TECH, SUSHI, GRILL, CAKE, ICE_CREAM, NOODLES, PETS, HEALTH -> Color(0xFFFFDE86)
        YARN, FISHING, MAGIC, MATCHA, BEACH, COMMUNITY, FITNESS, YOGA, LAUNDRY, GOLF, FLOWERS, CHESS, BIRDS, SCIENCE, AQUARIUM, COFFEE, CAR, TOOLS, BOOKS, SCHOOL, SEAFOOD, PLANT -> Color(0xFFFFC6AC)
        else -> Color(0xFFBDE5FF)
    }

    private class Layer(val path: Path, val color: Color, val border: Boolean)
    private val prop = ArrayList<Layer>(8)
    private val hat = ArrayList<Layer>(4)
    private val outline = Stroke(1.95f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    private val pen = Stroke(1.75f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    private fun MutableList<Layer>.piece(color: Color, svg: String, border: Boolean = true) {
        add(Layer(Path().apply { addSvg(svg) }, color, border))
    }
    private fun MutableList<Layer>.disc(color: Color, x: Int, y: Int, radius: Int, border: Boolean = true) {
        add(Layer(Path().apply { addOval(Rect(Offset(x.toFloat(), y.toFloat()),radius.toFloat())) }, color, border))
    }
    private fun MutableList<Layer>.wheels() {
        for (x in listOf(10,30)) {
            disc(BrandInk,x,31,5)
            disc(Cream,x,31,2,false)
        }
    }
    private fun MutableList<Layer>.ink(svg: String) = piece(Color.Unspecified, svg, false)
    private fun paint(scope: DrawScope, layers: List<Layer>) = with(scope) {
        for (part in layers) {
            if (part.color == Color.Unspecified) drawPath(part.path, BrandInk, style = pen)
            else drawPath(part.path, part.color)
            if (part.border) drawPath(part.path, BrandInk, style = outline)
        }
    }
    // Tip the brim towards the tray once, in time with the executive's bow.
    fun head(scope: DrawScope, bow: Float) {
        if (western && bow > 0f) scope.rotate(-16f * bow, Offset(-19f,-14f)) { paint(this, hat) }
        else paint(scope, hat)
    }
    fun item(scope: DrawScope) = paint(scope, prop)

    init {
        with(prop) {
            when (motif) {
                PLAIN -> Unit
                DUMPLING -> {
                    piece(Orange,"M3 22Q19 15 37 22L35 32Q20 39 5 32Z")
                    piece(Cream,"M5 23C4 13 10 13 14 9L12 6L20 7L27 4L26 9Q38 15 35 23Q20 29 5 23Z")
                    ink("M14 9Q10 12 11 16M18 10L17 14M23 9L27 14M5 27Q20 33 35 27M16 18V19M24 18V19M18 21Q20 23 22 21")
                }
                MATCHA -> {
                    piece(Toast,"M23 18L29 4Q31 1 34 5L30 20Z")
                    piece(Leaf,"M5 16Q20 8 35 16V25Q34 32 26 33V36H14V33Q4 31 5 16Z")
                    piece(BrandMint,"M5 16Q17 9 35 16Q24 25 5 16Z")
                    piece(Cream,"M6 23L14 26L21 23L29 26L34 24Q33 32 25 33H14Q8 31 6 23Z",false)
                    ink("M13 16Q17 14 21 16M13 33H26")
                }
                JUICE -> {
                    piece(Cream,"M19 16L23 3H32V7H26L23 16Z")
                    piece(Orange,"M7 12H32L28 35H11Z")
                    piece(Pink,"M10 23H30L28 34H12Z",false)
                    piece(Cream,"M6 11H33V15H6Z")
                    disc(Gold,10,12,7)
                    ink("M10 7V17M5 12H15M24 21V27")
                }
                COOKIE -> {
                    piece(Gold,"M34 17Q40 28 27 34Q14 39 7 29Q0 20 8 10Q14 3 23 5Q21 11 27 11Q27 18 34 17Z")
                    for ((i,y) in intArrayOf(20,11,27,19,26).withIndex()) disc(Toast,12+i*4,y,2)
                    ink("M8 24L10 27M14 29L16 30")
                }
                FRIES -> {
                    for (i in 0..4) {
                        val x=6+i*6
                        val y=if (i%2==0) 9 else 4
                        piece(Gold,"M$x 24V$y H"+(x+5)+"V24Z")
                    }
                    piece(Coral,"M4 16Q20 24 36 16L32 35H8Z")
                    piece(Gold,"M20 21L22 25L27 26L23 29L24 33L20 31L16 33L17 29L13 26L18 25Z",false)
                }
                VINYL -> {
                    disc(BrandInk,20,20,16)
                    piece(Plum,"M6 20Q8 8 18 6L20 20ZM34 20Q33 31 22 34L20 20Z",false)
                    disc(BrandInk,20,20,12)
                    disc(Coral,20,20,8)
                    disc(Cream,20,20,2,false)
                }
                DISCO -> {
                    disc(Sky,19,21,14)
                    piece(Plum,"M5 21H33Q31 34 19 35Q7 34 5 21Z",false)
                    piece(Cream,"M12 13H19V21H12ZM19 21H26V29H19Z",false)
                    ink("M19 7V35M5 21H33M8 13H30M8 29H30M16 8Q6 21 16 34M22 8Q32 21 22 34")
                    piece(Gold,"M31 2L33 8L38 10L33 12L31 17L29 12L24 10L29 8Z")
                }
                YARN -> {
                    ink("M9 5L25 25M26 3L13 22")
                    disc(Orange,9,5,3);disc(Gold,26,4,3)
                    disc(Pink,18,22,13)
                    ink("M6 19Q18 17 22 10M7 25Q19 24 27 14M11 31Q23 29 30 19M8 15L12 17M21 21L26 26M16 30Q21 38 32 32Q35 30 38 34")
                }
                POTTERY -> {
                    piece(Toast,"M11 6H29Q32 9 26 12C25 17 40 21 30 32L25 36H15L10 32C0 21 15 17 14 12Q8 9 11 6Z")
                    piece(Orange,"M7 22H33L32 29H8Z",false)
                    ink("M14 12H26M8 24L14 28L20 23L26 28L32 24")
                    piece(Sky,"M10 6Q20 3 30 6Q31 11 27 12V15Q23 21 21 13Q19 9 17 16Q16 21 13 18V12Q8 9 10 6Z")
                }
                SKATES -> {
                    disc(Gold,12,32,4); disc(Gold,29,32,4)
                    piece(Plum,"M6 5H20L23 16L34 20Q38 22 36 28H5Z")
                    piece(Pink,"M6 5H20L21 10H6Z")
                    piece(Cream,"M6 23H36V28H6Z")
                    ink("M16 14H22M18 18H26M10 14V18")
                }
                BASKETBALL -> {
                    disc(Orange,20,20,16)
                    ink("M5 14L35 26M14 35L26 5M8 9C18 11 12 30 5 24M32 31C22 29 28 10 35 16")
                }
                FISHING -> {
                    piece(Sky,"M5 21Q13 7 28 19L37 13L35 22L37 30L28 25Q14 38 5 21Z")
                    piece(Gold,"M16 15L21 10L26 17ZM15 29L21 34L24 28Z")
                    ink("M16 16Q21 23 15 29M4 4V13Q3 19 9 16L9 13")
                    disc(BrandInk,12,21,2,false)
                }
                BEES -> {
                    piece(Cream,"M17 20C-1 7 19 0 18 16C22 -2 35 9 20 20Z")
                    piece(BrandInk,"M10 20L2 25L10 27Z")
                    piece(Gold,"M7 24C7 12 35 11 35 24C35 37 7 37 7 24Z")
                    ink("M14 17Q9 24 15 31M21 16Q16 25 21 32M25 16Q23 12 26 10M31 18L35 13")
                    disc(BrandInk,28,23,2,false)
                }
                BUTTERFLY -> {
                    piece(Pink,"M20 20C2 -8 -3 18 11 23C0 33 15 42 20 24C25 42 40 33 29 23C43 18 38 -8 20 20Z")
                    disc(Plum,11,15,4);disc(Plum,29,15,4)
                    disc(Gold,13,28,3);disc(Gold,27,28,3)
                    ink("M20 27V17L16 10M20 17L24 10")
                }
                DINO -> {
                    piece(Orange,"M6 21L7 13L13 18L17 10L22 18L26 13L31 23Z")
                    piece(Leaf,"M3 10Q3 5 11 5Q19 5 19 12L18 18Q27 22 37 19Q35 27 26 29V35H21V31H14V35H9V28L10 17Q3 18 3 14Z")
                    disc(BrandInk,12,10,2,false)
                    ink("M4 13H8M20 24L22 25M26 23L27 24")
                }
                MAGIC -> {
                    piece(BrandInk,"M4 31L26 11L30 15L9 36Z")
                    piece(Cream,"M21 15L26 10L31 15L26 20Z")
                    piece(Gold,"M30 2L32 8L38 10L32 12L30 18L28 12L22 10L28 8Z")
                    ink("M9 7V15M5 11H13M29 25V33M25 29H33")
                }
                PINBALL -> {
                    piece(Plum,"M7 5H33L37 34H3Z")
                    disc(Coral,15,13,4);disc(Gold,25,15,4)
                    disc(Cream,18,22,3)
                    piece(BrandMint,"M7 25L16 29L15 32L6 28ZM24 29L33 25L34 28L25 32Z")
                }
                PICNIC -> {
                    piece(Orange,"M11 22Q10 -5 20 9Q29 -6 29 22Z")
                    disc(Red,11,16,6);disc(Leaf,29,16,6)
                    piece(Gold,"M4 17H36L32 34H8Z")
                    ink("M12 19L14 34M28 19L26 34M7 26H33")
                    piece(Cream,"M6 17H31L21 30Z")
                    piece(Coral,"M11 18H17L23 26L21 29ZM20 18L24 23L28 18Z",false)
                }
                CANDLE -> {
                    piece(Orange,"M20 3C20 9 34 12 21 19C9 19 13 10 20 3Z")
                    piece(Gold,"M20 10Q28 17 20 18Q16 17 20 10Z",false)
                    piece(Plum,"M10 18H30V35H10Z")
                    piece(Cream,"M10 18H30V24C30 28 25 29 25 23Q23 20 21 26C19 34 15 30 15 24H10Z")
                    ink("M20 18V15")
                }
                DINING -> {
                    piece(Gold,"M16 11Q14 4 20 4Q26 4 24 11Z")
                    piece(Cream,"M4 30Q5 10 20 10Q35 10 36 30Z")
                    piece(Sky,"M21 12Q32 13 34 28H27Q28 17 21 12Z",false)
                    ink("M10 23Q11 18 16 16")
                    piece(Gold,"M2 30H38L34 35H6Z")
                }
                BURGER -> {
                    piece(Orange,"M4 27H36Q37 36 30 36H10Q3 36 4 27Z")
                    piece(Toast,"M6 21H34C40 21 40 29 34 29H6C0 29 0 21 6 21Z")
                    piece(Gold,"M5 21L25 20L32 22L25 29L18 23L6 24Z")
                    piece(Leaf,"M4 16H36Q41 21 35 23Q32 24 28 21Q24 25 20 22Q16 25 12 22Q1 26 2 19Z")
                    piece(Gold,"M3 17C3 0 37 0 37 17Z")
                    ink("M12 11L13 10M20 9L21 10M27 11L28 12")
                }
                PIZZA -> {
                    piece(Gold,"M5 10L36 16L13 36L12 26Q8 27 9 22Z")
                    piece(Orange,"M3 11L6 4Q27 3 38 14L35 19Q20 10 3 11Z")
                    piece(Red,"M11 17C11 12 18 12 18 17C18 22 11 22 11 17ZM21 20C21 16 27 16 27 20C27 24 21 24 21 20Z")
                    ink("M15 24L17 26M24 10L27 11")
                }
                TACO -> {
                    piece(Gold,"M3 34Q-1 14 22 11Q38 11 38 30L35 34Z")
                    piece(Leaf,"M4 30Q-1 24 5 20Q2 12 12 13Q16 5 22 11Q33 7 33 20L24 33Z")
                    piece(Red,"M5 24L9 17L16 21L10 29ZM17 19L21 12L28 17L24 22Z")
                    piece(Gold,"M4 35C6 13 36 6 36 35Z")
                    ink("M13 28L14 27M20 31H21M26 23H27")
                }
                NOODLES -> {
                    ink("M17 23L30 3M21 24L37 5")
                    piece(Gold,"M5 24V15C5 6 16 6 16 15V23M14 23V14C14 7 25 7 25 14V24")
                    ink("M10 13V21M20 13V21")
                    piece(Cream,"M25 17C22 9 36 7 36 16V22H25Z")
                    piece(Orange,"M28 17Q31 11 34 17V21H28Z",false)
                    piece(Red,"M2 20H38Q36 31 26 34V36H14V34Q4 31 2 20Z")
                    piece(Cream,"M4 24H36L35 27H5Z",false)
                }
                SUSHI -> {
                    piece(Cream,"M7 22Q6 14 16 14H29Q36 15 36 25V30Q36 36 29 36H11Q4 36 5 29Z")
                    piece(Coral,"M2 24Q2 6 19 6Q37 6 38 24Q22 17 2 24Z")
                    piece(Cream,"M10 10L13 8L8 20L5 21ZM27 9L30 10L35 21L32 20Z",false)
                    piece(BrandInk,"M17 6H23V36H17Z")
                    ink("M10 28H11M29 31H30")
                }
                CURRY -> {
                    piece(Gold,"M7 25C-2 8 13 -3 21 11L30 27Z")
                    ink("M10 12L11 11M14 16L15 15")
                    piece(Cream,"M16 23Q12 14 21 14Q25 6 31 15Q39 15 35 24Z")
                    piece(Orange,"M4 23Q5 14 14 17Q22 13 29 23Z")
                    piece(Leaf,"M17 21Q9 19 12 13Q17 13 19 17Q22 12 26 14Q26 21 17 21Z")
                    piece(Plum,"M2 23H38Q36 35 25 36H15Q5 35 2 23Z")
                    ink("M7 28H33")
                }
                WRAP -> {
                    piece(Leaf,"M8 20Q2 10 11 9Q15 2 21 7Q31 3 30 13Q37 15 29 22Z")
                    piece(Red,"M11 14L16 9L22 16L18 20ZM23 18L26 10L32 13L30 20Z")
                    piece(Gold,"M5 14Q17 12 21 21Q26 15 35 17L25 36H15Z")
                    ink("M21 21L18 31")
                    piece(Cream,"M10 25L30 27L25 36H15Z")
                }
                SEAFOOD -> {
                    piece(Sky,"M10 20Q21 2 38 21Q24 42 10 25L2 32L3 13Z")
                    piece(BrandMint,"M15 17L20 8L28 12L25 15Z")
                    ink("M26 15Q22 21 27 29M30 21H31M17 20L20 23L17 26")
                    piece(Gold,"M12 35H28Q20 22 12 35Z")
                }
                GRILL -> {
                    ink("M10 36L16 29M30 36L24 29M10 8L33 23M29 5L7 23")
                    piece(Orange,"M7 17Q6 12 11 9L18 14L13 21ZM18 11L24 5L31 11L25 18Z")
                    piece(Leaf,"M24 21L30 14L36 19L32 24Z")
                    piece(Red,"M2 21H38C36 38 4 38 2 21Z")
                    ink("M5 26H35")
                }
                SANDWICH -> {
                    piece(Gold,"M5 23L19 12L37 20L35 34L12 36L4 31Z")
                    piece(Leaf,"M3 23L34 18Q42 25 35 28L28 26Q24 32 19 28L13 32L5 29Z")
                    piece(Cream,"M2 22L25 5L38 19L13 26Z")
                    piece(Orange,"M13 26L38 19L37 23L13 30L2 26V22Z")
                    ink("M11 20L21 13")
                }
                SALAD -> {
                    piece(Leaf,"M6 26Q-2 15 10 13Q12 3 20 10Q28 5 31 14Q42 15 33 25Z")
                    piece(Red,"M7 20Q10 11 17 18L15 26H7Z")
                    piece(BrandMint,"M18 22Q19 13 28 15L24 23Z")
                    piece(Cream,"M2 22H38Q36 36 20 36Q4 36 2 22Z")
                    piece(Leaf,"M5 25H35L34 28H6Z",false)
                }
                BREAKFAST -> {
                    piece(Orange,"M6 22C-2 13 7 7 20 7C33 7 42 13 34 22V33Q34 36 30 36H10Q6 36 6 33Z")
                    piece(Cream,"M9 24C7 17 12 10 20 15C28 11 34 21 30 25C31 33 24 34 19 31Q8 34 9 24Z")
                    piece(Gold,"M15 23C15 16 25 16 25 23C25 30 15 30 15 23Z")
                }
                BREAD -> {
                    piece(Orange,"M5 33C-2 26 13 9 27 5C39 2 41 14 30 24C19 35 9 39 5 33Z")
                    piece(Gold,"M7 30Q7 19 27 8Q36 4 35 12L12 31Z",false)
                    ink("M10 20L16 25M16 14L22 19M23 9L28 14")
                }
                DOUGHNUT -> {
                    piece(Orange,"M4 20C4 -2 36 -2 36 20C36 41 4 41 4 20Z")
                    piece(Pink,"M5 21C2 1 37 -2 35 22Q31 30 26 25Q19 35 13 26Q6 29 5 21Z")
                    piece(Cream,"M15 19C15 12 25 12 25 19C25 26 15 26 15 19Z")
                    ink("M11 14L13 12M21 8L23 10M28 17L30 19M12 21H13M20 26L21 27")
                }
                ICE_CREAM -> {
                    piece(Gold,"M9 17H31L21 36H19Z")
                    ink("M16 23L22 29M24 23L18 29")
                    piece(Pink,"M7 17Q8 5 20 5Q32 5 33 17Q36 24 29 23L24 21Q19 31 15 21Q4 26 7 17Z")
                    ink("M14 14L16 12M23 11L25 13")
                }
                CAKE -> {
                    piece(Pink,"M5 18L28 8L36 18V36H5Z")
                    piece(Cream,"M5 25H36V29H5Z",false)
                    piece(Cream,"M5 17L27 8L36 17Q38 24 31 22Q27 28 23 21Q18 24 13 21Q4 27 5 17Z")
                    piece(Red,"M18 11C18 4 28 4 28 11C28 18 18 18 18 11Z")
                    ink("M23 7L26 3")
                }
                COFFEE -> {
                    ink("M11 10Q7 7 11 3M20 10Q16 7 20 3")
                    piece(Cream,"M25 16Q39 12 38 23Q38 31 25 30ZM29 20V26Q38 23 29 20Z")
                    piece(Cream,"M4 14H29V25Q29 35 17 35Q4 35 4 25Z")
                    piece(Toast,"M5 15Q16 10 28 15Q16 22 5 15Z")
                    ink("M13 24V28M20 24V28")
                }
                DRINK -> {
                    piece(BrandMint,"M25 18C25 3 40 6 38 17L35 27Z")
                    ink("M18 20L13 5L6 3")
                    piece(Cream,"M7 13H33L29 36H11Z")
                    piece(Orange,"M10 20Q16 23 30 19L27 34H13Z",false)
                    ink("M16 13L20 25M25 29V24")
                }
                BOOKS, SCHOOL -> {
                    piece(Plum,"M5 26H35V36H5ZM5 6H35V16H5Z")
                    piece(Coral,"M2 16H32V26H2Z")
                    piece(Cream,"M11 9H34V13H11ZM7 19H31V23H7ZM11 29H34V33H11Z",false)
                    piece(Gold,"M21 9H26V19L23 17L21 19Z")
                }
                PETS -> {
                    piece(Pink,"M7 30C9 25 14 18 20 18C26 18 31 25 33 30C35 40 24 34 20 34C16 34 5 40 7 30Z")
                    piece(Cream,"M11 10C11 2 19 2 19 10C19 18 11 18 11 10ZM22 10C22 2 30 2 30 10C30 18 22 18 22 10ZM3 18C1 10 9 10 10 18C11 25 4 25 3 18ZM30 18C31 10 39 10 37 18C36 25 29 25 30 18Z")
                }
                PLANT -> {
                    piece(Leaf,"M20 23Q16 5 36 5Q37 22 20 23ZM19 23Q1 24 4 10Q18 9 19 23Z")
                    ink("M10 16L20 24L29 13")
                    piece(Coral,"M8 23H32L28 36H12Z")
                    ink("M10 27H30")
                }
                TOOLS -> {
                    piece(Sky,"M5 29L19 15Q16 3 28 3L24 10L30 15L36 9Q38 22 25 22L12 35C8 39 1 34 5 29Z")
                    ink("M9 31H10")
                }
                HEALTH -> {
                    piece(Cream,"M6 26L23 7C31 -1 43 10 34 19L18 35C10 41 0 33 6 26Z")
                    piece(Coral,"M6 26L14 17L26 27L18 35C10 41 0 33 6 26Z")
                    ink("M23 14L27 10")
                }
                STAY -> {
                    piece(Gold,"M14 19C4 2 36 2 26 19L30 27L22 32L20 36L16 33L19 29L16 27L19 24L16 22Z")
                    piece(Cream,"M16 12C16 7 24 7 24 12C24 17 16 17 16 12Z")
                }
                CAR -> {
                    piece(Coral,"M4 21L10 10H30L36 21Q39 21 39 26V31H2V25Q2 21 4 21Z")
                    piece(Sky,"M9 21L13 13H27L31 21Z")
                    piece(BrandInk,"M5 31H12V36H5ZM29 31H36V36H29Z")
                    piece(Gold,"M5 25H11V28H5ZM29 25H35V28H29Z",false)
                    ink("M16 27H24")
                }
                BASKET, HARVEST -> {
                    piece(Leaf,"M3 22Q-2 9 8 14Q8 4 15 10L20 25ZM23 20Q26 3 31 12Q40 10 36 24Z")
                    piece(Red,"M11 19Q11 10 20 13Q28 10 29 19L26 27H15Z")
                    ink("M20 13L23 8")
                    piece(Gold,"M3 20H37L32 36H8Z")
                    ink("M4 24H36M12 28L13 32M20 28V32M28 28L27 32")
                }
                SHOP -> {
                    piece(Plum,"M7 13H33L36 36H4Z")
                    ink("M14 16V10C14 2 26 2 26 10V16")
                    piece(Cream,"M13 25H27V29H13Z",false)
                }
                SPORT -> {
                    piece(Orange,"M4 20C4 -2 36 -2 36 20C36 42 4 42 4 20Z")
                    ink("M4 20H36M20 4V36M10 7Q21 20 10 33M30 7Q19 20 30 33")
                }
                ART -> {
                    piece(Gold,"M3 21C4 4 26 -1 35 13C43 25 29 25 26 25Q21 26 24 31Q26 36 18 36C9 36 2 29 3 21Z")
                    piece(Cream,"M10 26C10 21 17 21 17 26C17 31 10 31 10 26Z")
                    piece(Red,"M8 16C8 11 15 11 15 16C15 21 8 21 8 16Z",false)
                    piece(Leaf,"M17 11C17 6 24 6 24 11C24 16 17 16 17 11Z",false)
                    piece(Plum,"M26 16C26 11 33 11 33 16C33 21 26 21 26 16Z",false)
                }
                MUSIC -> {
                    piece(Pink,"M12 25V9L34 4V28C34 35 20 36 20 29Q20 23 29 23V14L17 17V31C17 38 3 38 3 31Q3 25 12 25Z")
                    ink("M13 14L32 9")
                }
                FILM -> {
                    piece(Cream,"M4 16H36V35H4ZM3 11L34 4L36 11L5 18Z")
                    piece(BrandInk,"M5 24H35V34H5ZM6 17L9 10L15 9L12 16ZM20 14L23 7L29 6L26 13Z",false)
                    ink("M10 17L14 23M21 17L25 23M32 17L35 22")
                    piece(Gold,"M17 26L24 29L17 33Z",false)
                }
                BOBA -> {
                    piece(Plum,"M7 12H33L30 36H10Z")
                    piece(Pink,"M10 15H30L29 25Q20 21 11 25Z",false)
                    ink("M21 11L27 3H32")
                    piece(Cream,"M5 14Q4 9 9 9H31Q36 9 35 14Z")
                    for (x in 14..26 step 6) disc(BrandInk,x,31,2,false)
                    for (x in 17..23 step 6) disc(BrandInk,x,26,2,false)
                    ink("M13 17V21")
                }
                BREW -> {
                    piece(Gold,"M23 14H33Q40 14 38 21L36 26Q35 30 25 30V25H31L33 19H23Z")
                    piece(Orange,"M5 11H28V33Q28 36 24 36H9Q5 36 5 33Z")
                    piece(Cream,"M4 15C0 10 4 6 8 7Q11 1 17 5Q25 1 27 8Q35 9 29 15H14V20C14 25 8 24 8 20V15Z")
                    ink("M5 32H28M18 19V28M23 19V28M11 27V28")
                }
                VINE -> {
                    piece(Leaf,"M8 12Q5 3 16 5L22 14Q30 2 37 9Q35 19 25 20Z")
                    ink("M20 16Q19 4 26 3")
                    for (row in 0..2) for (i in 0..2-row) disc(Plum,10+5*row+10*i,15+8*row,5)
                    disc(Cream,9,13,1,false)
                    disc(Cream,19,13,1,false)
                }
                PASTA -> {
                    piece(Gold,"M4 23Q2 16 9 16Q8 9 17 11Q21 6 27 12Q36 11 36 24Z")
                    ink("M10 23Q13 10 21 17Q26 22 31 17M17 18L15 22")
                    piece(Red,"M12 13Q13 7 19 10Q29 6 31 16Q24 14 23 18Q20 13 12 13Z")
                    piece(Leaf,"M21 10Q12 12 13 4Q20 4 21 10Q25 1 31 5Q29 12 21 10Z")
                    piece(Cream,"M2 22H38Q36 36 20 36Q4 36 2 22Z")
                    ink("M4 27H36")
                }
                HOT_DOG -> {
                    piece(Gold,"M6 25L22 7C32 -3 45 11 34 19L18 35Q5 41 6 25Z")
                    piece(Red,"M4 26L25 5C31 0 39 7 34 13L12 34C7 40 -1 32 4 26Z")
                    piece(Orange,"M11 30L30 11Q39 8 37 17L18 36Q7 39 11 30Z")
                    piece(Gold,"M6 28L7 22L13 22L13 16L19 16L19 10L25 10L26 6L28 7L27 13H22V19H16V25H10L9 30Z",false)
                }
                CANDY -> {
                    piece(Pink,"M14 25L19 36L6 35L3 24ZM25 14L20 4L33 5L37 17Z")
                    disc(Red,20,20,12)
                    piece(Cream,"M10 24Q21 20 21 10L26 12Q24 23 13 28Z",false)
                }
                FOOD_TRUCK -> {
                    piece(Gold,"M2 8H25V16H32L38 24V31H2Z")
                    piece(Sky,"M26 19H33L36 24H26Z")
                    piece(Cream,"M6 13H21V24H6Z")
                    piece(Red,"M2 8H24L26 14H2Z")
                    piece(Cream,"M7 9H11L10 13H5ZM16 9H20L21 13H16Z",false)
                    ink("M6 21H21M26 25V30")
                    wheels()
                }
                BANK -> {
                    piece(Pink,"M10 15Q15 9 24 12L31 7V16L37 18V26H32L29 30V36H23V32H15V36H10L9 30C2 27 2 19 10 15Z")
                    ink("M15 16H22M28 20V21M6 24Q-1 21 4 18")
                    disc(Gold,16,7,5)
                    ink("M16 5V9")
                }
                LEGAL -> {
                    piece(Toast,"M21 11L36 26Q37 29 32 31L17 16Z")
                    piece(Orange,"M5 18L19 4L28 13L14 27Z")
                    ink("M9 15L17 23M15 8L24 17")
                    piece(Toast,"M4 31H24L27 36H1Z")
                }
                WORK -> {
                    ink("M13 13V6H27V13")
                    piece(Toast,"M4 12H36V35H4Z")
                    piece(Orange,"M2 11H38L36 23H4Z")
                    piece(Gold,"M17 20H23V26H17Z")
                    ink("M7 15H13")
                }
                PARCEL -> {
                    piece(Orange,"M3 12L19 4L37 12V28L20 36L3 28Z")
                    piece(Gold,"M3 12L19 4L37 12L20 20Z")
                    piece(Cream,"M9 9L15 6L31 15V22L26 25V17Z")
                    ink("M20 20V35M7 24L13 27")
                }
                HOME -> {
                    piece(Cream,"M7 17L20 6L33 17V36H7Z")
                    piece(Red,"M2 18L20 2L38 18L34 22L20 10L6 22Z")
                    piece(Sky,"M11 21H18V28H11Z")
                    piece(Leaf,"M22 21H29V36H22Z")
                }
                TRAVEL -> {
                    piece(Cream,"M4 25L16 15L7 6L11 3L24 9C35 0 42 7 33 15L27 19L30 33L25 36L19 23L11 30L10 36L6 34L5 30L1 27Z")
                    piece(Red,"M13 5L16 7L12 11L9 8Z",false)
                    ink("M19 18L25 13M29 10L30 11")
                }
                BIKE -> {
                    for (x in listOf(10,30)) disc(Cream,x,27,9)
                    piece(Coral,"M17 27L12 15H24L17 27Z")
                    ink("M10 27L12 16M10 27H17M8 12H15M30 27L24 10H29")
                    disc(Gold,18,27,3)
                }
                TECH -> {
                    piece(Plum,"M5 6H35V29H5Z")
                    piece(BrandInk,"M8 9H32V25H8Z",false)
                    piece(BrandMint,"M14 13H17V21H14ZM23 13H26V21H23Z",false)
                    piece(Cream,"M5 28H35L39 34L36 36H4L1 34Z")
                    ink("M17 32H23")
                }
                BEAUTY -> {
                    piece(Pink,"M5 6L20 17L33 4Q36 11 23 21L30 29L25 31L20 24L13 31L10 27L16 21Q4 13 5 6Z")
                    for (x in listOf(10,29)) {
                        disc(Plum,x,30,6)
                        disc(Cream,x,30,2)
                    }
                    disc(Gold,20,20,3)
                }
                FASHION -> {
                    piece(Plum,"M2 17L7 8L14 5Q20 13 26 5L33 8L38 17L31 22L28 19V36H12V19L9 22Z")
                    piece(Pink,"M12 23H28V28H12Z",false)
                    ink("M14 6Q20 20 26 6")
                }
                JEWEL -> {
                    piece(Sky,"M2 15L11 5H29L38 15L20 36Z")
                    piece(Cream,"M12 15L20 5L28 15L20 34Z")
                    ink("M2 15H38M10 6L12 15M29 6L28 15")
                }
                GIFT -> {
                    piece(Red,"M20 15C-7 14 10 -6 20 13C28 -5 45 13 20 15Z")
                    piece(Plum,"M6 18H34V36H6Z")
                    piece(Pink,"M4 13H36V21H4Z")
                    piece(Gold,"M17 13H23V36H17Z")
                }
                LAUNDRY -> {
                    piece(Sky,"M7 4H33V36H7Z")
                    disc(Cream,20,23,10)
                    piece(Plum,"M12 23Q16 19 20 23Q25 27 28 22Q27 31 20 31Q13 31 12 23Z",false)
                    ink("M8 11H32M12 7H17M27 7V8")
                }
                DENTAL -> {
                    piece(Cream,"M20 8C4 -2 1 14 8 23Q10 36 14 36C18 36 15 22 20 22C25 22 22 36 26 36Q30 36 32 23C39 14 36 -2 20 8Z")
                    ink("M11 14Q12 10 15 11M17 15V17M23 15V17")
                }
                FLOWERS -> {
                    piece(Leaf,"M19 36Q4 36 4 24Q14 24 19 32V16H21V32Q26 24 36 24Q35 36 19 36Z")
                    piece(Pink,"M15 8Q20 -3 25 8Q37 8 30 17Q33 27 20 22Q8 27 10 17Q2 8 15 8Z")
                    disc(Gold,20,14,5)
                }
                PHOTO -> {
                    piece(Plum,"M3 12H11L15 6H25L29 12H37V34H3Z")
                    disc(Cream,20,22,10)
                    disc(Sky,20,22,6)
                    disc(Cream,18,20,2,false)
                    ink("M7 16H9M31 16H33")
                }
                CAMP -> {
                    piece(Gold,"M2 35L14 7H27L39 35Z")
                    piece(Orange,"M2 35L14 7L27 35Z")
                    piece(BrandInk,"M9 34L14 20L20 34Z")
                    ink("M12 3L15 9L17 3M27 13L34 31")
                }
                HIKE -> {
                    piece(Orange,"M5 12L20 7Q18 20 26 21L32 22Q38 23 37 32H5Z")
                    piece(Toast,"M3 29H37V36H24L17 34L14 36H3ZM4 8L20 4L21 10L5 14Z")
                    ink("M15 17L20 15M17 21L22 19M20 25L25 22")
                }
                BIRDS -> {
                    piece(Leaf,"M4 25L10 8H16L18 15H22L24 8H30L36 25Z")
                    ink("M16 20H24")
                    for (x in listOf(11,29)) {
                        disc(BrandInk,x,26,9)
                        disc(Sky,x,26,6,false)
                        disc(Cream,x-2,24,2,false)
                    }
                }
                BEACH -> {
                    disc(Cream,20,20,16)
                    piece(Red,"M20 16Q16 5 8 10Q14 2 25 6Q31 9 20 16Z",false)
                    piece(Gold,"M20 16Q31 10 35 16Q38 28 26 34Q30 24 20 16Z",false)
                    piece(Sky,"M20 16Q8 21 6 13Q1 23 13 34Q10 23 20 16Z",false)
                    ink("M8 10Q16 5 20 16Q30 22 26 34M5 16Q8 21 20 16Q31 10 35 16M12 33Q10 24 20 16")
                    disc(Cream,20,16,4)
                }
                SWIM -> {
                    disc(Red,20,20,16)
                    piece(Cream,"M14 6Q20 3 26 6L22 15H18ZM14 34Q20 37 26 34L22 25H18ZM6 14Q3 20 6 26L15 22V18ZM34 14Q37 20 34 26L25 22V18Z",false)
                    disc(Sky,20,20,7)
                }
                BOAT -> {
                    piece(Cream,"M17 4V25H2Z")
                    piece(Gold,"M21 9L36 25H21Z")
                    piece(Red,"M2 28H38L31 36H10Z")
                    ink("M18 27V5")
                }
                AQUARIUM -> {
                    piece(Sky,"M4 9H36Q47 35 20 36Q-7 35 4 9Z")
                    piece(Cream,"M3 9Q7 12 13 9Q20 6 28 9L37 10V6H3Z")
                    piece(Orange,"M13 21Q23 10 33 23Q24 33 13 24L8 28V17Z")
                    ink("M26 21V22")
                    disc(Cream,30,14,2,false)
                }
                GOLF -> {
                    piece(Leaf,"M2 31Q2 26 19 26Q37 26 38 31Q38 36 19 36Q2 36 2 31Z")
                    ink("M21 31V4M18 31H24")
                    piece(Red,"M21 4L37 10L21 16Z")
                    disc(Cream,10,26,4)
                }
                TENNIS -> {
                    disc(Leaf,20,20,16)
                    piece(Cream,"M5 16Q15 11 17 5L20 5Q17 14 5 20ZM35 24Q25 29 23 35L20 35Q23 25 35 20Z",false)
                }
                RUN -> {
                    piece(Sky,"M3 14L8 10Q12 18 19 11L28 20Q38 22 38 29L33 33L3 30Z")
                    piece(Cream,"M3 26L38 28Q40 35 31 35L3 33Z")
                    piece(Red,"M9 19Q11 27 24 19Q5 33 9 19Z",false)
                    ink("M17 16L21 13M21 19L24 16M25 22L28 20M2 6H12")
                }
                FITNESS -> {
                    piece(Plum,"M5 12H13V28H5ZM27 12H35V28H27Z")
                    piece(Cream,"M2 17H38V23H2Z")
                    for (x in listOf(8,26)) piece(Plum,"M$x 8h6v24h-6Z")
                    ink("M11 12V16M29 12V16")
                }
                YOGA -> {
                    piece(Leaf,"M20 32Q5 37 2 20Q12 20 20 28Q27 20 38 20Q33 37 20 32Z")
                    piece(Plum,"M20 32Q5 26 8 10Q20 14 20 24Q24 12 32 10Q36 24 20 32Z")
                    piece(Pink,"M20 32Q7 18 20 4Q33 18 20 32Z")
                }
                SOCCER -> {
                    disc(Cream,20,20,16)
                    piece(BrandInk,"M13 18L20 13L27 18L24 26H16ZM15 5L20 10L25 5ZM4 15L9 19L5 25ZM36 15L31 19L35 25ZM8 30L15 30L16 35ZM32 30L25 30L24 35Z",false)
                    ink("M20 8V14M13 18H8M32 18H27M16 25L13 31M24 25L27 31")
                }
                BASEBALL -> {
                    disc(Cream,20,20,16)
                    piece(Red,"M7 11Q19 20 7 29L10 32Q24 20 10 8ZM33 11Q21 20 33 29L30 32Q16 20 30 8Z",false)
                    ink("M10 16L14 13M11 21H15M10 24L14 27M30 16L26 13M29 21H25M30 24L26 27")
                }
                BOWLING -> {
                    piece(Cream,"M23 36C15 25 24 18 23 13C16 -1 40 -1 32 13C29 20 41 24 33 36Z")
                    piece(Red,"M22 14H33V17H22ZM21 19H34V22H21Z",false)
                    disc(Plum,13,25,11)
                    ink("M11 19V20M16 20V21M13 24V25")
                }
                GAMES -> {
                    piece(Plum,"M9 12H31Q36 12 38 28Q37 38 28 28L25 24H15L9 31Q0 36 2 24Q4 12 9 12Z")
                    ink("M12 15V23M8 19H16M20 12V8Q21 5 25 6")
                    disc(Red,30,17,2)
                    disc(Gold,25,20,2)
                }
                CARDS -> {
                    piece(Plum,"M2 10L21 4L28 29L9 35Z")
                    piece(Cream,"M17 6L37 12L30 36L10 30Z")
                    piece(Red,"M22 27C10 14 21 11 24 18C30 13 36 22 22 27Z",false)
                    ink("M20 10L19 12M27 30V31")
                }
                CHESS -> {
                    piece(Cream,"M8 5H13V10H17V5H23V10H27V5H32V14L27 18L28 27L33 31V36H7V31L12 27L13 18L8 14Z")
                    piece(Plum,"M14 19H26L27 28H13Z",false)
                    ink("M13 18H27M12 27H28M8 31H32M20 20V24")
                }
                FAIR -> {
                    disc(Gold,20,17,13)
                    ink("M20 5V17M8 19L32 15M11 9L29 25M11 25L29 9")
                    piece(Cream,"M18 17H22L30 36H25L20 24L15 36H10Z")
                    for (x in listOf(7,33)) disc(Plum,x,17,4)
                    for (x in listOf(13,27)) disc(Red,x,7,4)
                    disc(Leaf,20,17,4)
                }
                KIDS -> {
                    for (x in listOf(9,31)) disc(Toast,x,11,7)
                    disc(Orange,20,21,15)
                    disc(Cream,20,27,7,false)
                    ink("M13 18V20M27 18V20M18 24H22L20 27Z")
                }
                FESTIVAL -> {
                    ink("M10 18Q7 31 23 36M30 15Q31 31 17 36M20 18V35")
                    disc(Sky,10,15,9)
                    disc(Gold,30,15,9)
                    piece(Red,"M20 25Q10 18 10 12C10 -1 30 -1 30 12Q30 19 20 25Z")
                    piece(Cream,"M13 11Q14 5 18 6L16 11Z",false)
                }
                VOLUNTEER -> {
                    piece(Red,"M20 23C-5 9 14 -3 20 9C26 -3 45 9 20 23Z")
                    piece(Gold,"M4 21H13L26 25L33 20Q39 18 38 24L23 35L4 30Z")
                    piece(Plum,"M2 19H10V34H2Z")
                    ink("M17 27L26 28L27 25")
                }
                COMMUNITY -> {
                    disc(Gold,9,15,5)
                    disc(Pink,31,15,5)
                    piece(Sky,"M2 31V26Q2 20 10 20H30Q38 20 38 26V31Z")
                    disc(Cream,20,12,7)
                    piece(Leaf,"M10 35V29Q10 20 20 20Q30 20 30 29V35Z")
                    ink("M17 35V30M23 35V30")
                }
                COMEDY -> {
                    piece(Plum,"M5 30L17 13L26 22L10 36Z")
                    disc(Gold,25,14,11)
                    ink("M15 10L29 24M20 5L34 19M19 17L28 8M14 25L17 22")
                }
                STAGE -> {
                    piece(Plum,"M3 7L22 4Q27 22 17 27Q6 26 3 7Z")
                    ink("M8 12L11 11M15 10H18M12 21Q14 17 18 20")
                    piece(Gold,"M15 12L38 16Q35 35 23 36Q13 31 15 12Z")
                    ink("M20 19L23 20M29 21H32M20 25Q23 33 30 27")
                }
                TRIVIA -> {
                    piece(Gold,"M13 27C12 21 7 21 7 14C7 -1 33 -1 33 14C33 21 28 21 27 27Z")
                    piece(Plum,"M13 27H27L24 36H16Z")
                    ink("M16 31H25M16 12C16 6 25 6 25 12Q25 15 21 16V18M21 22V23")
                }
                SCIENCE -> {
                    piece(Cream,"M14 4H26V9H24V15L36 30Q38 36 32 36H8Q2 36 4 30L16 15V9H14Z")
                    piece(Leaf,"M12 23Q18 20 21 24Q25 26 29 24L35 32Q35 35 30 35H9Q3 35 7 30Z",false)
                    ink("M15 9H25M16 15H20")
                    disc(Cream,16,28,2,false)
                    disc(Plum,24,30,2,false)
                }
                SPACE -> {
                    piece(Gold,"M10 24Q4 24 3 36Q17 36 16 29Z")
                    piece(Red,"M13 27L10 32L8 33L9 29Z",false)
                    piece(Red,"M5 23L6 14L20 11L27 19L24 33L16 34L16 24Z")
                    piece(Cream,"M9 22Q14 4 36 3Q35 24 17 30Z")
                    piece(Red,"M24 6Q29 4 35 4L33 15Z",false)
                    disc(Sky,23,16,5)
                }
                MAKER -> {
                    piece(Gold,"M4 18H36V35H4ZM9 18V7H31V18Z")
                    for (x in 12..23 step 11) piece(Red,"M$x 8v-4h5v4Z")
                    ink("M14 18V35M28 18V35M10 13H14M9 23V30")
                }
                MARKET -> {
                    piece(Gold,"M6 11H34V36H6Z")
                    piece(Cream,"M9 13H31V27H9Z")
                    disc(Red,15,23,4)
                    disc(Leaf,24,22,5)
                    piece(Red,"M3 15L7 5H33L37 15Q35 20 29 16Q24 20 20 16Q16 20 11 16Q5 20 3 15Z")
                    piece(Cream,"M13 6H17L16 16H11ZM23 6H27L29 16H24Z",false)
                    ink("M6 27H34")
                }
                CLOVER -> {
                    piece(Leaf,"M19 20C-4 34 -3 9 14 14C0 -2 40 -2 26 14C44 9 44 32 22 22Q21 30 29 34L22 36Q17 30 19 20Z")
                    ink("M20 18V9M9 18L16 19M25 19L32 18")
                }
                HALLOWEEN -> {
                    piece(Leaf,"M17 15L16 4L22 3L23 14Z")
                    piece(Orange,"M3 23Q2 8 16 11Q20 9 25 11C43 6 41 40 24 35Q20 37 16 35Q3 38 3 23Z")
                    piece(BrandInk,"M7 22L12 15L17 22ZM23 22L28 15L33 22ZM9 25L15 27L16 30H20L21 27L30 25Q21 39 9 25Z",false)
                }
                YULE -> {
                    piece(Toast,"M16 29H24V36H16Z")
                    piece(Leaf,"M20 6L32 20H28L37 31H3L12 20H8Z")
                    piece(Gold,"M20 1L23 6L28 7L24 11L25 16L20 13L15 16L16 11L12 7L17 6Z")
                    piece(Cream,"M12 21Q17 24 29 20Q20 28 12 21ZM8 29H11V26H8ZM23 29H26V26H23Z",false)
                }
                WINTER -> {
                    piece(Cream,"M8 26Q8 20 13 17C6 1 34 1 27 17Q32 20 32 26Q32 36 20 36Q8 36 8 26Z")
                    piece(Coral,"M11 18H29V23H18V29H13V23H11Z")
                    ink("M17 12V13M23 12V13M22 27H23M22 31H23")
                }
                FIREWORKS -> {
                    piece(Plum,"M6 35L11 13L27 28Z")
                    piece(Gold,"M11 13Q18 11 27 28Q17 32 11 13Z")
                    ink("M9 23L17 31")
                    piece(Coral,"M26 3L29 9L36 10L31 15L32 22L26 19L20 22L21 15L16 10L23 9Z")
                }
                HEART -> piece(Red,"M20 36C-17 12 14 -4 20 12C26 -4 57 12 20 36Z")
                EASTER -> {
                    piece(Pink,"M7 23C7 11 16 3 20 3C24 3 33 11 33 23C33 40 7 40 7 23Z")
                    piece(Gold,"M9 15L15 19L20 15L25 19L31 15L33 22L26 26L20 22L15 26L7 22Z")
                    ink("M18 10H21M18 30H21")
                }
            }
        }
        if (look.hat != null) regionalHat(requireNotNull(look.hat)) else headwear(look.occasion)
    }

    // Face-local coordinates keep the accessory on the robot throughout its bow.
    private fun regionalHat(style: LocalHat) = with(hat) {
        when (style) {
            LocalHat.SOMBRERO -> {
                // High crown, a turned-up woven brim and a two-tone zigzag border.
                piece(Gold,"M-14 -15L-7 -27Q0 -32 7 -27L14 -15Z")
                piece(Leaf,"M-11 -21Q0 -18 11 -21L13 -16H-13Z")
                piece(Gold,"M-30 -22Q0 -13 30 -22Q28 -14 21 -12Q0 -9 -21 -12Q-28 -14 -30 -22Z")
                piece(Red,"M-25 -19L-19 -13L-15 -17L-10 -12L-5 -16L0 -12L5 -16L10 -12L15 -17L19 -13L25 -19Q0 -13 -25 -19Z",false)
                ink("M-24 -18L-19 -14L-15 -17M15 -17L19 -14L24 -18")
            }
            LocalHat.CONICAL -> {
                // Straw ribs converge at the tip. Leave the robot's eyes clear.
                piece(Orange,"M-27 -13Q0 -8 27 -13L0 -25Z")
                piece(Gold,"M-28 -13L-2 -29Q0 -30 2 -29L28 -13Q0 -17 -28 -13Z")
                piece(Cream,"M-3 -27L-20 -15L-14 -16Z",false)
                ink("M-3 -26L-10 -16M3 -26L10 -16M0 -26V-16")
                piece(Red,"M-6 -26L-2 -29H2L6 -26Z")
            }
            LocalHat.BOATER -> {
                piece(Gold,"M-16 -16V-26Q0 -29 16 -26V-16Z")
                piece(Red,"M-16 -22H16V-16H-16Z")
                piece(Leaf,"M-15 -21H-5V-17H-15Z",false)
                piece(Cream,"M-5 -21H5V-17H-5Z",false)
                piece(Gold,"M-25 -16H25L23 -12H-23Z")
                piece(Red,"M15 -21L25 -23L22 -19L26 -15L15 -17Z")
            }
            LocalHat.SAFA -> {
                piece(Gold,"M9 -22Q12 -30 19 -29L17 -25L22 -24L14 -18Z")
                piece(Coral,"M-18 -14Q-20 -28 -3 -28Q17 -29 18 -14Q7 -15 0 -10Q-8 -15 -18 -14Z")
                piece(Orange,"M-16 -20Q-10 -29 10 -27L16 -23Q-1 -22 -10 -14L-17 -14Z")
                piece(Gold,"M-10 -26Q-2 -20 12 -16L2 -11Q-12 -16 -16 -22Z")
                piece(BrandMint,"M-3 -16L0 -20L3 -16L0 -12Z")
            }
            LocalHat.BERET -> {
                piece(BrandInk,"M-14 -17H14V-13H-14Z")
                piece(Sky,"M-16 -14C-29 -18 -15 -28 3 -27Q22 -27 18 -19Q13 -15 -16 -14Z")
                piece(Red,"M-16 -14Q-12 -19 -5 -19L-10 -14Z",false)
                ink("M-2 -26L-5 -30")
            }
            LocalHat.SAILOR -> {
                piece(Sky,"M-16 -15L-21 -23Q2 -32 20 -22L13 -15Z")
                piece(Cream,"M-16 -19H13L10 -14H-16Z")
                piece(BrandInk,"M-16 -15L-24 -11L6 -13L11 -15Z")
                piece(Gold,"M-6 -21L-2 -25L2 -21L-2 -17Z")
            }
            LocalHat.WESTERN -> {
                piece(Toast,"M-16 -14L-12 -27Q-10 -30 -4 -27Q0 -25 6 -28Q11 -30 12 -26L16 -14Z")
                piece(Sky,"M-14 -21H14L15 -16H-15Z")
                piece(Orange,"M-27 -21Q0 -12 27 -21Q24 -11 14 -12H-14Q-23 -11 -27 -21Z")
                piece(Gold,"M-3 -18L0 -21L3 -18L0 -15Z")
            }
            LocalHat.FEZ -> {
                piece(Red,"M-13 -14L-10 -29H10L13 -14Z")
                ink("M-10 -26H10M0 -28L16 -25L18 -19")
                piece(Gold,"M16 -19H20L22 -11H14Z")
            }
        }
    }

    private fun headwear(motif: LocalMotif) = with(hat) {
        when (motif) {
            BEES, BUTTERFLY -> {
                val wing = if (motif == BEES) Gold else Pink
                ink("M-8 -16Q-10 -25 -16 -26M8 -16Q10 -25 16 -26")
                disc(wing,-16,-26,3);disc(wing,16,-26,3)
                piece(wing,"M-19 -14Q-16 -21 0 -20Q16 -21 19 -14Z")
                if (motif == BEES) ink("M-8 -19L-10 -15M7 -19L10 -15")
            }
            DINO -> {
                piece(Orange,"M-22 -11L-21 -22L-13 -20L-9 -30L0 -24L8 -30L13 -20L22 -22L21 -12Z")
                piece(Leaf,"M-22 -11Q-19 -23 0 -23Q19 -23 22 -11Q0 -17 -22 -11Z")
                ink("M-12 -18H-9M5 -19H8")
            }
            YARN -> {
                piece(Plum,"M-17 -14Q-14 -27 0 -27Q14 -27 17 -14Z")
                disc(Pink,0,-27,4)
                piece(Pink,"M-19 -19H19V-13H-19Z")
                ink("M-12 -17V-15M-6 -17V-15M0 -17V-15M6 -17V-15M12 -17V-15")
            }
            FISHING -> {
                piece(Sky,"M-21 -13L-13 -26H13L21 -13Z")
                piece(Gold,"M-18 -20H18L20 -16H-20Z")
                piece(Sky,"M-19 -17H19L25 -11H-25Z")
                ink("M-9 -23H-8M-4 -23H-3")
            }
            DISCO -> {
                piece(Plum,"M-23 -13C-28 -20 -22 -25 -16 -24Q-12 -31 -6 -27Q0 -33 6 -27Q15 -31 17 -23Q28 -23 23 -12Z")
                piece(Gold,"M-9 -24L-7 -21L-4 -20L-7 -19L-9 -16L-10 -19L-14 -20L-10 -21Z",false)
                ink("M9 -25V-19M6 -22H12")
            }
            JUICE -> {
                piece(Orange,"M-17 -15Q-12 -25 0 -24Q12 -25 17 -15Z")
                piece(Leaf,"M0 -21Q-10 -31 -15 -27Q-10 -20 0 -21Q7 -32 14 -27Q11 -20 0 -21Z")
                piece(Cream,"M-22 -17H18V-13H-22Z")
            }
            FRIES, BOBA, BOWLING, BASEBALL, GOLF, BREW, BURGER, PIZZA, HOT_DOG, TACO, SANDWICH, COFFEE, DRINK, CAR, SHOP, BASKET -> {
                piece(if (motif == COFFEE) Gold else Coral,"M-18 -14Q-17 -27 -3 -27Q10 -27 14 -14Z")
                piece(Cream,"M-23 -17H15L16 -13H-25Q-27 -15 -23 -17Z")
                ink("M-3 -26Q-10 -24 -10 -18")
            }
            COOKIE, DUMPLING, MATCHA, FOOD_TRUCK, PASTA, DINING, SUSHI, NOODLES, CURRY, WRAP, GRILL, BREAKFAST, BREAD, DOUGHNUT, ICE_CREAM, CAKE, SALAD -> {
                piece(Cream,"M-13 -13V-18C-23 -21 -15 -31 -8 -26Q0 -34 8 -26C16 -31 23 -20 13 -18V-13Z")
                ink("M-12 -17H12M-6 -21V-18M5 -21V-18")
            }
            BOOKS, SCHOOL -> {
                piece(Plum,"M-14 -22H14V-13H-14Z")
                piece(BrandInk,"M-23 -23L0 -30L23 -23L0 -17Z")
                piece(Gold,"M0 -24L18 -22V-14L20 -10H15L17 -14V-21L0 -22Z",false)
            }
            HOME, TOOLS -> {
                piece(Gold,"M-18 -15Q-18 -28 0 -28Q18 -28 18 -15Z")
                piece(Orange,"M-21 -17H21V-13H-21Z")
                ink("M-3 -28V-21M3 -28V-21")
            }
            PETS -> {
                piece(BrandMint,"M-22 -9Q-24 -32 -17 -26L-5 -14M22 -9Q24 -32 17 -26L5 -14")
                piece(Pink,"M-20 -14L-19 -23L-11 -15ZM20 -14L19 -23L11 -15Z",false)
            }
            POTTERY, ART -> {
                piece(Plum,"M-15 -12Q-29 -18 -12 -24Q10 -31 18 -19Q21 -14 10 -15Z")
                ink("M-4 -26L-6 -29")
            }
            VINYL, MUSIC -> {
                ink("M-26 0V-10Q-26 -21 -4 -22M4 -22Q26 -21 26 -10V0")
                piece(Pink,"M-22 -7H-26Q-31 -7 -31 0Q-31 9 -26 9H-22ZM22 -7H26Q31 -7 31 0Q31 9 26 9H22Z")
            }
            YULE -> {
                piece(Red,"M-16 -15Q-11 -33 9 -28L23 -18L12 -20L15 -14Z")
                piece(Cream,"M-16 -18H15Q21 -15 15 -12H-16Q-22 -15 -16 -18ZM19 -17C19 -23 27 -23 27 -17C27 -11 19 -11 19 -17Z")
            }
            HALLOWEEN -> {
                piece(Plum,"M-16 -15L-5 -30L10 -27L4 -24L13 -15Z")
                piece(BrandInk,"M-24 -16H22L19 -12H-20Z")
                piece(Gold,"M-6 -18H2V-13H-6Z",false)
            }
            WINTER -> {
                piece(Sky,"M-17 -16Q0 -38 17 -16Z")
                piece(Cream,"M-18 -18H18V-12H-18ZM-3 -27C-3 -32 3 -32 3 -27C3 -23 -3 -23 -3 -27Z")
            }
            FESTIVAL, FIREWORKS -> {
                piece(Gold,"M-11 -14L0 -30L11 -14Z")
                ink("M-4 -23L3 -25M-7 -18L6 -21")
            }
            EASTER -> {
                piece(Cream,"M-12 -15C-29 -35 -9 -36 -5 -15ZM12 -15C29 -35 9 -36 5 -15Z")
                piece(Pink,"M-11 -17L-16 -26L-8 -17ZM11 -17L16 -26L8 -17Z",false)
            }
            STAY -> {
                // Bellhop pillbox with a braided gold band.
                piece(Red,"M-14 -13V-24Q0 -30 14 -24V-13Z")
                piece(Gold,"M-14 -19H14V-14H-14Z")
                piece(BrandInk,"M-4 -13L0 -21L4 -13Z")
            }
            FILM -> {
                // Anaglyph glasses pushed up above the eyes.
                piece(Cream,"M-22 -25H22L19 -13H4L0 -18L-4 -13H-19Z")
                piece(Red,"M-18 -22H-3L-6 -16H-16Z",false)
                piece(Sky,"M3 -22H18L16 -16H6Z",false)
                ink("M-21 -22L-25 -17M21 -22L25 -17")
            }
            VOLUNTEER, HEART -> piece(Red,"M0 -15C-20 -26 -5 -34 0 -26C5 -34 20 -26 0 -15Z")
            DENTAL, HEALTH -> {
                piece(Cream,"M-19 -19H19V-14H-19Z")
                piece(Sky,"M-8 -21C-8 -32 8 -32 8 -21C8 -10 -8 -10 -8 -21Z")
                piece(Cream,"M-2 -21C-2 -24 2 -24 2 -21C2 -18 -2 -18 -2 -21Z")
            }
            CLOVER -> {
                piece(Leaf,"M-14 -15L-16 -28H16L14 -15Z")
                piece(BrandInk,"M-14 -22H14V-17H-14Z",false)
                piece(Gold,"M-4 -23H4V-16H-4Z")
                piece(Leaf,"M-24 -16H24Q24 -10 0 -12Q-24 -10 -24 -16Z")
            }
            SPACE -> {
                // The visor stays uncovered as the helmet rotates.
                piece(Cream,"M-27 -2V-10C-27 -35 27 -35 27 -10V-2H23V-7Q23 -16 11 -16H-11Q-23 -16 -23 -7V-2Z")
                piece(Sky,"M-15 -20Q-4 -28 10 -23L5 -20Z",false)
                piece(Orange,"M-28 -6H-22V7H-28ZM22 -6H28V7H22Z")
                disc(Gold,0,-22,3)
            }
            SWIM, AQUARIUM -> {
                piece(Sky,"M-20 -14L-14 -24H14L20 -14Z")
                piece(Gold,"M-18 -19H18V-13H-18Z")
                piece(Orange,"M23 8H28V-26H23V4H21Z")
                ink("M22 -22H29")
            }
            SKATES, BASKETBALL, RUN, FITNESS, SPORT, SOCCER, TENNIS, YOGA -> {
                piece(if (motif == YOGA) Plum else Coral,"M-18 -14Q-16 -28 0 -28Q15 -28 18 -14Z")
                piece(Cream,"M-20 -20H20V-13H-20Z")
                piece(if (motif == YOGA) Pink else Sky,"M-19 -18H19V-16H-19Z",false)
                ink("M1 -23H6")
            }
            BIKE -> {
                piece(Gold,"M-21 -14C-20 -32 20 -32 21 -14Z")
                piece(Sky,"M-19 -19H19L21 -14H-21Z",false)
                ink("M-11 -24L-13 -21M-3 -26L-4 -21M6 -26L7 -21M15 -23L16 -21")
            }
            PICNIC, CAMP, HIKE, BIRDS, PLANT, HARVEST, MARKET, BEACH, VINE, PHOTO -> {
                piece(Gold,"M-17 -16Q-14 -28 0 -28Q14 -28 17 -16Z")
                piece(Leaf,"M-15 -20H15L17 -15H-17Z")
                piece(Orange,"M-25 -13L-17 -16H17L25 -13L20 -11H-20Z")
                if (motif == BEACH) {
                    disc(Red,13,-19,5)
                    disc(Gold,13,-19,2,false)
                }
            }
            FLOWERS, BEAUTY, GIFT, CANDY, FASHION -> {
                piece(Pink,"M-19 -15C-14 -30 13 -30 19 -15Z")
                piece(Red,"M0 -19Q-19 -36 -15 -13L0 -17Q20 -8 13 -29Z")
                disc(Gold,0,-19,4)
            }
            PINBALL, GAMES, TECH, MAKER -> {
                piece(BrandInk,"M-18 -20H18V-13H-18Z")
                piece(Plum,"M-16 -16V-21H-9V-26H-4V-22H5V-26H10V-21H16V-16Z")
                ink("M-14 -27H-10M10 -27H14")
                piece(Sky,"M-9 -20H-5V-17H-9ZM5 -20H9V-17H5Z",false)
            }
            MAGIC, CANDLE, BANK, LEGAL, WORK, CHESS, CARDS, COMEDY, STAGE, TRIVIA -> {
                piece(BrandInk,"M-12 -14L-15 -29H15L12 -14Z")
                piece(if (motif == STAGE) Red else Plum,"M-13 -22H13V-16H-13Z")
                piece(Gold,"M-20 -16H20Q22 -11 0 -12Q-22 -11 -20 -16Z")
            }
            PARCEL, TRAVEL -> {
                piece(Sky,"M-15 -15L-22 -24Q-6 -31 0 -29Q6 -31 22 -24L15 -15Z")
                piece(BrandInk,"M-17 -18H17Q13 -11 0 -12Q-13 -11 -17 -18Z")
                piece(Gold,"M-10 -24L0 -22L10 -24L7 -20L0 -18L-7 -20Z")
            }
            KIDS, FAIR -> {
                piece(Coral,"M-17 -15Q-10 -26 0 -24Q11 -26 17 -15Z")
                ink("M0 -22V-28")
                piece(Gold,"M0 -27Q-16 -34 -13 -26L0 -27Q14 -21 13 -29Z")
                piece(Sky,"M-5 -16Q-4 -22 0 -24Q4 -22 5 -16Z",false)
            }
            JEWEL -> {
                piece(Gold,"M-15 -13L-20 -26L-8 -20L0 -30L8 -20L20 -26L15 -13Z")
                disc(Red,0,-20,3)
            }
            SCIENCE -> {
                piece(Cream,"M-21 -22H21V-14H-21Z")
                disc(Sky,-9,-20,7)
                disc(Sky,9,-20,7)
                ink("M-11 -22L-9 -24M7 -22L9 -24")
            }
            LAUNDRY -> {
                disc(Sky,-8,-19,7)
                disc(Cream,2,-23,6)
                disc(Sky,10,-17,5)
                disc(Cream,-9,-21,2,false)
            }
            BOAT, SEAFOOD -> regionalHat(LocalHat.SAILOR)
            PLAIN, COMMUNITY -> Unit
        }
    }
}
