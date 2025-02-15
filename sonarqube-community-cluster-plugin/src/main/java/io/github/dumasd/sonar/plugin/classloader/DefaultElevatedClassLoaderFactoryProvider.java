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
package io.github.dumasd.sonar.plugin.classloader;

import org.sonar.api.Plugin;

/**
 * @author Bruce.Wu
 * @since 2025-02-12
 */
public final class DefaultElevatedClassLoaderFactoryProvider
        implements ElevatedClassLoaderFactoryProvider {

    private static final DefaultElevatedClassLoaderFactoryProvider INSTANCE =
            new DefaultElevatedClassLoaderFactoryProvider();

    private DefaultElevatedClassLoaderFactoryProvider() {
        super();
    }

    @Override
    public ElevatedClassLoaderFactory createFactory(Plugin.Context context) {
        return ProviderType.fromName(
                        context
                                .getBootConfiguration()
                                .get(ElevatedClassLoaderFactoryProvider.class.getName() + ".providerType")
                                .orElse(ProviderType.CLASS_REFERENCE.name()))
                .createFactory(context);
    }

    @Override
    public ElevatedClassLoaderFactory createFactory(String classRef) {
        return new ClassReferenceElevatedClassLoaderFactory(classRef);
    }

    public static DefaultElevatedClassLoaderFactoryProvider getInstance() {
        return INSTANCE;
    }
}
