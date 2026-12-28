package com.sdercolin.vlabeler.util

import com.sdercolin.vlabeler.env.Log
import kotlinx.serialization.Serializable
import org.graalvm.polyglot.Context
import org.graalvm.polyglot.Engine
import org.graalvm.polyglot.HostAccess
import org.graalvm.polyglot.Source
import org.graalvm.polyglot.Value
import java.io.Closeable
import java.io.File
import java.io.OutputStream
import java.nio.charset.StandardCharsets
import java.time.Instant

/**
 * A wrapper of JavaScript engine powered by GraalVM.
 */
class JavaScript(
    private val outputStream: OutputStream = CombinedLoggingOutputStream(),
    currentWorkingDirectory: File? = null,
) : Closeable {

    private val context = Context.newBuilder("js")
        .engine(sharedEngine)
        .allowHostAccess(HostAccess.ALL)
        .allowHostClassLookup { true }
        .out(outputStream)
        .allowIO(true)
        .currentWorkingDirectory(currentWorkingDirectory?.toPath() ?: HomeDir.toPath())
        .build()

    private val bindings get() = context.getBindings("js")

    fun eval(source: String): Value? = context.eval("js", source)

    fun exec(sourceFileName: String, source: String) {
        context.eval(Source.newBuilder("js", source, sourceFileName).build())
    }

    /**
     * Execute JavaScript code in a scope. The code will be wrapped in a function and executed immediately.
     */
    fun execInScope(source: String) {
        val wrappedSource = """
            (function() {
                $source
            })()
        """.trimIndent()
        eval(wrappedSource)
    }

    /**
     * Only for primitives. For other types, use [getJson]
     */
    fun <T : Any> getOrNull(name: String, ofClass: Class<T>): T? {
        val value = bindings.getMember(name) ?: return null
        if (value.isNull) return null
        return value.`as`(ofClass)
    }

    /**
     * Only for primitives. For other types, use [getJson]
     */
    inline fun <reified T : Any> get(name: String): T {
        return requireNotNull(getOrNull(name, T::class.java))
    }

    /**
     * Only for primitives. For other types, use [getJson]
     */
    inline fun <reified T : Any> getOrNull(name: String): T? {
        return getOrNull(name, T::class.java)
    }

    /**
     * Only for primitives. For other types, use [setJson]
     */
    fun set(name: String, value: Any?) {
        bindings.putMember(name, value)
    }

    /**
     * Pass object to JavaScript via JSON serialization
     */
    inline fun <reified T : @Serializable Any> setJson(name: String, value: T) {
        set(name, value.stringifyJson())
        eval("$name = JSON.parse($name)")
    }

    /**
     * Receive object from JavaScript via JSON deserialization
     */
    inline fun <reified T : @Serializable Any> getJson(name: String): T {
        val json = eval("JSON.stringify($name)")!!.asString()
        return json.parseJson()
    }

    /**
     * Receive object from JavaScript via JSON deserialization
     */
    inline fun <reified T : @Serializable Any> getJsonOrNull(name: String): T? {
        if (!hasValue(name)) return null
        return getJson(name)
    }

    /**
     * Only for JavaScript array types with unserializable elements. For serializable types, use [getJson]
     */
    fun <T : Any> getArrayOrNull(name: String, ofClass: Class<T>): List<T>? {
        val value = bindings.getMember(name) ?: return null
        if (value.isNull) return null
        if (!value.hasArrayElements()) return null
        return List(value.arraySize.toInt()) {
            value.getArrayElement(it.toLong()).`as`(ofClass)
        }
    }

    /**
     * Only for JavaScript array types with unserializable elements. For serializable types, use [getJson]
     */
    inline fun <reified T : Any> getArray(name: String): List<T> {
        return requireNotNull(getArrayOrNull(name, T::class.java))
    }

    /**
     * Only for JavaScript array types with unserializable elements. For serializable types, use [getJson]
     */
    inline fun <reified T : Any> getArrayOrNull(name: String): List<T>? {
        return getArrayOrNull(name, T::class.java)
    }

    /**
     * Only for JavaScript array types with unserializable elements. For serializable types, use [setJson]
     */
    fun setArray(name: String, list: List<Any?>) {
        val array = eval("[]")!!
        list.forEachIndexed { index, value -> array.setArrayElement(index.toLong(), value) }
        bindings.putMember(name, array)
    }

    /**
     * Check if a variable is defined in JavaScript
     */
    fun hasValue(name: String): Boolean {
        return eval("typeof($name) == \"undefined\" || $name == null")?.asBoolean() == false
    }

    override fun close() {
        runCatching { context.close() }
        if (outputStream is CombinedLoggingOutputStream) {
            runCatching { outputStream.close() }
        }
    }

    companion object {
        private val sharedEngine: Engine by lazy {
            Engine.newBuilder()
                .option("engine.WarnInterpreterOnly", "false")
                .build()
        }
    }
}

class CombinedLoggingOutputStream : OutputStream() {

    private val info = Log.getInfoOutputStream()
    private val lineBuffer = StringBuilder()
    private var atNewLine = true

    override fun write(b: Int) {
        if (atNewLine) {
            val timeTag = "[${Instant.now()}] "
            val buf = timeTag.toByteArray(StandardCharsets.UTF_8)
            System.out.write(buf)
            info.write(buf)
        }
        System.out.write(b)
        info.write(b)
        if (b == '\n'.code) {
            val line = lineBuffer.toString().trimEnd('\r')
            lineBuffer.setLength(0)
            if (line.isNotEmpty()) {
                Log.recordExternalOutput("JS", line)
            }
            atNewLine = true
        } else {
            lineBuffer.append(b.toChar())
            atNewLine = false
        }
    }

    override fun close() {
        if (lineBuffer.isNotEmpty()) {
            Log.recordExternalOutput("JS", lineBuffer.toString().trimEnd('\r'))
            lineBuffer.setLength(0)
        }
        runCatching {
            info.flush()
            info.close()
        }
    }
}
