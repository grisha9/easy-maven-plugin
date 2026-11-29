package ru.rzn.gmyasoedov.gmaven.project.externalSystem.service

import com.intellij.openapi.externalSystem.model.ExternalSystemException
import com.intellij.openapi.externalSystem.model.LocationAwareExternalSystemException
import com.intellij.openapi.externalSystem.service.notification.ExternalSystemNotificationExtension
import com.intellij.openapi.externalSystem.service.notification.NotificationData
import com.intellij.openapi.externalSystem.service.notification.callback.OpenExternalSystemSettingsCallback
import com.intellij.openapi.project.Project
import com.intellij.openapi.util.registry.Registry
import ru.rzn.gmyasoedov.gmaven.GMavenConstants
import ru.rzn.gmyasoedov.gmaven.project.externalSystem.notification.OpenGMavenSettingsCallback
import ru.rzn.gmyasoedov.gmaven.project.externalSystem.notification.ShowFullLogCallback
import ru.rzn.gmyasoedov.gmaven.server.MavenTaskFailedException
import ru.rzn.gmyasoedov.gmaven.utils.MavenLog

class GMavenNotificationExtension : ExternalSystemNotificationExtension {

    override fun getTargetExternalSystemId() = GMavenConstants.SYSTEM_ID

    override fun customize(
        notificationData: NotificationData, project: Project, externalProjectPath: String, error: Throwable?
    ) {
        printError(error)
        val e = (error as? ExternalSystemException) ?: return
        for (fix in e.quickFixes) {
            if (OpenGMavenSettingsCallback.ID == fix) {
                notificationData.setListener(OpenGMavenSettingsCallback.ID, OpenGMavenSettingsCallback(project))
            } else if (ShowFullLogCallback.ID == fix) {
                notificationData.setListener(ShowFullLogCallback.ID, ShowFullLogCallback(project))
            } else if (OpenExternalSystemSettingsCallback.ID == fix) {
                val linkedProjectPath =
                    if (e is LocationAwareExternalSystemException) e.filePath else null
                notificationData.setListener(
                    OpenExternalSystemSettingsCallback.ID,
                    OpenExternalSystemSettingsCallback(project, GMavenConstants.SYSTEM_ID, linkedProjectPath)
                )
            }
        }
    }

    /**
     * Failed Maven task: do not create a separate failure node in the Run tool window,
     * so the root node with the full Maven log stays selected.
     */
    override fun isInternalError(error: Throwable): Boolean {
        return generateSequence(error) { it.cause }.take(10).any { it is MavenTaskFailedException }
    }

    private fun printError(error: Throwable?) {
        if (!Registry.`is`("gmaven.show.all.errors")) return
        if (error?.stackTrace?.any { it.className.contains("ru.rzn.gmyasoedov.gmaven") } == true) {
            MavenLog.LOG.error(error)
        }
    }
}