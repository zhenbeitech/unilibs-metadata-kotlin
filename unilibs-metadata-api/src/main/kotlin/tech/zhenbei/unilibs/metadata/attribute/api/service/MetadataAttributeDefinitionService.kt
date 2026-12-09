package tech.zhenbei.unilibs.metadata.attribute.api.service

import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeApplicationUpsertReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeCreateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeMappingCreateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeMappingUpdateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeOptionCreateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeOptionUpdateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributePermissionUpsertReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeUpdateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.resp.MetadataAttributeAccessResp
import tech.zhenbei.unilibs.metadata.attribute.api.domain.resp.MetadataAttributeMappingResp
import tech.zhenbei.unilibs.metadata.attribute.api.domain.resp.MetadataAttributePermissionResp
import tech.zhenbei.unilibs.metadata.attribute.api.domain.resp.MetadataAttributeResp

/**
 * Internal reusable field capability and the backing service for system administration.
 */
interface MetadataAttributeDefinitionService {
    fun createAttribute(enterpriseId: Long?, req: MetadataAttributeCreateReq): String

    fun getAttribute(enterpriseId: Long?, fieldUuid: String): MetadataAttributeResp

    fun listAttributes(enterpriseId: Long?, objectType: String?, scene: String?): List<MetadataAttributeResp>

    fun updateAttribute(enterpriseId: Long?, fieldUuid: String, req: MetadataAttributeUpdateReq)

    /**
     * Merge an object patch under the definition lock; null members remove keys, arrays replace.
     */
    fun mergeAttributeMetadata(enterpriseId: Long?, fieldUuid: String, metadataPatch: String)

    fun deleteAttribute(enterpriseId: Long?, fieldUuid: String)

    fun createOption(enterpriseId: Long?, fieldUuid: String, req: MetadataAttributeOptionCreateReq): String

    fun updateOption(enterpriseId: Long?, optionUuid: String, req: MetadataAttributeOptionUpdateReq)

    fun deleteOption(enterpriseId: Long?, optionUuid: String)

    /**
     * Read the parent field (options embedded) that owns the option — used to echo option mutations.
     */
    fun getAttributeByOption(enterpriseId: Long?, optionUuid: String): MetadataAttributeResp {
        throw UnsupportedOperationException("getAttributeByOption not supported")
    }

    fun upsertApplication(enterpriseId: Long?, fieldUuid: String, objectType: String?,
                          scene: String?, req: MetadataAttributeApplicationUpsertReq)

    fun deleteApplication(enterpriseId: Long?, fieldUuid: String, objectType: String?, scene: String?)

    fun listPermissions(enterpriseId: Long?, objectType: String?, roleId: Long?): List<MetadataAttributePermissionResp>

    fun upsertPermission(enterpriseId: Long?, fieldUuid: String, objectType: String?,
                         roleId: Long?, req: MetadataAttributePermissionUpsertReq)

    fun deletePermission(enterpriseId: Long?, fieldUuid: String, objectType: String?, roleId: Long?)

    fun resolveAccess(enterpriseId: Long?, fieldUuid: String, objectType: String?,
                      scene: String?, roleIds: Collection<Long>?): MetadataAttributeAccessResp

    fun createMapping(enterpriseId: Long?, req: MetadataAttributeMappingCreateReq): String

    fun listMappings(enterpriseId: Long?): List<MetadataAttributeMappingResp>

    fun updateMapping(enterpriseId: Long?, mappingUuid: String, req: MetadataAttributeMappingUpdateReq)

    fun deleteMapping(enterpriseId: Long?, mappingUuid: String)

    /**
     * Read a single mapping by uuid — used to echo mapping mutations.
     */
    fun getMapping(enterpriseId: Long?, mappingUuid: String): MetadataAttributeMappingResp {
        throw UnsupportedOperationException("getMapping not supported")
    }

    /**
     * 解析源事件命中的启用映射：返回「目标字段 uuid → 值」对（引擎只算不写）。
     *
     * <p><b>触发协议（2026-10-18 收口定标）</b>：本方法无任何自动触发——由<b>源领域</b>在
     * 自己的业务事件里显式调用（事件 → 本方法 → 目标域值袋写入），三段缺一不可；
     * 未接线的源事件静默不映射（无报错），接入状态由各域自查。新对象维度接入时
     * 必须同时检查：字段是否 application 到目标场景、映射行是否配置、事件链是否接线。</p>
     */
    @JvmSuppressWildcards
    fun mapValues(enterpriseId: Long?, sourceObjectType: String?,
                  sourceScene: String?, triggerEvent: String?, sourceValues: Map<String, Any>?,
                  targetObjectType: String?): Map<String, Any>
}
