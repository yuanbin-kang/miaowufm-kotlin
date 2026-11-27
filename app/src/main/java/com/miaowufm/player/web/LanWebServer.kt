package com.miaowufm.player.web

import com.google.gson.Gson
import com.google.gson.JsonParser
import fi.iki.elonen.NanoHTTPD
import fi.iki.elonen.NanoHTTPD.Response.Status
import kotlinx.coroutines.runBlocking

class LanWebServer(
    private val facade: LanWebFacade,
    private val sessions: LanWebSessionStore,
    port: Int
) : NanoHTTPD("0.0.0.0", port) {
    private val gson = Gson()
    @Volatile
    private var contextAssets: android.content.res.AssetManager? = null

    fun attachAssets(context: android.content.Context) {
        contextAssets = context.applicationContext.assets
    }

    override fun serve(request: IHTTPSession): Response {
        val path = request.uri.substringBefore('?')
        if (path == "/" || path == "/index.html") return serveIndex(request)
        if (path == "/app.js" || path == "/styles.css") return asset(path)
        if (!path.startsWith("/api/v1/")) return notFound()

        val session = sessions.authenticate(request.headers)
        if (session == null) return json(Status.UNAUTHORIZED, WebEnvelope<Any>(false, error = "未配对或会话已过期"))
        return runCatching { api(request, path, session) }
            .getOrElse { json(Status.INTERNAL_ERROR, WebEnvelope<Any>(false, error = it.message ?: "服务处理失败")) }
    }

    private fun serveIndex(request: IHTTPSession): Response {
        val pair = request.parms["pair"]
        if (!pair.isNullOrBlank()) {
            val session = sessions.pair(pair) ?: return json(Status.UNAUTHORIZED, WebEnvelope<Any>(false, error = "配对链接无效或已失效"))
            return NanoHTTPD.newFixedLengthResponse(Status.REDIRECT, MIME_HTML, "").also {
                it.addHeader("Location", "/")
                it.addHeader("Set-Cookie", sessions.cookie(session))
                it.addHeader("Cache-Control", "no-store")
            }
        }
        return asset("/index.html")
    }

    private fun api(request: IHTTPSession, path: String, session: LanWebSession): Response = when {
        request.method == Method.GET && path == "/api/v1/session" -> json(Status.OK, WebEnvelope(true, WebSession(session.csrf)))
        request.method == Method.GET && path == "/api/v1/home" -> json(Status.OK, runBlocking { facade.home() })
        request.method == Method.GET && path == "/api/v1/search" -> json(Status.OK, runBlocking { facade.search(request.parms["q"].orEmpty()) })
        request.method == Method.GET && path == "/api/v1/detail" -> json(Status.OK, runBlocking { facade.detail(request.parms["id"].orEmpty()) })
        request.method == Method.GET && path == "/api/v1/library" -> json(Status.OK, runBlocking { facade.library() })
        request.method == Method.GET && path == "/api/v1/state" -> json(Status.OK, WebEnvelope(true, runBlocking { facade.state() }))
        request.method == Method.GET && path == "/api/v1/downloads" -> json(Status.OK, WebEnvelope<Any>(false, error = "第一阶段未开放下载任务 Web 控制"))
        request.method == Method.POST -> control(request, path, session)
        else -> json(Status.METHOD_NOT_ALLOWED, WebEnvelope<Any>(false, error = "不支持的请求"))
    }

    private fun control(request: IHTTPSession, path: String, session: LanWebSession): Response {
        if (!sessions.csrfMatches(session, request.headers)) return json(Status.FORBIDDEN, WebEnvelope<Any>(false, error = "CSRF 校验失败"))
        val files = mutableMapOf<String, String>()
        runCatching {
            request.parseBody(files)
        }.getOrElse {
            return json(Status.BAD_REQUEST, WebEnvelope<Any>(false, error = "请求体读取失败"))
        }
        val body = files["postData"].orEmpty().take(32_000)
        val payload = runCatching { JsonParser.parseString(body).asJsonObject }
            .getOrElse { return json(Status.BAD_REQUEST, WebEnvelope<Any>(false, error = "请求体格式错误")) }
        val result = when (path) {
            "/api/v1/control/play-episode" -> runBlocking {
                facade.playEpisode(payload.string("dramaId"), payload.string("seriesId"), payload.int("index"), payload.long("positionMs"))
            }
            "/api/v1/control/play" -> runBlocking { facade.command("play") }
            "/api/v1/control/pause" -> runBlocking { facade.command("pause") }
            "/api/v1/control/toggle" -> runBlocking { facade.command("toggle") }
            "/api/v1/control/next" -> runBlocking { facade.command("next") }
            "/api/v1/control/previous" -> runBlocking { facade.command("previous") }
            "/api/v1/control/seek" -> runBlocking { facade.command("seek", payload.long("positionMs")) }
            else -> return json(Status.NOT_FOUND, WebEnvelope<Any>(false, error = "未知控制接口"))
        }
        return json(Status.OK, result)
    }

    private fun asset(path: String): Response {
        val assetName = when (path) {
            "/" -> "lan_web/index.html"
            "/index.html" -> "lan_web/index.html"
            "/app.js" -> "lan_web/app.js"
            "/styles.css" -> "lan_web/styles.css"
            else -> return notFound()
        }
        val assets = contextAssets ?: return notFound()
        val bytes = runCatching { assets.open(assetName).use { it.readBytes() } }.getOrNull() ?: return notFound()
        val mime = when (path) {
            "/app.js" -> "application/javascript; charset=utf-8"
            "/styles.css" -> "text/css; charset=utf-8"
            else -> "text/html; charset=utf-8"
        }
        return NanoHTTPD.newFixedLengthResponse(Status.OK, mime, bytes.inputStream(), bytes.size.toLong()).also {
            it.addHeader("Cache-Control", "no-cache")
            it.addHeader("X-Content-Type-Options", "nosniff")
        }
    }

    private fun JsonObjectAccessor.string(name: String): String = runCatching { get(name)?.asString?.trim()?.take(160).orEmpty() }.getOrDefault("")
    private fun JsonObjectAccessor.long(name: String): Long = runCatching { get(name)?.asLong?.coerceIn(0L, 86_400_000L) ?: 0L }.getOrDefault(0L)
    private fun JsonObjectAccessor.int(name: String): Int = runCatching { get(name)?.asInt?.coerceIn(0, 100_000) ?: 0 }.getOrDefault(0)

    private fun json(status: Status, value: Any): Response = NanoHTTPD.newFixedLengthResponse(status, "application/json; charset=utf-8", gson.toJson(value)).also {
        it.addHeader("Cache-Control", "no-store")
        it.addHeader("X-Content-Type-Options", "nosniff")
    }

    private fun notFound(): Response = json(Status.NOT_FOUND, WebEnvelope<Any>(false, error = "资源不存在"))
}

private typealias JsonObjectAccessor = com.google.gson.JsonObject
