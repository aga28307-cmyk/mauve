package com.example.kinopoisk.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UrlInterceptorTest {

    @Test
    fun interceptsFilmUrlOnKinopoisk() {
        val result = UrlInterceptor.interceptUrl(
            rawUrl = "https://www.kinopoisk.ru/film/258687/",
            autoRedirectEnabled = true
        )
        assertTrue(result is InterceptionResult.Redirect)
        val redirect = result as InterceptionResult.Redirect
        assertEquals("https://kinokino.red/film/258687/", redirect.targetUrl)
        assertEquals("film/258687", redirect.mediaKey)
    }

    @Test
    fun interceptsSeriesUrlWithSubdomainAndQuery() {
        val result = UrlInterceptor.interceptUrl(
            rawUrl = "https://hd.kinopoisk.ru/series/464963/?from=search",
            autoRedirectEnabled = true
        )
        assertTrue(result is InterceptionResult.Redirect)
        val redirect = result as InterceptionResult.Redirect
        assertEquals("https://kinokino.red/series/464963/?from=search", redirect.targetUrl)
        assertEquals("series/464963", redirect.mediaKey)
    }

    @Test
    fun allowsCatalogAndHomePages() {
        val result = UrlInterceptor.interceptUrl(
            rawUrl = "https://www.kinopoisk.ru/lists/movies/top250/",
            autoRedirectEnabled = true
        )
        assertEquals(InterceptionResult.Allow, result)
    }

    @Test
    fun respectsDisabledAutoRedirect() {
        val result = UrlInterceptor.interceptUrl(
            rawUrl = "https://www.kinopoisk.ru/film/258687/",
            autoRedirectEnabled = false
        )
        assertEquals(InterceptionResult.Allow, result)
    }

    @Test
    fun respectsBypassedMediaKey() {
        val result = UrlInterceptor.interceptUrl(
            rawUrl = "https://www.kinopoisk.ru/film/258687/",
            autoRedirectEnabled = true,
            bypassedMediaKey = "film/258687"
        )
        assertEquals(InterceptionResult.Allow, result)
    }

    @Test
    fun convertsBetweenKinokinoAndKinopoisk() {
        assertEquals(
            "https://www.kinopoisk.ru/film/258687/",
            UrlInterceptor.toKinopoiskUrl("https://kinokino.red/film/258687/")
        )
        assertEquals(
            "https://kinokino.red/series/464963/",
            UrlInterceptor.toKinokinoUrl("https://www.kinopoisk.ru/series/464963/")
        )
        assertTrue(UrlInterceptor.isKinokinoUrl("https://kinokino.red/film/258687/"))
        assertFalse(UrlInterceptor.isKinokinoUrl("https://www.kinopoisk.ru/film/258687/"))
    }

    @Test
    fun buildsSearchAndDirectUrls() {
        assertEquals(
            "https://www.kinopoisk.ru/index.php?kp_query=Dune",
            UrlInterceptor.buildSearchUrl("Dune")
        )
        assertEquals(
            "https://kinopoisk.ru/film/435/",
            UrlInterceptor.buildSearchUrl("kinopoisk.ru/film/435/")
        )
    }

    @Test
    fun kinopoiskUrlInterceptorRequiresNumericMediaId() {
        val interceptor = KinopoiskUrlInterceptor()
        assertEquals(
            UrlInterceptionResult.Allow,
            interceptor.evaluateUrl("https://www.kinopoisk.ru/film/")
        )
        assertEquals(
            UrlInterceptionResult.Allow,
            interceptor.evaluateUrl("https://www.kinopoisk.ru/series/")
        )
        val redirect = interceptor.evaluateUrl("https://www.kinopoisk.ru/film/258687/")
        assertTrue(redirect is UrlInterceptionResult.RedirectToPlayer)
        assertEquals("258687", (redirect as UrlInterceptionResult.RedirectToPlayer).mediaId)
    }
}
