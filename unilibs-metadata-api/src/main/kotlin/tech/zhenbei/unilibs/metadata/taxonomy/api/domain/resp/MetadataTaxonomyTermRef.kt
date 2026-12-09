package tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp

/**
 * 词条最小引用：{uuid, name}，与原 TagRef 形状一致（各域 Resp 换类型不改 JSON）。
 */
@JvmRecord
data class MetadataTaxonomyTermRef(
    val uuid: String?,
    val name: String?
)
