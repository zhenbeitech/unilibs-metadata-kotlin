package tech.zhenbei.unilibs.metadata.attribute.core.service

import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeCategory
import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeSource
import tech.zhenbei.unilibs.metadata.attribute.api.domain.enums.MetadataAttributeValueType
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeApplicationUpsertReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeCreateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeMappingCreateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeMappingUpdateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeOptionCreateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeOptionUpdateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributePermissionUpsertReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.req.MetadataAttributeUpdateReq
import tech.zhenbei.unilibs.metadata.attribute.api.domain.resp.MetadataAttributeAccessResp
import tech.zhenbei.unilibs.metadata.attribute.api.domain.resp.MetadataAttributeApplicationResp
import tech.zhenbei.unilibs.metadata.attribute.api.domain.resp.MetadataAttributeMappingResp
import tech.zhenbei.unilibs.metadata.attribute.api.domain.resp.MetadataAttributeOptionResp
import tech.zhenbei.unilibs.metadata.attribute.api.domain.resp.MetadataAttributePermissionResp
import tech.zhenbei.unilibs.metadata.attribute.api.domain.resp.MetadataAttributeResp
import tech.zhenbei.unilibs.metadata.attribute.api.service.MetadataAttributeDefinitionService
import tech.zhenbei.unilibs.metadata.attribute.api.support.MetadataAttributeExceptions
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeApplication
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeDefinition
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeMapping
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributeOption
import tech.zhenbei.unilibs.metadata.attribute.core.model.MetadataAttributePermission
import tech.zhenbei.unilibs.metadata.attribute.core.repository.MetadataAttributeDefinitionRepository
import tech.zhenbei.unilibs.metadata.attribute.core.value.AttributePolicyReader
import tech.zhenbei.unilibs.metadata.attribute.api.value.AttributeDefinition
import tech.zhenbei.unilibs.metadata.spi.MetadataUnitOfWork

import java.util.HashSet
import java.util.LinkedHashMap
import java.util.Locale
import java.util.Objects
import java.util.Optional
import java.util.UUID
import java.util.function.Function

abstract class AbstractMetadataAttributeDefinitionService(
    @JvmField protected val repository: MetadataAttributeDefinitionRepository,
    @JvmField protected val transactions: MetadataUnitOfWork
) : MetadataAttributeDefinitionService {

    protected open fun defaultNamespace(): String {
        return "default"
    }

    final override fun createAttribute(enterpriseId: Long?, req: MetadataAttributeCreateReq): String {
        // 显式 <String>：避免对平台类型泛型返回值插入非空断言（保持 Java 版可回传 null uuid 的语义）。
        return transactions.required<String> {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            Objects.requireNonNull(req, "req")
            val fieldKey = requireText(req.fieldKey, "fieldKey")
            val displayName = requireText(req.displayName, "displayName")
            if (req.valueType == null) {
                throw MetadataAttributeExceptions.badRequest("valueType 不能为空")
            }
            if (fieldKey.length > 128) {
                throw MetadataAttributeExceptions.badRequest("fieldKey 不能超过 128 个字符")
            }
            val duplicated = repository.listAttributes(enterpriseId).any { field -> fieldKey == field.fieldKey }
            if (duplicated) {
                throw MetadataAttributeExceptions.badRequest("字段标识已存在: " + fieldKey)
            }
            val field = MetadataAttributeDefinition()
            field.enterpriseId = enterpriseId
            field.fieldKey = fieldKey
            field.displayName = displayName
            val category = req.category
            field.category = (if (category == null) MetadataAttributeCategory.EXTENSION else category).getCode()
            field.valueType = req.valueType!!.getCode()
            field.metadataJson = if (req.metadataJson == null) "{}" else req.metadataJson
            if (enterpriseId == null) throw MetadataAttributeExceptions.badRequest("系统共享字段由初始化种子维护")
            readPolicy(field, field.metadataJson)
            val source = req.source
            field.source = (if (source == null) MetadataAttributeSource.CUSTOM else source).getCode()
            field.sequence = if (req.sequence == null) nextSequence(enterpriseId) else req.sequence
            repository.insertField(field)
            // 2026-10-28 Java→Kotlin 转写：原样返回可能为 null 的 uuid（未回填 uuid 的仓储契约外
            // mock 路径），经平台类型穿透保持与 Java 版一致的返回语义。
            Objects.toString(field.uuid, null)
        }
    }

    override fun getAttribute(enterpriseId: Long?, fieldUuid: String): MetadataAttributeResp {
        return toResp(enterpriseId, requireField(enterpriseId, fieldUuid), applications(enterpriseId))
    }

    override fun listAttributes(enterpriseId: Long?, objectType: String?, scene: String?): List<MetadataAttributeResp> {
        val applications = applications(enterpriseId)
        return repository.listAttributes(enterpriseId).stream()
            .filter { field -> objectType == null || applications.any { application ->
                Objects.equals(application.fieldId, field.id)
                        && normalizeObjectType(objectType) == application.objectType
                        && (scene == null || normalize(scene) == application.scene) } }
            .map { field -> toResp(enterpriseId, field, applications) }
            .toList()
    }

    final override fun updateAttribute(enterpriseId: Long?, fieldUuid: String, req: MetadataAttributeUpdateReq) {
        transactions.required {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            val existing = lockField(enterpriseId, fieldUuid)
            requireMutable(existing)
            applyUpdate(existing, req)
            null
        }
    }

    private fun applyUpdate(existing: MetadataAttributeDefinition, req: MetadataAttributeUpdateReq) {
        if (req.metadataJson != null) {
            val policy = readPolicy(existing, req.metadataJson)
            if (repository.hasValues(existing.uuid) && readPolicy(existing, existing.metadataJson) != policy)
                throw MetadataAttributeExceptions.badRequest("已有值的字段策略需要受控重建，不能直接修改")
        }
        val patch = MetadataAttributeDefinition()
        patch.id = existing.id
        patch.uuid = existing.uuid
        if (req.displayName != null) {
            patch.displayName = requireText(req.displayName, "displayName")
        }
        if (req.sequence != null) {
            patch.sequence = req.sequence
        }
        patch.metadataJson = req.metadataJson
        repository.updateAttribute(patch)
    }

    final override fun mergeAttributeMetadata(enterpriseId: Long?, fieldUuid: String, metadataPatch: String) {
        transactions.required {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            val existing = lockField(enterpriseId, fieldUuid)
            requireMutable(existing)
            val merged = AttributePolicyReader.mergeMetadata(
                existing.metadataJson, metadataPatch)
            applyUpdate(existing, MetadataAttributeUpdateReq(null, null, merged))
            null
        }
    }

    final override fun deleteAttribute(enterpriseId: Long?, fieldUuid: String) {
        transactions.required {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            val field = lockField(enterpriseId, fieldUuid)
            val applied = applications(enterpriseId).any { application -> Objects.equals(application.fieldId, field.id) }
            if (applied) {
                throw MetadataAttributeExceptions.badRequest("字段仍在业务场景中使用，请先移除全部字段应用")
            }
            requireMutable(field)
            if (repository.hasValues(field.uuid))
                throw MetadataAttributeExceptions.badRequest("字段仍有属性值，请先通过业务命令清理")
            repository.listOptions(field.id).forEach { option -> repository.softDeleteOption(option.id) }
            repository.listMappings(enterpriseId)
                .filter { mapping -> Objects.equals(mapping.sourceFieldId, field.id)
                        || Objects.equals(mapping.targetFieldId, field.id) }
                .forEach { mapping -> repository.deleteMapping(mapping.id) }
            repository.deletePermissionsByField(enterpriseId, field.id)
            repository.softDeleteField(field.id)
            null
        }
    }

    final override fun createOption(enterpriseId: Long?, fieldUuid: String, req: MetadataAttributeOptionCreateReq): String {
        return transactions.required<String> {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            val field = lockField(enterpriseId, fieldUuid)
            requireOptionCatalog(enterpriseId, field)
            val option = MetadataAttributeOption()
            option.enterpriseId = enterpriseId
            option.fieldId = field.id
            option.optionLabel = requireText(req.optionLabel, "optionLabel")
            option.optionValue = requireText(req.optionValue, "optionValue")
            option.sequence = if (req.sequence == null) repository.listOptions(field.id).size else req.sequence
            repository.insertOption(option)
            Objects.toString(option.uuid, null)
        }
    }

    final override fun updateOption(enterpriseId: Long?, optionUuid: String, req: MetadataAttributeOptionUpdateReq) {
        transactions.required {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            val existing = requireOption(enterpriseId, optionUuid)
            requireOptionCatalog(enterpriseId, lockFieldById(enterpriseId, existing.fieldId))
            val patch = MetadataAttributeOption()
            patch.id = existing.id
            if (req.optionLabel != null)
                patch.optionLabel = requireText(req.optionLabel, "optionLabel")
            if (req.optionValue != null)
                patch.optionValue = requireText(req.optionValue, "optionValue")
            if (req.sequence != null)
                patch.sequence = req.sequence
            repository.updateOption(patch)
            null
        }
    }

    final override fun deleteOption(enterpriseId: Long?, optionUuid: String) {
        transactions.required {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            val option = requireOption(enterpriseId, optionUuid)
            val field = lockFieldById(enterpriseId, option.fieldId)
            requireOptionCatalog(enterpriseId, field)
            val policy = readPolicy(field, field.metadataJson)
            if (repository.optionHasValues(option.id) || policy.encrypted && repository.hasValues(field.uuid))
                throw MetadataAttributeExceptions.badRequest("选项仍被属性值引用，不可删除")
            repository.softDeleteOption(option.id)
            null
        }
    }

    override fun getAttributeByOption(enterpriseId: Long?, optionUuid: String): MetadataAttributeResp {
        val option = requireOption(enterpriseId, optionUuid)
        val field = repository.findField(enterpriseId, option.fieldId)
            .orElseThrow { MetadataAttributeExceptions.notFound("自定义字段不存在: " + option.fieldId) }
        return toResp(enterpriseId, field, applications(enterpriseId))
    }

    final override fun upsertApplication(enterpriseId: Long?, fieldUuid: String, objectType: String?,
                                         scene: String?, req: MetadataAttributeApplicationUpsertReq) {
        transactions.required {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            val field = lockField(enterpriseId, fieldUuid)
            if (objectType == null)
                throw MetadataAttributeExceptions.badRequest("objectType 不能为空")
            val normalizedScene = normalizeRequired(scene, "scene")
            val application = application(enterpriseId, field.id, normalizeObjectType(objectType), normalizedScene)
                .orElseGet { MetadataAttributeApplication() }
            if (enterpriseId == null) throw MetadataAttributeExceptions.badRequest("系统场景默认值由初始化种子维护")
            if (application.enterpriseId == null) {
                application.id = null
                application.uuid = null
                application.createdAt = null
                application.updatedAt = null
                application.deletedAt = null
            }
            val insert = application.id == null
            application.enterpriseId = enterpriseId
            application.fieldId = field.id
            application.objectType = normalizeObjectType(objectType)
            application.scene = normalizedScene
            val displayArea = req.displayArea
            application.displayArea = if (displayArea == null || displayArea.isBlank())
                "main" else normalize(displayArea)
            application.visible = req.visible
            application.editable = req.editable
            application.required = req.required
            application.filterable = req.filterable
            application.sequence = if (req.sequence == null) field.sequence else req.sequence
            if (insert)
                repository.insertApplication(application)
            else
                repository.updateApplication(application)
            null
        }
    }

    final override fun deleteApplication(enterpriseId: Long?, fieldUuid: String, objectType: String?, scene: String?) {
        transactions.required {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            val field = lockField(enterpriseId, fieldUuid)
            application(enterpriseId, field.id, normalizeObjectType(objectType), normalizeRequired(scene, "scene"))
                .filter { application -> Objects.equals(application.enterpriseId, enterpriseId) }
                .ifPresent { application -> repository.softDeleteApplication(application.id) }
            null
        }
    }

    override fun listPermissions(enterpriseId: Long?, objectType: String?,
                                 roleId: Long?): List<MetadataAttributePermissionResp> {
        if (objectType == null) {
            throw MetadataAttributeExceptions.badRequest("objectType 不能为空")
        }
        val fields = repository.listAttributes(enterpriseId).associateBy { it.id!! }
        return repository.listPermissions(enterpriseId, normalizeObjectType(objectType), roleId)
            .filter { permission -> fields.containsKey(permission.fieldId!!) }
            .map { permission -> toPermissionResp(permission, fields[permission.fieldId!!]!!) }
            .toList()
    }

    final override fun upsertPermission(enterpriseId: Long?, fieldUuid: String, objectType: String?,
                                        roleId: Long?, req: MetadataAttributePermissionUpsertReq) {
        transactions.required {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            Objects.requireNonNull(req, "req")
            if (objectType == null)
                throw MetadataAttributeExceptions.badRequest("objectType 不能为空")
            if (roleId == null || roleId <= 0)
                throw MetadataAttributeExceptions.badRequest("roleId 必须为正数")
            val field = lockField(enterpriseId, fieldUuid)
            requireAppliedToObject(enterpriseId, field, objectType)
            val permission = repository
                .findPermission(enterpriseId, field.id, normalizeObjectType(objectType), roleId)
                .orElseGet { MetadataAttributePermission() }
            val insert = permission.id == null
            permission.enterpriseId = enterpriseId
            permission.fieldId = field.id
            permission.objectType = normalizeObjectType(objectType)
            permission.roleId = roleId
            permission.visible = req.visible
            permission.editable = req.visible && req.editable
            if (insert)
                repository.insertPermission(permission)
            else
                repository.updatePermission(permission)
            null
        }
    }

    final override fun deletePermission(enterpriseId: Long?, fieldUuid: String, objectType: String?, roleId: Long?) {
        transactions.required {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            if (objectType == null)
                throw MetadataAttributeExceptions.badRequest("objectType 不能为空")
            val field = lockField(enterpriseId, fieldUuid)
            repository.findPermission(enterpriseId, field.id, normalizeObjectType(objectType), roleId)
                .ifPresent { permission -> repository.deletePermission(permission.id) }
            null
        }
    }

    override fun resolveAccess(enterpriseId: Long?, fieldUuid: String,
                               objectType: String?, scene: String?,
                               roleIds: Collection<Long>?): MetadataAttributeAccessResp {
        if (objectType == null)
            throw MetadataAttributeExceptions.badRequest("objectType 不能为空")
        val field = requireField(enterpriseId, fieldUuid)
        val application = application(enterpriseId, field.id,
            normalizeObjectType(objectType), normalizeRequired(scene, "scene"))
            .orElseThrow { MetadataAttributeExceptions.badRequest("字段尚未应用到所选场景") }
        if (roleIds == null || roleIds.isEmpty()) {
            val visible = java.lang.Boolean.TRUE == application.visible
            return MetadataAttributeAccessResp(visible, visible && java.lang.Boolean.TRUE == application.editable)
        }
        val requestedRoles = HashSet(roleIds)
        val overrides = repository
            .listPermissions(enterpriseId, normalizeObjectType(objectType), null)
            .filter { permission -> Objects.equals(permission.fieldId, field.id) }
            .filter { permission -> permission.roleId != null && requestedRoles.contains(permission.roleId!!) }
            .toList()
        val overrideByRole = overrides.associateBy { it.roleId!! }
        val inheritedVisible = java.lang.Boolean.TRUE == application.visible
        val inheritedEditable = inheritedVisible && java.lang.Boolean.TRUE == application.editable
        val visible = requestedRoles.any { roleId ->
            val override = overrideByRole[roleId]
            if (override == null) inheritedVisible else java.lang.Boolean.TRUE == override.visible
        }
        val editable = visible && requestedRoles.any { roleId ->
            val override = overrideByRole[roleId]
            if (override == null) inheritedEditable
            else inheritedEditable && java.lang.Boolean.TRUE == override.visible
                    && java.lang.Boolean.TRUE == override.editable
        }
        return MetadataAttributeAccessResp(visible, editable)
    }

    final override fun createMapping(enterpriseId: Long?, req: MetadataAttributeMappingCreateReq): String {
        return transactions.required<String> {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            if (req.sourceObjectType == null || req.targetObjectType == null) {
                throw MetadataAttributeExceptions.badRequest("映射的源和目标业务对象不能为空")
            }
            val locked = HashMap<String, MetadataAttributeDefinition>()
            listOf(req.sourceFieldUuid, req.targetFieldUuid).distinct()
                .sortedWith(compareBy { it!! })
                .forEach { uuid -> locked[uuid!!] = lockField(enterpriseId, uuid) }
            val source = locked[req.sourceFieldUuid!!]
            val target = locked[req.targetFieldUuid!!]
            if (source!!.valueType != target!!.valueType) {
                throw MetadataAttributeExceptions.badRequest("只能映射相同值类型的字段")
            }
            requireApplied(enterpriseId, source, req.sourceObjectType, req.sourceScene)
            requireApplied(enterpriseId, target, req.targetObjectType, req.targetScene)
            val mapping = MetadataAttributeMapping()
            mapping.enterpriseId = enterpriseId
            mapping.sourceObjectType = normalizeObjectType(req.sourceObjectType)
            mapping.sourceScene = normalizeRequired(req.sourceScene, "sourceScene")
            mapping.sourceFieldId = source.id
            mapping.targetObjectType = normalizeObjectType(req.targetObjectType)
            mapping.targetScene = normalizeRequired(req.targetScene, "targetScene")
            mapping.targetFieldId = target.id
            mapping.triggerEvent = normalizeRequired(req.triggerEvent, "triggerEvent")
            mapping.enabled = req.enabled
            repository.insertMapping(mapping)
            Objects.toString(mapping.uuid, null)
        }
    }

    override fun listMappings(enterpriseId: Long?): List<MetadataAttributeMappingResp> {
        val fields = repository.listAttributes(enterpriseId).associateBy { it.id!! }
        return repository.listMappings(enterpriseId)
            .filter { mapping -> fields.containsKey(mapping.sourceFieldId!!) && fields.containsKey(mapping.targetFieldId!!) }
            .map { mapping -> toMappingResp(mapping, fields) }
            .toList()
    }

    final override fun updateMapping(enterpriseId: Long?, mappingUuid: String, req: MetadataAttributeMappingUpdateReq) {
        transactions.required {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            val existing = requireMapping(enterpriseId, mappingUuid)
            if (req.enabled == null)
                return@required null
            val patch = MetadataAttributeMapping()
            patch.id = existing.id
            patch.enabled = req.enabled
            repository.updateMapping(patch)
            null
        }
    }

    final override fun deleteMapping(enterpriseId: Long?, mappingUuid: String) {
        transactions.required {
            if (enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统配置由初始化种子维护，企业标识不能为空")
            repository.deleteMapping(requireMapping(enterpriseId, mappingUuid).id)
            null
        }
    }

    override fun getMapping(enterpriseId: Long?, mappingUuid: String): MetadataAttributeMappingResp {
        val mapping = requireMapping(enterpriseId, mappingUuid)
        val fields = repository.listAttributes(enterpriseId).associateBy { it.id!! }
        return toMappingResp(mapping, fields)
    }

    @JvmSuppressWildcards
    override fun mapValues(enterpriseId: Long?, sourceObjectType: String?,
                           sourceScene: String?, triggerEvent: String?, sourceValues: Map<String, Any>?,
                           targetObjectType: String?): Map<String, Any> {
        if (sourceValues == null || sourceValues.isEmpty())
            return java.util.Map.of()
        val fields = repository.listAttributes(enterpriseId).associateBy { it.id!! }
        val result = LinkedHashMap<String, Any>()
        repository.listMappings(enterpriseId)
            .filter { mapping -> java.lang.Boolean.TRUE == mapping.enabled }
            .filter { mapping -> normalizeObjectType(sourceObjectType) == mapping.sourceObjectType }
            .filter { mapping -> normalize(sourceScene) == mapping.sourceScene }
            .filter { mapping -> normalize(triggerEvent) == mapping.triggerEvent }
            .filter { mapping -> normalizeObjectType(targetObjectType) == mapping.targetObjectType }
            .forEach { mapping ->
                val source = fields[mapping.sourceFieldId!!]
                val target = fields[mapping.targetFieldId!!]
                if (source != null && target != null && source.uuid != null && sourceValues.containsKey(source.uuid)) {
                    result[target.uuid!!] = sourceValues[source.uuid]!!
                }
            }
        return result
    }

    private fun toResp(enterpriseId: Long?, field: MetadataAttributeDefinition, applications: List<MetadataAttributeApplication>): MetadataAttributeResp {
        val applied = applications
            .filter { application -> Objects.equals(application.fieldId, field.id) }
            .map { application -> toApplicationResp(application) }
        val options = repository.listOptions(field.id)
            .filter { option -> Objects.equals(option.enterpriseId, enterpriseId) }
            .map { option -> MetadataAttributeOptionResp(option.uuid, option.optionLabel,
                option.optionValue, option.sequence) }
        return MetadataAttributeResp(field.uuid, field.fieldKey,
            field.displayName, enumValue(Function { value: String -> MetadataAttributeCategory.fromCodeOrName(value) }, field.category, MetadataAttributeCategory.EXTENSION),
            enumValue(Function { value: String -> MetadataAttributeValueType.fromCodeOrName(value) }, field.valueType, MetadataAttributeValueType.TEXT),
            enumValue(Function { value: String -> MetadataAttributeSource.fromCodeOrName(value) }, field.source, MetadataAttributeSource.CUSTOM),
            field.sequence, if (field.metadataJson == null) "{}" else field.metadataJson, applied, options, if (field.enterpriseId == null) "system" else "enterprise")
    }

    private fun toApplicationResp(application: MetadataAttributeApplication): MetadataAttributeApplicationResp {
        val sequence = application.sequence
        return MetadataAttributeApplicationResp(application.uuid,
            normalizeObjectType(application.objectType), application.scene,
            application.displayArea, java.lang.Boolean.TRUE == application.visible,
            java.lang.Boolean.TRUE == application.editable, java.lang.Boolean.TRUE == application.required,
            java.lang.Boolean.TRUE == application.filterable, if (sequence == null) 0 else sequence)
    }

    private fun toMappingResp(mapping: MetadataAttributeMapping, fields: Map<Long, MetadataAttributeDefinition>): MetadataAttributeMappingResp {
        val source = fields[mapping.sourceFieldId!!]!!
        val target = fields[mapping.targetFieldId!!]!!
        return MetadataAttributeMappingResp(mapping.uuid, normalizeObjectType(mapping.sourceObjectType),
            mapping.sourceScene, source.uuid, source.displayName,
            normalizeObjectType(mapping.targetObjectType), mapping.targetScene,
            target.uuid, target.displayName, mapping.triggerEvent, java.lang.Boolean.TRUE == mapping.enabled)
    }

    private fun toPermissionResp(permission: MetadataAttributePermission, field: MetadataAttributeDefinition): MetadataAttributePermissionResp {
        return MetadataAttributePermissionResp(permission.uuid, field.uuid, field.displayName,
            normalizeObjectType(permission.objectType),
            java.lang.Boolean.TRUE == permission.visible, java.lang.Boolean.TRUE == permission.editable)
    }

    private fun requireField(enterpriseId: Long?, uuid: String?): MetadataAttributeDefinition {
        return repository.findField(enterpriseId, requireText(uuid, "fieldUuid"))
            .orElseThrow { MetadataAttributeExceptions.notFound("自定义字段不存在: " + uuid) }
    }

    private fun requireOption(enterpriseId: Long?, uuid: String?): MetadataAttributeOption {
        return repository.findOption(enterpriseId, requireText(uuid, "optionUuid"))
            .orElseThrow { MetadataAttributeExceptions.notFound("字段选项不存在: " + uuid) }
    }

    private fun requireMapping(enterpriseId: Long?, uuid: String?): MetadataAttributeMapping {
        return repository.findMapping(enterpriseId, requireText(uuid, "mappingUuid"))
            .orElseThrow { MetadataAttributeExceptions.notFound("字段映射不存在: " + uuid) }
    }

    private fun requireApplied(enterpriseId: Long?, field: MetadataAttributeDefinition, objectType: String?, scene: String?) {
        if (application(enterpriseId, field.id, normalizeObjectType(objectType),
                normalizeRequired(scene, "scene")).isEmpty) {
            throw MetadataAttributeExceptions.badRequest("字段「" + field.displayName + "」尚未应用到所选场景")
        }
    }

    private fun requireAppliedToObject(enterpriseId: Long?, field: MetadataAttributeDefinition, objectType: String?) {
        val applied = applications(enterpriseId).any { application -> Objects.equals(application.fieldId, field.id)
                && normalizeObjectType(objectType) == application.objectType }
        if (!applied) {
            throw MetadataAttributeExceptions.badRequest("字段「" + field.displayName + "」尚未应用到所选业务对象")
        }
    }

    private fun nextSequence(enterpriseId: Long?): Int {
        return (repository.listAttributes(enterpriseId).map { it.sequence }
            .filterNotNull().maxOrNull() ?: -1) + 1
    }

    private fun lockField(enterprise: Long?, uuid: String?): MetadataAttributeDefinition {
        return repository.lockField(enterprise, requireText(uuid, "fieldUuid"))
            .orElseThrow { MetadataAttributeExceptions.notFound("自定义字段不存在: " + uuid) }
    }

    private fun lockFieldById(enterprise: Long?, id: Long?): MetadataAttributeDefinition {
        val field = repository.findField(enterprise, id).orElseThrow { MetadataAttributeExceptions.notFound("自定义字段不存在") }
        return lockField(enterprise, field.uuid)
    }

    private fun requireOptionCatalog(enterprise: Long?, field: MetadataAttributeDefinition) {
        if (enterprise == null || field.enterpriseId != null && enterprise != field.enterpriseId)
            throw MetadataAttributeExceptions.badRequest("选项目录不属于当前企业")
        val policy = readPolicy(field, field.metadataJson)
        if (policy.type != AttributeDefinition.Type.ENUM || !policy.codes!!.isEmpty())
            throw MetadataAttributeExceptions.badRequest("此字段不使用企业选项目录")
    }

    private fun applications(enterprise: Long?): List<MetadataAttributeApplication> {
        val raw = repository.listApplications(enterprise)
        val effective = LinkedHashMap<List<Any?>, MetadataAttributeApplication>()
        raw.filter { a -> a.enterpriseId == null }.forEach { a -> effective[listOf(a.fieldId, a.objectType, a.scene)] = a }
        raw.filter { a -> Objects.equals(a.enterpriseId, enterprise) }.forEach { a -> effective[listOf(a.fieldId, a.objectType, a.scene)] = a }
        return effective.values.toList()
    }

    private fun application(enterprise: Long?, field: Long?, objectType: String?, scene: String?): Optional<MetadataAttributeApplication> {
        val found = applications(enterprise).firstOrNull { a -> Objects.equals(a.fieldId, field)
                && Objects.equals(a.objectType, objectType) && Objects.equals(a.scene, scene) }
        return Optional.ofNullable(found).map { a ->
            val copy = MetadataAttributeApplication()
            copy.id = a.id
            copy.uuid = a.uuid
            copy.enterpriseId = a.enterpriseId
            copy.fieldId = a.fieldId
            copy.objectType = a.objectType
            copy.scene = a.scene
            copy.displayArea = a.displayArea
            copy.visible = a.visible
            copy.editable = a.editable
            copy.required = a.required
            copy.filterable = a.filterable
            copy.sequence = a.sequence
            copy.deletedAt = a.deletedAt
            copy.createdAt = a.createdAt
            copy.updatedAt = a.updatedAt
            copy
        }
    }

    protected open fun readPolicy(field: MetadataAttributeDefinition, json: String?): AttributeDefinition {
        return AttributePolicyReader.read(
            if (field.uuid == null) UUID.randomUUID().toString() else field.uuid, field.fieldKey, field.valueType, json,
            defaultNamespace())
    }

    companion object {
        /**
         * object_type 归一（2026-10-18 词根开放收口）：trim + 小写——库值/入参均按小写 code
         * 存储与比较，存量行的大写枚举名兜底同此归一。引擎不解释 object_type 语义。
         */
        private fun normalizeObjectType(value: String?): String? {
            return if (value == null) null else value.trim().lowercase(Locale.ROOT)
        }

        private fun requireEnumField(field: MetadataAttributeDefinition) {
            if ("select" != field.valueType && "multiselect" != field.valueType && "enum" != field.valueType) {
                throw MetadataAttributeExceptions.badRequest("只有单选或多选字段可以维护选项")
            }
        }

        private fun requireText(value: String?, name: String): String {
            if (value == null || value.isBlank())
                throw MetadataAttributeExceptions.badRequest(name + " 不能为空")
            return value.trim()
        }

        private fun normalizeRequired(value: String?, name: String): String? {
            return normalize(requireText(value, name))
        }

        /**
         * scene/display_area/trigger_event 归一（2026-08-31 枚举小写规范；2026-10-20 自大写改正）：
         * trim + 小写——库值/入参均按小写 code 存储与比较，大写入参兜底同此归一。引擎不解释场景语义。
         */
        private fun normalize(value: String?): String? {
            return if (value == null) null else value.trim().lowercase(Locale.ROOT)
        }

        /**
         * 读侧宽容解析：小写 code 优先（2026-08-31 枚举小写统一），存量行的大写枚举名兜底，
         * 解析失败回落 fallback（库值由服务写侧落，理论不脏；脏行不炸读）。
         */
        private fun <E> enumValue(parser: Function<String, E>, value: String?, fallback: E): E {
            if (value == null || value.isBlank())
                return fallback
            return try {
                parser.apply(value)
            } catch (ignored: IllegalArgumentException) {
                fallback
            }
        }

        private fun requireMutable(field: MetadataAttributeDefinition) {
            if (field.enterpriseId == null)
                throw MetadataAttributeExceptions.badRequest("系统共享字段定义不可修改或删除，请配置企业场景或权限")
        }
    }
}
