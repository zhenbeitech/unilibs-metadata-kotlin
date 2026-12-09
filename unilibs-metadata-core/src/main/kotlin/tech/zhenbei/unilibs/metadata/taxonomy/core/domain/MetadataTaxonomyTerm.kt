package tech.zhenbei.unilibs.metadata.taxonomy.core.domain

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums.MetadataTaxonomy

import java.time.LocalDateTime

/**
 * A term node in an enterprise's metadata taxonomy tree.
 */
class MetadataTaxonomyTerm {
    var id: Long? = null

    /**
     * 对外不透明行标识（DB uuid 列，UUIDv7）；雪花 id 仅内部使用
     */
    var uuid: String? = null
    var enterpriseId: Long? = null

    /**
     * 所属 taxonomy 命名空间；DO 侧存 String（小写 code），转换在持久化转换器
     */
    var taxonomy: MetadataTaxonomy? = null

    /**
     * taxonomy 专属扩展位（策略解释取值），引擎不解释
     */
    var category: String? = null
    var parentId: Long? = null
    var name: String? = null
    var description: String? = null

    /**
     * 词条状态；引擎不解释取值，策略负责校验
     */
    var status: String? = null
    var sort: Int = 0

    /**
     * taxonomy 专属扩展位（策略解释取值），引擎不解释
     */
    var scope: String? = null

    /**
     * 属主员工 identity uuid 锚（等保 P2 uuid 翻转）；可空 = 无属主。
     */
    var ownerIdentityUuid: String? = null
    var createdAt: LocalDateTime? = null
    var updatedAt: LocalDateTime? = null
}
