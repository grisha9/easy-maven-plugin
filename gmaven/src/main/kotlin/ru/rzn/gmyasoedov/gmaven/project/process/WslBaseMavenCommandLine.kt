package ru.rzn.gmyasoedov.gmaven.project.process

import com.intellij.execution.configurations.GeneralCommandLine
import com.intellij.execution.wsl.WSLCommandLineOptions
import com.intellij.execution.wsl.WSLDistribution
import com.intellij.execution.wsl.WslPath
import com.intellij.openapi.externalSystem.model.ExternalSystemException
import com.intellij.openapi.externalSystem.service.execution.ExternalSystemJdkException
import com.intellij.openapi.externalSystem.service.notification.callback.OpenProjectJdkSettingsCallback
import ru.rzn.gmyasoedov.gmaven.bundle.GBundle
import ru.rzn.gmyasoedov.gmaven.project.externalSystem.notification.OpenGMavenSettingsCallback
import ru.rzn.gmyasoedov.gmaven.project.process.BaseMavenCommandLine.Companion.setupDebugParam
import ru.rzn.gmyasoedov.gmaven.project.process.BaseMavenCommandLine.Companion.setupMavenOpts
import ru.rzn.gmyasoedov.gmaven.server.GServerRequest
import ru.rzn.gmyasoedov.gmaven.util.MavenPathUtil.getExtClassesJarPathString
import ru.rzn.gmyasoedov.serverapi.GMavenServer
import java.nio.file.Path
import kotlin.io.path.absolutePathString
import kotlin.io.path.name


class WslBaseMavenCommandLine(
    private val request: GServerRequest,
    private val wslDistribution: WSLDistribution,
    private val isImport: Boolean = true
) {
    private val workingDirectory = getWorkingDirectory(request)
    val resultFilePath: Path = detectResultFilePath()

    fun getCommandLine(): GeneralCommandLine {
        val commandLine = GeneralCommandLine()
        val javaHomePath = request.settings.javaHome?.let { Path.of(it) } ?: throwWslHomeException()
        if (!isInProjectDistribution(javaHomePath)) throwWslHomeException()

        commandLine.environment["JAVA_HOME"] = wslDistribution.getWslPath(javaHomePath)
        val wslExtClassesJarPath = wslDistribution.getWslPath(Path.of(getExtClassesJarPathString()))
            ?: throwWslHomeException()
        val resultJsonFilePath = wslDistribution.getWslPath(resultFilePath)!!
        BaseMavenCommandLine.setupGmavenPluginsProperty(
            commandLine, request, isImport, resultJsonFilePath, wslExtClassesJarPath
        )
        setupMavenOpts(request, commandLine)
        setupProjectPath(commandLine, request)
        setupDebugParam(commandLine, request)

        val windowsPath = getExeMavenPath()
        if (!isInProjectDistribution(windowsPath)) {
            val message = "WSL " + GBundle.message("gmaven.notification.mvn.not.found", OpenGMavenSettingsCallback.ID)
            throw ExternalSystemException(message, OpenGMavenSettingsCallback.ID)
        }
        commandLine.exePath = wslDistribution.getWslPath(windowsPath)!!
        commandLine.workDirectory = workingDirectory.toFile()
        commandLine.isRedirectErrorStream = true
        return commandLine
    }

    /**
     * Must be called after ALL parameters and environment variables have been added to [commandLine]:
     * in non-IJent mode WSL patching rebuilds the parameter list into `wsl.exe ... sh -c "<cmd>"`,
     * so anything added afterwards would be ignored.
     */
    fun patchCommandLine(commandLine: GeneralCommandLine): GeneralCommandLine {
        // explicit Linux working directory: Windows UNC workDirectory (\\wsl$\...) is not reliably
        // translated in all launch modes; mvnw relies on cwd to locate .mvn/
        val options = WSLCommandLineOptions()
            .setRemoteWorkingDirectory(wslDistribution.getWslPath(workingDirectory))
        return wslDistribution.patchCommandLine(commandLine, request.taskId.findProject(), options)
    }

    /**
     * Checks that [windowsPath] is a WSL UNC path (`\\wsl$\...` or `\\wsl.localhost\...`) of the same distribution
     * as the project. Otherwise [WSLDistribution.getWslPath] would throw IllegalArgumentException.
     */
    private fun isInProjectDistribution(windowsPath: Path): Boolean {
        val wslPath = WslPath.parseWindowsUncPath(windowsPath.absolutePathString()) ?: return false
        return wslPath.distributionId.equals(wslDistribution.msId, ignoreCase = true)
    }

    private fun throwWslHomeException(): Nothing {
        val message = "WSL " + GBundle.message(
            "gmaven.project_jdk.not_specified", OpenProjectJdkSettingsCallback.ID
        )
        throw ExternalSystemJdkException(message, null, OpenProjectJdkSettingsCallback.ID)
    }

    private fun setupProjectPath(commandLine: GeneralCommandLine, request: GServerRequest) {
        commandLine.addParameters("-f", wslDistribution.getWslPath(request.projectPath))
    }

    private fun getExeMavenPath(): Path {
        val mavenPath = request.mavenPath
        if (mavenPath.name == "mvnd.sh") return mavenPath
        if (mavenPath.name == "mvnw") return mavenPath
        return BaseMavenCommandLine.getUnixPath(mavenPath)
    }

    private fun getWorkingDirectory(request: GServerRequest): Path {
        return if (request.projectPath.toFile().isDirectory) request.projectPath else request.projectPath.parent
    }

    private fun detectResultFilePath(): Path {
        val targetPath = workingDirectory.resolve("target")
        if (targetPath.toFile().exists()) {
            return targetPath.resolve(GMavenServer.GMAVEN_RESPONSE_POM_FILE)
        }
        return workingDirectory.resolve(GMavenServer.GMAVEN_RESPONSE_POM_FILE)
    }
}