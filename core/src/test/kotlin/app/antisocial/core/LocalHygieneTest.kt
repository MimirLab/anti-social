/* anti social, GPL-3.0-or-later */
package app.antisocial.core

import java.time.LocalDate
import org.junit.Test
import kotlin.test.*

class LocalHygieneTest {
    private val record="https://ratings.food.gov.uk/business/777777"
    private val business=LocalBusiness("fixture","Spruce Kitchen",address="42 Pine Street, XX1 2YZ",point=LocalPoint(54.0,-1.0),
        evidence=listOf(LocalDiscoveryIdentity.evidence("food hygiene ID","777777","https://www.openstreetmap.org/way/131",1,LocalEvidenceKind.DIRECTORY)))
    private val sample="""{"FHRSID":777777,"BusinessName":"Spruce Kitchen","RatingValue":"4","SchemeType":"FHRS",
        "RatingDate":"2025-02-11T00:00:00","LocalAuthorityName":"Example Council","NewRatingPending":true,
        "RightToReply":"Our reply","AddressLine2":"42 Pine Street","PostCode":"XX12YZ",
        "geocode":{"latitude":"54.0001","longitude":"-1.0001"}}"""
    private fun read(json:String=sample,b:LocalBusiness=business,url:String=record)=
        LocalHygiene.read(b,url,json,LocalDate.of(2025,3,2))

    @Test fun requestIsBoundToOneAgencyAndOneRecordedId() {
        assertEquals("https://api.ratings.food.gov.uk/Establishments/777777",LocalHygiene.endpoint(record))
        for(bad in listOf("$record?other","$record/next",record.replace(".uk/",".uk.example/"),"http://ratings.food.gov.uk/business/1"))
            assertNull(LocalHygiene.endpoint(bad))
        assertNull(read(b=business.copy(evidence=emptyList())))
        assertNull(read(sample.replace("777777","123456"),url=record.replace("777777","123456")))
        assertNull(read(sample.replace("777777","123456")))
    }
    @Test fun inspectionRetainsPendingAndResponseAndDoesNotConvertSchemes() {
        assertEquals(LocalHygiene("4 out of 5",LocalDate.of(2025,2,11),"Example Council",true,true),read())
        val other=sample.replace("FHRS\"","FHIS\"")
        assertNull(read(other))
        assertEquals("Pass",read(other.replace("\"4\"","\"Pass\""))?.result)
        assertNull(read(sample.replace("\"4\"","\"Awaiting inspection\"")))
        assertNull(read(sample.replace("2025-02-11","2025-03-03")))
        assertNull(read(sample.replace("2025-02-11","invalid")))
        assertNull(read("<html>Unavailable</html>"))
        assertNull(read(sample+" ".repeat(65537)))
    }
    @Test fun matchingNameAndLocationAreBothRequiredAndContradictionsWin() {
        assertNotNull(read(b=business.copy(point=null)))
        assertNotNull(read(b=business.copy(address="")))
        assertNull(read(b=business.copy(point=null,address="XX1 2YZ")))
        assertNull(read(b=business.copy(name="Spruce Kitchen Two")))
        assertNull(read(b=business.copy(address="43 Pine Street, XX1 2YZ")))
        assertNull(read(b=business.copy(address="42 Pine Street, XX1 2YY")))
        assertNull(read(b=business.copy(point=LocalPoint(54.01,-1.0))))
        assertNull(read(sample.replace("54.0001","NaN")))
    }
}
