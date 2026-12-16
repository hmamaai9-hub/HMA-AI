package com.example.data.media

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale

enum class VideoLinkPlatform(
    val labelEn: String,
    val labelMm: String
) {
    TIKTOK("TikTok", "TikTok"),
    FACEBOOK("Facebook", "Facebook"),
    INSTAGRAM("Instagram", "Instagram"),
    DIRECT("Direct MP4", "Direct MP4"),
    UNSUPPORTED("Unsupported", "မပံ့ပိုးပါ"),
    UNKNOWN("Link", "လင့်ခ်")
}

enum class LinkFailureReason {
    INVALID_URL,
    PRIVATE_OR_LOGIN_REQUIRED,
    UNSUPPORTED_OR_NOT_FOUND,
    FILE_TOO_LARGE,
    NETWORK_ERROR
}

class VideoLinkResolutionException(
    val platform: VideoLinkPlatform,
    val reason: LinkFailureReason,
    message: String
) : Exception(message)

data class ResolvedVideoMedia(
    val platform: VideoLinkPlatform,
    val originalUrl: String,
    val downloadUrl: String,
    val title: String?,
    val extraHeaders: Map<String, String> = emptyMap()
)

object SocialVideoLinkResolver {

    private const val DESKTOP_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"
    private const val MOBILE_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private const val CRAWLER_USER_AGENT = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"

    private val urlRegex = Regex("""https?://[^\s<>"'\)\]]+""", RegexOption.IGNORE_CASE)

    fun extractFirstUrl(rawText: String): String? {
        val match = urlRegex.find(rawText.trim()) ?: return null
        return match.value.trimEnd('.', ',', ';', '!', '?', ')', ']', '"', '\'')
    }

    fun detectPlatform(rawText: String): VideoLinkPlatform {
        val urlStr = extractFirstUrl(rawText) ?: return VideoLinkPlatform.UNKNOWN
        val parsed = runCatching { URL(urlStr) }.getOrNull() ?: return VideoLinkPlatform.UNKNOWN
        val host = parsed.host.lowercase(Locale.US)
        val path = parsed.path.lowercase(Locale.US)
        val lowerUrl = urlStr.lowercase(Locale.US)
        return when {
            host.contains("tiktok.com") || host.contains("tikwm.com") -> VideoLinkPlatform.TIKTOK
            host.contains("facebook.com") || host.contains("fb.watch") || host == "fb.com" || host.endsWith(".fb.com") -> VideoLinkPlatform.FACEBOOK
            host.contains("instagram.com") || host.contains("instagr.am") -> VideoLinkPlatform.INSTAGRAM
            host == "youtu.be" || host.endsWith(".youtu.be") || host == "youtube.com" || host.endsWith(".youtube.com") -> VideoLinkPlatform.UNSUPPORTED
            path.endsWith(".mp4") || path.endsWith(".mov") || path.endsWith(".webm") || path.endsWith(".m4v") ||
                lowerUrl.contains(".mp4?") || lowerUrl.contains(".mov?") || lowerUrl.contains(".webm?") -> VideoLinkPlatform.DIRECT
            else -> VideoLinkPlatform.UNKNOWN
        }
    }

    fun isSupportedClipboardCandidate(rawText: String): Boolean {
        val url = extractFirstUrl(rawText) ?: return false
        return when (detectPlatform(url)) {
            VideoLinkPlatform.TIKTOK,
            VideoLinkPlatform.FACEBOOK,
            VideoLinkPlatform.INSTAGRAM,
            VideoLinkPlatform.DIRECT -> true
            VideoLinkPlatform.UNSUPPORTED,
            VideoLinkPlatform.UNKNOWN -> false
        }
    }

    suspend fun resolve(rawInput: String): ResolvedVideoMedia = withContext(Dispatchers.IO) {
        val extracted = extractFirstUrl(rawInput)
            ?: throw VideoLinkResolutionException(
                VideoLinkPlatform.UNKNOWN,
                LinkFailureReason.INVALID_URL,
                "Please paste a valid TikTok, Facebook, Instagram, or video link."
            )

        val initialPlatform = detectPlatform(extracted)
        if (initialPlatform == VideoLinkPlatform.UNSUPPORTED) {
            throw VideoLinkResolutionException(
                VideoLinkPlatform.UNSUPPORTED,
                LinkFailureReason.UNSUPPORTED_OR_NOT_FOUND,
                "This link host is not supported for direct download."
            )
        }

        val canonicalUrl = followRedirects(extracted)
        val resolvedPlatform = detectPlatform(canonicalUrl)
        if (resolvedPlatform == VideoLinkPlatform.UNSUPPORTED) {
            throw VideoLinkResolutionException(
                VideoLinkPlatform.UNSUPPORTED,
                LinkFailureReason.UNSUPPORTED_OR_NOT_FOUND,
                "This link host is not supported for direct download."
            )
        }

        val platform = when {
            resolvedPlatform != VideoLinkPlatform.UNKNOWN -> resolvedPlatform
            initialPlatform != VideoLinkPlatform.UNKNOWN -> initialPlatform
            else -> VideoLinkPlatform.UNKNOWN
        }

        when (platform) {
            VideoLinkPlatform.TIKTOK -> resolveTikTok(canonicalUrl)
            VideoLinkPlatform.FACEBOOK -> resolveFacebook(canonicalUrl)
            VideoLinkPlatform.INSTAGRAM -> resolveInstagram(canonicalUrl)
            VideoLinkPlatform.DIRECT,
            VideoLinkPlatform.UNKNOWN -> resolveDirectOrOpenGraph(canonicalUrl)
            VideoLinkPlatform.UNSUPPORTED -> throw VideoLinkResolutionException(
                VideoLinkPlatform.UNSUPPORTED,
                LinkFailureReason.UNSUPPORTED_OR_NOT_FOUND,
                "This link host is not supported for direct download."
            )
        }
    }

    private fun resolveTikTok(url: String): ResolvedVideoMedia {
        // 1. Primary: TikWM public JSON API (supports standard & short links, no watermark)
        val apiFailure: Throwable? = runCatching {
            val encoded = URLEncoder.encode(url, "UTF-8")
            val jsonBody = httpGetText(
                urlStr = "https://www.tikwm.com/api/?url=$encoded&hd=1",
                userAgent = DESKTOP_USER_AGENT,
                extraHeaders = mapOf("Accept" to "application/json")
            )
            if (!jsonBody.isNullOrBlank()) {
                val root = JSONObject(jsonBody)
                if (root.optInt("code", -1) == 0) {
                    val data = root.optJSONObject("data")
                    if (data != null) {
                        val candidates = listOf(
                            data.optString("hdplay"),
                            data.optString("play"),
                            data.optString("wmplay")
                        ).map { raw ->
                            val clean = raw.trim()
                            if (clean.startsWith("/")) "https://www.tikwm.com$clean" else clean
                        }.filter { it.startsWith("http") }

                        val bestUrl = candidates.firstOrNull()
                        if (!bestUrl.isNullOrBlank()) {
                            val title = data.optString("title").trim().ifBlank { null }
                            return ResolvedVideoMedia(
                                platform = VideoLinkPlatform.TIKTOK,
                                originalUrl = url,
                                downloadUrl = bestUrl,
                                title = title,
                                extraHeaders = mapOf(
                                    "Referer" to "https://www.tikwm.com/",
                                    "User-Agent" to DESKTOP_USER_AGENT
                                )
                            )
                        }
                    }
                }
            }
            error("TikWM returned no playable video URL")
        }.exceptionOrNull()

        // 2. Fallback: Direct TikTok HTML embedded JSON extraction
        val html = httpGetText(
            urlStr = url,
            userAgent = MOBILE_USER_AGENT,
            extraHeaders = mapOf(
                "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                "Accept-Language" to "en-US,en;q=0.9"
            )
        )
        if (!html.isNullOrBlank()) {
            val directUrl = firstRegexMatch(
                html,
                listOf(
                    Regex(""""playAddr"\s*:\s*"([^"]+)""""),
                    Regex(""""downloadAddr"\s*:\s*"([^"]+)""""),
                    Regex("""<meta[^>]+property=["']og:video:secure_url["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                    Regex("""<meta[^>]+property=["']og:video["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
                )
            )
            if (!directUrl.isNullOrBlank()) {
                return ResolvedVideoMedia(
                    platform = VideoLinkPlatform.TIKTOK,
                    originalUrl = url,
                    downloadUrl = directUrl,
                    title = extractHtmlTitle(html),
                    extraHeaders = mapOf(
                        "Referer" to "https://www.tiktok.com/",
                        "User-Agent" to MOBILE_USER_AGENT
                    )
                )
            }
        }

        throw VideoLinkResolutionException(
            VideoLinkPlatform.TIKTOK,
            LinkFailureReason.PRIVATE_OR_LOGIN_REQUIRED,
            apiFailure?.message ?: "Could not extract a public MP4 from this TikTok link."
        )
    }

    private fun resolveFacebook(url: String): ResolvedVideoMedia {
        val urlsToTry = buildList {
            add(url)
            val encoded = URLEncoder.encode(url, "UTF-8")
            add("https://www.facebook.com/plugins/video.php?href=$encoded&show_text=false")
            val mobileUrl = url
                .replace("www.facebook.com", "m.facebook.com")
                .replace("web.facebook.com", "m.facebook.com")
            if (mobileUrl != url) add(mobileUrl)
        }

        val regexPatterns = listOf(
            Regex(""""browser_native_hd_url"\s*:\s*"([^"]+)""""),
            Regex(""""playable_url_quality_hd"\s*:\s*"([^"]+)""""),
            Regex(""""hd_src_no_ratelimit"\s*:\s*"([^"]+)""""),
            Regex(""""hd_src"\s*:\s*"([^"]+)""""),
            Regex(""""browser_native_sd_url"\s*:\s*"([^"]+)""""),
            Regex(""""playable_url"\s*:\s*"([^"]+)""""),
            Regex(""""sd_src_no_ratelimit"\s*:\s*"([^"]+)""""),
            Regex(""""sd_src"\s*:\s*"([^"]+)""""),
            Regex("""<meta[^>]+property=["']og:video:secure_url["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+property=["']og:video["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:video(?::secure_url)?["']""", RegexOption.IGNORE_CASE)
        )

        var lastTitle: String? = null
        for (candidate in urlsToTry) {
            for (ua in listOf(DESKTOP_USER_AGENT, CRAWLER_USER_AGENT)) {
                val html = httpGetText(
                    urlStr = candidate,
                    userAgent = ua,
                    extraHeaders = mapOf(
                        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                        "Accept-Language" to "en-US,en;q=0.9",
                        "Sec-Fetch-Mode" to "navigate"
                    )
                ) ?: continue
                if (lastTitle == null) {
                    lastTitle = extractHtmlTitle(html)
                }
                val direct = firstRegexMatch(html, regexPatterns)
                if (!direct.isNullOrBlank() && direct.startsWith("http")) {
                    return ResolvedVideoMedia(
                        platform = VideoLinkPlatform.FACEBOOK,
                        originalUrl = url,
                        downloadUrl = direct,
                        title = lastTitle,
                        extraHeaders = mapOf("User-Agent" to DESKTOP_USER_AGENT)
                    )
                }
            }
        }

        // mbasic fallback for video_redirect/?src=
        val mbasicUrl = url
            .replace("www.facebook.com", "mbasic.facebook.com")
            .replace("m.facebook.com", "mbasic.facebook.com")
            .replace("web.facebook.com", "mbasic.facebook.com")
        val mbasicHtml = httpGetText(mbasicUrl, MOBILE_USER_AGENT)
        if (!mbasicHtml.isNullOrBlank()) {
            val redirectMatch = Regex("""/video_redirect/\?src=([^"&]+)""").find(mbasicHtml)
            val encodedSrc = redirectMatch?.groupValues?.getOrNull(1)
            if (!encodedSrc.isNullOrBlank()) {
                val decoded = runCatching { URLDecoder.decode(encodedSrc, "UTF-8") }.getOrNull()
                if (!decoded.isNullOrBlank() && decoded.startsWith("http")) {
                    return ResolvedVideoMedia(
                        platform = VideoLinkPlatform.FACEBOOK,
                        originalUrl = url,
                        downloadUrl = decoded,
                        title = lastTitle ?: extractHtmlTitle(mbasicHtml),
                        extraHeaders = mapOf("User-Agent" to MOBILE_USER_AGENT)
                    )
                }
            }
        }

        throw VideoLinkResolutionException(
            VideoLinkPlatform.FACEBOOK,
            LinkFailureReason.PRIVATE_OR_LOGIN_REQUIRED,
            "Unable to extract a public video from this Facebook link. Private or group videos require login."
        )
    }

    private fun resolveInstagram(url: String): ResolvedVideoMedia {
        val shortcode = Regex("""/(?:reel|reels|p|tv)/([A-Za-z0-9_-]+)""")
            .find(url)
            ?.groupValues
            ?.getOrNull(1)

        val candidates = buildList {
            if (!shortcode.isNullOrBlank()) {
                add("https://www.instagram.com/p/$shortcode/embed/captioned/")
                add("https://www.instagram.com/reel/$shortcode/embed/")
            }
            add(url)
        }

        val regexPatterns = listOf(
            Regex(""""video_url"\s*:\s*"([^"]+)""""),
            Regex(""""video_versions"\s*:\s*\[\s*\{[^}]*?"url"\s*:\s*"([^"]+)""""),
            Regex(""""playable_url"\s*:\s*"([^"]+)""""),
            Regex("""<meta[^>]+property=["']og:video:secure_url["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+property=["']og:video["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content=["']([^"']+)["'][^>]+property=["']og:video(?::secure_url)?["']""", RegexOption.IGNORE_CASE)
        )

        var lastTitle: String? = null
        for (candidate in candidates) {
            for (ua in listOf(DESKTOP_USER_AGENT, CRAWLER_USER_AGENT)) {
                val html = httpGetText(
                    urlStr = candidate,
                    userAgent = ua,
                    extraHeaders = mapOf(
                        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
                        "Accept-Language" to "en-US,en;q=0.9"
                    )
                ) ?: continue
                if (lastTitle == null) {
                    lastTitle = extractHtmlTitle(html)
                }
                val direct = firstRegexMatch(html, regexPatterns)
                if (!direct.isNullOrBlank() && direct.startsWith("http")) {
                    return ResolvedVideoMedia(
                        platform = VideoLinkPlatform.INSTAGRAM,
                        originalUrl = url,
                        downloadUrl = direct,
                        title = lastTitle,
                        extraHeaders = mapOf(
                            "Referer" to "https://www.instagram.com/",
                            "User-Agent" to DESKTOP_USER_AGENT
                        )
                    )
                }
            }
        }

        throw VideoLinkResolutionException(
            VideoLinkPlatform.INSTAGRAM,
            LinkFailureReason.PRIVATE_OR_LOGIN_REQUIRED,
            "Unable to extract a public Reel from this Instagram link. Private or login-gated posts cannot be fetched."
        )
    }

    private fun resolveDirectOrOpenGraph(url: String): ResolvedVideoMedia {
        val probe = probeUrl(url)
        val contentType = probe.first.lowercase(Locale.US)
        val pathLower = runCatching { URL(url).path.lowercase(Locale.US) }.getOrDefault("")
        val isDirectVideo = contentType.startsWith("video/") ||
            contentType.contains("octet-stream") ||
            pathLower.endsWith(".mp4") ||
            pathLower.endsWith(".mov") ||
            pathLower.endsWith(".webm") ||
            pathLower.endsWith(".m4v")

        if (isDirectVideo) {
            return ResolvedVideoMedia(
                platform = VideoLinkPlatform.DIRECT,
                originalUrl = url,
                downloadUrl = url,
                title = URL(url).path.substringAfterLast('/').ifBlank { null },
                extraHeaders = mapOf("User-Agent" to DESKTOP_USER_AGENT)
            )
        }

        if (contentType.contains("html") || contentType.isBlank()) {
            val html = httpGetText(url, DESKTOP_USER_AGENT)
            if (!html.isNullOrBlank()) {
                val ogVideo = firstRegexMatch(
                    html,
                    listOf(
                        Regex("""<meta[^>]+property=["']og:video:secure_url["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                        Regex("""<meta[^>]+property=["']og:video["'][^>]+content=["']([^"']+)["']""", RegexOption.IGNORE_CASE),
                        Regex(""""contentUrl"\s*:\s*"([^"]+\.mp4[^"]*)"""", RegexOption.IGNORE_CASE)
                    )
                )
                if (!ogVideo.isNullOrBlank() && ogVideo.startsWith("http")) {
                    return ResolvedVideoMedia(
                        platform = VideoLinkPlatform.DIRECT,
                        originalUrl = url,
                        downloadUrl = ogVideo,
                        title = extractHtmlTitle(html),
                        extraHeaders = mapOf("User-Agent" to DESKTOP_USER_AGENT)
                    )
                }
            }
        }

        throw VideoLinkResolutionException(
            VideoLinkPlatform.DIRECT,
            LinkFailureReason.UNSUPPORTED_OR_NOT_FOUND,
            "Could not find a downloadable MP4 video at this link."
        )
    }

    private fun followRedirects(startUrl: String): String {
        var current = startUrl
        repeat(6) {
            var conn: HttpURLConnection? = null
            try {
                conn = (URL(current).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 10_000
                    setRequestProperty("User-Agent", MOBILE_USER_AGENT)
                    setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val loc = conn.getHeaderField("Location") ?: return current
                    val nextUrl = URL(URL(current), loc).toString()
                    if (nextUrl == current) return current
                    current = nextUrl
                } else {
                    return current
                }
            } catch (_: Exception) {
                return current
            } finally {
                conn?.disconnect()
            }
        }
        return current
    }

    private fun probeUrl(urlStr: String): Pair<String, Int> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                requestMethod = "HEAD"
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty("User-Agent", DESKTOP_USER_AGENT)
            }
            val code = conn.responseCode
            val type = conn.contentType.orEmpty()
            type to code
        } catch (_: Exception) {
            "" to 0
        } finally {
            conn?.disconnect()
        }
    }

    private fun httpGetText(
        urlStr: String,
        userAgent: String,
        extraHeaders: Map<String, String> = emptyMap()
    ): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", userAgent)
                extraHeaders.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                if (code == 401 || code == 403 || code == 429) {
                    return null
                }
                throw IOException("HTTP $code")
            }
            val stream = conn.inputStream ?: return null
            val bytes = stream.use { input ->
                val buffer = ByteArray(16 * 1024)
                val out = java.io.ByteArrayOutputStream()
                var total = 0
                while (total < 1_500_000) {
                    val read = input.read(buffer)
                    if (read == -1) break
                    out.write(buffer, 0, read)
                    total += read
                }
                out.toByteArray()
            }
            String(bytes, Charsets.UTF_8)
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    private fun firstRegexMatch(html: String, patterns: List<Regex>): String? {
        for (regex in patterns) {
            val raw = regex.find(html)?.groupValues?.getOrNull(1)
            if (!raw.isNullOrBlank()) {
                val cleaned = unescapeMediaUrl(raw)
                if (cleaned.startsWith("http://") || cleaned.startsWith("https://")) {
                    return cleaned
                }
            }
        }
        return null
    }

    private fun extractHtmlTitle(html: String): String? {
        val raw = Regex(
            """<meta[^>]+property=["']og:title["'][^>]+content=["']([^"']+)["']""",
            RegexOption.IGNORE_CASE
        ).find(html)?.groupValues?.getOrNull(1)
            ?: Regex("""<title>([^<]+)</title>""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)
        return raw?.let { unescapeHtmlEntities(it).trim() }?.ifBlank { null }
    }

    private fun unescapeMediaUrl(raw: String): String {
        var result = raw
            .replace("\\/", "/")
            .replace("\\u002F", "/", ignoreCase = true)
            .replace("\\u0026", "&", ignoreCase = true)
            .replace("\\u0025", "%", ignoreCase = true)
            .replace("\\u003D", "=", ignoreCase = true)
            .replace("\\u003F", "?", ignoreCase = true)
        result = unescapeHtmlEntities(result)
        return result.trim()
    }

    private fun unescapeHtmlEntities(raw: String): String {
        return raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }
}
