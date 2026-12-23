package com.keymote.remote.transport

/**
 * HID Usage 映射表（标准 HID Usage Tables：Keyboard Page 0x07 / Consumer Page 0x0C）。
 * 与原版 Keymote 的 HID Device 方案对齐：手机模拟标准蓝牙键鼠，对端走原生 HID Host 驱动。
 */
object HidKeyMaps {

    // ---- 键盘修饰键位（Report 1 首字节位掩码） ----
    const val MOD_LCTRL: Int = 0x01
    const val MOD_LSHIFT: Int = 0x02
    const val MOD_LALT: Int = 0x04
    const val MOD_LMETA: Int = 0x08
    const val MOD_RCTRL: Int = 0x10
    const val MOD_RSHIFT: Int = 0x20
    const val MOD_RALT: Int = 0x40
    const val MOD_RMETA: Int = 0x80

    /** App 内部修饰键名 → HID 修饰位 */
    fun modMask(name: String): Int = when (name.lowercase()) {
        "ctrl" -> MOD_LCTRL
        "shift" -> MOD_LSHIFT
        "opt", "alt" -> MOD_LALT
        "cmd", "meta", "win" -> MOD_LMETA
        else -> 0
    }

    /** 功能键 code（来自键盘页按钮）→ HID Usage ID */
    val FUNCTION_KEYS: Map<String, Int> = mapOf(
        "esc" to 0x29,
        "tab" to 0x2B,
        "backspace" to 0x2A,
        "del" to 0x4C,
        "enter" to 0x28,
        "home" to 0x4A,
        "pgup" to 0x4B,
        "up" to 0x52,
        "end" to 0x4D,
        "pgdn" to 0x4E,
        "left" to 0x50,
        "down" to 0x51,
        "right" to 0x4F,
        "f1" to 0x3A, "f2" to 0x3B, "f3" to 0x3C, "f4" to 0x3D,
        "f5" to 0x3E, "f6" to 0x3F, "f7" to 0x40, "f8" to 0x41,
        "f9" to 0x42, "f10" to 0x43, "f11" to 0x44, "f12" to 0x45
    )

    /** Consumer（媒体）键名 → 16-bit Consumer Usage（小端由发送层拆分） */
    val CONSUMER_KEYS: Map<String, Int> = mapOf(
        "playpause" to 0x00CD,
        "next" to 0x00B5,
        "prev" to 0x00B6,
        "volup" to 0x00E9,
        "voldown" to 0x00EA,
        "mute" to 0x00E2
    )

    /** 普通字符 → (Usage ID, 修饰键位)；不支持返回 null。US 英文布局。 */
    fun usageForChar(c: Char): Pair<Int, Int>? = when (c) {
        in 'a'..'z' -> (0x04 + (c - 'a')) to 0
        in 'A'..'Z' -> (0x04 + (c - 'A')) to MOD_LSHIFT
        '1' -> 0x1E to 0; '2' -> 0x1F to 0; '3' -> 0x20 to 0; '4' -> 0x21 to 0
        '5' -> 0x22 to 0; '6' -> 0x23 to 0; '7' -> 0x24 to 0; '8' -> 0x25 to 0
        '9' -> 0x26 to 0; '0' -> 0x27 to 0
        ' ' -> 0x2C to 0
        '\n' -> 0x28 to 0
        '-' -> 0x2D to 0; '=' -> 0x2E to 0; '[' -> 0x2F to 0; ']' -> 0x30 to 0
        '\\' -> 0x31 to 0; ';' -> 0x33 to 0; '\'' -> 0x34 to 0; '`' -> 0x35 to 0
        ',' -> 0x36 to 0; '.' -> 0x37 to 0; '/' -> 0x38 to 0
        '!' -> 0x1E to MOD_LSHIFT; '@' -> 0x1F to MOD_LSHIFT; '#' -> 0x20 to MOD_LSHIFT
        '$' -> 0x21 to MOD_LSHIFT; '%' -> 0x22 to MOD_LSHIFT; '^' -> 0x23 to MOD_LSHIFT
        '&' -> 0x24 to MOD_LSHIFT; '*' -> 0x25 to MOD_LSHIFT; '(' -> 0x26 to MOD_LSHIFT
        ')' -> 0x27 to MOD_LSHIFT
        '_' -> 0x2D to MOD_LSHIFT; '+' -> 0x2E to MOD_LSHIFT
        '{' -> 0x2F to MOD_LSHIFT; '}' -> 0x30 to MOD_LSHIFT; '|' -> 0x31 to MOD_LSHIFT
        ':' -> 0x33 to MOD_LSHIFT; '"' -> 0x34 to MOD_LSHIFT; '~' -> 0x35 to MOD_LSHIFT
        '<' -> 0x36 to MOD_LSHIFT; '>' -> 0x37 to MOD_LSHIFT; '?' -> 0x38 to MOD_LSHIFT
        else -> null
    }
}
