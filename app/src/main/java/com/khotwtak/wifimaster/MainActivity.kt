package com.khotwtak.wifimaster

import android.app.Activity
import android.os.Bundle
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.graphics.Color
import android.view.Gravity
import android.widget.*
import java.net.HttpURLConnection
import java.net.URL
import kotlin.concurrent.thread

class MainActivity : Activity() {
    private val navy = Color.rgb(13, 31, 51)
    private val panel = Color.rgb(25, 53, 79)
    private val cyan = Color.rgb(45, 198, 210)
    private val pale = Color.rgb(195, 214, 229)
    private lateinit var gatewayText: TextView
    private lateinit var connectionText: TextView
    private lateinit var speedText: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        render()
        refreshNetwork()
    }

    private fun render() {
        val scroll = ScrollView(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(24), dp(18), dp(20))
            setBackgroundColor(navy)
        }
        scroll.addView(root)

        root.addView(text("WiFi Master", 28f, Color.WHITE, true))
        root.addView(text("إدارة شبكتك بذكاء", 14f, pale))
        root.addView(card().apply {
            addView(text("لوحة الشبكة", 18f, Color.WHITE, true))
            connectionText = text("جارٍ فحص الاتصال...", 15f, cyan)
            addView(connectionText)
            gatewayText = text("عنوان الراوتر: —", 15f, Color.WHITE)
            addView(gatewayText)
        })

        root.addView(card().apply {
            addView(text("أدوات الشبكة", 18f, Color.WHITE, true))
            addView(button("فتح صفحة إدارة الراوتر").apply {
                setOnClickListener { openRouterAdmin() }
            })
            addView(text("تغيير اسم الشبكة وكلمة المرور وحظر الأجهزة يعتمد على توافق موديل الراوتر ونسخة البرنامج الثابت.", 12f, pale))
        })

        root.addView(card().apply {
            addView(text("اختبار سرعة الإنترنت", 18f, Color.WHITE, true))
            speedText = text("لم يتم إجراء اختبار بعد", 18f, Color.WHITE, true)
            addView(speedText)
            addView(button("قياس سرعة التحميل").apply { setOnClickListener { runSpeedTest() } })
        })

        root.addView(button("تحديث معلومات الشبكة").apply { setOnClickListener { refreshNetwork() } })

        root.addView(card().apply {
            addView(text("حول التطبيق", 17f, Color.WHITE, true))
            addView(text("WiFi Master • الإصدار التجريبي 0.1.0", 12f, pale))
            addView(text("صنع بواسطة طارق أبو عبادي", 16f, cyan, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(12), 0, dp(4))
            })
            addView(text("Made by Tarek Apo Abady", 12f, pale).apply { gravity = Gravity.CENTER })
        })

        setContentView(scroll)
    }

    private fun card() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(15), dp(14), dp(15), dp(14))
        setBackgroundColor(panel)
        val p = LinearLayout.LayoutParams(-1, -2)
        p.topMargin = dp(14)
        layoutParams = p
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, dp(5), 0, dp(5))
        }

    private fun button(value: String) = Button(this).apply {
        text = value
        isAllCaps = false
        setTextColor(navy)
        setBackgroundColor(cyan)
        val p = LinearLayout.LayoutParams(-1, -2)
        p.topMargin = dp(9)
        layoutParams = p
    }

    private fun refreshNetwork() {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork
        val caps = network?.let { cm.getNetworkCapabilities(it) }
        val isWifi = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        connectionText.text = if (isWifi) "حالة الاتصال: متصل بشبكة Wi-Fi" else "حالة الاتصال: لا يوجد اتصال Wi-Fi"
        val gateway = try {
            val process = Runtime.getRuntime().exec("ip route")
            process.inputStream.bufferedReader().readText()
                .lineSequence().firstOrNull { it.startsWith("default") }
                ?.split(" ")?.getOrNull(2) ?: "غير متاح"
        } catch (_: Exception) { "غير متاح" }
        gatewayText.text = "عنوان الراوتر: $gateway"
        gatewayText.tag = gateway
    }

    private fun openRouterAdmin() {
        val gateway = gatewayText.tag as? String ?: "غير متاح"
        if (gateway == "غير متاح") {
            Toast.makeText(this, "تعذر اكتشاف عنوان الراوتر. تأكد من الاتصال بشبكة Wi-Fi.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://$gateway")))
        } catch (_: Exception) {
            Toast.makeText(this, "تعذر فتح صفحة الراوتر", Toast.LENGTH_SHORT).show()
        }
    }

    private fun runSpeedTest() {
        speedText.text = "جارٍ القياس..."
        thread {
            try {
                val conn = (URL("https://speed.cloudflare.com/__down?bytes=5000000").openConnection() as HttpURLConnection)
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
                runOnUiThread { speedText.text = String.format("%.2f Mbps (تقديري)", mbps) }
            } catch (_: Exception) {
                runOnUiThread { speedText.text = "تعذر إجراء الاختبار. تحقق من الإنترنت." }
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
