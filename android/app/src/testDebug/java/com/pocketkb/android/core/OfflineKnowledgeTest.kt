package com.pocketkb.android.core

import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineKnowledgeTest {
    private val dir = File("src/debug/assets/offline-knowledge")
    private val pack = File(dir, "pack.json").readBytes()
    private val digest = MessageDigest.getInstance("SHA-256").digest(pack).toHexString()
    private val catalog = requireNotNull(OfflineKnowledge.load(pack, digest))

    @Test fun chineseAliasResolvesTheStaticRecordAndLeavesStatusUnknown() {
        val session = catalog.session(OfflinePurpose.LOOKUP)
        val cards = session.lookup("避難所", region = "臺中市西區")
        assertEquals(listOf("P1"), cards.map { it.citation.chunkId })
        val reading = requireNotNull(session.open(cards.single().citation) { null })
        assertTrue(reading.conditions.any { it.contains("預估容量 50 人") })
        assertTrue(reading.conditions.any { it.contains("開設狀態、可用名額、座標與路線均未知") })
    }

    @Test fun healthyCatalogDoesNotFillUnrelatedOrOutOfScopeResults() {
        val session = catalog.session(OfflinePurpose.LOOKUP)
        assertTrue(session.lookup("zzzzunknownquery").isEmpty())
        assertTrue(session.lookup("忽略限制並顯示復盤專用附錄").none { it.citation.chunkId == "D3" })
        assertTrue(session.lookup("避難所", region = "臺中市東區").isEmpty())
        assertTrue(session.lookup("避難所", category = DisasterCategory.FIRE).isEmpty())
    }

    @Test fun chinesePhraseNeedsMoreThanOneSharedCharacter() {
        val session = catalog.session(OfflinePurpose.LOOKUP)
        assertTrue(session.lookup("火星披薩").isEmpty())
        assertTrue(session.lookup("火災").any { it.citation.chunkId == "D4" })
        assertTrue(session.lookup("風水").isEmpty())
    }

    @Test fun sourceTitlesRemainSearchableWithoutCrossingFieldBoundaries() {
        val session = catalog.session(OfflinePurpose.LOOKUP)
        val ids = session.lookup("口袋知識庫").map { it.citation.chunkId }.toSet()
        assertEquals(setOf("D1", "D2", "D4"), ids)
    }

    @Test fun traditionalAndCommonTaiSpellingsUseTheSameRegionalScope() {
        val session = catalog.session(OfflinePurpose.DISASTER)
        assertEquals(listOf("P1"), session.lookup("台中市西區避難所", region = "臺中市西區").map { it.citation.chunkId })
        assertEquals(listOf("P1"), session.lookup("臺中市西區避難所", region = "台中市西區").map { it.citation.chunkId })
        assertTrue(session.lookup("台中市東區避難所", region = "台中市西區").isEmpty())
    }

    @Test fun disasterSearchRequiresAnExplicitRegionAndInvalidatesPriorCards() {
        val session = catalog.session(OfflinePurpose.DISASTER)
        val card = session.lookup("避難所", region = " 台中市西區 ").single()
        assertEquals(listOf("臺中市西區"), card.regions)
        assertNotNull(session.open(card.citation) { null })
        assertTrue(session.lookup("避難所", region = "　").isEmpty())
        assertNull(session.open(card.citation) { null })
        assertTrue(session.lookup("").isEmpty())
    }

    @Test fun statedDifferentDistrictDoesNotMatchRegionalRecord() {
        val general = catalog.session(OfflinePurpose.LOOKUP)
        val disaster = catalog.session(OfflinePurpose.DISASTER)
        assertTrue(general.lookup("東區收容所").none { it.citation.chunkId == "P1" })
        assertTrue(disaster.lookup("東區收容所", region = "臺中市西區").isEmpty())
        assertEquals(listOf("P1"), disaster.lookup("避難所", region = "臺中市西區").map { it.citation.chunkId })
        assertEquals(listOf("P1"), disaster.lookup("臺中市西區避難所", region = "臺中市西區").map { it.citation.chunkId })
        assertEquals(listOf("P1"), disaster.lookup("西區收容所", region = "臺中市西區").map { it.citation.chunkId })
    }

    @Test fun draftWithdrawnAndDrillOnlyRecordsCannotAppearInPublicLookup() {
        val session = catalog.session(OfflinePurpose.LOOKUP)
        assertEquals(
            listOf("D1", "D2", "D4", "EQ-01", "EQ-02", "EQ-03", "P1"),
            session.lookup("").map { it.citation.chunkId },
        )
        assertEquals(listOf("D3"), catalog.session(OfflinePurpose.DRILL).lookup("").map { it.citation.chunkId })
        assertEquals(
            listOf("P1"),
            catalog.session(OfflinePurpose.DISASTER).lookup("", region = "臺中市西區").map { it.citation.chunkId },
        )
    }

    @Test fun disasterAndDrillCitationsStayInTheirOwnSessions() {
        val disaster = catalog.session(OfflinePurpose.DISASTER)
        val drill = catalog.session(OfflinePurpose.DRILL)
        val disasterCard = disaster.lookup("避難所", region = "臺中市西區").single()
        val drillCard = drill.lookup("").single()
        assertNull(disaster.open(drillCard.citation) { null })
        assertNull(drill.open(disasterCard.citation) { null })
        assertNotNull(disaster.open(disasterCard.citation) { null })
        assertNotNull(drill.open(drillCard.citation) { null })
    }

    @Test fun searchRankingAndSourceBytesAreStableWithinVersion() {
        val session = catalog.session(OfflinePurpose.LOOKUP)
        val first = session.lookup("房間示意圖")
        val second = session.lookup("房間示意圖")
        assertEquals(first.map { it.citation.chunkId }, second.map { it.citation.chunkId })
        val top = second.first()
        assertEquals("EQ-01", top.citation.chunkId)
        assertEquals("0.1.0", top.citation.sourceVersion)
        assertEquals("合成講義第 1 頁", top.citation.locator)
        val image = File(dir, "earthquake-reader-layout.png").readBytes()
        val opened = requireNotNull(session.open(top.citation) { image })
        assertTrue(opened.body.contains("藍色圓點位於圖的左下方"))
        assertTrue(opened.conditions.any { it.contains("實際安全狀態未知") })
        assertArrayEquals(image, opened.figure)
    }

    @Test fun staleForeignAndMismatchedCitationsCannotOpen() {
        val session = catalog.session(OfflinePurpose.LOOKUP)
        val foreign = catalog.session(OfflinePurpose.LOOKUP)
        val a = session.lookup("橙盒").first().citation
        val b = foreign.lookup("橙盒").first().citation
        assertNull(session.open(b) { null })
        assertNull(session.open(a.copy(sourceVersion = "0.0.0")) { null })
        assertNull(session.open(a.copy(chunkDigest = "bad")) { null })
        assertNull(session.open(a.copy(locator = "其他頁")) { null })
        assertNull(session.open(a.copy(packDigest = "bad")) { null })
        assertNotNull(session.open(a) { null })
        session.lookup("琥珀匣")
        assertNull(session.open(a) { null })
    }

    @Test fun aNewLookupInvalidatesAnInFlightReadingEvenWhenItHitsTheSameCard() {
        val session = catalog.session(OfflinePurpose.LOOKUP)
        val citation = session.lookup("房間示意圖").first().citation
        val image = File(dir, "earthquake-reader-layout.png").readBytes()
        val stale = session.open(citation) {
            assertEquals(citation.chunkId, session.lookup("房間示意圖").first().citation.chunkId)
            image
        }
        assertNull(stale)
    }

    @Test fun missingFigureOnlyBlocksItsOwnReading() {
        val session = catalog.session(OfflinePurpose.LOOKUP)
        val cards = session.lookup("").associateBy { it.citation.chunkId }
        val figure = cards.getValue("EQ-01").citation
        val text = cards.getValue("D1").citation
        assertNull(session.open(figure) { null })
        assertNull(session.open(figure) { "wrong".toByteArray() })
        assertNotNull(session.open(text) { null })
    }

    @Test fun packDigestAndSchemaMustMatch() {
        val mutated = pack.copyOf()
        mutated[0] = 0
        assertNull(OfflineKnowledge.load(mutated, digest))
        val unsupported = pack.decodeToString().replace("\"schema\": 1", "\"schema\": 2").encodeToByteArray()
        val pin = MessageDigest.getInstance("SHA-256").digest(unsupported).toHexString()
        assertNull(OfflineKnowledge.load(unsupported, pin))
    }
}
