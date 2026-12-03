package org.liupack.varianthub.ui

import com.intellij.execution.executors.DefaultRunExecutor
import com.intellij.execution.impl.ConsoleViewImpl
import com.intellij.execution.ui.ConsoleView
import com.intellij.execution.ui.ConsoleViewContentType
import com.intellij.execution.ui.RunContentDescriptor
import com.intellij.execution.ui.RunContentManager
import com.intellij.openapi.Disposable
import com.intellij.openapi.application.ApplicationManager
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.Disposer

/**
 * 把构建输出挂到 Run 工具窗的 "VariantHub" 页。
 *
 * 线程约束：`ConsoleViewImpl` 的创建与 `showRunContent` 只能在 EDT 执行；
 * 打印可以从任意线程调用 —— 这里把文本累积后统一切到 EDT 刷新，既保证顺序又避免刷爆 EDT。
 *
 * @author LiuPack
 */
class VariantHubConsole(private val project: Project) : Disposable {

    private var console: ConsoleView? = null
    private var descriptor: RunContentDescriptor? = null
    private val pending = StringBuilder()
    private val lock = Any()
    private var flushScheduled = false

    /** 在 EDT 上创建并显示 console；后台线程调用时会阻塞等待完成。 */
    fun open() {
        val application = ApplicationManager.getApplication()
        if (application.isDispatchThread) {
            doOpen()
        } else {
            application.invokeAndWait { doOpen() }
        }
    }

    private fun doOpen() {
        if (console != null) return
        val view = ConsoleViewImpl(project, true)
        console = view
        val content = RunContentDescriptor(null, null, view.component, TITLE)
        descriptor = content
        RunContentManager.getInstance(project).showRunContent(
            DefaultRunExecutor.getRunExecutorInstance(),
            content,
            null,
        )
    }

    fun println(text: String) = enqueue(text)

    fun error(text: String) = enqueue(text)

    private fun enqueue(text: String) {
        synchronized(lock) {
            pending.append(text).append('\n')
            if (flushScheduled) return
            flushScheduled = true
        }
        ApplicationManager.getApplication().invokeLater { flush() }
    }

    private fun flush() {
        val chunk = synchronized(lock) {
            val text = pending.toString()
            pending.setLength(0)
            flushScheduled = false
            text
        }
        val view = console ?: return
        if (chunk.isNotEmpty()) {
            view.print(chunk, ConsoleViewContentType.NORMAL_OUTPUT)
        }
    }

    override fun dispose() {
        val application = ApplicationManager.getApplication()
        val release = {
            console?.let { Disposer.dispose(it) }
            console = null
            descriptor = null
        }
        if (application.isDispatchThread) release() else application.invokeLater { release() }
    }

    private companion object {
        const val TITLE = "VariantHub"
    }
}
