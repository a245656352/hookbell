package com.hookbell.app.service

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

@Serializable
data class UiBundleMeta(
    @SerialName("ui_version") val uiVersion: String = "",
    val sha256: String = "",
    val size: Long = 0L,
    @SerialName("download_url") val downloadUrl: String = ""
)

@Serializable
private data class UiMetaResponse(
    val ok: Boolean = false,
    val data: UiBundleMeta? = null
)

data class CachedUiBundle(
    val html: String,
    val version: String,
    val sha256: String
)

sealed class UiSyncResult {
    data class Updated(val bundle: CachedUiBundle) : UiSyncResult()
    data class UpToDate(val bundle: CachedUiBundle) : UiSyncResult()
    data class Failed(val error: String) : UiSyncResult()
}

class UiBundleManager(context: Context) {
    private val bundleDir = File(context.applicationContext.filesDir, "ui_bundle").apply { mkdirs() }
    private val htmlFile = File(bundleDir, "index.html")
    private val metaFile = File(bundleDir, "meta.json")

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    fun loadCached(): CachedUiBundle? {
        if (!htmlFile.exists() || htmlFile.length() == 0L) return null
        return try {
            val html = htmlFile.readText(StandardCharsets.UTF_8)
            val meta = if (metaFile.exists()) {
                json.decodeFromString<UiBundleMeta>(metaFile.readText(StandardCharsets.UTF_8))
            } else {
                UiBundleMeta()
            }
            CachedUiBundle(
                html = html,
                version = meta.uiVersion.ifBlank { "3.0.0" },
                sha256 = meta.sha256
            )
        } catch (_: Exception) {
            null
        }
    }

    suspend fun syncLatest(serverBaseUrl: String): UiSyncResult = withContext(Dispatchers.IO) {
        val base = serverBaseUrl.trim().trimEnd('/')
        if (base.isBlank()) return@withContext UiSyncResult.Failed("未配置服务器地址")

        try {
            val metaReq = Request.Builder()
                .url("$base/api/app/ui-meta")
                .header("Accept", "application/json")
                .header("Cache-Control", "no-cache")
                .get()
                .build()

            val remoteMeta = client.newCall(metaReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext UiSyncResult.Failed("获取前端版本失败 (HTTP ${resp.code})")
                }
                val body = resp.body?.string().orEmpty()
                val parsed = json.decodeFromString<UiMetaResponse>(body)
                if (!parsed.ok || parsed.data == null) {
                    return@withContext UiSyncResult.Failed("服务端暂不支持前端热更新")
                }
                parsed.data
            }

            val cached = loadCached()
            if (cached != null && remoteMeta.sha256.isNotBlank() && cached.sha256.equals(remoteMeta.sha256, ignoreCase = true)) {
                return@withContext UiSyncResult.UpToDate(cached)
            }

            val bundleUrl = "$base/api/app/ui-bundle"
            val bundleReq = Request.Builder()
                .url(bundleUrl)
                .header("Cache-Control", "no-cache")
                .get()
                .build()

            val htmlBytes = client.newCall(bundleReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext UiSyncResult.Failed("拉取前端页面失败 (HTTP ${resp.code})")
                }
                resp.body?.bytes() ?: return@withContext UiSyncResult.Failed("前端资源内容为空")
            }

            val actualHash = sha256Hex(htmlBytes)
            if (remoteMeta.sha256.isNotBlank() && !actualHash.equals(remoteMeta.sha256, ignoreCase = true)) {
                return@withContext UiSyncResult.Failed("前端页面 SHA-256 校验失败")
            }

            bundleDir.mkdirs()
            val tmpHtml = File(bundleDir, "index.html.part")
            tmpHtml.writeBytes(htmlBytes)
            if (htmlFile.exists()) htmlFile.delete()
            if (!tmpHtml.renameTo(htmlFile)) {
                tmpHtml.copyTo(htmlFile, overwrite = true)
                tmpHtml.delete()
            }

            val savedMeta = remoteMeta.copy(sha256 = actualHash, size = htmlBytes.size.toLong())
            metaFile.writeText(json.encodeToString(savedMeta), StandardCharsets.UTF_8)

            UiSyncResult.Updated(
                CachedUiBundle(
                    html = String(htmlBytes, StandardCharsets.UTF_8),
                    version = savedMeta.uiVersion.ifBlank { "3.0.0" },
                    sha256 = actualHash
                )
            )
        } catch (e: Exception) {
            UiSyncResult.Failed(e.message ?: "网络异常")
        }
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    companion object {
        fun loadingHtml(message: String = "正在自动拉取最新界面...", showRetry: Boolean = false): String {
            val retryBtn = if (showRetry) {
                """<button onclick="window.RuiBridge && window.RuiBridge.checkUiUpdate()" style="margin-top:18px;background:#007AFF;color:#fff;border:none;border-radius:11px;padding:11px 28px;font-size:15px;font-weight:600;">重新拉取</button>"""
            } else {
                ""
            }
            return """<!DOCTYPE html>
<html lang="zh-CN">
<head>
<meta charset="UTF-8" />
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
<meta name="color-scheme" content="light dark" />
<style>
:root { --bg:#F2F2F7; --fg:#000; --sub:#6E6E73; }
@media (prefers-color-scheme: dark) { :root { --bg:#000; --fg:#fff; --sub:#98989F; } }
body { margin:0; height:100vh; display:flex; flex-direction:column; align-items:center; justify-content:center; background:var(--bg); color:var(--fg); font-family:-apple-system,sans-serif; padding:24px; text-align:center; }
</style>
</head>
<body>
<div style="font-size:44px;margin-bottom:12px;">🔔</div>
<div style="font-size:20px;font-weight:700;margin-bottom:6px;">瑞通知</div>
<div style="font-size:14px;color:var(--sub);">$message</div>
$retryBtn
</body>
</html>"""
        }
    }
}
