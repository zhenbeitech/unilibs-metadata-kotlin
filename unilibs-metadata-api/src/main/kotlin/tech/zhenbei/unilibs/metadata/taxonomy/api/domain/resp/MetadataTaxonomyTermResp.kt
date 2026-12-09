package tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums.MetadataTaxonomy

import java.time.LocalDateTime
import java.util.List

/**
 * @param owner 词条属主引用（uuid + 姓名；staff 端口缺席/属主已删降级 null，雪花 ownerStaffId 不对外）
 */
@JvmRecord
data class MetadataTaxonomyTermResp(
    val uuid: String?,
    val taxonomy: MetadataTaxonomy?,
    val category: String?,
    val parentUuid: String?,
    val name: String?,
    val description: String?,
    val status: String?,
    val sort: Int?,
    val scope: String?,
    val owner: MetadataOwnerRef?,
    val createdAt: LocalDateTime?,
    val children: List<MetadataTaxonomyTermResp>?
)
