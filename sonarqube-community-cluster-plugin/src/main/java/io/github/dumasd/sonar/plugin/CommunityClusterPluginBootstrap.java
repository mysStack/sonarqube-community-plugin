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

import io.github.dumasd.sonar.plugin.classloader.ProviderType;
import io.github.dumasd.sonar.plugin.configuration.KubernetesConfiguration;
import org.sonar.api.Plugin;
import org.sonar.api.SonarQubeSide;

/**
 * @author Bruce.Wu
 * @since 2025-02-12
 */
public class CommunityClusterPluginBootstrap implements Plugin {

    @Override
    public void define(Context context) {
        if (SonarQubeSide.COMPUTE_ENGINE == context.getRuntime().getSonarQubeSide()) {
            try {
                ClassLoader classLoader = ProviderType.REFLECTIVE.createFactory(context).createClassLoader(getClass());
                Class<?> targetClass = classLoader.loadClass(getClass().getName().replace("Bootstrap", ""));

                Object instance = targetClass.getDeclaredConstructor().newInstance();
                if (!(instance instanceof Plugin)) {
                    throw new IllegalStateException(
                            String.format(
                                    "Expected loaded class to be instance of '%s' but was '%s'",
                                    Plugin.class.getName(), instance.getClass().getName()));
                }
                ((Plugin) instance).define(context);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Can't initialize class", e);
            }
        } else if (SonarQubeSide.SERVER == context.getRuntime().getSonarQubeSide()) {
            context.addExtensions(KubernetesConfiguration.definitions());
        }
    }
}
