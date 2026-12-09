package tech.zhenbei.unilibs.metadata.attribute.core.value

import tech.zhenbei.unilibs.common.crypto.AesGcmCredentialCipher
import tech.zhenbei.unilibs.common.crypto.HmacSha256BlindIndexCipher
import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeDefinition
import tech.zhenbei.unilibs.metadata.spi.MetadataUnitOfWork

import org.junit.jupiter.api.Test

import org.assertj.core.api.Assertions.assertThatThrownBy

/**
 * Java 宿主可空实参直传契约：values 收到 null 必须走库内
 * IllegalArgumentException("Invalid attribute patch")，而不是入口参数检查 NPE。
 */
class MetadataAttributeValueNullableArgsTest {

    @Test
    fun patchTreatsNullValuesAsInvalidPatchInsteadOfEntryNpe() {
        val service = NoopService(AttributeCrypto(AesGcmCredentialCipher(ByteArray(32)),
            HmacSha256BlindIndexCipher(ByteArray(32))))

        assertThatThrownBy { service.patch(7L, "object", "crm", null, null, "tester") }
            .isInstanceOf(IllegalArgumentException::class.java)
            .hasMessage("Invalid attribute patch")
    }

    private class NoopService(crypto: AttributeCrypto) :
        AbstractMetadataAttributeValueService(crypto, MetadataUnitOfWork.inMemory()) {

        override fun loadDefinition(enterprise: Long?, key: String, lock: Boolean): AttributeDefinition =
            throw UnsupportedOperationException()

        override fun validateAddress(enterprise: Long?, objectUuid: String, namespace: String) {
        }

        override fun authorizeWrite(definition: AttributeDefinition, namespace: String, writer: String) {
        }

        override fun validateReference(enterprise: Long?, definition: AttributeDefinition, value: Any?) {
        }

        override fun lockVersion(enterprise: Long?, objectUuid: String, namespace: String): Long = 0L

        override fun saveVersion(enterprise: Long?, objectUuid: String, namespace: String, version: Long) {
        }

        override fun persist(enterprise: Long?, objectUuid: String, namespace: String,
                             write: AttributeValueWrite, version: Long) {
        }

        override fun readBag(enterprise: Long?, objectUuid: String, namespace: String): Map<String, Any?> = mapOf()

        override fun loadVersion(enterprise: Long?, objectUuid: String, namespace: String): Long = 0L
    }
}
