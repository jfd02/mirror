package java.util.concurrent

fun interface Executor {
    fun execute(command: () -> Unit)
}
