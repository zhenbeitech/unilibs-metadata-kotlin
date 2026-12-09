package tech.zhenbei.unilibs.metadata.taxonomy.core.service

import tech.zhenbei.unilibs.rest.problem.ProblemException

import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.enums.MetadataTaxonomy
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req.MetadataTaxonomyTermCreateReq
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req.MetadataTaxonomyTermQuery
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.req.MetadataTaxonomyTermUpdateReq
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp.MetadataTaxonomyTermRef
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.resp.MetadataTaxonomyTermResp
import tech.zhenbei.unilibs.metadata.taxonomy.api.domain.snapshot.MetadataTaxonomyTermSnapshot
import tech.zhenbei.unilibs.metadata.taxonomy.api.service.MetadataTaxonomyPolicy
import tech.zhenbei.unilibs.metadata.taxonomy.core.domain.MetadataTaxonomyRelationEntity
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.InMemoryMetadataTaxonomyRelationRepository
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.InMemoryMetadataTaxonomyTermRepository
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyTermCriteria
import tech.zhenbei.unilibs.metadata.taxonomy.core.repository.MetadataTaxonomyTermRepository

import org.junit.jupiter.api.Test

import java.util.function.Function

import java.time.LocalDateTime

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy

class DefaultMetadataTaxonomyServiceTest {

    companion object {
        private val ENTERPRISE_ID = 7L
    }

    @Test
    fun createsRootAndNestedChild() {
        val repository = InMemoryMetadataTaxonomyTermRepository()
        val service = service(repository)
        val rootUuid = create(service, null, "根目录", null, null, 0)
        // 插入顺序 B(2) → A(1)：tree 必须按 sort 重排，证明排序是服务端职责
        val childB = create(service, rootUuid, "子类B", null, null, 2)
        val childA = create(service, rootUuid, "子类A", null, null, 1)
        val grandUuid = create(service, childA, "孙类", null, null, 0)
        // 另一 taxonomy 的根不得混入 TAG 树
        create(service, ENTERPRISE_ID, MetadataTaxonomy.fromCode("project")!!, null, "项目根", null, null, 0)

        val tree = service.tree(ENTERPRISE_ID, MetadataTaxonomy.TAG)

        assertThat(tree).hasSize(1)
        val root = tree[0]
        assertThat(root.uuid).isEqualTo(rootUuid)
        assertThat(root.taxonomy).isEqualTo(MetadataTaxonomy.TAG)
        assertThat(root.status).isEqualTo("ACTIVE")
        assertThat(root.sort).isZero()
        assertThat(root.children).extracting(Function { resp: MetadataTaxonomyTermResp -> resp.uuid }).containsExactly(childA, childB)
        assertThat(root.children!![0].name).isEqualTo("子类A")
        assertThat(root.children!![0].parentUuid).isEqualTo(rootUuid)
        assertThat(root.children!![0].children!!)
                .extracting(Function { resp: MetadataTaxonomyTermResp -> resp.uuid })
                .containsExactly(grandUuid)
        assertThat(root.children!![1].children).isEmpty()

        assertThat(service.tree(ENTERPRISE_ID, MetadataTaxonomy.fromCode("project")!!)).hasSize(1)
    }

    @Test
    fun rejectsParentOfAnotherTaxonomy() {
        val service = service(InMemoryMetadataTaxonomyTermRepository())
        val projectRoot = create(service, ENTERPRISE_ID, MetadataTaxonomy.fromCode("project")!!, null, "项目根", null, null, 0)

        assertThatThrownBy { create(service, ENTERPRISE_ID, MetadataTaxonomy.fromCode("content_catalog")!!,
                projectRoot, "目录", null, null, 0) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("taxonomy")
    }

    @Test
    fun allowsMixedCategoryParenting() {
        val service = service(InMemoryMetadataTaxonomyTermRepository())

        // 2026-10-10 标签中枢裁定：category 一致性下沉命名空间 Policy，引擎核心不再一刀切——
        // tag 命名空间的 group 节点下建 tag 叶（mixed category）必须放行
        val groupNode = create(service, null, "客户等级", "group", null, 0)
        val tagLeaf = create(service, groupNode, "一般", "tag", null, 0)
        assertThat(tagLeaf).isNotBlank()
        assertThat(service.tree(ENTERPRISE_ID, MetadataTaxonomy.TAG).first().children)
                .extracting(Function { resp: MetadataTaxonomyTermResp -> resp.category })
                .containsExactly("tag")

        // 同 category 可挂；category 为空（引擎不解释）也可挂——既有语义不变
        assertThat(create(service, groupNode, "同组子", "group", null, 0)).isNotBlank()
        assertThat(create(service, groupNode, "无类目子", null, null, 0)).isNotBlank()
    }

    @Test
    fun rejectsCycleOnUpdate() {
        val service = service(InMemoryMetadataTaxonomyTermRepository())
        val root = create(service, null, "root", null, null, 0)
        val child = create(service, root, "child", null, null, 0)
        val grandchild = create(service, child, "grandchild", null, null, 0)

        // child 挂到自己的子孙 grandchild 下 → 环
        assertThatThrownBy { service.updateTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, child,
                MetadataTaxonomyTermUpdateReq(grandchild, "child", null, null)) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("descendant")
        // child 挂到自己 → 同样拒绝
        assertThatThrownBy { service.updateTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, child,
                MetadataTaxonomyTermUpdateReq(child, "child", null, null)) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("descendant")
        // 合法移动：grandchild 挂到 root 下
        service.updateTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, grandchild,
                MetadataTaxonomyTermUpdateReq(root, "grandchild", null, null))
        assertThat(service.tree(ENTERPRISE_ID, MetadataTaxonomy.TAG).first().children)
                .extracting(Function { resp: MetadataTaxonomyTermResp -> resp.uuid })
                .containsExactly(child, grandchild)
    }

    @Test
    fun rejectsDepthBeyondTen() {
        val service = service(InMemoryMetadataTaxonomyTermRepository())
        var parent: String? = null
        var depth10: String? = null
        for (level in 1..10) {
            depth10 = create(service, parent, "L$level", null, null, 0)
            parent = depth10
        }
        val detached = create(service, null, "detached", null, null, 0)
        val depth10Uuid = depth10

        // 第 10 层下再挂子 → 深度 11 > 10
        assertThatThrownBy { service.updateTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, detached,
                MetadataTaxonomyTermUpdateReq(depth10Uuid, "detached", null, null)) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("depth")

        // 边界：第 9 层下挂子 → 深度 10 恰好合法
        var parent9: String? = null
        var depth9: String? = null
        for (level in 1..9) {
            depth9 = create(service, parent9, "M$level", null, null, 0)
            parent9 = depth9
        }
        val detached2 = create(service, null, "detached2", null, null, 0)
        service.updateTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, detached2,
                MetadataTaxonomyTermUpdateReq(depth9, "detached2", null, null))
        assertThat(service.resolveTermId(ENTERPRISE_ID, MetadataTaxonomy.TAG, detached2)).isNotNull()
    }

    @Test
    fun rejectsCreateBeyondDepthTen() {
        val service = service(InMemoryMetadataTaxonomyTermRepository())
        var parent: String? = null
        var depth10: String? = null
        for (level in 1..10) {
            depth10 = create(service, parent, "L$level", null, null, 0)
            parent = depth10
        }
        val depth10Uuid = depth10

        // 第 10 层下直接建子 → 深度 11 > 10（创建路径与移动路径同样受 spec §4 深度上限约束）
        assertThatThrownBy { create(service, depth10Uuid, "L11", null, null, 0) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("depth")

        // 边界：第 9 层下建子 → 深度 10 恰好合法
        var parent9: String? = null
        var depth9: String? = null
        for (level in 1..9) {
            depth9 = create(service, parent9, "M$level", null, null, 0)
            parent9 = depth9
        }
        assertThat(create(service, depth9, "M10", null, null, 0)).isNotBlank()
    }

    @Test
    fun rejectsDeleteWhenChildrenExist() {
        val service = service(InMemoryMetadataTaxonomyTermRepository())
        val root = create(service, null, "root", null, null, 0)
        val child = create(service, root, "child", null, null, 0)

        assertThatThrownBy { service.deleteTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, root) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("child")
        // 叶子可删；删完父节点成为叶子
        service.deleteTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, child)
        service.deleteTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, root)
        assertThat(service.tree(ENTERPRISE_ID, MetadataTaxonomy.TAG)).isEmpty()
    }

    @Test
    fun rejectsDeleteWhenActiveBindingExists() {
        val termRepository = InMemoryMetadataTaxonomyTermRepository()
        val relationRepository = InMemoryMetadataTaxonomyRelationRepository()
        val service = DefaultMetadataTaxonomyService(
                termRepository, listOf(), null, relationRepository)
        val uuid = create(service, null, "标签", null, null, 0)
        val termId = termRepository.findByUuid(ENTERPRISE_ID, uuid).orElseThrow().id

        // 仓储直存一条指向该词条的活跃绑定（撤标不删行：unbound_at 为空即活跃）
        val relation = MetadataTaxonomyRelationEntity()
        relation.enterpriseId = ENTERPRISE_ID
        relation.objectType = "customer"
        relation.objectId = 100L
        relation.termId = termId
        relation.source = "console"
        relationRepository.save(relation)

        // 活跃守卫 400：文案用 uuid（对外不回显内部 id）
        assertThatThrownBy { service.deleteTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, uuid) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("词条存在活跃绑定，须先解绑: " + uuid)
        assertThat(termRepository.findByUuid(ENTERPRISE_ID, uuid)).isPresent()

        // 解绑（写 unbound_at）后活跃守卫放行，但历史守卫接棒：留史行使物理删除必撞
        // relation 硬外键，曾被打过标的词条一律拒绝删除（文案同样用 uuid）
        relation.unboundAt = LocalDateTime.now()
        relationRepository.update(relation)
        assertThatThrownBy { service.deleteTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, uuid) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("词条存在绑定历史，不可删除: " + uuid)
        assertThat(termRepository.findByUuid(ENTERPRISE_ID, uuid)).isPresent()
    }

    @Test
    fun deletesTermWithoutAnyBindingHistory() {
        val termRepository = InMemoryMetadataTaxonomyTermRepository()
        val relationRepository = InMemoryMetadataTaxonomyRelationRepository()
        val service = DefaultMetadataTaxonomyService(
                termRepository, listOf(), null, relationRepository)
        val neverBound = create(service, null, "从未绑定", null, null, 0)
        val otherTerm = create(service, null, "他词条", null, null, 0)
        val otherTermId = termRepository.findByUuid(ENTERPRISE_ID, otherTerm).orElseThrow().id

        // 他词条的历史绑定不影响本词条：从未被绑定过的词条可直接物理删除
        val relation = MetadataTaxonomyRelationEntity()
        relation.enterpriseId = ENTERPRISE_ID
        relation.objectType = "customer"
        relation.objectId = 100L
        relation.termId = otherTermId
        relation.source = "console"
        relationRepository.save(relation)

        service.deleteTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, neverBound)
        assertThat(termRepository.findByUuid(ENTERPRISE_ID, neverBound)).isEmpty()
    }

    @Test
    fun policyOnDeleteVetoBlocksDelete() {
        val repository = InMemoryMetadataTaxonomyTermRepository()
        val policy = FakePolicy(MetadataTaxonomy.TAG)
        val veto = IllegalStateException("policy veto")
        policy.onDeleteVeto = veto
        val service = service(repository, policy)
        val uuid = create(service, null, "root", null, null, 0)
        val termId = repository.findByUuid(ENTERPRISE_ID, uuid).orElseThrow().id

        assertThatThrownBy { service.deleteTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, uuid) }
                .isSameAs(veto)
        // 词条仍在库里，未被物理删除
        assertThat(repository.findByUuid(ENTERPRISE_ID, uuid)).isPresent()
        assertThat(policy.onDeleteIds).containsExactly(termId)
    }

    @Test
    fun policyValidateSaveReceivesSnapshots() {
        val repository = InMemoryMetadataTaxonomyTermRepository()
        // 模拟 content 策略语义：个人 scope 词条不得挂在企业 scope 父下
        val policy: FakePolicy = object : FakePolicy(MetadataTaxonomy.fromCode("content_catalog")!!) {
            override fun validateSave(enterpriseId: Long?, term: MetadataTaxonomyTermSnapshot,
                                     parent: MetadataTaxonomyTermSnapshot?) {
                super.validateSave(enterpriseId, term, parent)
                if ("ENTERPRISE" == parent!!.scope && "PERSONAL" == term.scope) {
                    throw IllegalStateException("scope mismatch")
                }
            }
        }
        val service = service(repository, policy)
        val parentUuid = create(service, ENTERPRISE_ID, MetadataTaxonomy.fromCode("content_catalog")!!,
                null, "企业库", null, "ENTERPRISE", 0)
        val parentId = repository.findByUuid(ENTERPRISE_ID, parentUuid).orElseThrow().id

        assertThatThrownBy { create(service, ENTERPRISE_ID, MetadataTaxonomy.fromCode("content_catalog")!!,
                parentUuid, "个人项", null, "PERSONAL", 0) }
                .isInstanceOf(IllegalStateException::class.java)
                .hasMessageContaining("scope")
        // 策略否决发生在 save 之前：PERSONAL 词条不得落库
        assertThat(repository.query(ENTERPRISE_ID, MetadataTaxonomyTermCriteria(
                MetadataTaxonomy.fromCode("content_catalog"), null, "PERSONAL", null, null, null))).isEmpty()
        // 快照内容：term 与 parent 均已填充
        assertThat(policy.validateSaveParents).hasSize(1)
        assertThat(policy.validateSaveParents[0]!!.id).isEqualTo(parentId)
        assertThat(policy.validateSaveParents[0]!!.scope).isEqualTo("ENTERPRISE")
        assertThat(policy.validateSaveTerms).hasSize(1)
        assertThat(policy.validateSaveTerms[0].scope).isEqualTo("PERSONAL")
        assertThat(policy.validateSaveTerms[0].name).isEqualTo("个人项")
        assertThat(policy.validateSaveTerms[0].taxonomy).isEqualTo(MetadataTaxonomy.fromCode("content_catalog"))
        // scope 一致时可正常保存
        assertThat(create(service, ENTERPRISE_ID, MetadataTaxonomy.fromCode("content_catalog"),
                parentUuid, "企业项", null, "ENTERPRISE", 0)).isNotBlank()
    }

    @Test
    fun resolveTermIdReturnsInternalId() {
        val repository = InMemoryMetadataTaxonomyTermRepository()
        val service = service(repository)
        val uuid = create(service, null, "root", null, null, 0)
        val internalId = repository.findByUuid(ENTERPRISE_ID, uuid).orElseThrow().id

        assertThat(service.resolveTermId(ENTERPRISE_ID, MetadataTaxonomy.TAG, uuid)).isEqualTo(internalId)
    }

    @Test
    fun resolveTermIdNotFoundThrows() {
        val service = service(InMemoryMetadataTaxonomyTermRepository())
        val uuid = create(service, null, "root", null, null, 0)

        assertThatThrownBy { service.resolveTermId(ENTERPRISE_ID, MetadataTaxonomy.TAG, "missing") }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("not found")
        // taxonomy 不匹配同样视为不存在
        assertThatThrownBy { service.resolveTermId(ENTERPRISE_ID, MetadataTaxonomy.fromCode("project")!!, uuid) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("not found")
    }

    @Test
    fun findRefsMapsUuidAndNameAndSkipsMissing() {
        val repository = InMemoryMetadataTaxonomyTermRepository()
        val service = service(repository)
        val uuidA = create(service, null, "甲", null, null, 0)
        val uuidB = create(service, null, "乙", null, null, 0)
        val idA = repository.findByUuid(ENTERPRISE_ID, uuidA).orElseThrow().id
        val idB = repository.findByUuid(ENTERPRISE_ID, uuidB).orElseThrow().id

        val refs = service.findRefs(listOf(idA!!, 999L, idB!!))

        assertThat(refs).containsOnlyKeys(idA, idB)
        assertThat(refs[idA]!!.uuid).isEqualTo(uuidA)
        assertThat(refs[idA]!!.name).isEqualTo("甲")
        assertThat(refs[idB]!!.name).isEqualTo("乙")
        assertThat(service.findRefs(listOf())).isEmpty()
        assertThat(service.findRefs(null)).isEmpty()
    }

    @Test
    fun assertReferenceChecksEnterpriseTaxonomyCategory() {
        val repository = InMemoryMetadataTaxonomyTermRepository()
        val service = service(repository)
        val uuid = create(service, null, "类目", "A", null, 0)
        val termId = repository.findByUuid(ENTERPRISE_ID, uuid).orElseThrow().id

        // null termId 放行；完全匹配放行；category 参数为 null 跳过该项校验
        service.assertReference(ENTERPRISE_ID, MetadataTaxonomy.TAG, "A", null)
        service.assertReference(ENTERPRISE_ID, MetadataTaxonomy.TAG, "A", termId)
        service.assertReference(ENTERPRISE_ID, MetadataTaxonomy.TAG, null, termId)

        assertThatThrownBy { service.assertReference(8L, MetadataTaxonomy.TAG, "A", termId) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("enterprise")
        assertThatThrownBy { service.assertReference(ENTERPRISE_ID, MetadataTaxonomy.fromCode("project")!!, "A", termId) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("taxonomy")
        assertThatThrownBy { service.assertReference(ENTERPRISE_ID, MetadataTaxonomy.TAG, "B", termId) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("category")
        assertThatThrownBy { service.assertReference(ENTERPRISE_ID, MetadataTaxonomy.TAG, "A", 999L) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("not found")
    }

    @Test
    fun findTermReturnsNullOnMismatch() {
        val repository = InMemoryMetadataTaxonomyTermRepository()
        val service = service(repository)
        val uuid = create(service, null, "root", null, null, 0)
        val termId = repository.findByUuid(ENTERPRISE_ID, uuid).orElseThrow().id

        val found = service.findTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, termId)
        assertThat(found).isNotNull()
        assertThat(found!!.uuid).isEqualTo(uuid)
        assertThat(service.findTerm(8L, MetadataTaxonomy.TAG, termId)).isNull()
        assertThat(service.findTerm(ENTERPRISE_ID, MetadataTaxonomy.fromCode("project")!!, termId)).isNull()
        assertThat(service.findTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, 999L)).isNull()
        assertThat(service.findTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, null)).isNull()
    }

    @Test
    fun listFiltersByParentQueryAndReturnsEmptyForUnknownParent() {
        val service = service(InMemoryMetadataTaxonomyTermRepository())
        val rootA = create(service, null, "根A", "TYPE_A", null, 0)
        create(service, rootA, "甲类", "TYPE_A", "ENTERPRISE", 0)
        val rootB = create(service, null, "根B", "TYPE_B", null, 0)
        create(service, rootB, "乙类", "TYPE_B", "PERSONAL", 0)

        // 按 parentUuid 平铺取直接子词条
        assertThat(service.list(ENTERPRISE_ID, MetadataTaxonomy.TAG,
                MetadataTaxonomyTermQuery(rootA, null, null, null, null)))
                .hasSize(1)
                .extracting(Function { resp: MetadataTaxonomyTermResp -> resp.name })
                .containsExactly("甲类")
        // 按 q 大小写不敏感包含
        assertThat(service.list(ENTERPRISE_ID, MetadataTaxonomy.TAG,
                MetadataTaxonomyTermQuery(null, null, null, null, "甲")))
                .extracting(Function { resp: MetadataTaxonomyTermResp -> resp.name })
                .containsExactly("甲类")
        // 组合 category + scope
        assertThat(service.list(ENTERPRISE_ID, MetadataTaxonomy.TAG,
                MetadataTaxonomyTermQuery(null, "TYPE_B", "PERSONAL", null, null)))
                .extracting(Function { resp: MetadataTaxonomyTermResp -> resp.name })
                .containsExactly("乙类")
        // parentUuid 查不到 → 空表
        assertThat(service.list(ENTERPRISE_ID, MetadataTaxonomy.TAG,
                MetadataTaxonomyTermQuery("no-such-uuid", null, null, null, null))).isEmpty()
        // 无过滤条件 → 全量
        assertThat(service.list(ENTERPRISE_ID, MetadataTaxonomy.TAG,
                MetadataTaxonomyTermQuery(null, null, null, null, null))).hasSize(4)
    }

    @Test
    fun getTermReturnsRespAndThrowsNotFoundOnMismatch() {
        val repository = InMemoryMetadataTaxonomyTermRepository()
        val service = service(repository)
        val uuid = create(service, null, "root", null, null, 0)
        val termId = repository.findByUuid(ENTERPRISE_ID, uuid).orElseThrow().id
        // 更新：改名 + 移动 + sort
        service.updateTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, uuid,
                MetadataTaxonomyTermUpdateReq(null, "改名", "描述", 5))

        val resp = service.getTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, uuid)
        assertThat(resp.name).isEqualTo("改名")
        assertThat(resp.description).isEqualTo("描述")
        assertThat(resp.sort).isEqualTo(5)
        assertThat(resp.parentUuid).isNull()

        assertThatThrownBy { service.getTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, "missing") }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("not found")
        assertThatThrownBy { service.getTerm(8L, MetadataTaxonomy.TAG, uuid) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("not found")
        assertThatThrownBy { service.getTerm(ENTERPRISE_ID, MetadataTaxonomy.fromCode("project")!!, uuid) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("not found")
        assertThat(repository.findById(termId)).isPresent()
    }

    @Test
    fun updateRejectsParentOfAnotherTaxonomy() {
        val service = service(InMemoryMetadataTaxonomyTermRepository())
        val projectRoot = create(service, ENTERPRISE_ID, MetadataTaxonomy.fromCode("project")!!, null, "项目根", null, null, 0)
        val term = create(service, null, "词条", null, null, 0)

        assertThatThrownBy { service.updateTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG, term,
                MetadataTaxonomyTermUpdateReq(projectRoot, "词条", null, null)) }
                .isInstanceOf(ProblemException::class.java)
                .hasMessageContaining("taxonomy")
    }

    private fun service(repository: MetadataTaxonomyTermRepository,
                        vararg policies: MetadataTaxonomyPolicy): DefaultMetadataTaxonomyService {
        val registered = ArrayList<MetadataTaxonomyPolicy>(policies.toList())
        for (code in listOf("project", "content_catalog", "livecode_group")) {
            val taxonomy = MetadataTaxonomy.fromCode(code)
            if (registered.none { p -> p.taxonomy() == taxonomy })
                registered.add(FakePolicy(taxonomy!!))
        }
        return DefaultMetadataTaxonomyService(repository, registered)
    }

    private fun create(service: DefaultMetadataTaxonomyService, parentUuid: String?, name: String?,
                       category: String?, scope: String?, sort: Int?): String {
        return service.createTerm(ENTERPRISE_ID, MetadataTaxonomy.TAG,
                MetadataTaxonomyTermCreateReq(parentUuid, name, null, category, scope, null, sort))
    }

    private fun create(service: DefaultMetadataTaxonomyService, enterpriseId: Long?,
                       taxonomy: MetadataTaxonomy?, parentUuid: String?, name: String?,
                       category: String?, scope: String?, sort: Int?): String {
        return service.createTerm(enterpriseId, taxonomy!!,
                MetadataTaxonomyTermCreateReq(parentUuid, name, null, category, scope, null, sort))
    }

    /**
     * 记录型 fake 策略：默认无否决；测试按需注入 onDelete 否决或覆写 validateSave。
     * （open：policyValidateSaveReceivesSnapshots 以匿名子类覆写 validateSave，Java 匿名继承语义。）
     */
    private open class FakePolicy(private val taxonomyValue: MetadataTaxonomy) : MetadataTaxonomyPolicy {
        val validateSaveTerms = ArrayList<MetadataTaxonomyTermSnapshot>()
        val validateSaveParents = ArrayList<MetadataTaxonomyTermSnapshot?>()
        val onDeleteIds = ArrayList<Long?>()
        var onDeleteVeto: RuntimeException? = null

        override fun taxonomy(): MetadataTaxonomy {
            return taxonomyValue
        }

        override fun validateSave(enterpriseId: Long?, term: MetadataTaxonomyTermSnapshot,
                                 parent: MetadataTaxonomyTermSnapshot?) {
            validateSaveTerms.add(term)
            validateSaveParents.add(parent)
        }

        override fun onDelete(enterpriseId: Long?, termId: Long?) {
            onDeleteIds.add(termId)
            if (onDeleteVeto != null) {
                throw onDeleteVeto!!
            }
        }
    }
}
