package ru.rzn.gmyasoedov.gmaven.project.externalSystem.notification

import com.intellij.build.BuildContentManager
import com.intellij.notification.Notification
import com.intellij.notification.NotificationListener
import com.intellij.openapi.project.Project
import com.intellij.openapi.wm.ToolWindowManager
import com.intellij.util.ui.UIUtil
import java.awt.Component
import javax.swing.JTree
import javax.swing.SwingUtilities
import javax.swing.event.HyperlinkEvent
import javax.swing.tree.TreePath

/**
 * Navigates from a sync error node of the build tree (Build tool window) to the top (root) build node,
 * whose console contains the full Maven log.
 */
class ShowFullLogCallback(private val project: Project) : NotificationListener.Adapter() {

    override fun hyperlinkActivated(notification: Notification, e: HyperlinkEvent) {
        if (project.isDisposed) return
        val toolWindow = ToolWindowManager.getInstance(project)
            .getToolWindow(BuildContentManager.TOOL_WINDOW_ID) ?: return
        val contentManager = toolWindow.contentManager
        val source = e.source as? Component
        // the tab where the link was clicked, otherwise (e.g. balloon notification) the selected one
        val content = source?.let { s ->
            contentManager.contents.find { SwingUtilities.isDescendingFrom(s, it.component) }
        } ?: contentManager.selectedContent ?: return
        val tree = UIUtil.findComponentOfType(content.component, JTree::class.java) ?: return
        if (contentManager.selectedContent != content) {
            contentManager.setSelectedContent(content)
        }
        selectMainLogNode(tree)
    }

    private fun selectMainLogNode(tree: JTree) {
        val root = tree.model?.root ?: return
        val path = if (tree.isRootVisible) {
            TreePath(root)
        } else {
            val selected = tree.selectionPath
            if (selected != null && selected.pathCount > 1) {
                TreePath(arrayOf(selected.getPathComponent(0), selected.getPathComponent(1)))
            } else {
                tree.getPathForRow(0)
            }
        } ?: return
        tree.selectionPath = path
        tree.scrollPathToVisible(path)
    }

    companion object {
        const val ID = "#gmaven_show_full_log"
    }
}
