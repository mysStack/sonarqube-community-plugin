package io.github.mysstack.sonar.worker;

import java.util.ServiceLoader;
import org.sonar.core.extension.CoreExtension;

public final class WorkerTest {
  public static void main(String[] args) {
    if (ConfiguredWorkers.readCount(null) != 1 || ConfiguredWorkers.readCount(" 2 ") != 2) {
      throw new AssertionError("Default or whitespace handling failed");
    }
    for (int n = 1; n <= 10; n++) {
      if (ConfiguredWorkers.readCount(Integer.toString(n)) != n) {
        throw new AssertionError("Incorrect count for " + n);
      }
    }
    for (String invalid : new String[] {"", " ", "-1", "0", "11", "1.5", "2x", "2147483648"}) {
      try {
        ConfiguredWorkers.readCount(invalid);
        throw new AssertionError("Accepted invalid count: " + invalid);
      } catch (IllegalArgumentException expected) {
        // All invalid inputs must be rejected before the server starts.
      }
    }
    if (new ConfiguredWorkers().get() != Integer.parseInt(args[0])) {
      throw new AssertionError("Worker count did not match the environment");
    }
    long matches = ServiceLoader.load(CoreExtension.class).stream()
        .filter(provider -> provider.type() == WorkerExtension.class).count();
    if (matches != 1) {
      throw new AssertionError("Failed to discover the packaged CoreExtension");
    }
    System.out.println("Worker configuration and agent discovery OK, workers=" + args[0]);
  }
}
