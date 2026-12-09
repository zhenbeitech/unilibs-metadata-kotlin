package tech.zhenbei.unilibs.metadata.taxonomy.api.service

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp.MetadataOwnerRef

/**
 * Host-owned reference resolution; metadata has no dependency on an identity provider.
 */
interface MetadataTaxonomyOwnerPort {
    fun ownerExists(enterpriseId: Long?, ownerUuid: String): Boolean

    fun findOwner(ownerUuid: String): MetadataOwnerRef?
}
