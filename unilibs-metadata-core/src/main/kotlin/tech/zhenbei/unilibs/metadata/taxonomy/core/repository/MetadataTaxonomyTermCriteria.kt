package tech.zhenbei.unilibs.metadata.taxonomy.core.repository

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums.MetadataTaxonomy

/**
 * 全字段可空；q 由实现做 name contains。
 */
@JvmRecord
data class MetadataTaxonomyTermCriteria(
    val taxonomy: MetadataTaxonomy?,
    val category: String?,
    val scope: String?,
    val ownerIdentityUuid: String?,
    val parentId: Long?,
    val q: String?
)
