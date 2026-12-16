/* anti social, GPL-3.0-or-later. UK Food Standards Agency, Open Government Licence.
 * A map link identifies a record to check. It is never sufficient to assign a rating. */
package app.antisocial.core

import com.google.gson.JsonParser
import java.time.LocalDate
import java.util.Locale

data class LocalHygiene(val result:String,val inspected:LocalDate,val authority:String,
    val pending:Boolean,val hasReply:Boolean) {
    companion object {
        private val recordPattern=Regex("""https://ratings\.food\.gov\.uk/business/([1-9][0-9]{0,9})""")
        private val postcode=Regex("""(?i)\b[A-Z]{1,2}\d[A-Z\d]?\s*\d[A-Z]{2}\b""")
        private fun id(record:String)=recordPattern.matchEntire(record)?.groupValues?.get(1)
        fun endpoint(record:String)=id(record)?.let {"https://api.ratings.food.gov.uk/Establishments/$it"}

        /** Parse just the display fields, with no reuse of contacts or untrusted links.
         * An exact name and precise location are both needed. Conflicting location
         * evidence overrides any proximity match, including on the same high street. */
        fun read(b:LocalBusiness,record:String,body:String,today:LocalDate):LocalHygiene? {
            val id=id(record) ?: return null
            if(body.length !in 2..65536||LocalVisit.forPlace(b).hygieneRecord!=record)return null
            val o=runCatching {JsonParser.parseString(body).asJsonObject}.getOrNull() ?: return null
            fun field(key:String)=o[key]?.takeIf {it.isJsonPrimitive}?.asString.orEmpty().trim()
            if(field("FHRSID")!=id)return null
            val name=LocalBusinessOwnership.nameWords(b.name)
            if(name.isEmpty()||name!=LocalBusinessOwnership.nameWords(field("BusinessName")))return null
            val street=LocalDiscoveryMerge.street(b.address)
            val official=LocalDiscoveryMerge.street((1..4).joinToString(", "){field("AddressLine$it")})
            if(street!=null&&official!=null&&street!=official)return null
            fun code(raw:String)=postcode.find(raw)?.value?.replace(" ","")?.uppercase(Locale.ROOT)
            val localCode=code(b.address)
            val listedCode=code(field("PostCode"))
            if(localCode!=null&&listedCode!=null&&localCode!=listedCode)return null
            val geo=o["geocode"]?.takeIf {it.isJsonObject}?.asJsonObject
            fun coord(key:String)=geo?.get(key)?.takeIf {it.isJsonPrimitive}?.asString?.toDoubleOrNull()
            val lat=coord("latitude")
            val lon=coord("longitude")
            val distance=if(lat!=null&&lon!=null)b.point?.distanceKm(LocalPoint(lat,lon)) else null
            if(distance!=null&&distance>0.15)return null
            if((distance==null||distance>0.075)&&!(street!=null&&street==official&&localCode!=null&&localCode==listedCode))return null
            val date=runCatching {LocalDate.parse(field("RatingDate").substringBefore('T'))}.getOrNull() ?: return null
            if(date.year<2000||date>today)return null
            val value=field("RatingValue")
            val result=when(field("SchemeType")) {
                "FHRS" -> if(value in setOf("0","1","2","3","4","5"))"$value out of 5" else return null
                "FHIS" -> when(value.lowercase(Locale.ROOT)) {
                    "pass" -> "Pass"
                    "pass and eat safe" -> "Pass and Eat Safe"
                    "improvement required" -> "Improvement required"
                    else -> return null
                }
                else -> return null
            }
            return LocalHygiene(result,date,LocalDocumentWashing.text(field("LocalAuthorityName"),120),
                field("NewRatingPending").toBoolean(),field("RightToReply").isNotBlank())
        }
    }
}
