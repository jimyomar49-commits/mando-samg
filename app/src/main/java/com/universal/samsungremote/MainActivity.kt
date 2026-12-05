package com.universal.samsungremote

import android.graphics.Color
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    private lateinit var client: SamsungTvClient
    private lateinit var ir: IrController
    private lateinit var ipInput: EditText
    private lateinit var status: TextView
    private lateinit var irSwitch: Switch

    private val prefs by lazy { getSharedPreferences("samsung_remote", MODE_PRIVATE) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ir = IrController(this)
        client = SamsungTvClient(this) { msg, ok ->
            runOnUiThread {
                status.text = msg
                status.setTextColor(if (ok) Color.rgb(46, 160, 67) else Color.GRAY)
            }
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(14), dp(14), dp(24))
        }

        // ---- Conexión ----
        ipInput = EditText(this).apply {
            hint = "IP de la TV (ej. 192.168.1.50)"
            inputType = InputType.TYPE_CLASS_PHONE
            setText(prefs.getString("last_ip", ""))
            setSingleLine()
        }
        root.addView(ipInput, matchWrap())

        val connRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        connRow.addView(button("Buscar TV") { discover() }, weighted())
        connRow.addView(button("Conectar") { connect() }, weighted())
        root.addView(connRow, matchWrap())

        status = TextView(this).apply {
            text = "Sin conexión"
            setTextColor(Color.GRAY)
            setPadding(dp(4), dp(6), dp(4), dp(6))
        }
        root.addView(status, matchWrap())

        irSwitch = Switch(this).apply {
            text = if (ir.available) "Usar infrarrojo (IR)" else "Infrarrojo no disponible en este móvil"
            isEnabled = ir.available
            setPadding(dp(4), dp(4), dp(4), dp(8))
        }
        root.addView(irSwitch, matchWrap())

        // ---- Mando ----
        root.addView(row("⏻" to "KEY_POWER", "Fuente" to "KEY_SOURCE", "Silencio" to "KEY_MUTE"))
        root.addView(row("Home" to "KEY_HOME", "Menú" to "KEY_MENU", "Guía" to "KEY_GUIDE"))
        root.addView(row("" to "", "▲" to "KEY_UP", "" to ""))
        root.addView(row("◀" to "KEY_LEFT", "OK" to "KEY_ENTER", "▶" to "KEY_RIGHT"))
        root.addView(row("" to "", "▼" to "KEY_DOWN", "" to ""))
        root.addView(row("Atrás" to "KEY_RETURN", "Info" to "KEY_INFO", "Salir" to "KEY_EXIT"))

        root.addView(label("Volumen y canales"))
        root.addView(row("Vol +" to "KEY_VOLUP", "Canal +" to "KEY_CHUP"))
        root.addView(row("Vol −" to "KEY_VOLDOWN", "Canal −" to "KEY_CHDOWN"))

        root.addView(label("Números"))
        root.addView(row("1" to "KEY_1", "2" to "KEY_2", "3" to "KEY_3"))
        root.addView(row("4" to "KEY_4", "5" to "KEY_5", "6" to "KEY_6"))
        root.addView(row("7" to "KEY_7", "8" to "KEY_8", "9" to "KEY_9"))
        root.addView(row("Tools" to "KEY_TOOLS", "0" to "KEY_0", "" to ""))

        root.addView(label("Multimedia"))
        root.addView(row("⏪" to "KEY_REWIND", "▶" to "KEY_PLAY", "⏸" to "KEY_PAUSE", "⏩" to "KEY_FF"))
        root.addView(row("⏹" to "KEY_STOP"))

        root.addView(label("Colores"))
        val colors = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(
            "KEY_RED" to Color.rgb(211, 47, 47), "KEY_GREEN" to Color.rgb(56, 142, 60),
            "KEY_YELLOW" to Color.rgb(249, 168, 37), "KEY_CYAN" to Color.rgb(25, 118, 210)
        ).forEach { (key, color) ->
            val b = button(" ") { press(key) }
            b.setBackgroundColor(color)
            colors.addView(b, weighted())
        }
        root.addView(colors, matchWrap())

        setContentView(ScrollView(this).apply { addView(root) })

        // Reconectar automáticamente a la última TV
        val last = prefs.getString("last_ip", "").orEmpty()
        if (last.isNotEmpty()) client.connect(last)
    }

    override fun onDestroy() {
        client.disconnect()
        super.onDestroy()
    }

    // ---------- Acciones ----------
    private fun connect() {
        val ip = ipInput.text.toString().trim()
        if (ip.isEmpty()) {
            toast("Escribe la IP de la TV o usa «Buscar TV»")
            return
        }
        prefs.edit().putString("last_ip", ip).apply()
        client.connect(ip)
    }

    private fun discover() {
        status.text = "Buscando TVs Samsung…"
        TvDiscovery.scan(this) { list ->
            when {
                list.isEmpty() -> {
                    status.text = "No se encontró ninguna TV. Escribe la IP manualmente."
                }
                list.size == 1 -> {
                    ipInput.setText(list[0]); connect()
                }
                else -> AlertDialog.Builder(this)
                    .setTitle("Elige tu TV")
                    .setItems(list.toTypedArray()) { _, i -> ipInput.setText(list[i]); connect() }
                    .show()
            }
        }
    }

    private fun press(key: String) {
        if (key.isEmpty()) return
        if (irSwitch.isChecked) {
            if (!ir.send(key)) toast("No se pudo enviar por IR")
        } else if (!client.sendKey(key)) {
            toast("Primero conéctate a la TV")
        }
    }

    // ---------- Helpers de UI ----------
    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun matchWrap() = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun weighted() = LinearLayout.LayoutParams(0, dp(56), 1f).apply {
        setMargins(dp(3), dp(3), dp(3), dp(3))
    }

    private fun button(text: String, onClick: (View) -> Unit) = Button(this).apply {
        this.text = text
        isAllCaps = false
        setOnClickListener {
            it.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onClick(it)
        }
    }

    private fun label(text: String) = TextView(this).apply {
        this.text = text
        textSize = 13f
        gravity = Gravity.START
        setPadding(dp(4), dp(14), dp(4), dp(2))
    }

    private fun row(vararg items: Pair<String, String>): LinearLayout {
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        items.forEach { (text, key) ->
            if (key.isEmpty()) {
                row.addView(View(this), weighted())
            } else {
                row.addView(button(text) { press(key) }, weighted())
            }
        }
        return row
    }
}
