package ai.openclaw.app

import java.net.InetAddress
import java.net.ServerSocket
import java.util.concurrent.Executor
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import org.junit.Test

// Throwaway proof (never merged): how often does bindLoopbackRedirect finish on the
// launching thread without ever posting its resume to the caller dispatcher?
class ProviderBindResumeRepro {
  @Test
  fun countSynchronousCompletions() {
    val address = InetAddress.getByName("127.0.0.1")
    val runs = 2000
    var completedAtLaunchReturn = 0
    var neverPosted = 0
    repeat(runs) {
      val port = ServerSocket(0, 1, address).use { it.localPort }
      val callbacks = LinkedBlockingQueue<Runnable>()
      val caller = Executor { callbacks.add(it) }.asCoroutineDispatcher()
      val binding = CoroutineScope(caller).launch(start = CoroutineStart.UNDISPATCHED) { bindLoopbackRedirect(port)?.close() }
      if (binding.isCompleted) completedAtLaunchReturn++
      val resume = callbacks.poll(2, TimeUnit.SECONDS)
      if (resume == null) {
        neverPosted++
        check(binding.isCompleted) { "lost resume but binding not completed" }
      } else {
        binding.cancel()
        resume.run()
      }
    }
    println("REPRO runs=$runs completedAtLaunchReturn=$completedAtLaunchReturn neverPosted=$neverPosted")
  }
}
