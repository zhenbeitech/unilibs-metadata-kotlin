package tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req

/**
 * 全字段可空；q 按 name 大小写不敏感包含匹配。
 */
@JvmRecord
data class MetadataTaxonomyTermQuery(
    val parentUuid: String?,
    val category: String?,
    val scope: String?,
    val ownerStaffUuid: String?,
    val q: String?
)
