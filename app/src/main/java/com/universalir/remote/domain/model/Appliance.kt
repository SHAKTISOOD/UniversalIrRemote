package com.universalir.remote.domain.model

import kotlinx.serialization.Serializable

enum class DeviceCategory(val label: String) {
    TV("TV"),
    AC("Air conditioner"),
    SET_TOP_BOX("Set-top box"),
    FAN("Fan"),
    PROJECTOR("Projector")
}

/** Every button the app knows. The names double as the button keys in ir_codes.json. */
enum class RemoteButton(val label: String, val repeats: Boolean = false) {
    POWER("Power"), POWER_ON("Power on"), POWER_OFF("Power off"),
    MUTE("Mute"),
    VOL_UP("Volume up", repeats = true), VOL_DOWN("Volume down", repeats = true),
    CH_UP("Channel up", repeats = true), CH_DOWN("Channel down", repeats = true),
    UP("Up", repeats = true), DOWN("Down", repeats = true),
    LEFT("Left", repeats = true), RIGHT("Right", repeats = true),
    OK("OK"), HOME("Home"), BACK("Back"), MENU("Menu"), INPUT("Input"),
    INFO("Info"), GUIDE("Guide"), EXIT("Exit"), SETTINGS("Settings"), LAST_CHANNEL("Last channel"),
    NUM_0("0"), NUM_1("1"), NUM_2("2"), NUM_3("3"), NUM_4("4"),
    NUM_5("5"), NUM_6("6"), NUM_7("7"), NUM_8("8"), NUM_9("9"),
    RED("Red"), GREEN("Green"), YELLOW("Yellow"), BLUE("Blue"),
    PLAY("Play"), PAUSE("Pause"), STOP("Stop"), REWIND("Rewind"), FORWARD("Forward"),
    NETFLIX("Netflix"),
    SPEED_1("Speed 1"), SPEED_2("Speed 2"), SPEED_3("Speed 3"), SPEED_4("Speed 4"), SPEED_5("Speed 5"),
    SPEED_UP("Speed up"), SPEED_DOWN("Speed down"), SPEED("Speed"),
    BOOST("Boost"), MODE("Mode"), OSCILLATE("Oscillate"), LIGHT("Light"), TIMER("Timer"), SLEEP("Sleep"),
    FREEZE("Freeze"), BLANK("Blank screen"), PAGE_UP("Page up"), PAGE_DOWN("Page down"),
    TEMP_UP("Temperature up", repeats = true), TEMP_DOWN("Temperature down", repeats = true),
    AC_MODE("AC mode"), AC_FAN("Fan speed"), SWING("Swing");

    companion object {
        /** What an AC remote offers; an AC code set lists no individual buttons. */
        val AC_BUTTONS = listOf(POWER, POWER_ON, POWER_OFF, TEMP_UP, TEMP_DOWN, AC_MODE, AC_FAN, SWING)

        fun parse(name: String): RemoteButton? = entries.firstOrNull { it.name == name }
    }
}

/** Root of assets/ir_codes.json. */
@Serializable
data class CodeCatalogFile(val version: Int, val categories: List<CategoryCodes>)

@Serializable
data class CategoryCodes(val type: DeviceCategory, val brands: List<Brand>)

@Serializable
data class Brand(val id: String, val name: String, val codeSets: List<CodeSet>)

/**
 * One remote's worth of codes. Quick Pair tries a brand's sets in order, so list likelier ones first.
 *
 * For ACs, [protocol] names an [com.universalir.remote.ir.ac.AcProtocol] and [buttons] stays empty.
 * Otherwise it names an [com.universalir.remote.ir.IrProtocol]; see IrEncoder.encodeCode for the
 * code formats that [buttons] accepts.
 */
@Serializable
data class CodeSet(
    val id: String,
    val name: String,
    val protocol: String? = null,
    val address: String = "0",
    val confidence: Confidence = Confidence.LOW,
    val source: String = "",
    val buttons: Map<String, String> = emptyMap()
)

@Serializable
enum class Confidence { HIGH, MEDIUM, LOW }
