/* anti social, GPL-3.0-or-later. Original miniature illustrations for local discovery. */
package app.antisocial.android

import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.geometry.Offset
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
    companion object {
        // Rows often share a category. Reuse the finished, read-only paths,
        // never retaining a business, user query or Android context.
        private val illustrations = android.util.LruCache<LocalLook, LocalProps>(8)
        fun forLook(look: LocalLook): LocalProps = illustrations.get(look)
            ?: LocalProps(look).also { illustrations.put(look, it) }
    }

    val accent = when (motif) {
        BURGER, PIZZA, BREAD, TACO, BREAKFAST, WRAP, SPORT, BASKET, ART -> BrandMint
        SUSHI, GRILL, CAKE, ICE_CREAM, NOODLES, PETS, HEALTH -> Color(0xFFFFDE86)
        COFFEE, CAR, TOOLS, BOOKS, SCHOOL, SEAFOOD, PLANT -> Color(0xFFFFC6AC)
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
        if (look.hat != null) regionalHat(requireNotNull(look.hat)) else headwear()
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

    private fun headwear() = with(hat) {
        when (motif) {
            BURGER, PIZZA, TACO, SANDWICH, COFFEE, DRINK, CAR, SPORT, SHOP, BASKET -> {
                piece(if (motif == COFFEE) Gold else Coral,"M-18 -14Q-17 -27 -3 -27Q10 -27 14 -14Z")
                piece(Cream,"M-23 -17H15L16 -13H-25Q-27 -15 -23 -17Z")
                ink("M-3 -26Q-10 -24 -10 -18")
            }
            DINING, SUSHI, NOODLES, CURRY, WRAP, SEAFOOD, GRILL, BREAKFAST, BREAD, DOUGHNUT, ICE_CREAM, CAKE, SALAD -> {
                piece(Cream,"M-13 -13V-18C-23 -21 -15 -31 -8 -26Q0 -34 8 -26C16 -31 23 -20 13 -18V-13Z")
                ink("M-12 -17H12M-6 -21V-18M5 -21V-18")
            }
            BOOKS, SCHOOL -> {
                piece(Plum,"M-14 -22H14V-13H-14Z")
                piece(BrandInk,"M-23 -23L0 -30L23 -23L0 -17Z")
                piece(Gold,"M0 -24L18 -22V-14L20 -10H15L17 -14V-21L0 -22Z",false)
            }
            TOOLS -> {
                piece(Gold,"M-18 -15Q-18 -28 0 -28Q18 -28 18 -15Z")
                piece(Orange,"M-21 -17H21V-13H-21Z")
                ink("M-3 -28V-21M3 -28V-21")
            }
            PETS -> {
                piece(BrandMint,"M-22 -9Q-24 -32 -17 -26L-5 -14M22 -9Q24 -32 17 -26L5 -14")
                piece(Pink,"M-20 -14L-19 -23L-11 -15ZM20 -14L19 -23L11 -15Z",false)
            }
            PLANT, HARVEST -> piece(Leaf,"M0 -16Q-14 -15 -15 -26Q-3 -27 0 -19Q3 -30 16 -28Q15 -15 0 -16Z")
            ART -> {
                piece(Plum,"M-15 -12Q-29 -18 -12 -24Q10 -31 18 -19Q21 -14 10 -15Z")
                ink("M-4 -26L-6 -29")
            }
            MUSIC -> {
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
            FIREWORKS -> {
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
            HEART -> piece(Red,"M0 -15C-20 -26 -5 -34 0 -26C5 -34 20 -26 0 -15Z")
            HEALTH -> {
                piece(Cream,"M-19 -19H19V-14H-19Z")
                piece(Sky,"M-8 -21C-8 -32 8 -32 8 -21C8 -10 -8 -10 -8 -21Z")
                piece(Cream,"M-2 -21C-2 -24 2 -24 2 -21C2 -18 -2 -18 -2 -21Z")
            }
            PLAIN -> Unit
        }
    }
}
