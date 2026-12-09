package tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req

import jakarta.validation.constraints.NotBlank

/**
 * parentUuid 为空 = 移到根（移动语义与 content 目录现状一致）；category/scope/ownerStaffId 建后不可改。
 */
@JvmRecord
data class MetadataTaxonomyTermUpdateReq(
    val parentUuid: String?,
    @field:NotBlank val name: String?,
    val description: String?,
    val sort: Int?
)
