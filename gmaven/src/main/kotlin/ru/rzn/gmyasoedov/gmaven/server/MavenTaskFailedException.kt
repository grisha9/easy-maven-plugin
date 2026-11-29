package ru.rzn.gmyasoedov.gmaven.server

import com.intellij.openapi.externalSystem.model.ExternalSystemException
import ru.rzn.gmyasoedov.gmaven.bundle.GBundle

/**
 * Maven task process finished with a non-zero exit code.
 * The reason is already present in the Maven output (root node of the build tree), so this error is treated as
 * "internal" (see [ru.rzn.gmyasoedov.gmaven.project.externalSystem.service.GMavenNotificationExtension.isInternalError])
 * and no separate failure node is added to the Run tool window: the full Maven log stays shown.
 */
class MavenTaskFailedException(exitCode: Int) :
    ExternalSystemException(GBundle.message("gmaven.notification.task.failed", exitCode.toString()))
