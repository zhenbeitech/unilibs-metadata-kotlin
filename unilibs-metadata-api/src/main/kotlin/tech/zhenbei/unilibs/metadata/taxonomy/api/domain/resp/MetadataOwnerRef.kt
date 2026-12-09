package tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp

/**
 * Metadata-owned public owner reference. Resolution belongs to the host.
 */
@JvmRecord
data class MetadataOwnerRef(
    val uuid: String?,
    val name: String?
)
