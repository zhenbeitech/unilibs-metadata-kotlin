package tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req

import jakarta.validation.constraints.NotBlank

/**
 * parentUuid 为空 = 建根词条；category/scope/ownerStaffUuid 为 taxonomy 专属扩展位
 * （CONTENT_CATALOG 分别存 item_type/个人库 scope/属主），由对应策略校验。
 *
 * @param ownerStaffUuid 属主员工 uuid（引擎经 OwnerStaffPort 换算内部 id 落库；雪花 id 不进契约）
 */
@JvmRecord
data class MetadataTaxonomyTermCreateReq(
    val parentUuid: String?,
    @field:NotBlank val name: String?,
    val description: String?,
    val category: String?,
    val scope: String?,
    val ownerStaffUuid: String?,
    val sort: Int?
)
