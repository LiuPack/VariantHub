/**
 * @author LiuPack
 */
package org.liupack.varianthub.build

/**
 * 命令拼装失败的原因。
 */
enum class GradleCommandFailure {
    ROOT_MISSING,
    WRAPPER_MISSING,
    NO_TASKS,
    FORBIDDEN_ARGUMENT,
}
