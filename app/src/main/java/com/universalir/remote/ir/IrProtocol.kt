package com.universalir.remote.ir

/** Protocols whose buttons are a fixed address plus a command. */
enum class IrProtocol {
    /** 8-bit address and command, each followed by its inverse. */
    NEC,

    /** Extended NEC: 16-bit address and 16-bit command, both sent as given. */
    NECEXT,
    SAMSUNG32,
    SIRC12,
    SIRC15,
    SIRC20,
    RC5,

    /** RC6 mode 0: 8-bit address, 8-bit command. */
    RC6,

    /** RC6 mode 6 with a 20-bit payload, used by Sky and Tata Sky / Tata Play boxes. */
    RC6_SKY,

    /** 12-bit RCA, used by many TCL TVs. */
    RCA,

    /** Xiaomi's 20-bit protocol that packs two bits into each pulse. */
    XIAOMI;

    /** These flip a toggle bit on each new press so the device can tell presses from repeats. */
    val usesToggle: Boolean get() = this == RC5 || this == RC6 || this == RC6_SKY

    companion object {
        fun parse(name: String): IrProtocol =
            entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }
                ?: throw IllegalArgumentException("Unknown IR protocol: $name")
    }
}
