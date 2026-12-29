package id.siberllm.mobile

import id.siberllm.mobile.data.HubFile
import id.siberllm.mobile.data.LocalModel
import id.siberllm.mobile.data.Repository
import org.junit.Assert.*
import org.junit.Test

class LocalModelTest {
    private val file = HubFile(Repository("owner/model", "revision", false), "variant.gguf", 100, "a".repeat(64))

    @Test fun recognizesIdenticalFilesAcrossNamesButRejectsDifferentContents() {
        val sameContent = LocalModel("1", "renamed", 100, "A".repeat(64))
        assertTrue(sameContent.matches(file))
        assertFalse(sameContent.copy(size = 99).matches(file))
        val different = sameContent.copy(name = "variant", checksum = "b".repeat(64))
        assertFalse(different.matches(file))
        assertFalse(different.hasSameNameAndSize(file))
    }

    @Test fun legacyModelsCanShowAnUnconfirmedMatch() {
        val legacy = LocalModel("legacy", "Variant", 100)
        assertFalse(legacy.matches(file))
        assertTrue(legacy.hasSameNameAndSize(file))
        assertFalse(legacy.copy(size = 99).hasSameNameAndSize(file))
    }
}
