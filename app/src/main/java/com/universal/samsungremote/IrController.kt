package com.universal.samsungremote

import android.content.Context
import android.hardware.ConsumerIrManager

/** Envío por infrarrojo (solo móviles con emisor IR). Protocolo Samsung32, 38 kHz. */
class IrController(context: Context) {
    private val manager: ConsumerIrManager? =
        context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

    val available: Boolean get() = manager?.hasIrEmitter() == true

    private val codes: Map<String, Long> = mapOf(
        "KEY_POWER" to 0xE0E040BF, "KEY_SOURCE" to 0xE0E0807F,
        "KEY_VOLUP" to 0xE0E0E01F, "KEY_VOLDOWN" to 0xE0E0D02F, "KEY_MUTE" to 0xE0E0F00F,
        "KEY_CHUP" to 0xE0E048B7, "KEY_CHDOWN" to 0xE0E008F7,
        "KEY_MENU" to 0xE0E058A7, "KEY_HOME" to 0xE0E09E61,
        "KEY_UP" to 0xE0E006F9, "KEY_DOWN" to 0xE0E08679,
        "KEY_LEFT" to 0xE0E0A659, "KEY_RIGHT" to 0xE0E046B9,
        "KEY_ENTER" to 0xE0E016E9, "KEY_RETURN" to 0xE0E01AE5, "KEY_EXIT" to 0xE0E0B44B,
        "KEY_INFO" to 0xE0E0F807, "KEY_TOOLS" to 0xE0E0D22D, "KEY_GUIDE" to 0xE0E0F20D,
        "KEY_0" to 0xE0E08877, "KEY_1" to 0xE0E020DF, "KEY_2" to 0xE0E0A05F,
        "KEY_3" to 0xE0E0609F, "KEY_4" to 0xE0E010EF, "KEY_5" to 0xE0E0906F,
        "KEY_6" to 0xE0E050AF, "KEY_7" to 0xE0E030CF, "KEY_8" to 0xE0E0B04F,
        "KEY_9" to 0xE0E0708F,
        "KEY_RED" to 0xE0E036C9, "KEY_GREEN" to 0xE0E028D7,
        "KEY_YELLOW" to 0xE0E0A857, "KEY_CYAN" to 0xE0E06897,
        "KEY_PLAY" to 0xE0E0E21D, "KEY_PAUSE" to 0xE0E052AD, "KEY_STOP" to 0xE0E0629D,
        "KEY_FF" to 0xE0E012ED, "KEY_REWIND" to 0xE0E0A25D
    )

    fun send(key: String): Boolean {
        val m = manager ?: return false
        if (!m.hasIrEmitter()) return false
        val code = codes[key] ?: return false
        val pattern = ArrayList<Int>()
        pattern += 4500; pattern += 4500                       // cabecera
        for (i in 31 downTo 0) {
            pattern += 560
            pattern += if ((code shr i) and 1L == 1L) 1690 else 560
        }
        pattern += 560; pattern += 46000                       // stop
        return try {
            m.transmit(38000, pattern.toIntArray()); true
        } catch (e: Exception) {
            false
        }
    }
}
