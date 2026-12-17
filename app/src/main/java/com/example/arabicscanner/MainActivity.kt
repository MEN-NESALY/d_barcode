package com.example.arabicscanner

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.*
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

class MainActivity : AppCompatActivity() {
    private lateinit var barcodeInput: EditText
    private lateinit var qtyInput: EditText
    private lateinit var listView: LinearLayout
    private val items = mutableListOf<Pair<String, Int>>()
    private val executor = Executors.newSingleThreadExecutor()
    private val client = OkHttpClient()

    // ⚠️ استبدل هذا بعنوان Firebase الخاص بك، بدون / في النهاية
    private val backendUrl = "https://arabdevice-default-rtdb.europe-west1.firebasedatabase.app"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        barcodeInput = EditText(this).apply { hint = "الباركود" }
        qtyInput = EditText(this).apply { hint = "الكمية"; setText("1") }
        listView = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        layout.addView(barcodeInput)
        layout.addView(qtyInput)
        layout.addView(Button(this).apply {
            text = "+ إضافة منتج"
            setOnClickListener { addItem() }
        })
        layout.addView(Button(this).apply {
            text = "📷 مسح بالكاميرا"
            setOnClickListener { requestCameraAndScan() }
        })
        layout.addView(listView)
        layout.addView(Button(this).apply {
            text = "إنهاء - إنشاء المفتاح"
            setOnClickListener { finishAndUpload() }
        })

        setContentView(layout)
    }

    private fun addItem() {
        val code = barcodeInput.text.toString().trim()
        val qty = qtyInput.text.toString().toIntOrNull() ?: 1
        if (code.isEmpty()) return
        val existing = items.indexOfFirst { it.first == code }
        if (existing >= 0) {
            items[existing] = code to (items[existing].second + qty)
        } else {
            items.add(code to qty)
        }
        barcodeInput.setText("")
        qtyInput.setText("1")
        renderList()
    }

    private fun renderList() {
        listView.removeAllViews()
        items.forEach { (code, qty) ->
            listView.addView(TextView(this).apply { text = "$code  ×  $qty" })
        }
    }

    private fun requestCameraAndScan() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA)
            != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.CAMERA), 100)
        } else {
            startCameraScan()
        }
    }

    private fun startCameraScan() {
        // استخدم CameraX + ML Kit لمسح الباركود
        // للحصول على التنفيذ الكامل، راجع نموذج CameraX-MLKit الرسمي
        Toast.makeText(this, "جاهز للمسح", Toast.LENGTH_SHORT).show()
    }

    private fun finishAndUpload() {
        if (items.isEmpty()) return
        val key = (100000..999999).random().toString()
        val session = JSONObject().apply {
            put("key", key)
            put("date", java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault()).format(java.util.Date()))
            put("items", JSONArray().apply {
                items.forEach { (code, qty) ->
                    put(JSONObject().apply {
                        put("barcode", code)
                        put("qty", qty)
                    })
                }
            })
        }

        val url = "$backendUrl/sessions/$key.json"
        val body = session.toString().toRequestBody("application/json".toMediaType())
        val request = Request.Builder().url(url).put(body).build()

        executor.execute {
            try {
                val response = client.newCall(request).execute()
                runOnUiThread {
                    if (response.isSuccessful) {
                        Toast.makeText(this, "✅ تم الإرسال، المفتاح: $key", Toast.LENGTH_LONG).show()
                        items.clear()
                        renderList()
                    } else {
                        Toast.makeText(this, "❌ فشل: ${response.code}", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                runOnUiThread {
                    Toast.makeText(this, "❌ خطأ في الشبكة: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}