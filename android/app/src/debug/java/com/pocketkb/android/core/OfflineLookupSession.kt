package com.pocketkb.android.core

import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/** Each publication has its own identity, even for a same-version withdrawal. */
internal class OfflineCatalogSnapshot(
    val pack: OfflineKnowledge?,
    revoked: Set<OfflineSourceVersion> = emptySet(),
) {
    val generation: UUID = UUID.randomUUID()
    val revoked = revoked.toSet()
}

internal interface OfflineKnowledgeBackend {
    val catalog: StateFlow<OfflineCatalogSnapshot>
    suspend fun search(request: OfflineSearchRequest, snapshot: OfflineCatalogSnapshot): OfflineSearchResult
    suspend fun openCitation(
        citation: OfflineCitation,
        result: OfflineSearchResult,
        snapshot: OfflineCatalogSnapshot,
    ): OfflineReading?
}

internal class OfflineKnowledgeService(
    initial: OfflineCatalogSnapshot,
    private val readAsset: (String) -> ByteArray?,
) : OfflineKnowledgeBackend {
    private val current = MutableStateFlow(initial)
    override val catalog = current.asStateFlow()

    // Used by the version/withdrawal contract. The bundled pack has no updater.
    fun publish(pack: OfflineKnowledge?, revoked: Set<OfflineSourceVersion> = emptySet()) {
        current.value = OfflineCatalogSnapshot(pack, revoked)
    }

    override suspend fun search(request: OfflineSearchRequest, snapshot: OfflineCatalogSnapshot): OfflineSearchResult =
        withContext(Dispatchers.Default) {
            val result = snapshot.pack?.search(request, snapshot.revoked)
            val available = result?.takeIf { snapshot === catalog.value }
            (available ?: OfflineSearchResult(request.id, OfflineStatus.UNAVAILABLE))
                .copy(catalogGeneration = snapshot.generation)
        }

    override suspend fun openCitation(
        citation: OfflineCitation,
        result: OfflineSearchResult,
        snapshot: OfflineCatalogSnapshot,
    ): OfflineReading? = withContext(Dispatchers.IO) {
        if (snapshot !== catalog.value || result.catalogGeneration != snapshot.generation ||
            result.requestId != citation.requestId ||
            result.cards.none { it.citation == citation }
        ) return@withContext null
        val reading = snapshot.pack?.openCitation(citation, snapshot.revoked, readAsset)
        reading?.takeIf { snapshot === catalog.value }
    }
}
