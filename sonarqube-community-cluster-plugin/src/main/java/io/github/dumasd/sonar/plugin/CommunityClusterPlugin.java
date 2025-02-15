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
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.sonar.api.Plugin;
import org.sonar.api.SonarQubeSide;
import org.sonar.core.extension.CoreExtension;
import org.sonar.core.extension.PlatformLevel;

/**
 * @author Bruce.Wu
 * @since 2025-02-12
 */
@PlatformLevel(value = 1)
public class CommunityClusterPlugin implements Plugin, CoreExtension {

    private static final Logger LOG = LoggerFactory.getLogger(CommunityClusterPlugin.class);

    @Override
    public void define(Plugin.Context context) {
        LOG.info("Define plugin");
//        if (SonarQubeSide.COMPUTE_ENGINE == context.getRuntime().getSonarQubeSide()) {
//            CommunityWorkerCountProvider communityWorkerCountProvider = new CommunityWorkerCountProvider(context.getBootConfiguration());
//            context.addExtension(communityWorkerCountProvider);
//        }
    }

    @Override
    public String getName() {
        return "Community Kubernetes Plugin";
    }

    @Override
    public void load(CoreExtension.Context context) {
        LOG.info("Load core extension");
        if (context.getRuntime().getSonarQubeSide() == SonarQubeSide.SERVER) {
            context.addExtension(new CommunityClusterFeature());
        } else if (context.getRuntime().getSonarQubeSide() == SonarQubeSide.COMPUTE_ENGINE) {
            CommunityWorkerCountProvider communityWorkerCountProvider = new CommunityWorkerCountProvider(context.getBootConfiguration());
            context.addExtension(communityWorkerCountProvider);
        }
    }

}
