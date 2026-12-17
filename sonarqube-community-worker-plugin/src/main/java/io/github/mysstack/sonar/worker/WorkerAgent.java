package io.github.mysstack.sonar.worker;

/** The JVM adds the agent JAR to the system class path for CoreExtension discovery. */
public final class WorkerAgent {
  private WorkerAgent() {}

  public static void premain(String arguments) {
    if (arguments != null && !arguments.isEmpty()) {
      throw new IllegalArgumentException("Use SQ_CE_WORKERS instead of agent arguments");
    }
    // No class transformation. Both processes validate their configuration at startup.
    ConfiguredWorkers.readCount(System.getenv(ConfiguredWorkers.ENV));
  }
}
