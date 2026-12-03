/**
 * @author LiuPack
 */
package org.liupack.varianthub.build

/**
 * 命令拼装结果。
 */
sealed interface GradleCommandResult {
    data class Ready(val command: GradleCommand) : GradleCommandResult

    data class Rejected(val failure: GradleCommandFailure, val detail: String) : GradleCommandResult
}
