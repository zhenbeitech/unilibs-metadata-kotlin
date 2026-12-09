package tech.zhenbei.unilibs.metadata.attribute.core.value

import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeDefinition
import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeMask

import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import tools.jackson.databind.node.ObjectNode

import java.util.LinkedHashSet
import java.util.Locale

/**
 * Strictly validates persisted policies. Broken security policies never become plain values.
 */
object AttributePolicyReader {
    private val JSON: JsonMapper = JsonMapper.builder().findAndAddModules().build()

    @JvmStatic
    fun read(uuid: String?, key: String?, type: String?, metadata: String?): AttributeDefinition {
        return read(uuid, key, type, metadata, "default")
    }

    @JvmStatic
    fun read(uuid: String?, key: String?, type: String?, metadata: String?, defaultNamespace: String?): AttributeDefinition {
        try {
            val policy: JsonNode = if (metadata == null || metadata.isBlank()) JSON.createObjectNode() else JSON.readTree(metadata)
            if (!policy.isObject || policy.has("attribute") || policy.has("security") || policy.has("indexes")) {
                throw IllegalArgumentException("Expected a flat value policy")
            }
            val encrypted = bool(policy, "encrypted", false)
            var owners = strings(policy.path("owners"))
            if (owners.isEmpty()) owners = java.util.Set.of(defaultNamespace!!)
            val valueType = when (type) {
                "select", "multiselect", "enum" -> AttributeDefinition.Type.ENUM
                else -> AttributeDefinition.Type.valueOf(type!!.uppercase(Locale.ROOT))
            }
            val mask = policy.path("mask")
            if (!mask.isMissingNode && !mask.isObject) throw IllegalArgumentException("Invalid mask policy")
            return AttributeDefinition(uuid, key, valueType,
                bool(policy, "multiple", "multiselect" == type), encrypted,
                policy.path("normalize").asText("none"), owners,
                integer(policy, "max_length", 4096), integer(policy, "precision", 38),
                integer(policy, "scale", 10), policy.path("writer").asText("editable"),
                strings(policy.path("codes")), integer(mask, "keep_head", 0), integer(mask, "keep_tail", 0),
                AttributeMask.Mode.valueOf(
                    mask.path("mode").asText("head_tail").uppercase(Locale.ROOT)))
        } catch (ex: Exception) {
            throw IllegalArgumentException("Invalid definition policy for attribute " + key)
        }
    }

    private fun bool(node: JsonNode, key: String, fallback: Boolean): Boolean {
        val value = node.get(key) ?: return fallback
        if (!value.isBoolean) {
            throw IllegalArgumentException("Expected policy boolean")
        }
        return value.booleanValue()
    }

    private fun integer(node: JsonNode, key: String, fallback: Int): Int {
        val value = node.get(key) ?: return fallback
        if (!value.isIntegralNumber || !value.canConvertToInt()) {
            throw IllegalArgumentException("Expected policy integer")
        }
        return value.intValue()
    }

    private fun strings(array: JsonNode): Set<String> {
        val result = LinkedHashSet<String>()
        if (!array.isMissingNode && !array.isArray) {
            throw IllegalArgumentException("Expected policy array")
        }
        for (value in array) {
            if (!value.isTextual) {
                throw IllegalArgumentException("Expected policy string")
            }
            result.add(value.asText())
        }
        return result
    }

    /**
     * JSON merge patch, restricted to an object root. Preserves unrelated host/standard members.
     */
    @JvmStatic
    fun mergeMetadata(metadata: String?, patch: String?): String {
        try {
            val target = JSON.readTree(if (metadata == null || metadata.isBlank()) "{}" else metadata)
            val changes = if (patch == null) null else JSON.readTree(patch)
            if (!target.isObject || changes == null || !changes.isObject)
                throw IllegalArgumentException("Metadata merge requires object documents")
            return JSON.writeValueAsString(mergeObject(target as ObjectNode, changes))
        } catch (ex: Exception) {
            throw IllegalArgumentException("Invalid metadata merge patch", ex)
        }
    }

    private fun mergeObject(target: ObjectNode, patch: JsonNode): JsonNode {
        patch.properties().forEach { entry ->
            val value = entry.value
            if (value.isNull) target.remove(entry.key)
            else if (value.isObject) {
                val previous = target.get(entry.key)
                val obj = if (previous != null && previous.isObject)
                    previous as ObjectNode else JSON.createObjectNode()
                target.set(entry.key, mergeObject(obj, value))
            } else target.set(entry.key, value)
        }
        return target
    }
}
