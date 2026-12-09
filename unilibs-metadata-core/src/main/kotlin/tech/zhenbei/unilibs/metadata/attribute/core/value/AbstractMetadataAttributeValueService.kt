package tech.zhenbei.unilibs.metadata.attribute.core.value

import tech.zhenbei.unilibs.metadata.attribute.api.support.MetadataAttributeExceptions
import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeDefinition
import tech.zhenbei.unilibs.metadata.attribute.api.value.MetadataAttributeValueService
import tech.zhenbei.unilibs.metadata.spi.MetadataUnitOfWork

import java.util.LinkedHashMap

/**
 * Template for typed values, normalization, cardinality, encryption and projection. No database or product dependencies.
 */
abstract class AbstractMetadataAttributeValueService(
    @JvmField protected val crypto: AttributeCrypto,
    @JvmField protected val transactions: MetadataUnitOfWork
) : MetadataAttributeValueService {

    protected abstract fun loadDefinition(enterprise: Long?, key: String, lock: Boolean): AttributeDefinition

    protected abstract fun validateAddress(enterprise: Long?, objectUuid: String, namespace: String)

    protected abstract fun authorizeWrite(definition: AttributeDefinition, namespace: String, writer: String)

    protected abstract fun validateReference(enterprise: Long?, definition: AttributeDefinition, value: Any?)

    protected open fun multiple(definition: AttributeDefinition, namespace: String): Boolean {
        return definition.multiple
    }

    protected abstract fun lockVersion(enterprise: Long?, objectUuid: String, namespace: String): Long

    protected abstract fun saveVersion(enterprise: Long?, objectUuid: String, namespace: String, version: Long)

    protected abstract fun persist(enterprise: Long?, objectUuid: String, namespace: String, write: AttributeValueWrite, version: Long)

    protected abstract fun readBag(enterprise: Long?, objectUuid: String, namespace: String): Map<String, Any?>

    protected abstract fun loadVersion(enterprise: Long?, objectUuid: String, namespace: String): Long

    final override fun definition(enterprise: Long?, key: String): AttributeDefinition {
        return loadDefinition(enterprise, key, false)
    }

    final override fun version(enterprise: Long?, objectUuid: String, namespace: String): Long {
        validateAddress(enterprise, objectUuid, namespace)
        return loadVersion(enterprise, objectUuid, namespace)
    }

    @JvmSuppressWildcards
    final override fun patch(enterprise: Long?, objectUuid: String, namespace: String, patch: Map<String, Any>?,
                             expectedVersion: Long?, writer: String): Long {
        return transactions.required {
            validateAddress(enterprise, objectUuid, namespace)
            if (patch == null || patch.size > 100) throw IllegalArgumentException("Invalid attribute patch")
            val prepared = ArrayList<Map.Entry<AttributeDefinition, List<Any?>>>()
            for (change in patch.entries.sortedBy { it.key }) {
                val definition = loadDefinition(enterprise, change.key, true)
                if (!definition.owners!!.contains(namespace))
                    throw IllegalArgumentException("Attribute is not available for this namespace")
                authorizeWrite(definition, namespace, writer)
                val raw: Any? = change.value
                val many = multiple(definition, namespace)
                if (raw != null && many != (raw is Collection<*>)) {
                    throw IllegalArgumentException("Invalid attribute cardinality: " + definition.key)
                }
                val items: Collection<Any?> = if (raw == null) listOf() else if (raw is Collection<*>) raw else listOf(raw)
                if (items.size > 100) throw IllegalArgumentException("Attribute cardinality exceeded")
                val unique = LinkedHashMap<String, Any?>()
                for (item in items) {
                    if (item == null) throw IllegalArgumentException("Null collection member")
                    val normalized = AttributeValues.normalize(definition, item)
                    validateReference(enterprise, definition, normalized)
                    unique.putIfAbsent(AttributeValues.canonical(normalized), normalized)
                }
                prepared.add(java.util.Map.entry(definition, unique.values.toList()))
            }
            val version = lockVersion(enterprise, objectUuid, namespace)
            if (expectedVersion != null && expectedVersion != version) {
                throw MetadataAttributeExceptions.conflict("Attribute version conflict")
            }
            val next = Math.addExact(version, 1L)
            for (value in prepared)
                persist(enterprise, objectUuid, namespace,
                    materialize(enterprise, objectUuid, namespace, value.key, value.value), next)
            saveVersion(enterprise, objectUuid, namespace, next)
            next
        }
    }

    protected fun materialize(enterprise: Long?, objectUuid: String, namespace: String,
                             definition: AttributeDefinition, values: List<Any?>): AttributeValueWrite {
        var payload: Any? = if (values.isEmpty()) null else if (multiple(definition, namespace)) values else values.first()
        if (payload != null && definition.encrypted) payload =
            crypto.encrypt(enterprise, objectUuid, namespace, definition.uuid, SINGLE_ITEM, payload)
        return AttributeValueWrite(definition, payload)
    }

    /**
     * Decode a storage snapshot; search policy never chooses the source value's storage shape.
     */
    protected fun decodeBag(enterprise: Long?, objectUuid: String, namespace: String,
                           bag: Map<String, Any?>, definitions: Collection<AttributeDefinition>): MutableMap<String, Any> {
        val result = LinkedHashMap<String, Any>()
        for (definition in definitions) {
            if (!definition.owners!!.contains(namespace))
                throw IllegalArgumentException("Attribute is not available for this namespace")
            var value: Any? = bag[definition.uuid!!]
            if (value == null) continue
            if (definition.encrypted) {
                if (value !is String)
                    throw IllegalStateException("Invalid encrypted attribute bag")
                value = crypto.decrypt(enterprise, objectUuid, namespace, definition.uuid, SINGLE_ITEM, value)
            }
            value = if (multiple(definition, namespace)) {
                if (value !is Collection<*>)
                    throw IllegalStateException("Invalid attribute cardinality")
                value.map { item -> AttributeValues.normalize(definition, item) }
            } else AttributeValues.normalize(definition, value)
            result[definition.key!!] = value!!
        }
        return result
    }

    final override fun read(enterprise: Long?, objectUuid: String, namespace: String, keys: Collection<String>): Map<String, Any> {
        validateAddress(enterprise, objectUuid, namespace)
        return decodeBag(enterprise, objectUuid, namespace, readBag(enterprise, objectUuid, namespace),
            keys.map { key -> definition(enterprise, key) })
    }

    companion object {
        const val SINGLE_ITEM: String = "00000000-0000-0000-0000-000000000001"
    }
}
