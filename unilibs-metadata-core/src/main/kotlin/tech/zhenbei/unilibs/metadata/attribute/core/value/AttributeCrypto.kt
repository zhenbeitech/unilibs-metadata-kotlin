package tech.zhenbei.unilibs.metadata.attribute.core.value

import tech.zhenbei.unilibs.common.crypto.BlindIndexCipher
import tech.zhenbei.unilibs.common.crypto.CredentialCipher
import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeDefinition

import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.json.JsonMapper

import java.nio.charset.StandardCharsets
import java.util.Base64

/**
 * Context is authenticated inside the GCM envelope; relocating ciphertext is rejected.
 */
class AttributeCrypto(
    private val cipher: CredentialCipher,
    private val blindIndex: BlindIndexCipher
) {
    fun encrypt(enterprise: Long?, identity: String?, owner: String?, attribute: String?, item: String?, value: Any?): String {
        try {
            val context = frame("attribute-value-v1", enterprise, identity, owner, attribute, item)
            val ciphertext = cipher.encrypt(JSON.writeValueAsString(Envelope(context, value)))
            requireCiphertext(ciphertext)
            return ciphertext!!
        } catch (ex: Exception) {
            throw IllegalStateException("Attribute encryption failed")
        }
    }

    fun decrypt(enterprise: Long?, identity: String?, owner: String?, attribute: String?, item: String?, ciphertext: String?): Any? {
        try {
            requireCiphertext(ciphertext)
            val envelope = JSON.readValue(cipher.decrypt(ciphertext), Envelope::class.java)
            if (envelope.context != frame("attribute-value-v1", enterprise, identity, owner, attribute, item)) {
                throw IllegalStateException("Attribute ciphertext context mismatch")
            }
            return envelope.value
        } catch (ex: Exception) {
            throw IllegalStateException("Attribute decryption failed")
        }
    }

    fun index(enterprise: Long?, owner: String?, definition: AttributeDefinition,
              purpose: String?, version: Int, canonical: String?): String {
        return purpose + ":" + version + ":1:1:" + digest(frame(
            "attribute-index-v1", enterprise, owner, definition.uuid, purpose, version,
            definition.normalize, canonical))
    }

    fun itemId(enterprise: Long?, identity: String?, owner: String?, definition: AttributeDefinition, value: Any?): String {
        val secret = digest(frame("attribute-member-v1", enterprise, identity, owner,
            definition.uuid, AttributeValues.canonical(value)))
        return java.util.UUID.nameUUIDFromBytes(secret.toByteArray(StandardCharsets.UTF_8)).toString()
    }

    private fun digest(input: String): String {
        val digest = blindIndex.index(input)
        if (digest == null || !digest.matches(Regex("[0-9a-f]{64}"))) {
            throw IllegalStateException("Attribute blind index requires HMAC-SHA256")
        }
        return digest
    }

    companion object {
        private val JSON: JsonMapper = JsonMapper.builder().findAndAddModules()
            .enable(DeserializationFeature.USE_BIG_DECIMAL_FOR_FLOATS).build()

        private fun requireCiphertext(value: String?) {
            if (value == null || !value.matches(Regex("v[1-9]:.+"))) {
                throw IllegalStateException("Encrypted attributes require a versioned cipher")
            }
        }

        private fun frame(vararg parts: Any?): String {
            val result = StringBuilder()
            for (part in parts) {
                val bytes = java.util.Objects.toString(part).toByteArray(StandardCharsets.UTF_8)
                result.append(bytes.size).append(':').append(Base64.getEncoder().encodeToString(bytes)).append(';')
            }
            return result.toString()
        }
    }

    @JvmRecord
    data class Envelope(val context: String?, val value: Any?)
}
