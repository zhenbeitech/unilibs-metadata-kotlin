package tech.zhenbei.unilibs.metadata.taxonomy.core.service

import tech.zhenbei.unilibs.rest.problem.ProblemException
import tech.zhenbei.unilibs.metadata.spi.MetadataUnitOfWork
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums.MetadataTaxonomy
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req.MetadataTaxonomyTermCreateReq
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req.MetadataTaxonomyTermQuery
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req.MetadataTaxonomyTermUpdateReq
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp.MetadataOwnerRef
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp.MetadataTaxonomyTermRef
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp.MetadataTaxonomyTermResp
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.snapshot.MetadataTaxonomyTermSnapshot
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyOwnerPort
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyPolicy
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyService
import tech.zhenbei.unilibs.metadata.taxonomy.api.support.MetadataTaxonomyTermExceptions
import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyTerm
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyRelationRepository
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyTermCriteria
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyTermRepository

import org.springframework.http.HttpStatus

import java.time.LocalDateTime
import java.util.ArrayList
import java.util.HashMap
import java.util.LinkedHashMap
import java.util.Objects
import java.util.stream.Collectors

/**
 * 通用 metadata 树引擎：通用父校验（同企业同 taxonomy、category 一致）、环检测、
 * 深度上限 10、有子词条或绑定（活跃/历史）拒删；taxonomy 专属语义经 [MetadataTaxonomyPolicy] 按
 * [MetadataTaxonomyPolicy.taxonomy] 分发，引擎不解释 category/scope 取值。
 */
abstract class AbstractMetadataTaxonomyService(
    @JvmField protected val repository: MetadataTaxonomyTermRepository,
    private val policies: List<MetadataTaxonomyPolicy>,
    private val ownerPort: MetadataTaxonomyOwnerPort?,
    private val relationRepository: MetadataTaxonomyRelationRepository?,
    @JvmField protected val transactions: MetadataUnitOfWork
) : MetadataTaxonomyService {

    final override fun createTerm(enterpriseId: Long?, taxonomy: MetadataTaxonomy, req: MetadataTaxonomyTermCreateReq): String {
        return transactions.required<String> {
            requireTaxonomy(taxonomy)
            repository.lockTree(enterpriseId, taxonomy)
            Objects.requireNonNull(req)
            val name = requireName(req.name)
            var parent: MetadataTaxonomyTerm? = null
            val parentUuid = blankToNull(req.parentUuid)
            if (parentUuid != null) {
                parent = requireTerm(enterpriseId, parentUuid)
                validateParent(enterpriseId, taxonomy, parent)
            }
            val term = MetadataTaxonomyTerm()
            term.enterpriseId = enterpriseId
            term.taxonomy = taxonomy
            term.category = req.category
            term.parentId = if (parent == null) null else parent.id
            term.name = name
            term.description = req.description
            term.status = STATUS_ACTIVE
            val sort = req.sort
            term.sort = if (sort == null) 0 else sort
            term.scope = req.scope
            term.ownerIdentityUuid = resolveOwnerUuid(enterpriseId, req.ownerStaffUuid)
            if (parent != null) {
                // 新词条尚无子树（heightBelow=0）：depth(parent)+1 ≤ MAX_DEPTH，spec §4 深度上限无条件适用
                requireDepthWithinLimit(enterpriseId, taxonomy, term, parent)
            }
            invokeValidateSave(taxonomy, term, parent)
            // 2026-10-28 Java→Kotlin 转写：原 Java 直接 return save(term).getUuid()（契约外
            // 未回填 uuid 的路径可返回 null），经平台类型穿透保持返回语义。
            Objects.toString(repository.save(term).uuid, null)
        }
    }

    override fun getTerm(enterpriseId: Long?, taxonomy: MetadataTaxonomy, termUuid: String): MetadataTaxonomyTermResp {
        requireTaxonomy(taxonomy)
        val term = requireTaxonomyTerm(enterpriseId, taxonomy, termUuid)
        return toResp(term, null)
    }

    override fun findTerm(enterpriseId: Long?, taxonomy: MetadataTaxonomy, termId: Long?): MetadataTaxonomyTermResp? {
        requireTaxonomy(taxonomy)
        if (termId == null) {
            return null
        }
        return repository.findById(termId)
            .filter { term -> matches(term, enterpriseId, taxonomy) }
            .map { term -> toResp(term, null) }
            .orElse(null)
    }

    override fun tree(enterpriseId: Long?, taxonomy: MetadataTaxonomy): List<MetadataTaxonomyTermResp> {
        requireTaxonomy(taxonomy)
        val all = repository.query(enterpriseId, criteria(taxonomy))
        val childrenByParent = groupChildren(all)
        val uuidsById = uuidsById(all)
        return all
            .filter { term -> term.parentId == null }
            .sortedWith(TERM_ORDER)
            .map { root -> toTreeResp(root, childrenByParent, uuidsById) }
            .toList()
    }

    override fun list(enterpriseId: Long?, taxonomy: MetadataTaxonomy,
                      query: MetadataTaxonomyTermQuery): List<MetadataTaxonomyTermResp> {
        requireTaxonomy(taxonomy)
        val effective = query ?: MetadataTaxonomyTermQuery(null, null, null, null, null)
        var parentId: Long? = null
        val parentUuid = blankToNull(effective.parentUuid)
        if (parentUuid != null) {
            val parent = repository.findByUuid(enterpriseId, parentUuid).orElse(null) ?: return listOf()
            parentId = parent.id
        }
        val terms = repository.query(enterpriseId,
            MetadataTaxonomyTermCriteria(taxonomy, effective.category, effective.scope,
                effective.ownerStaffUuid, parentId, effective.q))
        val uuidsById = uuidsById(terms)
        return terms
            .sortedWith(TERM_ORDER)
            .map { term -> toResp(term, uuidsById[term.parentId]) }
            .toList()
    }

    override fun resolveTermId(enterpriseId: Long?, taxonomy: MetadataTaxonomy, termUuid: String): Long? {
        requireTaxonomy(taxonomy)
        return requireTaxonomyTerm(enterpriseId, taxonomy, termUuid).id
    }

    override fun findRefs(termIds: Collection<Long>?): Map<Long, MetadataTaxonomyTermRef> {
        if (termIds == null || termIds.isEmpty()) {
            return mapOf()
        }
        return repository.findByIds(termIds)
            .associateBy({ it.id!! }, { term -> MetadataTaxonomyTermRef(term.uuid, term.name) })
    }

    final override fun updateTerm(enterpriseId: Long?, taxonomy: MetadataTaxonomy, termUuid: String,
                                  req: MetadataTaxonomyTermUpdateReq) {
        transactions.required {
            requireTaxonomy(taxonomy)
            repository.lockTree(enterpriseId, taxonomy)
            Objects.requireNonNull(req)
            val term = requireTaxonomyTerm(enterpriseId, taxonomy, termUuid)
            val name = requireName(req.name)
            val parentUuid = blankToNull(req.parentUuid)
            val parent = if (parentUuid == null) null else requireTerm(enterpriseId, parentUuid)
            if (parent != null) {
                rejectSelfOrDescendantParent(term, parent)
                requireDepthWithinLimit(enterpriseId, taxonomy, term, parent)
                validateParent(enterpriseId, taxonomy, parent)
            }
            term.parentId = if (parent == null) null else parent.id
            term.name = name
            term.description = req.description
            val sort = req.sort
            if (sort != null) {
                term.sort = sort
            }
            invokeValidateSave(taxonomy, term, parent)
            repository.update(term)
            null
        }
    }

    final override fun deleteTerm(enterpriseId: Long?, taxonomy: MetadataTaxonomy, termUuid: String) {
        transactions.required {
            requireTaxonomy(taxonomy)
            repository.lockTree(enterpriseId, taxonomy)
            val term = requireTaxonomyTerm(enterpriseId, taxonomy, termUuid)
            if (repository.existsByParentId(term.id)) {
                throw MetadataTaxonomyTermExceptions.badRequest(
                    "词条存在子词条，无法删除 (has child terms): " + termUuid)
            }

            // 活跃绑定守卫：词条被任一活跃绑定引用时拒绝删除（须先解绑）；relation 端口缺席时守卫降级关闭
            if (relationRepository != null && relationRepository.existsActiveByTerm(term.id)) {
                throw MetadataTaxonomyTermExceptions.badRequest(
                    "词条存在活跃绑定，须先解绑: " + termUuid)
            }

            // 绑定历史守卫：撤标留史不删行，曾被打过标（含已全部解绑）的词条物理删除必撞
            // relation 硬外键（fk_..._term 无 ON DELETE）——须整体拒绝（软退役是正经出路，波次二）
            if (relationRepository != null && relationRepository.existsByTerm(term.id)) {
                throw MetadataTaxonomyTermExceptions.badRequest(
                    "词条存在绑定历史，不可删除: " + termUuid)
            }

            val policy = policy(taxonomy)
            if (policy != null) {
                policy.onDelete(enterpriseId, term.id)
            }
            repository.deleteById(term.id)
            null
        }
    }

    override fun assertReference(enterpriseId: Long?, taxonomy: MetadataTaxonomy, category: String?, termId: Long?) {
        requireTaxonomy(taxonomy)
        if (termId == null) {
            return
        }
        val term = repository.findById(termId).orElse(null) ?: throw MetadataTaxonomyTermExceptions.notFound(termId)
        if (!Objects.equals(term.enterpriseId, enterpriseId)) {
            throw MetadataTaxonomyTermExceptions.badRequest("引用词条不属于该企业 (enterprise mismatch): " + termId)
        }
        if (!Objects.equals(term.taxonomy, taxonomy)) {
            throw MetadataTaxonomyTermExceptions.badRequest("引用词条 taxonomy 不匹配 (taxonomy mismatch): " + termId)
        }
        if (category != null && !Objects.equals(term.category, category)) {
            throw MetadataTaxonomyTermExceptions.badRequest("引用词条 category 不匹配 (category mismatch): " + termId)
        }
    }

    // ---------- 内部逻辑 ----------

    private fun requireTerm(enterpriseId: Long?, termUuid: String?): MetadataTaxonomyTerm {
        return repository.findByUuid(enterpriseId, termUuid)
            .orElseThrow { MetadataTaxonomyTermExceptions.notFound(termUuid) }
    }

    /**
     * 企业 + taxonomy 均匹配才算命中，否则一律 404（对外不暴露其他 taxonomy 的 uuid）。
     */
    private fun requireTaxonomyTerm(enterpriseId: Long?, taxonomy: MetadataTaxonomy,
                                    termUuid: String): MetadataTaxonomyTerm {
        val term = requireTerm(enterpriseId, termUuid)
        if (!matches(term, enterpriseId, taxonomy)) {
            throw MetadataTaxonomyTermExceptions.notFound(termUuid)
        }
        return term
    }

    /**
     * 环检测：从新父沿 parentId 上溯，遇 term 自身即环（断链 404）。
     */
    private fun rejectSelfOrDescendantParent(term: MetadataTaxonomyTerm, newParent: MetadataTaxonomyTerm) {
        var cursor: MetadataTaxonomyTerm? = newParent
        while (cursor != null) {
            if (Objects.equals(cursor.id, term.id)) {
                throw MetadataTaxonomyTermExceptions.badRequest(
                    "不能移动到自身或其后代 (self or descendant): " + term.uuid)
            }
            val parentId = cursor.parentId
            cursor = if (parentId == null) null
            else repository.findById(parentId)
                .orElseThrow { MetadataTaxonomyTermExceptions.notFound(parentId) }
        }
    }

    /**
     * 深度校验：depth(newParent) + 1 + height(term 子树) ≤ MAX_DEPTH。
     */
    private fun requireDepthWithinLimit(enterpriseId: Long?, taxonomy: MetadataTaxonomy,
                                        term: MetadataTaxonomyTerm, newParent: MetadataTaxonomyTerm) {
        val parentDepth = depth(newParent)
        val childrenByParent =
            groupChildren(repository.query(enterpriseId, criteria(taxonomy)))
        val subtreeHeight = heightBelow(term, childrenByParent)
        if (parentDepth + 1 + subtreeHeight > MAX_DEPTH) {
            throw MetadataTaxonomyTermExceptions.badRequest(
                "树深度超出上限 " + MAX_DEPTH + " (depth limit exceeded): " + term.uuid)
        }
    }

    /**
     * 根深度为 1，沿 parentId 上溯累加（断链 404）。
     */
    private fun depth(term: MetadataTaxonomyTerm): Int {
        var depth = 1
        var parentId = term.parentId
        while (parentId != null) {
            depth++
            val hop = parentId
            parentId = repository.findById(hop)
                .orElseThrow { MetadataTaxonomyTermExceptions.notFound(hop) }
                .parentId
        }
        return depth
    }

    private fun invokeValidateSave(taxonomy: MetadataTaxonomy, term: MetadataTaxonomyTerm,
                                   parent: MetadataTaxonomyTerm?) {
        if (parent == null) {
            return
        }
        val policy = policy(taxonomy)
        if (policy != null) {
            policy.validateSave(term.enterpriseId, snapshot(term), snapshot(parent))
        }
    }

    /**
     * 按 taxonomy() 分发策略；未注册策略的 taxonomy 无钩子（引擎通用行为兜底）。
     */
    private fun policy(taxonomy: MetadataTaxonomy): MetadataTaxonomyPolicy? {
        return policies
            .firstOrNull { policy -> Objects.equals(policy.taxonomy(), taxonomy) }
    }

    private fun toTreeResp(term: MetadataTaxonomyTerm,
                           childrenByParent: Map<Long?, List<MetadataTaxonomyTerm>>,
                           uuidsById: Map<Long?, String?>): MetadataTaxonomyTermResp {
        // api 侧 Resp 的 children 形参是上一批转写定型的 java.util.List（不可变 java 泛型，
        // Kotlin 侧任何 kotlin.collections.List 都不与其子型相容）——运行时两者擦除一致，
        // 此处按 Java 原版 stream 管线产出后经同擦除 cast 喂入。
        val children = childrenByParent
            .getOrDefault(term.id, listOf())
            .stream()
            .sorted(TERM_ORDER)
            .map { child -> toTreeResp(child, childrenByParent, uuidsById) }
            .collect(Collectors.toList())
        return toResp(term, uuidsById[term.parentId], children)
    }

    private fun toResp(term: MetadataTaxonomyTerm, parentUuid: String?): MetadataTaxonomyTermResp {
        return toResp(term, parentUuid, null)
    }

    private fun toResp(term: MetadataTaxonomyTerm, parentUuid: String?,
                       children: List<MetadataTaxonomyTermResp>?): MetadataTaxonomyTermResp {
        return MetadataTaxonomyTermResp(term.uuid, term.taxonomy, term.category,
            parentUuid, term.name, term.description, term.status, term.sort,
            term.scope, ownerRef(term.ownerIdentityUuid), term.createdAt,
            children as java.util.List<MetadataTaxonomyTermResp>?)
    }

    /**
     * 属主存在性校验（写路径）：空 uuid = 无属主（null 落库）；属主端口缺席 503；
     * uuid 解析不到（不存在/跨企业）404——不静默落空，避免词条挂到不存在的属主上。
     * 等保 P2 uuid 翻转后行内锚即 identity uuid，校验通过原样落库。
     */
    private fun resolveOwnerUuid(enterpriseId: Long?, ownerUuid: String?): String? {
        if (ownerUuid == null || ownerUuid.isBlank()) {
            return null
        }
        if (ownerPort == null) {
            throw ProblemException.serviceUnavailable(
                "MetadataTaxonomyOwnerPort is unavailable because owner resolution is not configured.")
        }
        if (!ownerPort.ownerExists(enterpriseId, ownerUuid)) {
            throw MetadataTaxonomyTermExceptions.notFound("owner " + ownerUuid)
        }
        return ownerUuid
    }

    /**
     * 属主 uuid → 对外引用（读路径；端口缺席/属主已删降级 null）。
     */
    private fun ownerRef(ownerUuid: String?): MetadataOwnerRef? {
        return if (ownerPort == null || ownerUuid == null) null else ownerPort.findOwner(ownerUuid)
    }

    private fun requireTaxonomy(taxonomy: MetadataTaxonomy) {
        if (taxonomy == null) throw MetadataTaxonomyTermExceptions.badRequest("taxonomy is required")
        val count = policies.filter { p -> Objects.equals(p.taxonomy(), taxonomy) }.size.toLong()
        if (count > 1) throw IllegalStateException("Duplicate taxonomy policy: " + taxonomy.getCode())
        if (count == 0L && MetadataTaxonomy.TAG != taxonomy)
            throw MetadataTaxonomyTermExceptions.badRequest("Unregistered taxonomy: " + taxonomy.getCode())
    }

    companion object {
        private const val MAX_DEPTH = 10
        private const val STATUS_ACTIVE = "ACTIVE"

        /**
         * 树/列表统一稳定排序：sort asc → createdAt asc → id asc（仓库顺序不保证）。sort 键 null 守卫兜底绕过引擎落库的行。
         */
        private val TERM_ORDER: Comparator<MetadataTaxonomyTerm> = Comparator
            .comparing(MetadataTaxonomyTerm::sort, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing(MetadataTaxonomyTerm::createdAt, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparing({ term: MetadataTaxonomyTerm -> term.id!! }, Comparator.naturalOrder<Long>())

        private fun matches(term: MetadataTaxonomyTerm, enterpriseId: Long?, taxonomy: MetadataTaxonomy): Boolean {
            return Objects.equals(term.enterpriseId, enterpriseId) && Objects.equals(term.taxonomy, taxonomy)
        }

        /**
         * 通用父校验：同企业、同 taxonomy 的结构性校验。category 一致性是命名空间语义——
         * 由各命名空间 Policy 自治（2026-10-10 标签中枢裁定：CONTENT_CATALOG 经
         * ContentCatalogTaxonomyPolicy 维持父子同 category，tag 命名空间允许 mixed
         * category——group 节点挂 tag 叶），引擎核心不再一刀切。
         */
        private fun validateParent(enterpriseId: Long?, taxonomy: MetadataTaxonomy,
                                   parent: MetadataTaxonomyTerm) {
            if (!Objects.equals(parent.enterpriseId, enterpriseId)) {
                throw MetadataTaxonomyTermExceptions.badRequest("父词条不属于该企业: " + parent.uuid)
            }
            if (!Objects.equals(parent.taxonomy, taxonomy)) {
                throw MetadataTaxonomyTermExceptions.badRequest(
                    "父词条 taxonomy 不匹配 (taxonomy mismatch): " + parent.taxonomy)
            }
        }

        /**
         * term 子树相对高度：叶为 0，每往下一层 +1。
         */
        private fun heightBelow(term: MetadataTaxonomyTerm, childrenByParent: Map<Long?, List<MetadataTaxonomyTerm>>): Int {
            var max = 0
            for (child in childrenByParent.getOrDefault(term.id, listOf())) {
                max = maxOf(max, heightBelow(child, childrenByParent) + 1)
            }
            return max
        }

        private fun snapshot(term: MetadataTaxonomyTerm): MetadataTaxonomyTermSnapshot {
            return MetadataTaxonomyTermSnapshot(term.id, term.uuid, term.enterpriseId,
                term.taxonomy, term.category, term.parentId, term.name,
                term.scope, term.ownerIdentityUuid)
        }

        private fun criteria(taxonomy: MetadataTaxonomy): MetadataTaxonomyTermCriteria {
            return MetadataTaxonomyTermCriteria(taxonomy, null, null, null, null, null)
        }

        private fun groupChildren(terms: List<MetadataTaxonomyTerm>): Map<Long?, List<MetadataTaxonomyTerm>> {
            val childrenByParent = HashMap<Long?, MutableList<MetadataTaxonomyTerm>>()
            for (term in terms) {
                val parentId = term.parentId
                if (parentId != null) {
                    childrenByParent.computeIfAbsent(parentId) { ArrayList<MetadataTaxonomyTerm>() }.add(term)
                }
            }
            return childrenByParent
        }

        private fun uuidsById(terms: List<MetadataTaxonomyTerm>): Map<Long?, String?> {
            val uuidsById = LinkedHashMap<Long?, String?>()
            for (term in terms) {
                uuidsById[term.id] = term.uuid
            }
            return uuidsById
        }

        private fun requireName(raw: String?): String {
            val name = if (raw == null) "" else raw.trim()
            if (name.isEmpty()) {
                throw MetadataTaxonomyTermExceptions.badRequest("name 不能为空")
            }
            return name
        }

        private fun blankToNull(raw: String?): String? {
            if (raw == null || raw.isBlank()) {
                return null
            }
            return raw.trim()
        }
    }
}
