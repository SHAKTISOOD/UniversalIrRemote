package com.universalir.remote.data.catalog

import com.universalir.remote.domain.model.Brand
import com.universalir.remote.domain.model.CodeCatalogFile
import com.universalir.remote.domain.model.CodeSet
import com.universalir.remote.domain.model.DeviceCategory
import com.universalir.remote.domain.model.RemoteButton
import kotlinx.serialization.json.Json

/** Read-only access to the bundled ir_codes.json, parsed once on first use. */
class CodeCatalog(private val readJson: () -> String) {

    private val json = Json { ignoreUnknownKeys = true }

    private val file: CodeCatalogFile by lazy {
        json.decodeFromString(CodeCatalogFile.serializer(), readJson())
    }

    private val setsById: Map<String, CodeSet> by lazy {
        file.categories.flatMap { it.brands }.flatMap { it.codeSets }.associateBy { it.id }
    }

    /** Parses the file ahead of time so the first screen never waits for it. */
    fun preload() {
        setsById.size
    }

    fun brands(category: DeviceCategory): List<Brand> =
        file.categories.filter { it.type == category }.flatMap { it.brands }

    fun codeSet(id: String): CodeSet? = setsById[id]

    fun buttons(category: DeviceCategory, codeSetId: String): List<RemoteButton> =
        if (category == DeviceCategory.AC) RemoteButton.AC_BUTTONS
        else codeSet(codeSetId)?.buttons?.keys?.mapNotNull(RemoteButton::parse).orEmpty().sorted()
}
