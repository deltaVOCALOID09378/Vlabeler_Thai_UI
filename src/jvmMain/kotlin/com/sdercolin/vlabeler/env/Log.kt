package com.sdercolin.vlabeler.env

import com.sdercolin.vlabeler.flag.FeatureFlags
import com.sdercolin.vlabeler.hasUncaughtError
import com.sdercolin.vlabeler.tracking.event.FatalErrorEvent
import com.sdercolin.vlabeler.util.AppDir
import com.sdercolin.vlabeler.util.ResourcePath
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.time.Duration
import java.time.Instant
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.logging.FileHandler
import java.util.logging.Formatter
import java.util.logging.Level
import java.util.logging.LogRecord
import java.util.logging.Logger
import java.util.logging.StreamHandler

/**
 * The logger for the application.
 *
 * Maintains upstream rotating log files under [LoggingPath] and also creates a per-session
 * Markdown log (`log-dd-MM-yy_HH-mm-ss.md`) inside the portable `logs/` folder located
 * alongside the application executable so every run's operational history and errors are
 * preserved in an accessible, human-readable format.
 */
object Log {

    val LoggingPath: String = AppDir.resolve(".logs").absolutePath
    private const val INFO_LOG_FILE_NAME = "info.log"
    private const val ERROR_LOG_FILE_NAME = "error.log"
    private const val SESSION_LOGS_FOLDER_NAME = "logs"
    private val FILE_TIMESTAMP_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yy_HH-mm-ss")
    private val DISPLAY_TIMESTAMP_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yy HH:mm:ss")
    private val EVENT_TIMESTAMP_FORMATTER: DateTimeFormatter = DateTimeFormatter.ofPattern("dd-MM-yy HH:mm:ss.SSS")

    private val infoLogger = Logger.getLogger("info")
    private val errorLogger = Logger.getLogger("error")
    private val formatter = object : Formatter() {
        override fun format(record: LogRecord?): String {
            record ?: return ""
            val tag = "[${record.instant}]"
            val message = formatMessage(record)
            val lines = message.split("\n")
            val throwable = record.thrown?.stackTraceToString()
            return lines.joinToString("") { listOfNotNull(tag, it, throwable).joinToString(" ") + "\n" }
        }
    }
    private lateinit var infoFileHandler: FileHandler
    private val errorStreamHandler = StreamHandler(System.err, formatter)

    private val sessionLock = Any()
    private var sessionWriter: BufferedWriter? = null
    private var sessionStartedAt: ZonedDateTime? = null
    private val sessionClosed = AtomicBoolean(false)
    private val eventCount = AtomicInteger(0)
    private val warningCount = AtomicInteger(0)
    private val errorCount = AtomicInteger(0)
    private val fatalCount = AtomicInteger(0)

    @Volatile
    var SessionLogsPath: String = resolveAppLogsDirectory().absolutePath
        private set

    @Volatile
    var sessionLogFile: File? = null
        private set

    fun getInfoOutputStream() = FileOutputStream("$LoggingPath/$INFO_LOG_FILE_NAME", true)

    /**
     * Resolve the `logs` directory placed alongside the application executable.
     */
    internal fun resolveAppLogsDirectory(
        jpackageAppPath: String? = System.getProperty("jpackage.app-path"),
        resourcePath: String? = ResourcePath,
        userDir: String? = System.getProperty("user.dir"),
    ): File {
        val executableDir = jpackageAppPath
            ?.takeIf { it.isNotBlank() }
            ?.let { File(it).parentFile }
            ?: resourcePath
                ?.takeIf { it.isNotBlank() }
                ?.let { File(it) }
                ?.let { resDir ->
                    if (resDir.parentFile?.name.equals("app", ignoreCase = true)) {
                        resDir.parentFile?.parentFile
                    } else {
                        resDir.parentFile
                    }
                }
            ?: userDir
                ?.takeIf { it.isNotBlank() }
                ?.let { File(it) }
            ?: AppDir
        return executableDir.resolve(SESSION_LOGS_FOLDER_NAME)
    }

    /**
     * Build a Windows-safe unique session log filename `log-dd-MM-yy_HH-mm-ss.md`.
     * Uses `-` instead of `:` because `:` is an illegal filename character on Windows NTFS/FAT32.
     */
    internal fun createUniqueSessionLogFile(logsDir: File, timestamp: ZonedDateTime): File {
        val baseName = "log-${timestamp.format(FILE_TIMESTAMP_FORMATTER)}"
        var candidate = logsDir.resolve("$baseName.md")
        var suffix = 2
        while (candidate.exists()) {
            candidate = logsDir.resolve("${baseName}_$suffix.md")
            suffix++
        }
        return candidate
    }

    internal fun initSessionMarkdownLog(
        preferredDir: File = resolveAppLogsDirectory(),
        fallbackDir: File = AppDir.resolve(SESSION_LOGS_FOLDER_NAME),
        now: ZonedDateTime = ZonedDateTime.now(),
    ): File? = synchronized(sessionLock) {
        closeSessionInternal(writeFooter = false)
        sessionClosed.set(false)
        eventCount.set(0)
        warningCount.set(0)
        errorCount.set(0)
        fatalCount.set(0)
        sessionStartedAt = now

        val candidates = listOf(preferredDir, fallbackDir).distinctBy { it.absolutePath }
        for ((index, dir) in candidates.withIndex()) {
            val created = runCatching {
                if (!dir.exists()) dir.mkdirs()
                if (!dir.isDirectory) return@runCatching null
                val file = createUniqueSessionLogFile(dir, now)
                val writer = BufferedWriter(
                    OutputStreamWriter(FileOutputStream(file, true), StandardCharsets.UTF_8),
                )
                sessionWriter = writer
                sessionLogFile = file
                SessionLogsPath = dir.absolutePath
                writeSessionHeaderLocked(writer, file, now, usedFallback = index > 0, preferredDir = preferredDir)
                file
            }.getOrNull()
            if (created != null) {
                return@synchronized created
            }
        }
        null
    }

    private fun writeSessionHeaderLocked(
        writer: BufferedWriter,
        file: File,
        now: ZonedDateTime,
        usedFallback: Boolean,
        preferredDir: File,
    ) {
        val displayTime = now.format(DISPLAY_TIMESTAMP_FORMATTER)
        val flags = runCatching { FeatureFlags.all.filter { it.get() }.joinToString { it.key } }.getOrDefault("")
        val appVer = runCatching { appVersion.toString() }.getOrDefault("unknown")
        val runtimeVer = runCatching { runtimeVersion?.toString().orEmpty() }.getOrDefault("unknown")
        val currentOsInfo = runCatching { osInfo }.getOrDefault(System.getProperty("os.name").orEmpty())
        val currentLocale = runCatching { Locale.toString() }.getOrDefault("")
        val header = buildString {
            appendLine("# vLabeler Session Log — $displayTime")
            appendLine()
            appendLine("- **Application:** vLabeler v$appVer")
            appendLine("- **Started At:** $displayTime (`${now.toOffsetDateTime()}`)")
            appendLine("- **OS:** $currentOsInfo")
            appendLine("- **Java Runtime:** $runtimeVer")
            appendLine("- **Locale:** $currentLocale")
            appendLine("- **Debug Mode:** $isDebug")
            appendLine("- **Resources Dir:** `${ResourcePath ?: "N/A"}`")
            appendLine("- **App Data Dir:** `${AppDir.absolutePath}`")
            appendLine("- **Log File:** `${file.absolutePath}`")
            if (flags.isNotBlank()) {
                appendLine("- **Feature Flags:** `$flags`")
            }
            if (usedFallback) {
                appendLine(
                    "- **Storage Note:** Preferred logs directory `${preferredDir.absolutePath}` was not writable; " +
                        "using fallback directory `${file.parentFile.absolutePath}`.",
                )
            }
            appendLine()
            appendLine("---")
            appendLine()
            appendLine("## Event & Error History")
            appendLine()
        }
        writer.write(header)
        writer.flush()
    }

    private fun appendSessionEntry(level: String, message: String, isErrorBlock: Boolean = false) {
        if (muted && !isErrorBlock) return
        val timestamp = ZonedDateTime.now().format(EVENT_TIMESTAMP_FORMATTER)
        val threadName = Thread.currentThread().name
        eventCount.incrementAndGet()
        when (level) {
            "WARN" -> warningCount.incrementAndGet()
            "ERROR" -> errorCount.incrementAndGet()
            "FATAL" -> {
                errorCount.incrementAndGet()
                fatalCount.incrementAndGet()
            }
        }
        synchronized(sessionLock) {
            val writer = sessionWriter ?: return
            runCatching {
                if (isErrorBlock) {
                    writer.write("\n### [$level] $timestamp (Thread: `$threadName`)\n")
                    writer.write("```text\n")
                    writer.write(message.trimEnd())
                    writer.write("\n```\n\n")
                    writer.flush()
                } else {
                    val sanitizedLines = message.lines()
                    if (sanitizedLines.size <= 1) {
                        writer.write("- **[$timestamp]** `[$level]` ${sanitizedLines.firstOrNull().orEmpty()}\n")
                    } else {
                        writer.write("- **[$timestamp]** `[$level]` ${sanitizedLines.first()}\n")
                        for (i in 1 until sanitizedLines.size) {
                            writer.write("  ${sanitizedLines[i]}\n")
                        }
                    }
                    writer.flush()
                }
            }
        }
    }

    fun closeSession() {
        synchronized(sessionLock) {
            closeSessionInternal(writeFooter = true)
        }
    }

    private fun closeSessionInternal(writeFooter: Boolean) {
        val writer = sessionWriter ?: return
        if (writeFooter && sessionClosed.compareAndSet(false, true)) {
            runCatching {
                val endedAt = ZonedDateTime.now()
                val durationSec = sessionStartedAt?.let {
                    Duration.between(it, endedAt).seconds.coerceAtLeast(0L)
                } ?: 0L
                val status = if (hasUncaughtError || fatalCount.get() > 0) {
                    "Terminated with Uncaught Error"
                } else if (errorCount.get() > 0) {
                    "Completed with Logged Errors (${errorCount.get()})"
                } else {
                    "Clean Exit (0 Errors)"
                }
                writer.write(
                    buildString {
                        appendLine()
                        appendLine("---")
                        appendLine()
                        appendLine("## Session Summary")
                        appendLine()
                        appendLine("- **Ended At:** ${endedAt.format(DISPLAY_TIMESTAMP_FORMATTER)}")
                        appendLine("- **Duration:** ${durationSec}s")
                        appendLine("- **Status:** $status")
                        appendLine("- **Total Recorded Events:** ${eventCount.get()}")
                        appendLine("- **Warnings:** ${warningCount.get()}")
                        appendLine("- **Errors:** ${errorCount.get()}")
                        appendLine("- **Fatal / Uncaught Exceptions:** ${fatalCount.get()}")
                    },
                )
                writer.flush()
            }
        }
        runCatching { writer.close() }
        sessionWriter = null
    }

    fun init() {
        val loggingDir = File(LoggingPath)
        if (loggingDir.exists().not()) loggingDir.mkdirs()
        infoFileHandler = FileHandler("$LoggingPath/$INFO_LOG_FILE_NAME", true)
        infoFileHandler.formatter = formatter
        infoLogger.useParentHandlers = false
        infoLogger.addHandler(infoFileHandler)
        infoLogger.level = Level.INFO

        val errorHandler = FileHandler("$LoggingPath/$ERROR_LOG_FILE_NAME", true)
        errorHandler.formatter = formatter
        errorLogger.useParentHandlers = false
        errorLogger.addHandler(errorHandler)
        errorLogger.addHandler(errorStreamHandler)
        errorLogger.level = Level.SEVERE

        initSessionMarkdownLog()

        runCatching {
            Runtime.getRuntime().addShutdownHook(
                Thread({ closeSession() }, "vlabeler-log-shutdown"),
            )
        }

        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            hasUncaughtError = true
            val fullTrace = "Uncaught exception in Thread ${t.name}: ${e.stackTraceToString()}"
            infoLogger.severe(fullTrace)
            errorLogger.severe(fullTrace)
            errorStreamHandler.flush()
            appendSessionEntry("FATAL", fullTrace, isErrorBlock = true)
            fatal(e)
        }

        info("Log initialized (session log: ${sessionLogFile?.absolutePath ?: "unavailable"})")
        val flags = FeatureFlags.all.filter { it.get() }.joinToString { it.key }
        val launchInfo = mapOf(
            "javaRuntimeVersion" to runtimeVersion,
            "appVersion" to appVersion,
            "debug" to isDebug,
            "workingDir" to ResourcePath,
            "appDir" to AppDir,
            "sessionLogsDir" to SessionLogsPath,
            "locale" to Locale,
            "flags" to flags,
        )
        debug("Launched in $osInfo, ${launchInfo.entries.joinToString(", ") { "${it.key}=${it.value}" }}")
    }

    fun info(message: String) {
        infoLogger.fine(message)
        appendSessionEntry("INFO", message)
        message.lines().forEach {
            println("[${Instant.now()}] INFO: $it")
        }
    }

    fun debug(message: String) {
        infoLogger.info(message)
        appendSessionEntry("DEBUG", message)
        message.lines().forEach {
            println("[${Instant.now()}] DEBUG: $it")
        }
    }

    fun debug(exception: Throwable) {
        debug(exception.stackTraceToString())
    }

    fun warn(message: String) {
        infoLogger.warning(message)
        appendSessionEntry("WARN", message)
        message.lines().forEach {
            println("[${Instant.now()}] WARN: $it")
        }
    }

    fun recordExternalOutput(source: String, line: String) {
        appendSessionEntry(source, line)
    }

    fun error(message: String) {
        infoLogger.severe(message)
        errorLogger.severe(message)
        errorStreamHandler.flush()
        appendSessionEntry("ERROR", message, isErrorBlock = true)
    }

    fun error(exception: Throwable) {
        error(exception.stackTraceToString())
    }

    private fun fatal(exception: Throwable) {
        fatalErrorTracker?.track(
            FatalErrorEvent(
                appVersion = appVersion.toString(),
                runtime = runtimeVersion.toString(),
                osInfo = osInfo,
                isDebug = isDebug,
                locale = Locale.toString(),
                error = exception.stackTraceToString(),
            ),
        )
    }

    var fatalErrorTracker: FatalErrorTracker? = null

    fun enableFineLogging(enabled: Boolean) {
        infoLogger.level = if (enabled) Level.FINE else Level.INFO
    }

    var muted: Boolean = false
        set(value) {
            field = value
            infoLogger.level = if (value) Level.OFF else Level.INFO
            errorLogger.level = if (value) Level.OFF else Level.SEVERE
        }

    fun interface FatalErrorTracker {
        fun track(fatalErrorEvent: FatalErrorEvent)
    }
}
