package tech.zhenbei.unilibs.metadata.taxonomy.core.domain

import java.time.LocalDateTime

/**
 * 业务对象 × taxonomy 词条 的绑定关系（打标本体）。
 * 撤标不删行：写 unbound_at，历史全留；同对象同词条至多一条活跃行（partial uk）。
 */
class MetadataTaxonomyRelationEntity {

    var id: Long? = null

    /**
     * 对外不透明行标识（UUIDv7）；雪花 id 仅内部使用。
     */
    var uuid: String? = null

    var enterpriseId: Long? = null

    /**
     * customer | groupchat | staff（引擎不解释，收口小写）。
     */
    var objectType: String? = null

    /**
     * 多态对象 id（各域内部雪花 id；无外键，靠服务层校验）。
     */
    var objectId: Long? = null

    /**
     * 绑定的词条（taxonomy 任意命名空间；硬外键 → metadata_taxonomy_terms.id）。
     */
    var termId: Long? = null

    /**
     * 写入方自报来源（console/ai/sync/…），引擎只存储与过滤。
     */
    var source: String? = null

    /**
     * 操作者 identity uuid 锚（等保 P2 uuid 翻转）；同步行为 NULL。
     */
    var operatorIdentityUuid: String? = null

    var boundAt: LocalDateTime? = null

    var unboundAt: LocalDateTime? = null
}
