package tech.zhenbei.unilibs.metadata.attribute.core.value

import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeDefinition

/**
 * A single source value or encrypted envelope. Search projections belong to consuming domains.
 */
@JvmRecord
data class AttributeValueWrite(val definition: AttributeDefinition, val bagValue: Any?)
