/* anti social, GPL-3.0-or-later. Read deliberate profile links on the already parsed page. */
package app.antisocial.core

import org.jsoup.nodes.Document
import org.jsoup.nodes.Element

internal object LocalAccountDeclarations {
    private val excluded = Regex("(?i)(?:^|[-_ ])(?:share|sharing|sharer|sharethis|addtoany|partners?|sponsors?|authors?|comments?|related|credits?|testimonials?)(?:$|[-_ ])")
    private val social = Regex("(?i)(?:^|[-_ ])(?:socials?|sociallinks|socialicons|socialmedia|follow-us|followus)(?:$|[-_ ])")
    private val heading = Regex("(?i)^(?:(?:find|follow|like|join|connect with|keep up with) us(?: (?:on|at)(?: social(?: media)?)?)?|our social(?:s| media))\\s*[:!↓]?$")
    private val action = Regex("(?i)^(?:find|follow|like|join|connect with) us (?:on|at) [\\p{L} ]{1,32}[!.]?$")
    private val titleTags = setOf("h1","h2","h3","h4","h5","h6","p","strong","b","span","div","label")
    private val inlineRows = setOf("a","p","li","span")
    private val boundaries = setOf("body","html","main")
    private val thirdParties = setOf("author","sponsor","founder","employee","performer")
    private val blocks = setOf("address","footer","header")
    private val excludedTags = setOf("template","noscript","blockquote")

    // WYSIWYG editors often put a short invitation in one paragraph and one
    // network per following paragraph. Never walk across unrelated prose.
    private fun followsInvitation(link: Element): Boolean {
        if (action.matches(link.text().trim().take(100)) || action.matches(link.attr("aria-label").trim().take(100))) return true
        var row = link
        repeat(4) {
            var previous = row.previousElementSibling()
            for (i in 0 until 6) {
                val candidate = previous ?: break
                if (candidate.tagName() in titleTags && candidate.childNodeSize() <= 6 &&
                    candidate.childrenSize() <= 2 && heading.matches(candidate.text().trim().take(100))) return true
                if (candidate.tagName() !in inlineRows || candidate.childrenSize() > 2) return false
                val sibling = if (candidate.tagName()=="a") candidate else candidate.selectFirst("a[href]") ?: return false
                if (!LocalStructuredData.accountLink(sibling.absUrl("href")) || candidate.text() != sibling.text()) return false
                previous = candidate.previousElementSibling()
            }
            val parent = row.parent() ?: return false
            if (parent.tagName() in boundaries) return false
            row = parent
        }
        return false
    }

    // WordPress can render an entire static contact page as one article.
    // Keep the article exclusion for posts, authors and ordinary mentions.
    private fun contactLink(node: Element, link: Element, target: String, name: String): Boolean {
        if(!node.hasClass("type-page") || node.selectFirst("h1,h2,h3")?.text()?.trim()?.lowercase()
            !in setOf("contact","contact us","get in touch","connect with us"))return false
        val row=link.parent() ?: return false
        if(row.tagName() !in inlineRows || row.childrenSize()!=1)return false
        val label=row.ownText().trim().trimEnd('-', '–', '—', ':').trim()
        val platform=SocialLinkHosts.platform(target) ?: return false
        if(!label.equals(platform.label,true) && !(platform==Platform.X && label.equals("Twitter",true)))return false
        return LocalBusinessOwnership.sameBrand(name,link.text().take(200))
    }

    fun links(page: Document, url: String, name: String): List<String> {
        val found = linkedSetOf<String>()
        for (link in page.select("a[href],link[rel][href],[itemprop=sameAs][href]").take(1500)) {
            val raw = link.attr("href").trim()
            if (raw.length !in 5..8192 || !(raw.startsWith("//") || raw.startsWith("https://",true) || raw.startsWith("http://",true))) continue
            if (SocialLinkHosts.platform(raw) == null && !raw.startsWith("//")) continue
            val target = LocalDiscoveryIdentity.url(raw,url) ?: continue
            if (!LocalStructuredData.accountLink(target) || target in found) continue
            var declared = link.attr("rel").split(' ').any { it.equals("me",true) } || link.attr("itemprop").equals("sameAs",true)
            var blocked = false
            var node: Element? = link
            var depth = 0
            while (node != null && depth++ < 32) {
                val label = node.id().take(120)+" "+node.className().take(240)+" "+node.attr("aria-label").take(120)
                if (node.tagName() in excludedTags || excluded.containsMatchIn(label) ||
                    node.attr("itemprop") in thirdParties ||
                    node.attr("itemtype").substringAfterLast('/') == "Person") {
                    blocked = true
                    break
                }
                if (node.tagName()=="article") {
                    if (!contactLink(node,link,target,name)) {blocked=true;break}
                    declared=true
                }
                if (node.tagName() in blocks || node.attr("role")=="contentinfo" ||
                    node.id().equals("footer",true) || node.className().contains("footer",true) ||
                    (depth <= 5 && social.containsMatchIn(label))) declared = true
                node = node.parent()
            }
            if (!blocked && (declared || followsInvitation(link))) found += target
            if (found.size == 24) break
        }
        return found.toList()
    }
}
