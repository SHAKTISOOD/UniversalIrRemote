package com.universalir.remote.domain.model

enum class AcMode(val label: String) { COOL("Cool"), DRY("Dry"), FAN("Fan"), AUTO("Auto") }

enum class AcFan(val label: String) { AUTO("Auto"), LOW("Low"), MEDIUM("Medium"), HIGH("High") }

/** Everything an AC remote sends. The phone must remember it, because an AC never replies. */
data class AcState(
    val power: Boolean = false,
    val temperature: Int = 24,
    val mode: AcMode = AcMode.COOL,
    val fan: AcFan = AcFan.AUTO,
    val swing: Boolean = false
) {
    /** The state after pressing [button], or null when the button does nothing on an AC. */
    fun after(button: RemoteButton, minTemp: Int, maxTemp: Int): AcState? = when (button) {
        RemoteButton.POWER -> copy(power = !power)
        RemoteButton.POWER_ON -> copy(power = true)
        RemoteButton.POWER_OFF -> copy(power = false)
        RemoteButton.TEMP_UP -> copy(temperature = (temperature + 1).coerceIn(minTemp, maxTemp))
        RemoteButton.TEMP_DOWN -> copy(temperature = (temperature - 1).coerceIn(minTemp, maxTemp))
        RemoteButton.AC_MODE -> copy(mode = next(mode, AcMode.entries))
        RemoteButton.AC_FAN -> copy(fan = next(fan, AcFan.entries))
        RemoteButton.SWING -> copy(swing = !swing)
        else -> null
    }

    private fun <T> next(current: T, all: List<T>): T = all[(all.indexOf(current) + 1) % all.size]
}
