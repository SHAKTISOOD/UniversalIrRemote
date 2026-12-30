package com.universalir.remote.data.repository

import com.universalir.remote.data.db.MacroDao
import com.universalir.remote.data.db.MacroStepEntity
import com.universalir.remote.data.db.MacroWithSteps
import com.universalir.remote.domain.model.Macro
import com.universalir.remote.domain.model.MacroStep
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MacroRepository(private val dao: MacroDao) {

    val macros: Flow<List<Macro>> = dao.observeMacros().map { macros -> macros.map { it.toDomain() } }

    suspend fun getMacro(id: Long): Macro? = dao.getMacro(id)?.toDomain()

    /** Saves a new macro when its id is 0, or replaces the existing one. */
    suspend fun save(macro: Macro) = dao.saveMacro(
        id = macro.id,
        name = macro.name.trim(),
        steps = macro.steps.mapIndexed { index, step ->
            MacroStepEntity(
                macroId = macro.id,
                position = index,
                remoteId = step.remoteId,
                button = step.button,
                delayAfterMs = step.delayAfterMs
            )
        }
    )

    suspend fun delete(id: Long) = dao.deleteMacro(id)

    private fun MacroWithSteps.toDomain() = Macro(
        id = macro.id,
        name = macro.name,
        steps = steps.sortedBy { it.position }.map { MacroStep(it.remoteId, it.button, it.delayAfterMs) }
    )
}
