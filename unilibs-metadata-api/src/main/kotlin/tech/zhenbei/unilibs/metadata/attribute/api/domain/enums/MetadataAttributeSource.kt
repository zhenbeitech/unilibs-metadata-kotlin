package tech.zhenbei.unilibs.metadata.attribute.api.domain.enums

import com.fasterxml.jackson.annotation.JsonCreator
import com.fasterxml.jackson.annotation.JsonValue

/**
 * 属性来源。库存小写 code（2026-08-31 枚举小写统一，metadata_attributes.source
 * 写侧此前即 name 小写且列默认值 'custom'，无需迁移）。
 */
enum class MetadataAttributeSource(@field:JsonValue private val code: String) {
    CUSTOM("custom"),
    SYSTEM("system"),
    ;

    fun getCode(): String = code

    /**
     * 接口入参按小写 code 反序列化；未知值抛错 → Jackson 400。
     */
    companion object {
        @JsonCreator
        @JvmStatic
        fun fromCode(code: String?): MetadataAttributeSource? {
            if (code == null) {
                return null
            }
            for (source in values()) {
                if (source.code == code) {
                    return source
                }
            }
            throw IllegalArgumentException("Unknown MetadataAttributeSource code: $code")
        }

        /**
         * code 优先、枚举名兜底的宽解析（库读侧用：存量行大写枚举名兼容）；未知值抛 IAE。
         */
        @JvmStatic
        fun fromCodeOrName(value: String?): MetadataAttributeSource? {
            if (value == null || value.isEmpty()) {
                return null
            }
            for (source in values()) {
                if (source.code == value) {
                    return source
                }
            }
            return valueOf(value)
        }
    }
}
