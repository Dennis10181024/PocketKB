package com.pocketkb.android.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal enum class ComputeMode(val label: String) { CPU("CPU"), GPU("GPU") }
internal data class Execution(val requested: ComputeMode, val actual: ComputeMode, val fallback: String? = null) {
    val label get() = if (fallback == null) "使用 ${actual.name}" else "GPU 無法使用，已切換為 CPU"
}

// All calls run under the coordinator mutex. Never retain two live engines.
internal class BackendModel(
    private val requested: ComputeMode,
    private val open: (ComputeMode) -> ChoiceModel,
    private val notify: (Execution) -> Unit = {},
) : ChoiceModel {
    private var execution = Execution(requested, if (requested == ComputeMode.CPU) ComputeMode.CPU else ComputeMode.GPU)
    private var delegate: ChoiceModel? = try {
        open(execution.actual)
    } catch (failure: Throwable) {
        useCpu("gpu_init", failure)
    }
    init { notify(execution) }

    private fun useCpu(reason: String, failure: Throwable): ChoiceModel {
        if (execution.actual != ComputeMode.GPU || failure is CancellationException ||
            (failure !is Exception && failure !is LinkageError && failure !is OutOfMemoryError)) throw failure
        close()
        execution = Execution(requested, ComputeMode.CPU, reason)
        return open(ComputeMode.CPU)
    }

    private suspend fun <T> run(block: suspend (ChoiceModel) -> T): T {
        return try {
            block(checkNotNull(delegate))
        } catch (failure: Throwable) {
            currentCoroutineContext().ensureActive()
            val cpu = useCpu("gpu_generation", failure)
            delegate = cpu
            notify(execution)
            block(cpu)
        }
    }
    override suspend fun complete(prompt: String) = run { it.complete(prompt) }
    override suspend fun evaluate(prompt: String, maxTokens: Int): Rq1Generation =
        run { model -> model.evaluate(prompt, maxTokens).also { check(it.answer.isNotBlank()) } }
            .copy(execution = execution)

    override fun close() {
        val old = delegate
        delegate = null
        old?.close()
    }
}
