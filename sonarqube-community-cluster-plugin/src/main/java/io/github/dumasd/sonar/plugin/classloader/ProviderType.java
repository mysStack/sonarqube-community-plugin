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

import java.util.Arrays;

import org.sonar.api.Plugin;
import org.sonar.api.rules.ActiveRule;

public enum ProviderType {
    CLASS_REFERENCE {
        @Override
        public ElevatedClassLoaderFactory createFactory(Plugin.Context context) {
            return new ClassReferenceElevatedClassLoaderFactory(context.getBootConfiguration()
                    .get(ElevatedClassLoaderFactoryProvider.class
                            .getName() + ".targetType").orElse(ActiveRule.class.getName()));
        }
    },

    REFLECTIVE {
        @Override
        public ElevatedClassLoaderFactory createFactory(Plugin.Context context) {
            return new ReflectiveElevatedClassLoaderFactory();
        }
    },


    SYSTEM {
        @Override
        public ElevatedClassLoaderFactory createFactory(Plugin.Context context) {
            return new SystemElevatedClassLoaderFactory();
        }
    },
    ;


    public abstract ElevatedClassLoaderFactory createFactory(Plugin.Context context);

    /*package*/
    static ProviderType fromName(String name) {
        return Arrays.stream(values()).filter(v -> v.name().equals(name)).findFirst().orElseThrow(
                () -> new IllegalStateException(String.format("No provider with type '%s' could be found", name)));
    }

}
