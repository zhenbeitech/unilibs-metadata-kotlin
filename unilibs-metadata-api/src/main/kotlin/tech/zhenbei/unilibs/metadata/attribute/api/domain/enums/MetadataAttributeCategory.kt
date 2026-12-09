package tech.zhenbei.unilibs.metadata.attribute.api.domain.enums

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonValue

/**
 * Shared field classification. 库存小写 code（2026-08-31 枚举小写统一，metadata_attributes.category
 * 写侧此前即 name 小写，无需迁移）。LABEL 成员随 2026-10-10 标签中枢波次二退役
 * （标签定义归 metadata_taxonomy_terms 词条树，attributes 五表只服务非标签字段）；
 * 存量 category='label' 行由退役清单清理。
 */
enum class MetadataAttributeCategory(@field:JsonValue private val code: String) {
    BASIC("basic"),
    STAGE("stage"),
    EXTENSION("extension"),
    ;

    fun getCode(): String = code

    /**
     * 接口入参按小写 code 反序列化；未知值抛错 → Jackson 400。
     */
    companion object {
        @JsonCreator
        @JvmStatic
        fun fromCode(code: String?): MetadataAttributeCategory? {
            if (code == null) {
                return null
            }
            for (category in values()) {
                if (category.code == code) {
                    return category
                }
            }
            throw IllegalArgumentException("Unknown MetadataAttributeCategory code: $code")
        }

        /**
         * code 优先、枚举名兜底的宽解析（库读侧用：存量行大写枚举名兼容）；未知值抛 IAE。
         */
        @JvmStatic
        fun fromCodeOrName(value: String?): MetadataAttributeCategory? {
            if (value == null || value.isEmpty()) {
                return null
            }
            for (category in values()) {
                if (category.code == value) {
                    return category
                }
            }
            return valueOf(value)
        }
    }
}
