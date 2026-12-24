package com.jhsoft.avataragent.agent

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.runBlocking
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import org.jsoup.Jsoup
import java.util.concurrent.TimeUnit

object AgentTools {
    private val http = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .build()

    fun getFunctionDeclarationsJson(): JSONArray {
        return JSONArray().apply {
            put(decl("web_search", "Search the web for live information, news, prices, weather, or facts.", mapOf(
                "query" to ("STRING" to "Search query")
            ), listOf("query")))

            put(decl("fetch_webpage", "Fetch and read static webpage content from any URL.", mapOf(
                "url" to ("STRING" to "Full https:// URL to read")
            ), listOf("url")))

            put(decl("read_webpage_bg", "Use the built-in background browser to render JavaScript-heavy websites and extract live text.", mapOf(
                "url" to ("STRING" to "Full https:// URL to render in background browser")
            ), listOf("url")))

            put(decl("call_webhook", "Send JSON data to an external Webhook, n8n, Make, or r8-atg local bridge URL.", mapOf(
                "url" to ("STRING" to "Webhook URL (or leave empty to use saved default webhook URL)"),
                "payload_json" to ("STRING" to "JSON string payload")
            ), listOf("payload_json")))

            put(decl("read_notifications", "Read recent incoming notifications from WhatsApp, Messenger, SMS, Gmail, and other apps.", emptyMap(), emptyList()))

            put(decl("find_contact", "Search phone contacts by name to find a phone number.", mapOf(
                "name" to ("STRING" to "Contact name to search")
            ), listOf("name")))

            put(decl("run_device_action", "Control the Android phone, alarm, timer, clock, or open other apps.", mapOf(
                "action" to ("STRING" to "One of: whatsapp, youtube, maps, email, calendar, open_app, alarm, timer, clock, dial, sms, open_url, search, read_screen, click_text, scroll_down, go_home, go_back"),
                "target" to ("STRING" to "Target query, app name, contact/phone, HH:MM time, seconds for timer, URL, or UI text"),
                "extra" to ("STRING" to "Optional message body, email body, or alarm/timer label")
            ), listOf("action")))

            put(decl("save_memory", "Save an important personal fact or preference about the user for future conversations.", mapOf(
                "fact" to ("STRING" to "Concise fact to remember")
            ), listOf("fact")))
        }
    }

    private fun decl(name: String, description: String, props: Map<String, Pair<String, String>>, required: List<String>): JSONObject {
        val properties = JSONObject()
        props.forEach { (k, v) ->
            properties.put(k, JSONObject().apply {
                put("type", v.first)
                put("description", v.second)
            })
        }
        return JSONObject().apply {
            put("name", name)
            put("description", description)
            put("parameters", JSONObject().apply {
                put("type", "OBJECT")
                put("properties", properties)
                if (required.isNotEmpty()) put("required", JSONArray(required))
            })
        }
    }

    fun executeTool(
        context: Context,
        memoryStore: MemoryStore,
        defaultWebhookUrl: String,
        name: String,
        args: JSONObject
    ): String {
        DebugLogStore.log("Tool", "Calling $name($args)")
        val res = when (name) {
            "web_search" -> webSearch(args.optString("query"))
            "fetch_webpage" -> fetchWebpage(args.optString("url"))
            "read_webpage_bg" -> runBlocking {
                BackgroundBrowserClient.fetchRenderedText(context, args.optString("url"))
            }
            "call_webhook" -> {
                val url = args.optString("url").ifBlank { defaultWebhookUrl }
                callWebhook(url, args.optString("payload_json", "{}"))
            }
            "read_notifications" -> JivaNotificationListener.getRecentSummary()
            "find_contact" -> {
                val found = DeviceTaskExecutor.findContactNumber(context, args.optString("name"))
                if (found != null) "${found.first}: ${found.second}" else "কন্ট্যাক্ট পাওয়া যায়নি (বা READ_CONTACTS পারমিশন নেই)।"
            }
            "run_device_action" -> DeviceTaskExecutor.execute(
                context = context,
                action = args.optString("action"),
                target = args.optString("target"),
                extra = args.optString("extra")
            )
            "save_memory" -> {
                val fact = args.optString("fact")
                memoryStore.addMemory(fact)
                "মেমোরিতে সেভ করা হয়েছে: $fact"
            }
            else -> "Unknown tool: $name"
        }
        DebugLogStore.log("ToolResult", "$name -> ${res.take(120)}")
        return res
    }

    private fun webSearch(query: String): String {
        if (query.isBlank()) return "খালি সার্চ কোয়েরি।"
        return try {
            val url = "https://html.duckduckgo.com/html/?q=" + Uri.encode(query)
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                .build()
            http.newCall(req).execute().use { resp ->
                val html = resp.body?.string().orEmpty()
                val doc = Jsoup.parse(html)
                val results = doc.select(".result").take(5).mapIndexed { idx, el ->
                    val title = el.select(".result__a").text()
                    val snippet = el.select(".result__snippet").text()
                    val link = el.select(".result__a").attr("href")
                    "${idx + 1}. $title — $snippet ($link)"
                }
                if (results.isEmpty()) "কোনো সার্চ রেজাল্ট পাওয়া যায়নি।" else results.joinToString("\n")
            }
        } catch (e: Exception) {
            "ওয়েব সার্চ ত্রুটি: ${e.localizedMessage}"
        }
    }

    private fun fetchWebpage(url: String): String {
        if (!url.startsWith("http")) return "সঠিক http/https URL দিন।"
        return try {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36")
                .build()
            http.newCall(req).execute().use { resp ->
                val html = resp.body?.string().orEmpty()
                val doc = Jsoup.parse(html)
                doc.select("script, style, nav, footer, header").remove()
                val title = doc.title()
                val bodyText = doc.body()?.text().orEmpty().take(3000)
                "Title: $title\nContent: $bodyText"
            }
        } catch (e: Exception) {
            "পেজ পড়া যায়নি: ${e.localizedMessage}"
        }
    }

    private fun callWebhook(url: String, payloadJson: String): String {
        if (!url.startsWith("http")) return "কোনো Webhook/Bridge URL সেট করা নেই।"
        return try {
            val body = payloadJson.toRequestBody("application/json; charset=utf-8".toMediaType())
            val req = Request.Builder().url(url).post(body).build()
            http.newCall(req).execute().use { resp ->
                "HTTP ${resp.code}: ${resp.body?.string().orEmpty().take(1500)}"
            }
        } catch (e: Exception) {
            "Webhook এরর: ${e.localizedMessage}"
        }
    }
}
