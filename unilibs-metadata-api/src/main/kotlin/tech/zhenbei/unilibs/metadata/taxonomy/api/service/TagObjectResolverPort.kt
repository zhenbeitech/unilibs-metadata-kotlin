package tech.zhenbei.unilibs.metadata.taxonomy.api.service

/**
 * 打标对象 uuid → 域内 id 解析端口；各对象域在装配层注册实现。
 *
 * <p>门面（/api/v1/enterprise/tags/&#42;&#42;）按 [objectType] 分发解析：接口自包含、
 * 不引用引擎 biz 类型，故住 api 模块——对象域（customer 等）只依赖本 api 即可实现注册，
 * 依赖方向域 → 引擎 api 合法。无对应 resolver bean 的 object_type 请求由门面 400 拒绝。</p>
 */
interface TagObjectResolverPort {

    /**
     * 本实现负责的 object_type（小写收口）。
     */
    fun objectType(): String

    /**
     * 解析失败抛 notFound；实现须校验 enterprise 归属。
     */
    fun resolveObjectId(enterpriseId: Long?, objectUuid: String): Long?
}
