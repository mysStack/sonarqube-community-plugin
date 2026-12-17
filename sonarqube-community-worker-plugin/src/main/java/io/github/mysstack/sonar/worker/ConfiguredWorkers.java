package io.github.mysstack.sonar.worker;

import org.sonar.api.ce.ComputeEngineSide;
import org.sonar.api.server.ServerSide;
import org.sonar.ce.configuration.WorkerCountProvider;

@ComputeEngineSide
@ServerSide
public final class ConfiguredWorkers implements WorkerCountProvider {
  static final String ENV = "SQ_CE_WORKERS";
  private final int count = readCount(System.getenv(ENV));

  static int readCount(String value) {
    if (value == null) {
      return 1;
    }
    String count = value.strip();
    if (!count.matches("[1-9]|10")) {
      throw new IllegalArgumentException(ENV + " must be an integer from 1 to 10");
    }
    return Integer.parseInt(count);
  }

  @Override
  public int get() {
    return count;
  }
}
