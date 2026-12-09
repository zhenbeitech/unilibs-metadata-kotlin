package tech.zhenbei.unilibs.metadata.attribute.api.support

import tech.zhenbei.unilibs.rest.problem.ProblemException

import java.util.NoSuchElementException

/**
 * Factory for metadata-attribute business exceptions. Mirrors the `*Exceptions`
 * helpers used by the staff / content modules so call sites stay clean.
 */
object MetadataAttributeExceptions {

    @JvmStatic
    fun badRequest(message: String): ProblemException {
        return ProblemException.badRequest(message)
    }

    /**
     * 「按 uuid 找不到」统一 404（§八.3 resolve/orElseThrow 约定）：经
     * UniExceptionControllerAdvice 的 NoSuchElementException 映射出口，此前误用
     * badRequest(400) 的 uuid 定位失败全部收回。
     */
    @JvmStatic
    fun notFound(message: String): NoSuchElementException {
        return NoSuchElementException(message)
    }

    @JvmStatic
    fun conflict(message: String): ProblemException {
        return ProblemException.conflict(message)
    }
}
