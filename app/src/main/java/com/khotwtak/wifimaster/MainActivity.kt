package com.khotwtak.wifimaster

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.os.SystemClock
import android.os.Vibrator
import android.os.VibrationEffect
import android.media.AudioManager
import android.media.ToneGenerator
import android.view.MotionEvent
import android.view.HapticFeedbackConstants
import android.os.Handler
import android.os.Looper
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import java.net.HttpURLConnection
import java.net.URL
import java.net.CookieManager
import java.net.CookieHandler
import java.net.CookiePolicy
import java.net.HttpCookie
import java.net.URLEncoder
import kotlin.concurrent.thread

class MainActivity : Activity() {

    private val navy = Color.rgb(7, 23, 43)
    private val panel = Color.rgb(20, 43, 66)
    private val cyan = Color.rgb(45, 210, 220)
    private val pale = Color.rgb(195, 214, 229)

    private lateinit var gatewayText: TextView
    private lateinit var connectionText: TextView
    private lateinit var speedText: TextView
    private lateinit var modelText: TextView
    private lateinit var routerStatusText: TextView

    private var gateway = "192.168.1.1"
    private var selectedModel = "لم يتم تحديد الموديل"
    private var modelWasChosenManually = false
    private val prefs by lazy { getSharedPreferences("wifi_master_settings", Context.MODE_PRIVATE) }
    private var toneGenerator: ToneGenerator? = null
    private var routerSessionBase: String? = null
    private var routerLoginCookies = CookieManager().apply { setCookiePolicy(CookiePolicy.ACCEPT_ALL) }

    private val routerModels = arrayOf(
        "Huawei HG531 V1",
        "Huawei HG560 V1",
        "Huawei HG532",
        "Huawei HG630 / HG633",
        "Huawei DG8045",
        "Huawei HG8245 / GPON",
        "Huawei B315 / B535 (4G)",
        "ZTE ZXHN H168N V3.5 (Orange)",
        "ZTE ZXHN H168N V3.1",
        "ZTE H188A / H298A",
        "ZTE H188A",
        "ZTE H108N / H108L",
        "ZTE F660 / F670 / F680",
        "TP-Link Archer / DSL",
        "Nokia Fiber / GPON",
        "FiberHome AN5506 / GPON",
        "Sercomm / Orange",
        "Arcadyan / ISP Router",
        "Zyxel DSL / Fiber",
        "ASUS Router",
        "Tenda Router",
        "Mercusys Router",
        "D-Link DSL",
        "Netis Router",
        "موديل آخر / سوفت معدل"
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        val splashEndTime = SystemClock.uptimeMillis() + 650L
        splash.setKeepOnScreenCondition {
            SystemClock.uptimeMillis() < splashEndTime
        }
        super.onCreate(savedInstanceState)
        gateway = prefs.getString("router_ip", "192.168.1.1") ?: "192.168.1.1"
        showBrandSplash()
    }


    private fun showBrandSplash() {
        val splashRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(24), dp(28), dp(24))
            setBackgroundColor(navy)
            layoutDirection = LinearLayout.LAYOUT_DIRECTION_RTL
        }
        val logo = ImageView(this).apply {
            setImageResource(R.drawable.ic_launcher)
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            contentDescription = "شعار WiFi Master"
        }
        splashRoot.addView(logo, LinearLayout.LayoutParams(dp(260), dp(260)))
        splashRoot.addView(text("WiFi Master", 30f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(14), 0, dp(4))
        })
        splashRoot.addView(text("إدارة شبكتك بذكاء", 18f, cyan).apply {
            gravity = Gravity.CENTER
        })
        splashRoot.addView(text("صنع بواسطة طارق أبو عبادي", 17f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(34), 0, dp(4))
        })
        splashRoot.addView(text("Made by Tarek Apo Abady", 14f, pale).apply {
            gravity = Gravity.CENTER
        })
        setContentView(splashRoot)
        Handler(Looper.getMainLooper()).postDelayed({
            render()
            refreshNetwork()
            playTone(ToneGenerator.TONE_PROP_ACK)
        }, 8000L)
    }

    private fun render() {
        val scroll = ScrollView(this)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(20))
            setBackgroundColor(navy)
            layoutDirection = LinearLayout.LAYOUT_DIRECTION_RTL
        }

        scroll.addView(root)

        root.addView(text("WiFi Master", 29f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
        })
        root.addView(text("إدارة شبكتك بذكاء", 15f, cyan).apply {
            gravity = Gravity.CENTER
        })

        root.addView(card().apply {
            addView(text("لوحة الشبكة", 20f, Color.WHITE, true))

            connectionText = text("جارٍ فحص الاتصال...", 15f, cyan)
            addView(connectionText)

            gatewayText = text("عنوان الراوتر: —", 15f, Color.WHITE)
            addView(gatewayText)

            addView(button("اكتشاف الراوتر من جديد").apply {
                setOnClickListener { discoverRouter() }
            })
        })

        root.addView(card().apply {
            addView(text("اختيار الراوتر", 20f, Color.WHITE, true))

            modelText = text(selectedModel, 15f, cyan)
            addView(modelText)

            addView(button("اختيار الشركة والموديل").apply {
                setOnClickListener { showRouterModels() }
            })

            addView(button("إدخال عنوان الراوتر يدويًا").apply {
                setOnClickListener { enterGatewayManually() }
            })

            addView(text(
                "سيعرض التطبيق الوظائف المتاحة حسب موديل الراوتر وإصدار البرنامج الثابت.",
                13f, pale
            ))
        })

        root.addView(card().apply {
            addView(text("إدارة الراوتر", 20f, Color.WHITE, true))
            addView(text(
                "اختبر التطبيق أولًا إمكانية الوصول إلى صفحة إدارة الراوتر محليًا. الاختبار لا يرسل كلمة مرور ولا يغيّر أي إعداد.",
                13f, pale
            ))
            routerStatusText = text("حالة الراوتر: لم يتم الاختبار بعد", 14f, cyan)
            addView(routerStatusText)
            addView(button("اختبار الاتصال المحلي بالراوتر").apply {
                setOnClickListener { testRouterConnection() }
            })
            addView(button("تسجيل الدخول إلى الراوتر").apply {
                setOnClickListener { showRouterLoginDialog() }
            })
            addView(button("تشخيص صفحة دخول الراوتر (بدون كلمة مرور)").apply {
                setOnClickListener { diagnoseRouterLoginPage() }
            })
        })

        root.addView(card().apply {
            addView(text("اختبار سرعة الإنترنت", 20f, Color.WHITE, true))

            speedText = text("لم يتم إجراء اختبار بعد", 18f, Color.WHITE, true)
            addView(speedText)

            addView(button("قياس سرعة التحميل").apply {
                setOnClickListener { runSpeedTest() }
            })
        })

        root.addView(card().apply {
            addView(text("إعدادات التأثيرات", 19f, Color.WHITE, true))
            val soundSwitch = Switch(this@MainActivity).apply {
                text = "الأصوات"; setTextColor(Color.WHITE)
                isChecked = prefs.getBoolean("sounds", true)
                setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("sounds", checked).apply() }
            }
            val vibrationSwitch = Switch(this@MainActivity).apply {
                text = "الاهتزاز عند اللمس"; setTextColor(Color.WHITE)
                isChecked = prefs.getBoolean("vibration", true)
                setOnCheckedChangeListener { _, checked -> prefs.edit().putBoolean("vibration", checked).apply() }
            }
            addView(soundSwitch); addView(vibrationSwitch)
        })

        root.addView(card().apply {
            addView(text("حول التطبيق", 19f, Color.WHITE, true))
            addView(text("WiFi Master • الإصدار 0.10.3", 13f, pale))
            addView(text("صنع بواسطة طارق أبو عبادي", 17f, cyan, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(14), 0, dp(5))
            })
            addView(text("Made by Tarek Apo Abady", 13f, pale).apply {
                gravity = Gravity.CENTER
            })
        })

        setContentView(scroll)
    }

    private fun showRouterModels() {
        AlertDialog.Builder(this)
            .setTitle("اختر موديل الراوتر")
            .setItems(routerModels) { _, which ->
                selectedModel = routerModels[which]
                modelWasChosenManually = true
                modelText.text = selectedModel
                Toast.makeText(this, "تم اختيار $selectedModel", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun enterGatewayManually() {
        val input = EditText(this).apply {
            hint = "مثال: 192.168.1.1"
            setSingleLine(true)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            setText(gateway)
        }

        AlertDialog.Builder(this)
            .setTitle("عنوان الراوتر")
            .setView(input)
            .setPositiveButton("حفظ") { _, _ ->
                val value = input.text.toString().trim()
                val valid = value.matches(
                    Regex("^(?:(?:25[0-5]|2[0-4][0-9]|1?[0-9]?[0-9])\\.){3}(?:25[0-5]|2[0-4][0-9]|1?[0-9]?[0-9])$")
                )
                if (valid) {
                    gateway = value
                    prefs.edit().putString("router_ip", value).apply()
                    gatewayText.text = "عنوان الراوتر: $gateway"
                } else {
                    Toast.makeText(this, "اكتب عنوان IPv4 صحيحًا", Toast.LENGTH_LONG).show()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun decodeHtmlEntities(input: String): String {
        return Regex("&#(x[0-9a-fA-F]+|[0-9]+);").replace(input) { match ->
            try {
                val token = match.groupValues[1]
                val codePoint = if (token.startsWith("x", true)) {
                    token.substring(1).toInt(16)
                } else {
                    token.toInt(10)
                }
                String(Character.toChars(codePoint))
            } catch (_: Exception) {
                match.value
            }
        }
    }

    private fun testRouterConnection() {
        val target = gateway
        if (target == "غير متاح") {
            routerStatusText.text = "حالة الراوتر: لم يتم اكتشاف عنوانه. اتصل بشبكة Wi-Fi أولًا."
            return
        }

        routerStatusText.text = "حالة الراوتر: جارٍ اختبار الاتصال..."
        thread {
            var message: String
            var detectedModel: String? = null
            try {
                val conn = (URL("http://$target/").openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4500
                    readTimeout = 4500
                    instanceFollowRedirects = false
                    useCaches = false
                    setRequestProperty("Connection", "close")
                }
                val code = conn.responseCode
                val server = conn.getHeaderField("Server")?.take(80)
                val page = try {
                    (if (code in 200..399) conn.inputStream else conn.errorStream)
                        ?.bufferedReader()?.use { it.readText().take(250000) }.orEmpty()
                } catch (_: Exception) { "" }
                val finalUrl = conn.url
                // Collect only same-router public references from the landing page.
                // This is read-only fingerprinting; no credentials or configuration requests are sent.
                val resourcePaths = Regex("(?is)(?:<script\\b[^>]*src|<iframe\\b[^>]*src|<frame\\b[^>]*src|<link\\b[^>]*href)\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"]")
                    .findAll(page).map { it.groupValues[1] }.toMutableList()
                conn.disconnect()

                val resourceFingerprint = StringBuilder()
                val inspected = mutableSetOf<String>()
                (resourcePaths + listOf("/js/util.js", "/js/menu.js", "/html/").distinct()).take(16).forEach { path ->
                    try {
                        val resourceUrl = URL(finalUrl, path)
                        if (resourceUrl.host != finalUrl.host || !inspected.add(resourceUrl.toString())) return@forEach
                        val resource = (resourceUrl.openConnection() as HttpURLConnection).apply {
                            connectTimeout = 2500
                            readTimeout = 3500
                            instanceFollowRedirects = true
                            useCaches = false
                            setRequestProperty("Connection", "close")
                        }
                        if (resource.responseCode in 200..399) {
                            resourceFingerprint.append(
                                resource.inputStream.bufferedReader().use { it.readText().take(150000) }
                            ).append(' ')
                        }
                        resource.disconnect()
                    } catch (_: Exception) { }
                }

                val rawTitle = Regex("(?is)<title[^>]*>(.*?)</title>")
                    .find(page)?.groupValues?.getOrNull(1)
                val title = decodeHtmlEntities(rawTitle.orEmpty())
                    .replace(Regex("\\s+"), " ").trim().take(70)
                val decodedPage = decodeHtmlEntities(page)
                // Identify the vendor from the landing page itself first. Shared JavaScript
                // libraries and menu assets can mention unrelated vendors and must not override it.
                val pageFingerprint = (title + " " + decodedPage + " " + server.orEmpty()).lowercase()
                val pageVendor = RouterProfiles.detect(pageFingerprint)
                val assetFingerprint = resourceFingerprint.toString().lowercase()
                // Assets may contain shared vendor libraries (including unrelated brands).
                // Only accept a model-specific fingerprint from assets, never a generic vendor marker.
                val exactAssetProfile = RouterProfiles.all.firstOrNull { profile ->
                    profile.id in setOf("zte-h168n-v35-orange", "zte-h188a", "huawei-hg531") &&
                        profile.fingerprints.any { marker -> assetFingerprint.contains(marker) }
                }
                detectedModel = (pageVendor ?: exactAssetProfile)?.displayName
                message = when (code) {
                    in 200..399 -> "الراوتر يستجيب محليًا (HTTP $code)."
                    401, 403 -> "صفحة الراوتر متاحة وتطلب صلاحية دخول (HTTP $code)."
                    else -> "تم الوصول إلى الجهاز، وردّ بصفحة HTTP ($code)."
                }
                if (!title.isNullOrBlank()) message += " العنوان: $title."
                if (!server.isNullOrBlank()) message += " الخادم: $server."
                message += " لم يتم تسجيل الدخول أو تغيير أي إعداد."
            } catch (e: Exception) {
                message = "تعذر الوصول إلى صفحة الراوتر على $target. تأكد أنك متصل بشبكته وأن عنوان البوابة صحيح."
            }
            runOnUiThread {
                routerStatusText.text = "حالة الراوتر: $message"
                if (detectedModel != null && !modelWasChosenManually) {
                    selectedModel = detectedModel
                    val isVendorOnly = detectedModel.contains("يلزم تأكيد الموديل") ||
                        detectedModel.contains("يلزم تأكيد", true)
                    modelText.text = if (isVendorOnly) {
                        val vendorName = detectedModel.substringBefore(" (")
                        "الشركة المكتشفة: $vendorName — لم يتم تأكيد الموديل الدقيق بعد."
                    } else {
                        "الموديل المكتشف تلقائيًا: $detectedModel"
                    }
                } else if (detectedModel == null && !modelWasChosenManually) {
                    selectedModel = "موديل آخر / سوفت معدل"
                    modelText.text = "لم يتم تأكيد الشركة أو الموديل من صفحة الراوتر؛ لن نخمن نوعه."
                }
            }
        }
    }


    private fun showRouterLoginDialog() {
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(8), dp(18), dp(4))
        }
        val username = EditText(this).apply {
            hint = "اسم المستخدم"
            setSingleLine(true)
            setText("user")
        }
        val password = EditText(this).apply {
            hint = "كلمة مرور إدارة الراوتر"
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
        }
        form.addView(username)
        form.addView(password)
        val dialog = AlertDialog.Builder(this)
            .setTitle("تسجيل الدخول إلى الراوتر")
            .setMessage("أدخل بيانات إدارة الراوتر التي تستخدمها في المتصفح. ستُستخدم لهذه المحاولة فقط ولن يحفظ التطبيق كلمة المرور.")
            .setView(form)
            .setPositiveButton("تسجيل الدخول", null)
            .setNegativeButton("إلغاء", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val user = username.text.toString().trim()
                val pass = password.text.toString()
                if (user.isBlank() || pass.isBlank()) {
                    Toast.makeText(this, "اكتب اسم المستخدم وكلمة المرور", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                dialog.dismiss()
                routerStatusText.text = "جارٍ محاولة تسجيل الدخول محليًا..."
                if (selectedModel.contains("Huawei HG531", true)) {
                    loginToHuaweiRouter(user, pass)
                } else {
                    routerStatusText.text = "تم حفظ بيانات المحاولة محليًا فقط. بروتوكول الدخول لهذا الموديل لم يُعتمد بعد؛ لم تُرسل كلمة المرور ولم يتم تغيير أي إعداد."
                }
            }
        }
        dialog.show()
    }


    private fun diagnoseRouterLoginPage() {
        val host = gateway
        routerStatusText.text = "جارٍ فحص صفحة الدخول دون إرسال بيانات..."
        thread {
            val report = StringBuilder()
            var foundPage = false
            val schemes = listOf("https", "http")
            for (scheme in schemes) {
                try {
                    val pageUrl = URL("$scheme://$host/")
                    val connection = pageUrl.openConnection() as HttpURLConnection
                    connection.connectTimeout = 4500
                    connection.readTimeout = 6000
                    connection.instanceFollowRedirects = true
                    connection.useCaches = false
                    connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                    val code = connection.responseCode
                    val html = (if (code in 200..399) connection.inputStream else connection.errorStream)
                        ?.bufferedReader()?.use { it.readText().take(250000) }.orEmpty()
                    val finalUrl = connection.url
                    val contentType = connection.contentType.orEmpty()
                    connection.disconnect()
                    if (html.isBlank()) {
                        report.append("$scheme:// — HTTP $code، لا يوجد محتوى مقروء.\n")
                        continue
                    }
                    foundPage = true
                    val title = Regex("(?is)<title[^>]*>(.*?)</title>").find(html)
                        ?.groupValues?.getOrNull(1)?.replace(Regex("\\s+"), " ")?.trim()?.take(80) ?: "غير موجود"
                    val formTags = Regex("(?is)<form\\b([^>]*)>").findAll(html).take(5).toList()
                    val formActions = formTags.map { form ->
                        val attrs = form.groupValues[1]
                        val action = Regex("(?i)action\\s*=\\s*['\\\"]([^'\\\"]*)['\\\"]")
                            .find(attrs)?.groupValues?.getOrNull(1) ?: "(بدون action)"
                        val method = Regex("(?i)method\\s*=\\s*['\\\"]([^'\\\"]*)['\\\"]")
                            .find(attrs)?.groupValues?.getOrNull(1) ?: "GET"
                        "$method $action"
                    }
                    val inputFields = Regex("(?is)<input\\b([^>]*)>").findAll(html).take(30).map { match ->
                        val attrs = match.groupValues[1]
                        fun attr(name: String) = Regex("(?i)$name\\s*=\\s*['\\\"]([^'\\\"]*)['\\\"]")
                            .find(attrs)?.groupValues?.getOrNull(1)
                        "type=${attr("type") ?: "text"} name=${attr("name") ?: "(بدون name)"}" +
                            (attr("id")?.let { " id=$it" } ?: "")
                    }.toList()
                    val formEvents = Regex("(?is)<form\\b[^>]*>").findAll(html).mapNotNull { tag ->
                        Regex("(?i)onsubmit\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"]")
                            .find(tag.value)?.groupValues?.get(1)
                    }.take(5).toList()
                    val scripts = Regex("(?is)<script\\b[^>]*src\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"]")
                        .findAll(html).map { it.groupValues[1] }.take(12).toList()
                    val markers = listOf("login.cgi", "challange", "challenge", "Username", "Password", "SessionID")
                        .filter { html.contains(it, true) }
                    report.append("$scheme:// — HTTP $code\n")
                    report.append("العنوان: $title\n")
                    report.append("نوع المحتوى: $contentType\n")
                    report.append("النماذج: ${if (formActions.isEmpty()) "لا يوجد form ظاهر" else formActions.joinToString("، ")}\\n")
                    report.append("حقول النماذج دون قيم: ${if (inputFields.isEmpty()) "لا توجد" else inputFields.joinToString(" | ")}\\n")
                    if (formEvents.isNotEmpty()) report.append("أحداث النموذج: ${formEvents.joinToString(" | ")}\\n")
                    report.append("مؤشرات الصفحة: ${if (markers.isEmpty()) "لم تظهر" else markers.joinToString("، ")}\n")
                    report.append("ملفات JavaScript: ${if (scripts.isEmpty()) "لا توجد ملفات خارجية" else scripts.joinToString("، ")}\n")
                    val inlineScripts = Regex("(?is)<script\\b(?![^>]*src=)[^>]*>(.*?)</script>").findAll(html)
                        .map { it.groupValues[1] }.toList()
                    val interesting = Regex("(?i)login|challange|challenge|username|password|sessionid|csrf|token|sha256|md5|post")
                    val inlineHits = inlineScripts.flatMap { it.lines() }.filter { interesting.containsMatchIn(it) }.distinct().take(18)
                    if (inlineHits.isNotEmpty()) {
                        report.append("مقتطفات من JavaScript داخل الصفحة:\n")
                        inlineHits.forEach { report.append(it.trim().take(220)).append('\n') }
                    }
                    // Search the entire landing page for login-flow call sites rather than
                    // truncating at the first checklogin() helper. Never emit input values or tokens.
                    val loginMarkers = listOf("Frm_Password", "Frm_Username", "LoginId", "webSubmitForm",
                        "CreateNewSubmitForm", "addParameter", "_sessionTmpToken", "sha256", "submitForm")
                    val emittedRanges = mutableListOf<IntRange>()
                    loginMarkers.forEach { marker ->
                        var from = 0
                        var count = 0
                        while (count < 3) {
                            val hit = html.indexOf(marker, from, ignoreCase = true)
                            if (hit < 0) break
                            val left = (hit - 650).coerceAtLeast(0)
                            val right = (hit + 1150).coerceAtMost(html.length)
                            val range = left..right
                            if (emittedRanges.none { it.first <= range.last && range.first <= it.last }) {
                                emittedRanges.add(range)
                                var excerpt = html.substring(left, right)
                                excerpt = excerpt
                                    .replace(Regex("(?is)(_sessionTmpToken\\s*=\\s*['\\\"])[^'\\\"]+(['\\\"])"), "$1[REDACTED]$2")
                                    .replace(Regex("(?is)(<input\\b[^>]*\\bvalue\\s*=\\s*['\\\"])[^'\\\"]*(['\\\"][^>]*>)"), "$1[VALUE REDACTED]$2")
                                    .replace(Regex("(?i)(Frm_Password\\s*[,=:]\\s*['\\\"])[^'\\\"]+"), "$1[REDACTED]")
                                report.append("سياق كود الدخول حول $marker:\\n")
                                report.append(excerpt).append("\\n---\\n")
                            }
                            from = hit + marker.length
                            count++
                        }
                    }
                    if (emittedRanges.isEmpty()) report.append("لم تظهر مواضع كود الدخول المحددة في HTML.\\n")
                    val scriptPaths = (scripts + listOf("/js/util.js", "/lang/footer.res")).distinct().take(5)
                    for (scriptPath in scriptPaths) {
                        try {
                            val scriptUrl = URL(finalUrl, scriptPath)
                            val scriptConn = scriptUrl.openConnection() as HttpURLConnection
                            scriptConn.connectTimeout = 4000
                            scriptConn.readTimeout = 5000
                            scriptConn.instanceFollowRedirects = true
                            scriptConn.useCaches = false
                            scriptConn.setRequestProperty("User-Agent", "WiFiMaster-Diagnostic/0.9")
                            val scriptCode = scriptConn.responseCode
                            val scriptText = (if (scriptCode in 200..399) scriptConn.inputStream else scriptConn.errorStream)
                                ?.bufferedReader()?.use { it.readText().take(100000) }.orEmpty()
                            scriptConn.disconnect()
                            report.append("فحص $scriptPath: HTTP $scriptCode، حجم النص ${scriptText.length}\n")
                            val lines = scriptText.lines()
                            val hits = lines.withIndex().filter { interesting.containsMatchIn(it.value) }.take(24)
                            if (hits.isNotEmpty()) {
                                hits.forEach { hit ->
                                    report.append("L${hit.index + 1}: ${hit.value.trim().take(240)}\n")
                                }
                            } else {
                                report.append("لم تظهر كلمات مرتبطة بتسجيل الدخول في هذا الملف.\n")
                            }
                        } catch (scriptError: Exception) {
                            report.append("تعذر قراءة $scriptPath: ${scriptError.javaClass.simpleName}\n")
                        }
                    }
                    report.append("الرابط النهائي: $finalUrl\n\n")
                    break
                } catch (e: Exception) {
                    report.append("$scheme:// — تعذر الفحص: ${e.javaClass.simpleName}\n")
                }
            }
            if (!foundPage) report.append("لم يتمكن التطبيق من قراءة صفحة الراوتر عبر HTTP أو HTTPS.\n")
            report.append("\nلم يتم إرسال اسم المستخدم أو كلمة المرور، ولم يتم تغيير أي إعداد.")
            runOnUiThread {
                routerStatusText.text = "انتهى تشخيص صفحة الدخول."
                AlertDialog.Builder(this)
                    .setTitle("نتيجة تشخيص الراوتر")
                    .setMessage(report.toString())
                    .setPositiveButton("حسنًا", null)
                    .setNeutralButton("نسخ التقرير") { _, _ ->
                        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                        clipboard.setPrimaryClip(android.content.ClipData.newPlainText("WiFi Master Router Diagnostic", report.toString()))
                        Toast.makeText(this, "تم نسخ التقرير", Toast.LENGTH_SHORT).show()
                    }
                    .show()
            }
        }
    }

    private fun loginToHuaweiRouter(user: String, pass: String) {
        val host = gateway
        thread {
            var outcome = "تعذر قراءة صفحة تسجيل الدخول."
            val previousHandler = CookieHandler.getDefault()
            try {
                routerLoginCookies.cookieStore.removeAll()
                CookieHandler.setDefault(routerLoginCookies)
                val base = "http://$host"
                val entry = (URL("$base/").openConnection() as HttpURLConnection).apply {
                    connectTimeout = 5000
                    readTimeout = 7000
                    instanceFollowRedirects = true
                    useCaches = false
                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                }
                val entryCode = entry.responseCode
                val entryBody = (if (entryCode in 200..399) entry.inputStream else entry.errorStream)
                    ?.bufferedReader()?.use { it.readText().take(300000) }.orEmpty()
                val entryUrl = entry.url
                entry.disconnect()

                if (entryCode !in 200..399 || entryBody.isBlank()) {
                    outcome = "لم نتمكن من قراءة صفحة الراوتر (HTTP $entryCode)."
                } else {
                    val passwordHashHex = java.security.MessageDigest.getInstance("SHA-256")
                        .digest(pass.toByteArray(Charsets.UTF_8))
                        .joinToString("") { "%02x".format(it) }
                    val passwordProof = android.util.Base64.encodeToString(
                        passwordHashHex.toByteArray(Charsets.UTF_8),
                        android.util.Base64.NO_WRAP
                    )
                    // Keep cookies received from the router's initial GET. Add the menu/language
                    // cookies through CookieManager so they do not overwrite the router session cookie.
                    val routerUri = entryUrl.toURI()
                    listOf(
                        HttpCookie("FirstMenu", "Admin_0"),
                        HttpCookie("SecondMenu", "Admin_0_0"),
                        HttpCookie("ThirdMenu", "Admin_0_0_0"),
                        HttpCookie("Language", "en")
                    ).forEach { cookie ->
                        cookie.path = "/"
                        routerLoginCookies.cookieStore.add(routerUri, cookie)
                    }
                    val login = (URL("$base/index/login.cgi").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"
                        connectTimeout = 6000
                        readTimeout = 9000
                        instanceFollowRedirects = false
                        useCaches = false
                        doOutput = true
                        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                        setRequestProperty("Referer", entryUrl.toString())
                        setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                        setRequestProperty("Accept", "*/*")
                    }
                    val csrf = Regex("(?is)(?:var\\s+csrf_token\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"]|name\\s*=\\s*['\\\"]csrf_token['\\\"][^>]*value\\s*=\\s*['\\\"]([^'\\\"]+)['\\\"])")
                        .find(entryBody)?.let { it.groupValues[1].ifBlank { it.groupValues[2] } }
                    val postBody = buildString {
                        append("Username=").append(URLEncoder.encode(user, "UTF-8"))
                        append("&Password=").append(URLEncoder.encode(passwordProof, "UTF-8"))
                        if (!csrf.isNullOrBlank()) append("&csrf_token=").append(URLEncoder.encode(csrf, "UTF-8"))
                    }
                    login.outputStream.use { it.write(postBody.toByteArray(Charsets.UTF_8)) }
                    val loginCode = login.responseCode
                    val loginLocation = login.getHeaderField("Location")
                    val loginBody = (if (loginCode in 200..399) login.inputStream else login.errorStream)
                        ?.bufferedReader()?.use { it.readText().take(100000) }.orEmpty()
                    login.disconnect()

                    // Firmware variants do not all return the same JavaScript pageName marker.
                    // Always verify the authenticated session against protected, read-only pages.
                    val candidatePaths = linkedSetOf<String>()
                    if (!loginLocation.isNullOrBlank()) {
                        try {
                            val redirected = URL(URL("$base/"), loginLocation)
                            if (redirected.host == URL(base).host) candidatePaths.add(redirected.toString())
                        } catch (_: Exception) { }
                    }
                    listOf("/html/content.asp", "/html/index.asp", "/html/index.html", "/index.asp")
                        .forEach { candidatePaths.add("$base$it") }

                    var adminCode = -1
                    var adminUrl = ""
                    var adminBody = ""
                    for (candidate in candidatePaths) {
                        try {
                            val admin = (URL(candidate).openConnection() as HttpURLConnection).apply {
                                requestMethod = "GET"
                                connectTimeout = 6000
                                readTimeout = 9000
                                instanceFollowRedirects = true
                                useCaches = false
                                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                                setRequestProperty("Referer", "$base/")
                            }
                            val code = admin.responseCode
                            val resolvedUrl = admin.url.toString()
                            val body = (if (code in 200..399) admin.inputStream else admin.errorStream)
                                ?.bufferedReader()?.use { it.readText().take(250000) }.orEmpty()
                            admin.disconnect()
                            val isLoginPage = resolvedUrl.contains("login", true) ||
                                body.contains("txt_Username", true) || body.contains("txt_Password", true) ||
                                body.contains("login.cgi", true)
                            val hasAdminClues = Regex("(?i)content\\.asp|wlan|wireless|device|status|menu|frameset|iframe|maintenance|system")
                                .containsMatchIn(body)
                            if (code in 200..299 && body.isNotBlank() && !isLoginPage && hasAdminClues) {
                                adminCode = code
                                adminUrl = resolvedUrl
                                adminBody = body
                                break
                            }
                        } catch (_: Exception) { }
                    }
                    val adminTitle = Regex("(?is)<title[^>]*>(.*?)</title>")
                        .find(adminBody)?.groupValues?.getOrNull(1)
                        ?.replace(Regex("\\s+"), " ")?.trim()?.take(80)
                    if (adminCode in 200..299 && adminBody.isNotBlank()) {
                            routerSessionBase = base
                            // Huawei pages may be framesets or JS-driven menus rather than normal anchors.
                            // Collect same-router href/src targets and fetch only read-only page/script resources.
                            val resourceTargets = Regex("""(?is)(?:href|src)\s*=\s*['"]([^'"]+)['"]""")
                                .findAll(adminBody)
                                .map { it.groupValues[1].trim() }
                                .filter { it.isNotBlank() && !it.startsWith("#") &&
                                    !it.startsWith("javascript:", true) && !it.startsWith("data:", true) }
                                .distinct()
                                .filter { target ->
                                    Regex("(?i)status|device|system|info|wlan|wireless|version|about|content|menu|frame|main|home|\\.js(?:\\?|$)")
                                        .containsMatchIn(target)
                                }.take(18).toList()
                            val infoPages = StringBuilder(adminBody)
                            var fetchedResources = 0
                            resourceTargets.forEach { target ->
                                try {
                                    val infoUrl = URL(URL("$base/"), target)
                                    if (infoUrl.host != URL(base).host) return@forEach
                                    val infoConn = (infoUrl.openConnection() as HttpURLConnection).apply {
                                        requestMethod = "GET"
                                        connectTimeout = 3500
                                        readTimeout = 5000
                                        instanceFollowRedirects = true
                                        useCaches = false
                                        setRequestProperty("Referer", "$base/html/content.asp")
                                        setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                                    }
                                    if (infoConn.responseCode in 200..299) {
                                        infoPages.append('\n').append(
                                            infoConn.inputStream.bufferedReader().use { it.readText().take(100000) }
                                        )
                                        fetchedResources++
                                    }
                                    infoConn.disconnect()
                                } catch (_: Exception) { }
                            }
                            val infoText = infoPages.toString()
                            val modelMatch = Regex("(?i)\\bHG\\s*[-_]?(531|560|532|630|633)\\b").find(infoText)
                            val modelFromAdmin = modelMatch?.value?.replace(Regex("\\s+"), " ")
                            if (!modelFromAdmin.isNullOrBlank()) {
                                selectedModel = if (modelFromAdmin.contains("531")) "Huawei HG531 V1" else "Huawei $modelFromAdmin"
                                modelWasChosenManually = false
                            }
                            val firmwareMatch = Regex("(?i)(?:software|firmware|hardware|product)\\s*(?:version|name|model)?\\s*[:=]\\s*([A-Za-z0-9._-]{3,50})").find(infoText)
                            val firmwareInfo = firmwareMatch?.groupValues?.getOrNull(1)
                            outcome = "تم التحقق من فتح صفحة الإدارة بنجاح (HTTP $adminCode)." +
                                (adminTitle?.let { " عنوان الصفحة: $it." } ?: "") +
                                (modelFromAdmin?.let { " الموديل المكتشف: $it." } ?: " لم يظهر اسم الموديل في صفحات المعلومات المقروءة.") +
                                (firmwareInfo?.let { " إصدار/معرّف محتمل: $it." } ?: "") +
                                " تم فحص ${fetchedResources} من ${resourceTargets.size} موارد معلومات/إطارات/JavaScript للقراءة فقط."
                        } else {
                            outcome = "استجابة تسجيل الدخول بدت ناجحة، لكن تعذر إثبات فتح صفحة الإدارة. HTTP $adminCode، الرابط: $adminUrl."
                        }
                    } else {
                        val responseHint = when {
                            loginBody.contains("pageName = '/'", true) -> "الراوتر أعاد مؤشر رفض الدخول."
                            loginCode in 400..499 -> "الراوتر رفض الطلب أو بيانات الدخول."
                            else -> "لم نستطع إثبات فتح صفحة الإدارة بعد طلب الدخول."
                        }
                        outcome = "$responseHint HTTP $loginCode. لم يتم اعتبار الدخول ناجحًا."
                    }
                }
            } catch (e: Exception) {
                outcome = "تعذر إكمال تسجيل الدخول (" + e.javaClass.simpleName + ")."
            } finally {
                CookieHandler.setDefault(previousHandler)
            }
            runOnUiThread {
                routerStatusText.text = "حالة الراوتر: $outcome"
                if (!modelWasChosenManually && selectedModel.startsWith("Huawei HG")) {
                    modelText.text = "الموديل: $selectedModel"
                }
            }
        }
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(14))
            setBackgroundColor(panel)
            val p = LinearLayout.LayoutParams(-1, -2)
            p.topMargin = dp(14)
            layoutParams = p
        }
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, dp(5), 0, dp(5))
        }
    }

    private fun button(value: String): Button {
        return Button(this).apply {
            text = value
            isAllCaps = false
            setTextColor(navy)
            setBackgroundColor(cyan)
            setOnTouchListener { view, event ->
                if (event.action == MotionEvent.ACTION_DOWN) {
                    if (prefs.getBoolean("vibration", true)) view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    if (prefs.getBoolean("sounds", true)) playTone(ToneGenerator.TONE_PROP_BEEP)
                }
                false
            }
            val p = LinearLayout.LayoutParams(-1, -2)
            p.topMargin = dp(9)
            layoutParams = p
        }
    }

    private fun refreshNetwork() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true

        connectionText.text = if (isWifi) {
            "حالة الاتصال: متصل بشبكة Wi-Fi"
        } else {
            "حالة الاتصال: لا يوجد اتصال Wi-Fi"
        }

        val detected = try {
            val lp = if (network != null) cm.getLinkProperties(network) else null
            lp?.routes?.firstOrNull { it.isDefaultRoute && it.gateway != null }?.gateway?.hostAddress
        } catch (_: Exception) { null }

        if (!detected.isNullOrBlank()) {
            gateway = detected
            prefs.edit().putString("router_ip", detected).apply()
        } else if (gateway.isBlank()) {
            gateway = prefs.getString("router_ip", "192.168.1.1") ?: "192.168.1.1"
        }
        gatewayText.text = "عنوان الراوتر: $gateway"
    }

    private fun discoverRouter() {
        refreshNetwork()
        if (connectionText.text.toString().contains("لا يوجد اتصال Wi-Fi")) {
            routerStatusText.text = "حالة الراوتر: اتصل بشبكة Wi-Fi الخاصة بالراوتر أولًا."
            return
        }
        routerStatusText.text = "جارٍ اكتشاف الراوتر والموديل..."
        testRouterConnection()
    }

    private fun runSpeedTest() {
        speedText.text = "جارٍ القياس..."
        thread {
            try {
                val conn = URL("https://speed.cloudflare.com/__down?bytes=5000000")
                    .openConnection() as HttpURLConnection
                conn.connectTimeout = 12000
                conn.readTimeout = 25000
                val start = System.nanoTime()
                var bytes = 0L
                conn.inputStream.use { input ->
                    val buffer = ByteArray(8192)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        bytes += n
                    }
                }
                val seconds = (System.nanoTime() - start) / 1_000_000_000.0
                conn.disconnect()
                val mbps = bytes * 8.0 / 1_000_000.0 / seconds
                runOnUiThread {
                    speedText.text = String.format("%.2f Mbps (تقديري)", mbps)
                }
            } catch (_: Exception) {
                runOnUiThread {
                    speedText.text = "تعذر إجراء الاختبار. تحقق من الإنترنت."
                }
            }
        }
    }

    private fun playTone(tone: Int) {
        if (!prefs.getBoolean("sounds", true)) return
        try {
            if (toneGenerator == null) toneGenerator = ToneGenerator(AudioManager.STREAM_MUSIC, 55)
            toneGenerator?.startTone(tone, 110)
        } catch (_: Exception) { }
    }

    override fun onDestroy() {
        toneGenerator?.release()
        toneGenerator = null
        super.onDestroy()
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()
}
