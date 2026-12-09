package tech.zhenbei.unilibs.metadata.attribute.api.domain.resp

@JvmRecord
data class MetadataAttributeMappingResp(
    val uuid: String?,
    val sourceObjectType: String?,
    val sourceScene: String?,
    val sourceFieldUuid: String?,
    val sourceFieldName: String?,
    val targetObjectType: String?,
    val targetScene: String?,
    val targetFieldUuid: String?,
    val targetFieldName: String?,
    val triggerEvent: String?,
    val enabled: Boolean
)
