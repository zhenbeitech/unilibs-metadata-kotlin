package tech.zhenbei.unilibs.metadata.taxonomy.core.repository

/**
 * Required relation addresses never mean a wildcard, including calls without a login context.
 */
object MetadataTaxonomyRelationScope {

    @JvmStatic
    fun enterprise(enterpriseId: Long?) {
        if (enterpriseId == null || enterpriseId <= 0)
            throw IllegalArgumentException("Missing relation enterprise")
    }

    @JvmStatic
    fun `object`(enterpriseId: Long?, objectType: String?, objectId: Long?) {
        enterprise(enterpriseId)
        if (objectType == null || !objectType.matches(Regex("[a-z][a-z0-9_]{0,127}")) || objectId == null || objectId <= 0)
            throw IllegalArgumentException("Incomplete relation object address")
    }

    @JvmStatic
    fun term(enterpriseId: Long?, termId: Long?) {
        enterprise(enterpriseId)
        if (termId == null || termId <= 0) throw IllegalArgumentException("Missing relation term")
    }
}
