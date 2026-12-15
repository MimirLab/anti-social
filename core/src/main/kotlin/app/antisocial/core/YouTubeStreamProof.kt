/* AntiSocial, GPL-3.0-or-later. */
package app.antisocial.core

import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Reject login/error HTML before handing an alleged stream to the player. */
object YouTubeStreamProof {
    fun recognized(bytes: ByteArray,audio: Boolean=false): Boolean {
        fun ascii(offset: Int,value: String)=bytes.size>=offset+value.length&&value.indices.all {bytes[offset+it].toInt() and 255==value[it].code}
        val iso=listOf("ftyp","styp","moov","moof","mdat").any {ascii(4,it)}
        val webm=bytes.size>=4&&bytes.take(4).map {it.toInt() and 255}==listOf(0x1a,0x45,0xdf,0xa3)
        return iso||webm||VideoFormats.sniff(bytes)!=null||audio&&(ascii(0,"ID3")||ascii(0,"OggS")||bytes.size>1&&bytes[0].toInt() and 255==255&&bytes[1].toInt() and 224==224)
    }
    // Early negative evidence from the existing sample only. NetworkGateway
    // still checks every later playlist, segment and redirect at request time.
    private val uriAttribute=Regex("""(?:[:,])\s*URI="([^"]+)"""")
    internal fun blockedHlsLink(prefix:ByteArray,base:String,gateway:NetworkGateway):Boolean {
        if(VideoFormats.sniff(prefix)!=VideoFormats.HLS)return false
        val url=base.toHttpUrlOrNull() ?: return true
        return prefix.toString(Charsets.UTF_8).lineSequence().any {raw->
            val line=raw.trim()
            val reference=when {
                line.startsWith("#EXT") -> uriAttribute.find(line)?.groupValues?.get(1)
                line.isBlank() || line.startsWith('#') -> null
                else -> line
            }
            reference!=null && url.resolve(reference)?.host?.let(gateway::originalHost)==true
        }
    }
    suspend fun check(media: Media,sourceUrl: String,gateway: NetworkGateway,allowOriginal:Boolean=true) {
        val sample=gateway.sample(media.url,sourceUrl,limit=4096)
        require(recognized(sample)){"This source returned a page instead of playable video"}
        if((!allowOriginal || !gateway.originalFallback) && blockedHlsLink(sample,media.url,gateway))
            throw SourceFailure(HealthStatus.UNSUPPORTED,"The video playlist requires original-site access")
        media.audioUrl?.let {require(recognized(gateway.sample(it,sourceUrl,limit=4096),audio=true)){"This source returned unavailable audio"}}
    }
}
