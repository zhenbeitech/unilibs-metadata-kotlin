package tech.zhenbei.unilibs.metadata.attribute.api.domain.resp

/**
 * 角色级字段权限覆盖。行标识为 uuid；角色以调用方传入的 roleUuid 寻址，
 * 雪花 roleId 不对外（响应行不再回显角色标识）。
 */
@JvmRecord
data class MetadataAttributePermissionResp(
    val uuid: String?,
    val fieldUuid: String?,
    val fieldName: String?,
    val objectType: String?,
    val visible: Boolean,
    val editable: Boolean
)
