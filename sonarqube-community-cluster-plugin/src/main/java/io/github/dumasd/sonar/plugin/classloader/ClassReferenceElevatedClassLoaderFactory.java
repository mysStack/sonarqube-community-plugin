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
 * A {@link ElevatedClassLoaderFactory} that uses a ClassLoader from an exposed SonarQube core class
 * as a delegate for attempting to load any classes that are not found from the plugin's
 * ClassLoader.
 *
 * @author Michael Clarke
 */
public class ClassReferenceElevatedClassLoaderFactory implements ElevatedClassLoaderFactory {

  private final String className;

  /*package*/ ClassReferenceElevatedClassLoaderFactory(String className) {
    super();
    this.className = className;
  }

  @Override
  public ClassLoader createClassLoader(Class<? extends Plugin> pluginClass) {
    Class<?> coreClass;
    try {
      coreClass = Class.forName(className);
    } catch (ClassNotFoundException e) {
      throw new IllegalStateException(
          String.format("Could not load class '%s' from Plugin Classloader", className), e);
    }
    return createClassLoader(pluginClass.getClassLoader(), coreClass.getClassLoader());
  }
}
