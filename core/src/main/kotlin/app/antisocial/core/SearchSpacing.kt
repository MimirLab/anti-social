/* anti social, GPL-3.0-or-later. Spelling candidates only. NSI contributors,
 * BSD-3-Clause, see place-brands-LICENSE.txt and the build-time projection. */
package app.antisocial.core

/** A boundary repair may change where spaces go, never the order of the words.
 * Use a dictionary to suggest text before retrieval, and the actual name as
 * evidence after retrieval, including independent names absent from any list. */
internal object SearchSpacing {
    private val brands by lazy {
        requireNotNull(javaClass.getResourceAsStream("/place-spellings.txt")).bufferedReader().useLines { lines ->
            lines.associateBy { it.replace(" ", "") }
        }
    }

    fun key(words:List<String>):String? {
        if(words.size !in 1..4)return null
        val joined=words.joinToString("")
        return joined.takeIf {it.length in 5..32&&it.all(Char::isLetter)}
    }

    /** Try a single swapped pair only for an unresolved, substantial name.
     * Never use misspellings for exclusions, ownership, or general post text. */
    fun brand(key:String,transpose:Boolean=false):String? {
        if(key.any {it !in 'a'..'z'})return null
        brands[key]?.let {return it}
        if(!transpose||key.length<7)return null
        var found:String?=null
        val chars=key.toCharArray()
        for(i in 1 until key.lastIndex) {
            if(key[i]==key[i+1])continue
            chars[i]=key[i+1];chars[i+1]=key[i]
            val candidate=brands[chars.concatToString()]
            chars[i]=key[i];chars[i+1]=key[i+1]
            if(candidate!=null) {
                if(found!=null&&found!=candidate)return null
                found=candidate
            }
        }
        return found
    }

    // Match complete adjacent tokens only. No substrings, permutations, or
    // allocation of every possible n-gram of the returned name.
    fun contains(words:List<String>,key:String):Boolean {
        for(start in words.indices) {
            var offset=0
            for(index in start until minOf(start+4,words.size)) {
                val word=words[index]
                if(!key.startsWith(word,offset))break
                offset+=word.length
                if(offset==key.length)return true
            }
        }
        return false
    }

    fun boundaries(phrases:Iterable<String>):Map<String,String> {
        val index=mutableMapOf<String,String>()
        for(phrase in phrases) {
            if(' ' !in phrase)continue
            val key=key(phrase.split(' ')) ?: continue
            val old=index[key]
            index[key]=if(old==null||old==phrase)phrase else ""
        }
        return index.filterValues {it.isNotEmpty()}
    }
}
