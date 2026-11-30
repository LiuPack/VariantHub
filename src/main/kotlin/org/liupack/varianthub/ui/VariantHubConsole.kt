package org.liupack.varianthub.ui

import com.intellij.execution.ui.RunContentManager
import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.execution.impl.ConsoleViewImpl
import com.intellij.execution.ui.ConsoleView
import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.execution.ui.RunContentDescriptor
import com.intellij.openapi.Disposable
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer

/**
 * 把构建输出挂到 Run 工具窗的 "VariantHub" 页。
 */
class VariantHubConsole(private val project: Project) : Disposable {

    private val console: ConsoleView = ConsoleViewImpl(project, true)
    private var descriptor: RunContentDescriptor? = null

    fun open() {
        val content = RunContentDescriptor(null, null, console.component, TITLE)
        descriptor = content
        RunContentManager.getInstance(project).showRunContent(
            DefaultRunExecutor.getRunExecutorInstance(),
            content,
            null,
        )
    }

    fun println(text: String) {
        console.print(text + "\n", ConsoleViewContentType.NORMAL_OUTPUT)
    }

    fun error(text: String) {
        console.print(text + "\n", ConsoleViewContentType.ERROR_OUTPUT)
    }

    override fun dispose() {
        runCatching { Disposer.dispose(console) }
        descriptor = null
    }

    private companion object {
        const val TITLE = "VariantHub"
    }
}
