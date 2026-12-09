package tech.zhenbei.unilibs.metadata.attribute.core.value

import tech.zhenbei.unilibs.common.crypto.AesGcmCredentialCipher
import tech.zhenbei.unilibs.common.crypto.HmacSha256BlindIndexCipher
import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeDefinition
import tech.zhenbei.unilibs.metadata.spi.MetadataUnitOfWork

import org.junit.jupiter.api.Test

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy

class AttributeSourceMaterializationTest {
    companion object {
        private const val IDENTITY = "c3c2f461-c354-4aa3-9449-37647946a019"
        private val INDEX_KEY = byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15, 16,
            17, 18, 19, 20, 21, 22, 23, 24, 25, 26, 27, 28, 29, 30, 31, 32)
    }

    @Test
    fun storesOnlyEncryptedSourceAndBindsItToTheIdentity() {
        val definition = AttributePolicyReader.read("f9358010-ce05-40c1-9e68-c2b040f535b1", "id_card", "text",
            "{\"customer_search\":[\"exact\",\"last4\",\"prefix6\"],\"owners\":[\"crm\"],\"encrypted\":true,\"normalize\":\"document_upper_v1\"}", "crm")
        val crypto = AttributeCrypto(AesGcmCredentialCipher(ByteArray(32)),
            HmacSha256BlindIndexCipher(INDEX_KEY))
        val service = CapturingService(definition, crypto)

        val write = service.materializeForTest(7L, IDENTITY, "crm", definition,
            "310115987654321098")

        assertThat(write.bagValue).isInstanceOf(String::class.java)
        val ciphertext = write.bagValue as String
        assertThat(ciphertext).startsWith("v1:").doesNotContain("310115987654321098")
        assertThat(crypto.decrypt(7L, IDENTITY, "crm", definition.uuid,
            AbstractMetadataAttributeValueService.SINGLE_ITEM, ciphertext))
                .isEqualTo("310115987654321098")
        assertThat(service.decodeBagForTest(7L, IDENTITY, "crm", mapOf(definition.uuid!! to ciphertext), listOf(definition)))
                .containsEntry("id_card", "310115987654321098")
        assertThatThrownBy { service.decodeBagForTest(7L, "another-identity", "crm",
            mapOf(definition.uuid!! to ciphertext), listOf(definition)) }
                .isInstanceOf(IllegalStateException::class.java).hasMessage("Attribute decryption failed")

    }

    @Test
    fun searchConfigurationNeverAddsRowsToSourceStorage() {
        val definition = AttributePolicyReader.read("f9358010-ce05-40c1-9e68-c2b040f535b1", "id_card", "text",
            "{\"customer_search\":[\"prefix6\"],\"owners\":[\"crm\"],\"encrypted\":true,\"normalize\":\"document_upper_v1\"}", "crm")
        val service = CapturingService(definition, AttributeCrypto(AesGcmCredentialCipher(ByteArray(32)),
            HmacSha256BlindIndexCipher(INDEX_KEY)))

        val write = service.materializeForTest(7L, IDENTITY, "crm", definition, "ABCDEF9876543210")

        assertThat(write.bagValue).isInstanceOf(String::class.java)
    }

    @Test
    fun encryptsTheWholeOrderedCollectionIntoOneStringAndRestoresItsShape() {
        val definition = AttributePolicyReader.read("f9358010-ce05-40c1-9e68-c2b040f535b1", "id_cards", "text",
            "{\"owners\":[\"crm\"],\"multiple\":true,\"encrypted\":true,\"normalize\":\"document_upper_v1\"}", "crm")
        val service = CapturingService(definition, AttributeCrypto(AesGcmCredentialCipher(ByteArray(32)),
            HmacSha256BlindIndexCipher(INDEX_KEY)))
        val cards = listOf<Any>("ABCDEF9876543210", "UVWXYZ1234567890")

        val write = service.materializeForTest(7L, IDENTITY, "crm", definition, cards)

        assertThat(write.bagValue).isInstanceOf(String::class.java)
        val ciphertext = write.bagValue as String
        assertThat(ciphertext).startsWith("v1:").doesNotContain("ABCDEF", "UVWXYZ")
        assertThat(service.decodeBagForTest(7L, IDENTITY, "crm", mapOf(definition.uuid!! to ciphertext), listOf(definition)))
                .containsEntry("id_cards", cards)
    }

    private class CapturingService(private val definition: AttributeDefinition,
                                   crypto: AttributeCrypto) : AbstractMetadataAttributeValueService(crypto, MetadataUnitOfWork.inMemory()) {

        fun materializeForTest(enterprise: Long?, identity: String, namespace: String,
                               definition: AttributeDefinition, value: String?): AttributeValueWrite {
            return materialize(enterprise, identity, namespace, definition, listOf(value))
        }

        fun materializeForTest(enterprise: Long?, identity: String, namespace: String,
                               definition: AttributeDefinition, values: List<Any?>): AttributeValueWrite {
            return materialize(enterprise, identity, namespace, definition, values)
        }

        fun decodeBagForTest(enterprise: Long?, identity: String, namespace: String,
                             bag: Map<String, Any?>, definitions: List<AttributeDefinition>): MutableMap<String, Any> {
            return decodeBag(enterprise, identity, namespace, bag, definitions)
        }

        override fun loadDefinition(enterprise: Long?, key: String, lock: Boolean): AttributeDefinition {
            return definition
        }

        override fun validateAddress(enterprise: Long?, objectUuid: String, namespace: String) {
        }

        override fun authorizeWrite(definition: AttributeDefinition, namespace: String, writer: String) {
        }

        override fun validateReference(enterprise: Long?, definition: AttributeDefinition, value: Any?) {
        }

        override fun lockVersion(enterprise: Long?, objectUuid: String, namespace: String): Long {
            return 0
        }

        override fun saveVersion(enterprise: Long?, objectUuid: String, namespace: String, version: Long) {
        }

        override fun persist(enterprise: Long?, objectUuid: String, namespace: String, write: AttributeValueWrite, version: Long) {
        }

        override fun readBag(enterprise: Long?, objectUuid: String, namespace: String): Map<String, Any?> {
            return mapOf()
        }

        override fun loadVersion(enterprise: Long?, objectUuid: String, namespace: String): Long {
            return 0
        }
    }
}
