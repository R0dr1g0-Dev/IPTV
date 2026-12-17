package com.romeu.meuappiptv.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import java.net.URLEncoder

class DramaflixScraper {
    private val baseUrl = "https://dramaflix.cc"
    private val userAgent = "Mozilla/5.0 (Linux; Android 10; Mobile) AppleWebKit/537.36 Chrome/120 Safari/537.36"

    suspend fun scrapeCatalog(): List<DramaflixItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<DramaflixItem>()
        try {
            val doc = Jsoup.connect("$baseUrl/series/").userAgent(userAgent).get()
            val elements = doc.select(".list-series .item")
            elements.forEach { el ->
                val title = el.select(".title").text()
                val url = el.select("a").attr("href")
                val thumb = el.select("img").attr("src")
                val id = URLEncoder.encode(url, "UTF-8")
                if (title.isNotEmpty() && url.isNotEmpty()) {
                    items.add(DramaflixItem(id, title, url, thumb))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext items
    }

    suspend fun scrapeEpisodes(dramaUrl: String): List<DramaflixEpisode> = withContext(Dispatchers.IO) {
        val episodes = mutableListOf<DramaflixEpisode>()
        try {
            val doc = Jsoup.connect(dramaUrl).userAgent(userAgent).get()
            val dramaId = URLEncoder.encode(dramaUrl, "UTF-8")
            val elements = doc.select(".list-episodes .item")
            elements.forEachIndexed { index, el ->
                val title = el.select(".title").text()
                val url = el.select("a").attr("href")
                val id = URLEncoder.encode(url, "UTF-8")
                if (url.isNotEmpty()) {
                    episodes.add(DramaflixEpisode(id, dramaId, title, url, index + 1))
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return@withContext episodes
    }
}
