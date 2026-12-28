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
        "ZTE H168N",
        "ZTE H188A",
        "ZTE H108N / H108L",
        "ZTE F660 / F670 / F680",
        "TP-Link Archer / DSL",
        "Nokia Fiber / GPON",
        "D-Link DSL",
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
            addView(text("WiFi Master • الإصدار 0.9.0", 13f, pale))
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
                        ?.bufferedReader()?.use { it.readText().take(5000) }.orEmpty()
                } catch (_: Exception) { "" }
                conn.disconnect()

                val title = Regex("(?is)<title[^>]*>(.*?)</title>")
                    .find(page)?.groupValues?.getOrNull(1)
                    ?.replace(Regex("\\s+"), " ")?.trim()?.take(70)

                val fingerprint = (title.orEmpty() + " " + page + " " + server.orEmpty()).lowercase()
                detectedModel = when {
                    fingerprint.contains("hg531") -> "Huawei HG531 V1"
                    fingerprint.contains("hg560") -> "Huawei HG560 V1"
                    fingerprint.contains("hg532") -> "Huawei HG532"
                    fingerprint.contains("huawei") -> "Huawei (يلزم تأكيد الموديل)"
                    fingerprint.contains("zte") || fingerprint.contains("zxhn") -> "ZTE (يلزم تأكيد الموديل)"
                    fingerprint.contains("tp-link") || fingerprint.contains("tplink") -> "TP-Link (يلزم تأكيد الموديل)"
                    fingerprint.contains("d-link") || fingerprint.contains("dlink") -> "D-Link (يلزم تأكيد الموديل)"
                    fingerprint.contains("nokia") -> "Nokia (يلزم تأكيد الموديل)"
                    else -> null
                }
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
                    modelText.text = "الموديل المكتشف: $detectedModel"
                } else if (detectedModel == null && !modelWasChosenManually) {
                    modelText.text = "لم يتم التعرف تلقائيًا على الموديل؛ اختره يدويًا."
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
            .setTitle("تسجيل الدخول إلى Huawei HG531 V1")
            .setMessage("أدخل بيانات إدارة الراوتر التي تستخدمها في المتصفح. لن يحفظ التطبيق كلمة المرور.")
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
                loginToHuaweiRouter(user, pass)
            }
        }
        dialog.show()
    }


    private fun loginToHuaweiRouter(user: String, pass: String) {
        val host = gateway
        thread {
            var outcome = "تعذر قراءة صفحة تسجيل الدخول."
            val previousHandler = CookieHandler.getDefault()
            try {
                val schemes = listOf("https://$host", "http://$host")
                var authenticated = false
                for (base in schemes) {
                    try {
                        routerLoginCookies.cookieStore.removeAll()
                        CookieHandler.setDefault(routerLoginCookies)
                        val entryPaths = listOf("/html/index.html", "/html/index.asp", "/")
                        var loginHtml = ""
                        var entryUrl: URL? = null
                        for (path in entryPaths) {
                            val conn = (URL(base + path).openConnection() as HttpURLConnection).apply {
                                connectTimeout = 5000
                                readTimeout = 7000
                                instanceFollowRedirects = true
                                useCaches = false
                                setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                            }
                            val code = conn.responseCode
                            val body = (if (code in 200..399) conn.inputStream else conn.errorStream)
                                ?.bufferedReader()?.use { it.readText().take(400000) }.orEmpty()
                            val finalUrl = conn.url
                            conn.disconnect()
                            if (body.isNotBlank()) {
                                loginHtml = body
                                entryUrl = finalUrl
                                if (body.contains("login", true) || body.contains("challange", true) ||
                                    body.contains("Username", true) || body.contains("Password", true)) break
                            }
                        }
                        if (entryUrl == null || loginHtml.isBlank()) {
                            outcome = "تعذر تحميل صفحة الدخول عبر $base."
                            continue
                        }
                        routerLoginCookies.cookieStore.add(entryUrl.toURI(), java.net.HttpCookie("Language", "en"))
                        val challengePattern = Regex("(?is)(?:challange|challenge)\\s*[:=]\\s*['\"]([A-Za-z0-9+/=_-]{6,160})['\"]")
                        var challenge = challengePattern.find(loginHtml)?.groupValues?.get(1)
                        if (challenge.isNullOrBlank()) {
                            val challengePaths = listOf("/index/login.cgi", "/index/login.cgi?challange")
                            for (path in challengePaths) {
                                val challengeConn = (URL(base + path).openConnection() as HttpURLConnection).apply {
                                    connectTimeout = 5000
                                    readTimeout = 6000
                                    instanceFollowRedirects = true
                                    useCaches = false
                                    setRequestProperty("Referer", entryUrl.toString())
                                    setRequestProperty("X-Requested-With", "XMLHttpRequest")
                                    setRequestProperty("Accept", "*/*")
                                    setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                                }
                                val response = try {
                                    (if (challengeConn.responseCode in 200..399) challengeConn.inputStream else challengeConn.errorStream)
                                        ?.bufferedReader()?.use { it.readText().take(20000) }.orEmpty()
                                } catch (_: Exception) { "" }
                                challengeConn.disconnect()
                                challenge = challengePattern.find(response)?.groupValues?.get(1)
                                if (!challenge.isNullOrBlank()) break
                            }
                        }
                        if (challenge.isNullOrBlank()) {
                            outcome = "تم تحميل صفحة Huawei عبر $base، لكن لم نعثر على قيمة التحدي. لم نرسل كلمة المرور."
                            continue
                        }
                        val firstHashHex = java.security.MessageDigest.getInstance("SHA-256")
                            .digest(pass.toByteArray(Charsets.UTF_8))
                            .joinToString("") { "%02x".format(it) }
                        val firstHashBase64 = android.util.Base64.encodeToString(
                            firstHashHex.toByteArray(Charsets.UTF_8), android.util.Base64.NO_WRAP
                        )
                        val passwordProof = java.security.MessageDigest.getInstance("SHA-256")
                            .digest((firstHashBase64 + challenge).toByteArray(Charsets.UTF_8))
                            .joinToString("") { "%02x".format(it) }
                        val postBody = "Username=" + URLEncoder.encode(user, "UTF-8") +
                            "&Password=" + URLEncoder.encode(passwordProof, "UTF-8") +
                            "&challange=" + URLEncoder.encode(challenge, "UTF-8")
                        val loginConn = (URL(base + "/index/login.cgi").openConnection() as HttpURLConnection).apply {
                            requestMethod = "POST"
                            connectTimeout = 6000
                            readTimeout = 9000
                            instanceFollowRedirects = false
                            useCaches = false
                            doOutput = true
                            setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 12) AppleWebKit/537.36 Chrome/120 Mobile Safari/537.36")
                            setRequestProperty("Origin", base)
                            setRequestProperty("Referer", entryUrl.toString())
                            setRequestProperty("X-Requested-With", "XMLHttpRequest")
                            setRequestProperty("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                            setRequestProperty("Accept", "*/*")
                        }
                        loginConn.outputStream.use { it.write(postBody.toByteArray(Charsets.UTF_8)) }
                        val loginCode = loginConn.responseCode
                        val loginResponse = (if (loginCode in 200..399) loginConn.inputStream else loginConn.errorStream)
                            ?.bufferedReader()?.use { it.readText().take(30000) }.orEmpty()
                        loginConn.disconnect()
                        val sessionCookie = routerLoginCookies.cookieStore.cookies.any {
                            it.name.contains("SessionID", true) || it.name.contains("Session", true)
                        }
                        val responseSignalsSuccess = loginResponse.contains("success", true) ||
                            loginResponse.contains("ok", true) ||
                            loginResponse.contains("Login success", true)
                        if (loginCode in 200..399 && (sessionCookie || responseSignalsSuccess)) {
                            routerSessionBase = base
                            outcome = "استجاب الراوتر لطلب المصادقة عبر $base. جارٍ التحقق من جلسة الإدارة."
                            authenticated = true
                            break
                        } else {
                            outcome = "تم إرسال طلب المصادقة بتحدي Huawei، لكن الرد لم يؤكد نجاح الدخول. قد يختلف تنسيق التحدي في هذا السوفت."
                        }
                    } catch (e: javax.net.ssl.SSLException) {
                        outcome = "تعذر الاتصال الآمن عبر $base؛ سنجرب HTTP المحلي."
                    } catch (e: Exception) {
                        outcome = "تعذر إكمال المصادقة عبر $base (\${e.javaClass.simpleName})."
                    }
                }
                if (!authenticated && outcome.isBlank()) outcome = "لم ينجح تسجيل الدخول."
            } finally {
                CookieHandler.setDefault(previousHandler)
            }
            runOnUiThread { routerStatusText.text = "حالة الراوتر: $outcome" }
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
