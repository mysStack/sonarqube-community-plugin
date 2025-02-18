/*
 * sonarqube-community-cluster-plugin
 * Copyright (C) 2009-2025 dumasd
 * wukai213@gmail.com
 *
 * This program is free software; you can redistribute it and/or
 * modify it under the terms of the Sonar Source-Available License Version 1, as published by SonarSource SA.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the Sonar Source-Available License for more details.
 *
 * You should have received a copy of the Sonar Source-Available License
 * along with this program; if not, see https://sonarsource.com/license/ssal/
 */
package io.github.dumasd.sonar.plugin;

import io.github.dumasd.sonar.plugin.ce.CommunityWorkerCountProvider;
import io.github.dumasd.sonar.plugin.ce.SetWorkerCountAction;
import io.github.dumasd.sonar.plugin.cluster.ComputeEngineAbstractHazelcastMember;
import io.github.dumasd.sonar.plugin.cluster.WebServerAbstractHazelcastMember;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.sonar.api.SonarQubeSide;
import org.sonar.core.extension.CoreExtension;

/**
 * @author Bruce.Wu
 * @since 2025-02-17
 */
public class CommunityClusterExtension implements CoreExtension {

  private static final Logger LOG = LoggerFactory.getLogger(CommunityClusterExtension.class);

  @Override
  public String getName() {
    return "Community Cluster Extension";
  }

  @Override
  public void load(Context context) {
    SonarQubeSide side = context.getRuntime().getSonarQubeSide();
    if (SonarQubeSide.SCANNER == side) {
      return;
    }
    LOG.info("Load CommunityClusterExtension, side: {}", side);
    if (SonarQubeSide.COMPUTE_ENGINE == side) {
      context.addExtensions(
          ComputeEngineAbstractHazelcastMember.class, CommunityWorkerCountProvider.class);
    } else {
      context.addExtensions(
          WebServerAbstractHazelcastMember.class,
          CommunityWorkerCountProvider.class,
          SetWorkerCountAction.class);
    }
  }
}
