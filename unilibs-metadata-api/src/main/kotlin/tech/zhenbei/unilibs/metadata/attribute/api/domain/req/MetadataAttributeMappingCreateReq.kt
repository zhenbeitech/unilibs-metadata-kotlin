package tech.zhenbei.unilibs.metadata.attribute.api.domain.req

@JvmRecord
data class MetadataAttributeMappingCreateReq(
    val sourceObjectType: String?,
    val sourceScene: String?,
    val sourceFieldUuid: String?,
    val targetObjectType: String?,
    val targetScene: String?,
    val targetFieldUuid: String?,
    val triggerEvent: String?,
    val enabled: Boolean
)
