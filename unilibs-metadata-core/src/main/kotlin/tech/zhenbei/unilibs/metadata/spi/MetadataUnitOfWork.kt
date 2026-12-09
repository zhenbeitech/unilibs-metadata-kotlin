package tech.zhenbei.unilibs.metadata.spi

import java.util.function.Supplier

/**
 * Runs a complete metadata command in the host transaction; callbacks run only after commit.
 */
interface MetadataUnitOfWork {
    fun <T> required(command: Supplier<T>): T

    fun afterCommit(notification: Runnable)

    companion object {
        /**
         * Explicit non-persistent execution for examples and in-memory fixtures only.
         */
        @JvmStatic
        fun inMemory(): MetadataUnitOfWork {
            return object : MetadataUnitOfWork {
                override fun <T> required(command: Supplier<T>): T {
                    return command.get()
                }

                override fun afterCommit(notification: Runnable) {
                    notification.run()
                }
            }
        }
    }
}
