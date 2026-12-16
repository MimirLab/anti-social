/* anti social, GPL-3.0-or-later. Backdrops for the opened local pass. */
package app.antisocial.android

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import app.antisocial.core.LocalMotif
import app.antisocial.core.LocalMotif.*

/** All scenery uses the same 74-unit stage as the robot. Anchor a landmark
 * near the right edge and tile only the horizon on wider screens. */
internal enum class LocalScenery {
    TOWN, HILLS, COAST, REEF, ORBIT, SHOW, STANDS, FETE, ARCADE, CLOUDS, PARLOUR;

    companion object {
        fun of(motif: LocalMotif) = when (motif) {
            PLANT, HIKE, CAMP, BIRDS, BIKE, FLOWERS, YOGA, GOLF, PETS, VINE, HARVEST, CLOVER -> HILLS
            BOAT, BEACH, SWIM, SEAFOOD -> COAST
            AQUARIUM -> REEF
            SPACE, SCIENCE -> ORBIT
            MUSIC, COMEDY, STAGE, FILM, TRIVIA, CARDS -> SHOW
            SPORT, SOCCER, TENNIS, BASEBALL, RUN, FITNESS, BOWLING -> STANDS
            FAIR, FESTIVAL, MARKET, KIDS, COMMUNITY, VOLUNTEER, GIFT, FOOD_TRUCK, ART -> FETE
            TECH, GAMES, MAKER, CHESS -> ARCADE
            TRAVEL, STAY, PARCEL, HOME -> CLOUDS
            CAKE, CANDY, DOUGHNUT, ICE_CREAM, BOBA, BEAUTY, FASHION, JEWEL -> PARLOUR
            else -> TOWN
        }
    }
}

private val sunset = Color(0xFFFFAE83)
private val lemon = Color(0xFFFFDB69)
private val grass = Color(0xFF50B87E)
private val pine = Color(0xFF10584F)
private val sea = Color(0xFF428CC8)
private val lilac = Color(0xFFBB9AFF)
private val coralPink = Color(0xFFFF7E9B)
private val horizon = Color(0xFF97E0F2)
private val deep = Color(0xFF23204F)
private val rim = Stroke(1.8f,join=StrokeJoin.Round,cap=StrokeCap.Round)

private fun shape(svg: String) = Path().apply { addSvg(svg) }
private val peaks = shape("M-1 74V56L35 12L68 52L88 26L137 74Z")
private val snow = shape("M22 29L35 12L49 29L37 25L32 30L29 25Z")
private val fir = shape("M0 0L9 17H5L13 30H-13L-5 17H-9Z")
private const val surf = "M0 0Q10 9 20 0Q30 9 40 0Q50 9 60 0Q70 9 80 0"
private val crest = shape(surf)
private val waves = shape(surf + "V30H0Z")
private val bird = shape("M0 0Q4 -2 8 4Q10 -2 16 -3")
private val fish = shape("M0 0Q8 -9 18 -2L24 -6V6L18 2Q8 9 0 0Z")
private val flag = shape("M0 0L6 11L12 0Z")
private val beam = shape("M-3 0H3L32 93H-32Z")
private val cloud = shape("M0 0Q-2 -9 8 -9C10 -24 32 -24 34 -11Q46 -13 46 0Z")
private val sparkle = shape("M0 -5L1 -1L5 0L1 1L0 5L-1 1L-5 0L-1 -1Z")
private val pixelHill = shape("M0 32V24H8V16H16V8H24V0H40V8H48V16H56V24H64V32Z")
private val streamer = shape("M0 0Q45 15 90 0")

private fun DrawScope.sticker(path: Path, color: Color) {
    drawPath(path,color)
    drawPath(path,BrandInk,style=rim)
}

private fun DrawScope.woods(x:Float,y:Float,scale:Float) = translate(x,y) {
    scale(scale,Offset.Zero) {
        drawLine(BrandInk,Offset.Zero,Offset(0f,47f),3f)
        sticker(fir,pine)
    }
}

private fun DrawScope.lights(width:Float, pop:Float) {
    repeat((width/90).toInt()+1) { i ->
        translate(90f*i,1f) {
            drawPath(streamer,BrandInk,style=rim)
            for (n in 0..5) {
                val t = (n+.5f)/6
                translate(t*90-6,30*t*(1-t)) {
                    rotate((if (n%2==0) -10f else 9f)*pop,Offset(6f,0f)) {
                        sticker(flag,when ((i+n)%3) { 0 -> Coral; 1 -> lemon; else -> BrandMint })
                    }
                }
            }
        }
    }
}

/** Use the existing entrance progress for one small movement. No independent clocks. */
internal fun DrawScope.scenery(scene: LocalScenery, motif: LocalMotif, width:Float, x:Float, pop:Float, event:Boolean, showProp:Boolean):Color {
    fun sky(c: Color) = drawRect(c,size=Size(width,74f))
    fun ground(y: Float,c: Color) = drawRect(c,Offset(0f,y),Size(width,74f-y))
    fun dots(c: Color) {
        repeat((width/10).toInt()) { i ->
            drawCircle(c,if (i%3==0) 1.6f else 1f,Offset(i*10f+5,5f+i*17%54))
        }
    }
    when (scene) {
        LocalScenery.HILLS -> {
            val autumn = motif == HARVEST
            sky(if (autumn || motif == CAMP) sunset else horizon)
            drawCircle(Cream,27f,Offset(x,33f))
            for (i in -1..(width/115).toInt()) {
                translate(width-76f-i*115,0f) {
                    sticker(peaks,if (autumn) Coral else lilac)
                    sticker(snow,Cream)
                }
            }
            ground(53f,if (autumn) lemon else grass)
            woods(width-16,27f,1.36f)
            woods(width-35,39f,1.05f)
            woods(78f,36f,1.25f)
            translate(85f,14f-3f*pop) { drawPath(bird,BrandInk,style=rim) }
        }
        LocalScenery.COAST -> {
            sky(sunset)
            drawCircle(lemon,29f,Offset(width-33,34f))
            translate(width-44,17f-pop*4) { drawPath(bird,BrandInk,style=rim) }
            translate(79f,27f-pop*3) { drawPath(bird,BrandInk,style=rim) }
            ground(40f,sea)
            for (i in -1..(width/80).toInt()) {
                translate(80f*i+pop*6,42f) { drawPath(crest,BrandInk,style=rim) }
                translate(80f*i+9-pop*7,54f) { drawPath(waves,BrandMint) }
                translate(80f*i+pop*4,64f) { drawPath(waves,Cream) }
            }
        }
        LocalScenery.REEF -> {
            sky(sea)
            for (i in 0..(width/23).toInt()) {
                drawCircle(Cream,1.7f+(i%4),Offset(i*23f+5,11f+i*13%49-6*pop),style=rim)
            }
            for (i in 0..2) translate(width-35f-i%2*18-6*pop,20f+18*i) {
                sticker(fish,if (i==1) BrandMint else lemon)
                drawCircle(BrandInk,1.4f,Offset(7f,0f))
            }
            for (i in 0..(width/28).toInt()) drawCircle(pine,22f,Offset(28f*i,86f-(i%3)*4))
            return Cream
        }
        LocalScenery.ORBIT -> {
            sky(deep)
            dots(Cream)
            ground(63f,lilac)
            val center=Offset(width-31,31f-pop*4)
            rotate(-25f,center) {
                drawCircle(Coral,16f,center)
                drawCircle(BrandInk,16f,center,style=rim)
                drawLine(lemon,center-Offset(25f,0f),center+Offset(25f,0f),4f,StrokeCap.Round)
                drawCircle(lemon,3f,center-Offset(2f,8f))
            }
            translate(87f,24f) { drawPath(sparkle,lemon) }
            return Cream
        }
        LocalScenery.SHOW -> {
            sky(deep)
            dots(coralPink)
            for (side in 0..1) {
                translate(if (side==0) 40f else width-40,0f) {
                    rotate((if (side==0) -1 else 1)*(29f+9f*pop),Offset.Zero) {
                        drawPath(beam,if (side==0) lilac else lemon,alpha=.56f)
                        panel(-9f,-8f,18f,18f,4f,lemon,BrandInk)
                    }
                }
                for (i in 0..2) {
                    val left=if (side==0) 11f*i else width-14f-i*11
                    panel(left,-18f,16f,118f-16*i,8f,if (i%2==0) Coral else coralPink,BrandInk)
                }
            }
            ground(64f,BrandInk)
            repeat((width/13).toInt()) { i -> drawCircle(lemon,2f,Offset(7f+13f*i,69f)) }
            return Cream
        }
        LocalScenery.STANDS -> {
            sky(Color(0xFF5467B8))
            drawCircle(sunset,32f,Offset(x-7,34f))
            for (left in listOf(70f,width-42)) {
                drawLine(BrandInk,Offset(left+12,16f),Offset(left+12,48f),3f)
                panel(left,12f,26f,14f,3f,BrandInk,BrandInk)
                for (i in 0..3) for (j in 0..1)
                    drawCircle(if (i%2==0) lemon else Cream,2.2f,Offset(left+4+6*i,16f+6*j))
            }
            ground(39f,deep)
            for (i in 0..(width/7).toInt()) for (j in 0..1) {
                drawCircle(if ((i+j)%3==0) Coral else Cream,1.6f,Offset(i*7f+j*3,42f+j*6-pop*(i%3)))
            }
            ground(53f,grass)
            drawLine(Cream,Offset(0f,58f),Offset(width,58f),2f)
            drawLine(Cream,Offset(width-44,58f),Offset(width-30,74f),2f)
            return Cream
        }
        LocalScenery.FETE -> {
            sky(if (motif==MARKET || motif==FOOD_TRUCK) horizon else lilac)
            ground(52f,grass)
            for (i in 0..(width/42).toInt()) {
                val left=i*42f-8
                panel(left,40f,38f,35f,2f,Cream,BrandInk)
                panel(left+5,51f,28f,16f,2f,pine,BrandInk)
                for (j in 0..3) panel(left-1+j*10,33f,10f,14f,4f,
                    if (j%2==0) Cream else if(i%2==0) Coral else lemon,BrandInk)
            }
            lights(width,pop)
        }
        LocalScenery.ARCADE -> {
            sky(deep)
            for (i in 0..(width/18).toInt()) {
                val left=i*18f
                drawRect(if (i%2==0) lemon else coralPink,Offset(left+2,12f+i*11%26-pop*5),Size(4f,4f))
            }
            for (i in 0..(width/64).toInt()) translate(width-64-i*64f,37f+(i%2)*11) {
                sticker(pixelHill,if (i%2==0) lilac else sea)
            }
            ground(64f,BrandMint)
            ground(68f,pine)
            return Cream
        }
        LocalScenery.CLOUDS -> {
            sky(horizon)
            drawCircle(lemon,19f,Offset(width-32,27f))
            repeat((width/65).toInt()+1) { i ->
                translate(width-56-i*65f+pop*5,39f+(i%3)*13) { sticker(cloud,Cream) }
            }
            ground(66f,sea)
        }
        LocalScenery.PARLOUR -> {
            sky(Color(0xFFFFC1CF))
            for (i in 0..(width/14).toInt()) {
                val left=i*14f
                val top=6f+i*13%40
                drawLine(if (i%2==0) Cream else Coral,Offset(left,top),Offset(left+4,top+4),3f,StrokeCap.Round)
                drawCircle(if (i%2==0) lilac else lemon,10f,Offset(left,61f))
                drawCircle(BrandInk,10f,Offset(left,61f),style=rim)
            }
            ground(60f,Cream)
        }
        LocalScenery.TOWN -> return town(motif,width,x,pop,event,showProp)
    }
    return BrandInk
}
