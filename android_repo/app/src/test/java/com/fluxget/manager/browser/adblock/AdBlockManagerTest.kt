package com.fluxget.manager.browser.adblock

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockManagerTest {

    @Test
    fun exactDomainBlocked() {
        val blocked = setOf("exoclick.com", "doubleclick.net")

        assertTrue(AdBlockManager.isHostBlockedInternal("exoclick.com", true, blocked))
        assertTrue(AdBlockManager.isHostBlockedInternal("doubleclick.net", true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("wikipedia.org", true, blocked))
    }

    @Test
    fun subdomainHierarchicalBlocking() {
        val blocked = setOf("exoclick.com", "ads.google.com")

        assertTrue(AdBlockManager.isHostBlockedInternal("syndication.exoclick.com", true, blocked))
        assertTrue(AdBlockManager.isHostBlockedInternal("a.b.c.exoclick.com", true, blocked))
        assertTrue(AdBlockManager.isHostBlockedInternal("www.syndication.exoclick.com", true, blocked))

        assertTrue(AdBlockManager.isHostBlockedInternal("sub.ads.google.com", true, blocked))
        assertTrue(AdBlockManager.isHostBlockedInternal("cdn.sub.ads.google.com", true, blocked))

        assertFalse(AdBlockManager.isHostBlockedInternal("docs.google.com", true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("mail.google.com", true, blocked))
    }

    @Test
    fun essentialAuthDomainsNeverBlocked() {
        val blocked = setOf("google.com", "accounts.google.com", "github.com", "appleid.apple.com", "paypal.com")

        assertFalse(AdBlockManager.isHostBlockedInternal("accounts.google.com", true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("apis.google.com", true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("ssl.gstatic.com", true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("accounts.youtube.com", true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("appleid.apple.com", true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("login.microsoftonline.com", true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("login.live.com", true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("github.com", true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("paypal.com", true, blocked))
    }

    @Test
    fun wwwPrefixStripped() {
        val blocked = setOf("popads.net")

        assertTrue(AdBlockManager.isHostBlockedInternal("www.popads.net", true, blocked))
        assertTrue(AdBlockManager.isHostBlockedInternal("popads.net", true, blocked))
    }

    @Test
    fun masterToggleDisabled() {
        val blocked = setOf("exoclick.com")

        assertFalse(AdBlockManager.isHostBlockedInternal("exoclick.com", false, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("syndication.exoclick.com", false, blocked))
    }

    @Test
    fun emptyAndNullHostsSafe() {
        val blocked = setOf("exoclick.com")

        assertFalse(AdBlockManager.isHostBlockedInternal(null, true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("", true, blocked))
        assertFalse(AdBlockManager.isHostBlockedInternal("   ", true, blocked))
    }

    @Test
    fun popupAndRedirectBlocking() {
        val blocked = setOf("popads.net", "highcpmgate.com")
        val pathRules = mapOf("example-ads.com" to listOf("/promo/pop"))

        // Known ad host popup blocked even cross-origin
        assertTrue(AdBlockManager.shouldBlockPopupInternal("https://movie.site/watch", "https://popads.net/go", true, blocked, pathRules))
        // Cross-origin popunder path / query heuristics
        assertTrue(AdBlockManager.shouldBlockPopupInternal("https://movie.site/watch", "https://random-rotator.xyz/afu.php?id=9", true, blocked, pathRules))
        assertTrue(AdBlockManager.shouldBlockPopupInternal("https://movie.site/watch", "https://random-rotator.xyz/landing?zoneid=12345", true, blocked, pathRules))
        // Host+path rule
        assertTrue(AdBlockManager.shouldBlockPopupInternal("https://movie.site/watch", "https://example-ads.com/promo/pop/1", true, blocked, pathRules))
        // Immune/auth popup never blocked
        assertFalse(AdBlockManager.shouldBlockPopupInternal("https://movie.site/watch", "https://accounts.google.com/o/oauth2", true, blocked, pathRules))
        // Same-origin normal navigation popup not blocked by heuristic
        assertFalse(AdBlockManager.shouldBlockPopupInternal("https://movie.site/watch", "https://movie.site/episode/2", true, blocked, pathRules))
        // Disabled toggle lets everything pass
        assertFalse(AdBlockManager.shouldBlockPopupInternal("https://movie.site/watch", "https://popads.net/go", false, blocked, pathRules))

        // Navigation redirect blocking
        assertTrue(AdBlockManager.shouldBlockNavigationInternal("https://movie.site/watch", "https://sub.highcpmgate.com/abc", true, blocked, pathRules))
        assertFalse(AdBlockManager.shouldBlockNavigationInternal("https://movie.site/watch", "https://github.com/org/repo", true, blocked, pathRules))
    }

    @Test
    fun immuneDomainsHelper() {
        assertTrue(AdBlockManager.isImmuneDomain("google.com"))
        assertTrue(AdBlockManager.isImmuneDomain("www.google.com"))
        assertTrue(AdBlockManager.isImmuneDomain("google.co.uk"))
        assertTrue(AdBlockManager.isImmuneDomain("amazon.com"))
        assertTrue(AdBlockManager.isImmuneDomain("spotify.com"))
        assertTrue(AdBlockManager.isImmuneDomain("youtube.com"))
        assertTrue(AdBlockManager.isImmuneDomain("bing.com"))
        assertTrue(AdBlockManager.isImmuneDomain("wikipedia.org"))
        assertTrue(AdBlockManager.isImmuneDomain("apple.com"))
        assertTrue(AdBlockManager.isImmuneDomain("github.com"))

        assertFalse(AdBlockManager.isImmuneDomain("reddit.com"))
        assertFalse(AdBlockManager.isImmuneDomain("facebook.com"))
        assertFalse(AdBlockManager.isImmuneDomain("adservice.google.com"))
        assertFalse(AdBlockManager.isImmuneDomain("doubleclick.net"))
        assertFalse(AdBlockManager.isImmuneDomain("exoclick.com"))
    }

    @Test
    fun parseFilterListDomainsPathsAndCosmetic() {
        val filterList = listOf(
            "! Easylist / AdGuard / Liste AR sample",
            "# Comment",
            "[Adblock Plus 2.0]",
            "||google.com/_/+1/\$third-party",
            "||google.com^*/fastbutton?\$third-party",
            "||youtube.com^\$domain=sarapbabe.com",
            "||reddit.com^\$removeparam=recap_redirect",
            "@@||amazon.com^\$generichide",
            "google.com##.ad-container",
            "##.sponsored-banner-ad",
            "##.adsbox",
            "##.adsbygoogle",
            "##div[id^=\"bad_js\"]:has(> span)",
            "0.0.0.0 doubleclick.net",
            "127.0.0.1 tracker.example.com # ad tracker",
            "||adservice.google.com^",
            "||evil-tracker.org^\$third-party",
            "||cdn.example.net/ads/banner.js",
            "||ads.network.com^\$image,script",
            "popcash.net"
        ).joinToString("\n")

        val parsed = AdBlockManager.parseFilterList(filterList)

        assertFalse(parsed.domains.contains("google.com"))
        assertFalse(parsed.domains.contains("youtube.com"))
        assertFalse(parsed.domains.contains("reddit.com"))

        assertTrue(parsed.domains.contains("doubleclick.net"))
        assertTrue(parsed.domains.contains("tracker.example.com"))
        assertTrue(parsed.domains.contains("adservice.google.com"))
        assertTrue(parsed.domains.contains("evil-tracker.org"))
        assertTrue(parsed.domains.contains("ads.network.com"))
        assertTrue(parsed.domains.contains("popcash.net"))

        assertTrue(parsed.domainPathRules["cdn.example.net"]?.contains("/ads/banner.js") == true)
        assertTrue(parsed.cosmeticSelectors.contains(".sponsored-banner-ad"))
        assertFalse(parsed.cosmeticSelectors.contains(".adsbox"))
        assertFalse(parsed.cosmeticSelectors.contains(".adsbygoogle"))
        assertFalse(parsed.cosmeticSelectors.any { it.contains(":has(") })
    }

    @Test
    fun antiAdblockFirstPartyPathBlocking() {
        assertTrue(AdBlockManager.shouldBlockSubresourcePath("pahe.plus", "/_ac/s/cm"))
        assertTrue(AdBlockManager.shouldBlockSubresourcePath("intercelestial.com", "/_ac/s/cm?v=2"))
        assertTrue(AdBlockManager.shouldBlockSubresourcePath("example.com", "/anti-adblock.js"))
        assertFalse(AdBlockManager.shouldBlockSubresourcePath("github.com", "/_ac/s/cm"))
    }

    @Test
    fun documentStartJsContainsNoAggressivePrototypeHooks() {
        val js = AdBlockManager.getDocumentStartJs()
        assertFalse(js.contains("makeFakeWindow"))
        assertFalse(js.contains("Function.prototype.toString"))
        assertFalse(js.contains("attachShadow"))
        assertFalse(js.contains("HTMLAnchorElement.prototype.click"))
        assertFalse(js.contains("HTMLFormElement.prototype.submit"))
        assertFalse(js.contains("window.open"))
    }

    @Test
    fun blockedPopupCooldownTrackingByBaseHost() {
        AdBlockManager.recordPopupBlocked("https://www.pahe.plus/7Jsu", nowMs = 10_000L)
        assertTrue(AdBlockManager.msSinceLastBlockedPopup("https://pahe.plus/next", nowMs = 10_500L) == 500L)
        assertTrue(AdBlockManager.msSinceLastBlockedPopup("https://sub.pahe.plus/page", nowMs = 15_000L) == 5_000L)
        assertTrue(AdBlockManager.msSinceLastBlockedPopup("https://clean-site.example/doc", nowMs = 10_500L) == null)
    }
}
