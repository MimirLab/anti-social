/* anti social, GPL-3.0-or-later. Backdrops for the opened local pass. */
package app.antisocial.android

import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import app.antisocial.core.LocalLight
import app.antisocial.core.LocalLook
import app.antisocial.core.LocalMotif
import app.antisocial.core.LocalMotif.*

/** All scenery uses the same 74-unit stage as the robot. Anchor a landmark
 * near the right edge and tile only the horizon on wider screens. */
internal enum class LocalScenery {
    TOWN, HILLS, COAST, REEF, ORBIT, SHOW, STANDS, FETE, ARCADE, CLOUDS, PARLOUR,
    DINER, CAFE, STACKS, STUDIO, GROOVE, HOTHOUSE, JURASSIC, LANTERNS, PATIO;

    companion object {
        // Let an explicit setting travel with an activity. Keep a seasonal
        // scene intact and never turn a location hint into the main prop.
        fun forLook(look: LocalLook): LocalScenery {
            if (look.occasion.food && PICNIC in look.extras) return PATIO
            when (look.occasion) {
                YOGA, RUN, MUSIC, FILM, FITNESS, PHOTO, PICNIC -> when {
                    BEACH in look.extras -> return COAST
                    SPACE in look.extras -> return ORBIT
                    PICNIC in look.extras -> return HILLS
                    look.occasion == MUSIC && look.light == LocalLight.NEON -> return GROOVE
                }
                else -> Unit
            }
            return of(look.occasion)
        }

        fun of(motif: LocalMotif) = when (motif) {
            PLANT, FLOWERS, BEES, BUTTERFLY -> HOTHOUSE
            DINO -> JURASSIC
            DUMPLING, NOODLES, SUSHI -> LANTERNS
            COFFEE, DRINK, JUICE, MATCHA, BOBA, BREAD -> CAFE
            BURGER, FRIES, HOT_DOG, BREAKFAST, SANDWICH, PIZZA -> DINER
            BOOKS, SCHOOL -> STACKS
            POTTERY, CANDLE, YARN, ART -> STUDIO
            DISCO, VINYL, SKATES -> GROOVE
            PICNIC, HIKE, CAMP, BIRDS, BIKE, YOGA, GOLF, PETS, VINE, HARVEST, CLOVER -> HILLS
            BOAT, BEACH, SWIM, FISHING, SEAFOOD -> COAST
            AQUARIUM -> REEF
            SPACE, SCIENCE -> ORBIT
            MUSIC, COMEDY, STAGE, MAGIC, FILM, TRIVIA, CARDS -> SHOW
            SPORT, BASKETBALL, SOCCER, TENNIS, BASEBALL, RUN, FITNESS, BOWLING -> STANDS
            FAIR, FESTIVAL, MARKET, KIDS, COMMUNITY, VOLUNTEER, GIFT, FOOD_TRUCK -> FETE
            TECH, PINBALL, GAMES, MAKER, CHESS -> ARCADE
            TRAVEL, STAY, PARCEL, HOME -> CLOUDS
            CAKE, CANDY, DOUGHNUT, ICE_CREAM, COOKIE, BEAUTY, FASHION, JEWEL -> PARLOUR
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
private val parasol = shape("M-28 0Q-22 -14 0 -17Q22 -14 28 0Q21 8 14 0Q7 8 0 0Q-7 8 -14 0Q-21 8 -28 0Z")
private val stripe = shape("M0 -17Q-11 -11 -14 0Q-7 8 0 0Q7 8 14 0Q11 -11 0 -17Z")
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

private val lantern = shape("M-11 0Q-10 -11 0 -11Q10 -11 11 0Z")
private val leaf = shape("M0 0Q-18 -3 -14 -20Q1 -18 0 0Z")
private val reed = shape("M0 0Q-2 -20 9 -27Q10 -11 0 0Z")
private val cone = shape("M0 50L38 0H51L94 50Z")
private val lava = shape("M21 22L38 0H51L69 21L52 14L51 27L42 12L30 18L34 12Z")
private val record = shape("M-12 -1L-3 -12L0 0L12 1L3 12L0 0Z")

/** Four small sets of inks can be shared across outdoor and indoor sets. */
private enum class Inks(val sky: Color, val trim: Color, val sun: Color, val shadow: Color, val dark: Boolean) {
    DAY(horizon, Coral, lemon, pine, false),
    DAWN(Color(0xFFFFC9A8), Color(0xFFBC6080), Cream, Color(0xFF594078), false),
    DUSK(Color(0xFFFF8A81), Color(0xFFFFD074), Color(0xFFFFEC9D), Color(0xFF523678), false),
    NIGHT(Color(0xFF142653), Color(0xFF85EFDD), Color(0xFFFFE8B4), Color(0xFF080F2A), true),
    GLOW(Color(0xFF381952), Color(0xFFFF72C7), Color(0xFF6CFFE2), Color(0xFF150F31), true)
}

private fun DrawScope.sun(set: Inks, x:Float, y:Float, radius:Float) {
    drawCircle(set.sun,radius,Offset(x,y))
    if (set == Inks.NIGHT) drawCircle(set.sky,radius*.88f,Offset(x+radius*.47f,y-radius*.25f))
    if (set == Inks.DUSK || set == Inks.GLOW) for (i in 0..2)
        drawLine(set.sky,Offset(x-radius,y+i*radius*.22f),Offset(x+radius,y+i*radius*.22f),1f+i*.6f)
}

private fun DrawScope.pendant(x: Float, y: Float, shade: Color, pop: Float) {
    translate(x,y) {
        rotate(pop*8f,Offset(0f,-y)) {
            drawLine(BrandInk,Offset(0f,-y-4),Offset(0f,-9f),2f)
            drawCircle(lemon,5f,Offset.Zero)
            drawCircle(BrandInk,5f,Offset.Zero,style=rim)
            sticker(lantern,shade)
        }
    }
}

private fun DrawScope.potted(x:Float,y:Float,c:Color) = translate(x,y) {
    sticker(leaf,grass)
    sticker(reed,BrandMint)
    scale(-1f,1f,Offset.Zero){sticker(leaf,grass)}
    panel(-11f,-2f,22f,16f,3f,c,BrandInk)
    panel(-13f,-4f,26f,6f,2f,Cream,BrandInk)
}

private fun DrawScope.shopInterior(scene: LocalScenery, set: Inks, width:Float, pop:Float) {
    val reading = scene==LocalScenery.STACKS
    val craft = scene==LocalScenery.STUDIO
    val diner = scene==LocalScenery.DINER
    val wall = when {
        set!=Inks.DAY -> set.sky
        reading -> Color(0xFF49335C)
        craft -> Color(0xFFFFD8BA)
        diner -> Color(0xFFA8E8E6)
        else -> Color(0xFFF9DDA2)
    }
    drawRect(wall,size=Size(width,74f))
    if (diner) {
        // Chrome-edged booths, a tiled floor and a window with horizontal blinds.
        for (i in 0..(width/95).toInt()) {
            val left=width-96f-i*95f
            panel(left,6f,91f,42f,6f,if (set==Inks.DAY) horizon else set.sky,BrandInk)
            for (j in 0..2) drawLine(Cream,Offset(left+9+22*j,33f),Offset(left+21+22*j,14f),4f,StrokeCap.Round)
            for (j in 0..1) panel(left-1,4f+6*j,93f,6f,2f,lemon,BrandInk)
            panel(left,37f,94f,31f,9f,set.trim,BrandInk)
            for (j in 1..5) drawLine(BrandInk, Offset(left+16*j,43f),Offset(left+16*j,56f),1.3f)
        }
        panel(-2f,54f,width+4,6f,2f,Cream,BrandInk)
        for(i in 0..(width/8).toInt()) for(j in 0..1)
            drawRect(if ((i+j)%2==0) Cream else BrandInk,Offset(i*8f,60f+j*8f),Size(8f,8f))
        return
    }
    if (reading || craft) {
        val unit=if(craft) 18f else 9f
        for (row in 0..1) {
            val base=33f+row*32
            for (i in 0..(width/unit).toInt()) {
                val left=width-unit*(i+1)
                val h=15f+(i*7+row*5)%12
                val c=when ((i+row)%5) {0 -> Coral;1 -> lilac;2 -> BrandMint;3 -> lemon;else -> Cream}
                if (craft) {
                    val center=left+9
                    drawCircle(c,7f,Offset(center,base-7))
                    drawCircle(BrandInk,7f,Offset(center,base-7),style=rim)
                    panel(center-4,base-h+3,8f,h-13f,2f,c,BrandInk)
                    panel(center-5,base-h,10f,4f,1.5f,Cream,BrandInk)
                } else {
                    panel(left+1,base-h,8f,h,1.5f,c,BrandInk)
                    drawLine(BrandInk,Offset(left+3,base-h+5),Offset(left+7,base-h+5),1.6f)
                }
            }
            panel(-2f,base-1,width+4,5f,1f,sunset,BrandInk)
        }
        drawRect(BrandInk,Offset(0f,68f),Size(width,6f))
        if (craft) potted(width-21,50f,Coral)
        else pendant(width-26,21f,Coral,pop)
        return
    }
    // Espresso bar. Place the machine against the edge away from the tray.
    for (i in 0..(width/22).toInt()) for(j in 0..5)
        drawLine(BrandInk.copy(alpha=.13f),Offset(i*22f,12f*j),Offset(i*22f+20,12f*j),1.6f)
    panel(-2f,59f,width+4,18f,1f,set.shadow,BrandInk)
    panel(-2f,56f,width+4,6f,2f,sunset,BrandInk)
    val machine=width-50
    panel(machine,28f,43f,28f,3f,Coral,BrandInk)
    panel(machine-2,24f,47f,13f,3f,Cream,BrandInk)
    for (i in 0..2) drawCircle(if(i==0) grass else BrandInk,2.6f,Offset(machine+7+8*i,30f))
    panel(machine+6,37f,31f,19f,2f,BrandInk,BrandInk)
    drawLine(Cream,Offset(machine+18,39f),Offset(machine+31,39f),2.5f,StrokeCap.Round)
    panel(machine+14,46f,14f,9f,3f,Cream,BrandInk)
    for (i in 0..1) panel(machine+5+i*14,16f,12f,8f,2f,if (i==0) BrandMint else lemon,BrandInk)
    potted(69f,42f,Coral)
    for (i in 0..(width/110).toInt()) pendant(i*110f+22f,15f,if(i%2==0) Coral else grass,pop)
}

private fun DrawScope.groove(width: Float, pop: Float, set: Inks, vinyl: Boolean) {
    drawRect(if(set==Inks.DAY) deep else set.sky,size=Size(width,74f))
    val center=Offset(width-27,24f)
    drawLine(Cream,Offset(center.x,0f),center,1.5f)
    for(i in 0..(width/9).toInt()) {
        val high=2+(i*7)%6
        for(j in 0 until high) {
            val c=when {j<3->BrandMint;j<5->lemon;else->coralPink}
            drawRect(c,Offset(i*9f,58f-j*5f-pop*(i%4)), Size(6f,3f))
        }
        if (i%4==0) translate(i*9f,9f+i%3*8) {drawPath(sparkle, Cream)}
    }
    translate(center.x,center.y) {
        rotate(pop*24f,Offset.Zero) {
            drawCircle(Cream,18f,Offset.Zero)
            drawCircle(if (vinyl) BrandInk else lilac,16f,Offset.Zero)
            if (vinyl) {
                drawPath(record,Color(0xFF718298))
                drawCircle(coralPink,7f,Offset.Zero)
                drawCircle(Cream,2f,Offset.Zero)
            } else {
                for(i in -1..1) {
                    drawLine(BrandInk,Offset(i*8f,-14f),Offset(i*8f,14f),1.5f)
                    drawLine(BrandInk,Offset(-14f,i*8f),Offset(14f,i*8f),1.5f)
                }
                drawRect(Cream,Offset(-7f,-7f),Size(6f,6f))
                drawRect(BrandMint,Offset(1f,1f),Size(6f,6f))
                translate(11f,-11f){drawPath(sparkle,Cream)}
            }
        }
    }
    for(i in 0..(width/21).toInt()) for(j in 0..1)
        drawRect(when ((i+j)%3) {0->lilac;1->coralPink;else->BrandMint},Offset(i*21f,64f+j*6),Size(19f,5f))
}

/** Use the existing entrance progress for one small movement. No independent clocks. */
internal fun DrawScope.scenery(scene: LocalScenery, motif: LocalMotif, width:Float, x:Float, pop:Float, event:Boolean, showProp:Boolean, light: LocalLight?):Color {
    val set = when (light) {
        LocalLight.SUNRISE -> Inks.DAWN
        LocalLight.SUNSET -> Inks.DUSK
        LocalLight.MOON -> Inks.NIGHT
        LocalLight.NEON -> Inks.GLOW
        null -> Inks.DAY
    }
    fun sky(c: Color) {
        drawRect(if (light==null) c else set.sky,size=Size(width,74f))
        if (set.dark) for (i in 0..(width/19).toInt())
            drawCircle(Cream,if(i%3==0) 1.5f else .9f,Offset(i*19f,4f+i*13%34))
    }
    fun ground(y: Float,c: Color) = drawRect(c,Offset(0f,y),Size(width,74f-y))
    fun dots(c: Color) {
        repeat((width/10).toInt()) { i ->
            drawCircle(c,if (i%3==0) 1.6f else 1f,Offset(i*10f+5,5f+i*17%54))
        }
    }
    when (scene) {
        LocalScenery.DINER, LocalScenery.STACKS, LocalScenery.STUDIO, LocalScenery.CAFE -> {
            shopInterior(scene,set,width,pop)
            if (scene==LocalScenery.STACKS) return Cream
        }
        LocalScenery.GROOVE -> {
            groove(width,pop,set,motif==VINYL)
            return Cream
        }
        LocalScenery.HOTHOUSE -> {
            sky(Color(0xFFC7F5DC))
            if (light!=null) sun(set,width-35,20f,15f)
            for (i in 0..(width/50).toInt()) {
                val left=width-50f*i
                drawLine(pine,Offset(left-25,0f),Offset(left,24f),2f)
                drawLine(pine,Offset(left-25,0f),Offset(left-50,24f),2f)
                drawLine(pine,Offset(left,24f),Offset(left,63f),2f)
            }
            drawLine(pine,Offset(0f,24f),Offset(width,24f),2f)
            for (i in 0..(width/16).toInt()) {
                val xLeaf=width-i*16f
                drawCircle(if (i%2==0) grass else BrandMint,16f,Offset(xLeaf,56f-(i*7)%11))
                if (i%2==0) translate(xLeaf,49f-(i*7)%11) {
                    for (j in 0..4) rotate(j*72f+pop*12,Offset.Zero) { drawCircle(Cream,3f,Offset(0f,-4f)) }
                    drawCircle(Coral,3f,Offset.Zero)
                }
            }
            ground(57f,pine)
            potted(width-23,50f,Coral)
        }
        LocalScenery.JURASSIC -> {
            sky(lemon)
            sun(set,width-66,22f,17f)
            translate(width-89,21f) {
                sticker(cone,set.shadow)
                sticker(lava,Coral)
                for (i in -1..1) drawCircle(Coral,2.5f,Offset(44f+i*9, -6f-(2-i*i)*(3f+pop*3)))
            }
            for (i in 0..(width/38).toInt()) {
                drawCircle(grass,28f,Offset(i*38f,73f-(i*5)%13))
                translate(i*38f,76f) { sticker(leaf,pine);sticker(reed,BrandMint) }
            }
            translate(75f,12f-pop*3f) { drawPath(bird,BrandInk,style=rim) }
        }
        LocalScenery.LANTERNS -> {
            sky(Color(0xFFF7B09F))
            sun(set,width-52,39f,25f)
            for (i in 0..(width/68).toInt())
                drawCircle(set.shadow,51f,Offset(i*68f,90f-(i*7)%17))
            for (i in 0..(width/54).toInt()) translate(width-23f-i*54,0f) {
                rotate((if(i%2==0) -9f else 9f)*pop,Offset.Zero) {
                    val y=21f+i%2*10
                    drawLine(BrandInk,Offset.Zero,Offset(0f,y),2f)
                    drawLine(lemon,Offset(0f,y+12),Offset(0f,y+24),3f)
                    panel(-7f,y-17,14f,34f,3f,BrandInk,BrandInk)
                    panel(-12f,y-14,24f,28f,10f,if(i%2==0) Coral else lemon,BrandInk)
                    for (j in -1..1) drawLine(BrandInk,Offset(-11f,y+j*6),Offset(11f,y+j*6),1.4f)
                    drawLine(Cream,Offset(-6f,y-8),Offset(-6f,y+3),2f,StrokeCap.Round)
                }
            }
        }
        LocalScenery.PATIO -> {
            sky(horizon)
            sun(set,width*.31f,17f,11f)
            // Café terrace. The two umbrellas slide out toward opposite edges.
            for(i in 0..(width/18).toInt())
                drawCircle(if(set.dark)set.shadow else grass,16f,Offset(i*18f,53f+i%3*3))
            ground(57f,if(set.dark) set.shadow else Cream)
            drawLine(BrandInk,Offset(0f,57f),Offset(width,57f),1.8f)
            repeat(2) { side ->
                translate(if(side==0) 21f-4f*pop else width-18f+4f*pop,if(side==0) 25f else 31f) {
                    drawLine(BrandInk,Offset(0f,-19f),Offset(0f,46f),3f,StrokeCap.Round)
                    sticker(parasol,if(side==0) lemon else Coral)
                    sticker(stripe,Cream)
                    panel(-21f,26f,42f,6f,3f,BrandMint,BrandInk)
                    drawLine(BrandInk,Offset(-9f,46f),Offset(9f,46f),3f,StrokeCap.Round)
                }
            }
        }
        LocalScenery.HILLS -> {
            val autumn = motif == HARVEST
            sky(if (autumn || motif == CAMP) sunset else horizon)
            if (light==null) drawCircle(Cream,27f,Offset(x,33f)) else sun(set,width-49,17f,14f)
            for (i in -1..(width/115).toInt()) {
                translate(width-76f-i*115,0f) {
                    sticker(peaks,if (autumn) Coral else if (light!=null) set.shadow else lilac)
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
            sun(set,width-33,if (set.dark) 22f else 34f,if (set.dark) 17f else 29f)
            translate(width-44,17f-pop*4) { drawPath(bird,BrandInk,style=rim) }
            translate(79f,27f-pop*3) { drawPath(bird,BrandInk,style=rim) }
            ground(40f,if (set.dark) set.shadow else sea)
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
            if (light!=null) sun(set,width-27,23f,13f)
            ground(52f,if (set.dark) set.shadow else grass)
            for (i in 0..(width/42).toInt()) {
                val left=i*42f-8
                panel(left,40f,38f,35f,2f,Cream,BrandInk)
                panel(left+5,51f,28f,16f,2f,pine,BrandInk)
                for (j in 0..3) panel(left-1+j*10,33f,10f,14f,4f,
                    if (j%2==0) Cream else if(i%2==0) set.trim else lemon,BrandInk)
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
            sun(set,width-32,27f,19f)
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
        LocalScenery.TOWN -> return town(motif,width,x,pop,event,showProp,if (light==null) null else set.sky)
    }
    return if (set.dark) Cream else BrandInk
}
