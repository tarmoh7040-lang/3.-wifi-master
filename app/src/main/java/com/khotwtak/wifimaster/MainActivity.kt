
package com.khotwtak.wifimaster

import android.app.Activity
import android.app.AlertDialog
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
    private lateinit var modelText: TextView

    private var gateway = "غير متاح"
    private var selectedModel = "لم يتم تحديد الموديل"

    private val routerModels = arrayOf(
        "Huawei HG560 V1",
        "Huawei HG531",
        "Huawei HG532",
        "Huawei HG8245",
        "Huawei HG8545",
        "Huawei EG8145",
        "Huawei B311",
        "Huawei B315",
        "Huawei B535",
        "Huawei WS Series",
        "ZTE F660",
        "ZTE F670",
        "ZTE F680",
        "ZTE H108N",
        "ZTE H108L",
        "ZTE H198A",
        "ZTE ZXHN Series",
        "موديل آخر / سوفت معدل"
    )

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

        root.addView(text("WiFi Master", 29f, Color.WHITE, true))
        root.addView(text("إدارة شبكتك بذكاء", 15f, pale))

        root.addView(card().apply {
            addView(text("لوحة الشبكة", 20f, Color.WHITE, true))

            connectionText = text(
                "جارٍ فحص الاتصال...", 15f, cyan
            )
            addView(connectionText)

            gatewayText = text(
                "عنوان الراوتر: —", 15f, Color.WHITE
            )
            addView(gatewayText)

            addView(button("اكتشاف الراوتر من جديد").apply {
                setOnClickListener { refreshNetwork() }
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
                "يدعم التطبيق إعداد ملفات توافق لموديلات Huawei وZTE وإصدارات السوفت المختلفة.",
                13f, pale
            ))
        })

        root.addView(card().apply {
            addView(text("أدوات الشبكة", 20f, Color.WHITE, true))

            addView(button("فتح صفحة إدارة الراوتر").apply {
                setOnClickListener { openRouterAdmin() }
            })

            addView(text(
                "تغيير كلمة المرور وحظر الأجهزة وإعادة التشغيل ستُتاح حسب توافق موديل الراوتر والبرنامج الثابت.",
                13f, pale
            ))
        })

        root.addView(card().apply {
            addView(text("اختبار سرعة الإنترنت", 20f, Color.WHITE, true))

            speedText = text(
                "لم يتم إجراء اختبار بعد", 18f, Color.WHITE, true
            )
            addView(speedText)

            addView(button("قياس سرعة التحميل").apply {
                setOnClickListener { runSpeedTest() }
            })
        })

        root.addView(card().apply {
            addView(text("حول التطبيق", 19f, Color.WHITE, true))

            addView(text(
                "WiFi Master • الإصدار 0.2.0", 13f, pale
            ))

            addView(text(
                "صنع بواسطة طارق أبو عبادي",
                17f, cyan, true
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(14), 0, dp(5))
            })

            addView(text(
                "Made by Tarek Apo Abady", 13f, pale
            ).apply {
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
                modelText.text = selectedModel

                Toast.makeText(
                    this,
                    "تم اختيار $selectedModel",
                    Toast.LENGTH_SHORT
                ).show()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }

    private fun enterGatewayManually() {
        val input = EditText(this).apply {
            hint = "مثال: 192.168.1.1"
            setSingleLine(true)
            setPadding(dp(12), dp(12), dp(12), dp(12))

            if (gateway != "غير متاح") {
                setText(gateway)
            }
        }

        AlertDialog.Builder(this)
            .setTitle("عنوان الراوتر")
            .setView(input)
            .setPositiveButton("حفظ") { _, _ ->
                val value = input.text.toString().trim()

                val valid = value.matches(
                    Regex(
                        "^(?:(?:25[0-5]|2[0-4][0-9]|1?[0-9]?[0-9])\\.){3}(?:25[0-5]|2[0-4][0-9]|1?[0-9]?[0-9])$"
                    )
                )

                if (valid) {
                    gateway = value
                    gatewayText.text = "عنوان الراوتر: $gateway"
                } else {
                    Toast.makeText(
                        this,
                        "اكتب عنوان IPv4 صحيحًا",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
            .setNegativeButton("إلغاء", null)
            .show()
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

    private fun text(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)

            if (bold) {
                setTypeface(
                    null,
                    android.graphics.Typeface.BOLD
                )
            }

            setPadding(0, dp(5), 0, dp(5))
        }
    }

    private fun button(value: String): Button {
        return Button(this).apply {
            text = value
            isAllCaps = false
            setTextColor(navy)
            setBackgroundColor(cyan)

            val p = LinearLayout.LayoutParams(-1, -2)
            p.topMargin = dp(9)
            layoutParams = p
        }
    }

    private fun refreshNetwork() {
        val cm = getSystemService(
            Context.CONNECTIVITY_SERVICE
        ) as ConnectivityManager

        val network = cm.activeNetwork
        val caps = network?.let {
            cm.getNetworkCapabilities(it)
        }

        val isWifi = caps?.hasTransport(
            NetworkCapabilities.TRANSPORT_WIFI
        ) == true

        connectionText.text = if (isWifi) {
            "حالة الاتصال: متصل بشبكة Wi-Fi"
        } else {
            "حالة الاتصال: لا يوجد اتصال Wi-Fi"
        }

        val detected = try {
            val process = Runtime.getRuntime().exec("ip route")

            process.inputStream.bufferedReader().readText()
                .lineSequence()
                .firstOrNull { it.startsWith("default") }
                ?.split(Regex("\\s+"))
                ?.getOrNull(2) ?: "غير متاح"

        } catch (_: Exception) {
            "غير متاح"
        }

        if (detected != "غير متاح") {
            gateway = detected
        }

        gatewayText.text = "عنوان الراوتر: $gateway"
    }

    private fun openRouterAdmin() {
        if (gateway == "غير متاح") {
            Toast.makeText(
                this,
                "تعذر اكتشاف عنوان الراوتر. أدخله يدويًا.",
                Toast.LENGTH_LONG
            ).show()
            return
        }

        try {
            startActivity(
                Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("http://$gateway")
                )
            )
        } catch (_: Exception) {
            Toast.makeText(
                this,
                "تعذر فتح صفحة الراوتر",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun runSpeedTest() {
        speedText.text = "جارٍ القياس..."

        thread {
            try {
                val conn = URL(
                    "https://speed.cloudflare.com/__down?bytes=5000000"
                ).openConnection() as HttpURLConnection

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

                val seconds =
                    (System.nanoTime() - start) / 1_000_000_000.0

                conn.disconnect()

                val mbps =
                    bytes * 8.0 / 1_000_000.0 / seconds

                runOnUiThread {
                    speedText.text =
                        String.format("%.2f Mbps (تقديري)", mbps)
                }

            } catch (_: Exception) {
                runOnUiThread {
                    speedText.text =
                        "تعذر إجراء الاختبار. تحقق من الإنترنت."
                }
            }
        }
    }

    private fun dp(v: Int): Int {
        return (v * resources.displayMetrics.density).toInt()
    }
}
