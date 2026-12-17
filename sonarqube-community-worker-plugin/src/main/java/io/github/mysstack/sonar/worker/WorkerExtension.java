package io.github.mysstack.sonar.worker;

import org.sonar.api.SonarQubeSide;
import org.sonar.core.extension.CoreExtension;

public final class WorkerExtension implements CoreExtension {
  @Override
  public String getName() {
    return "Community CE Workers";
  }

  @Override
  public void load(Context context) {
    SonarQubeSide side = context.getRuntime().getSonarQubeSide();
    if (side == SonarQubeSide.COMPUTE_ENGINE || side == SonarQubeSide.SERVER) {
      context.addExtension(ConfiguredWorkers.class);
    }
  }
}
