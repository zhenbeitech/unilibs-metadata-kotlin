package tech.zhenbei.unilibs.metadata.taxonomy.api.domain.snapshot

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums.MetadataTaxonomy

/**
 * 策略 SPI 用只读快照。
 */
@JvmRecord
data class MetadataTaxonomyTermSnapshot(
    val id: Long?,
    val uuid: String?,
    val enterpriseId: Long?,
    val taxonomy: MetadataTaxonomy?,
    val category: String?,
    val parentId: Long?,
    val name: String?,
    val scope: String?,
    val ownerStaffUuid: String?
)
