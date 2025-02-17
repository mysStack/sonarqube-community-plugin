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
package io.github.dumasd.sonar.plugin.utils;

import org.sonar.api.config.Configuration;

import java.util.Optional;

public final class ConfigurationUtils {

  private ConfigurationUtils() {}

  public static String getNonNull(Configuration configuration, String key) {
    return configuration
        .get(key)
        .orElseThrow(() -> new IllegalArgumentException("Missing property: " + key));
  }

  public static String getNonNull(Configuration configuration, String key, String defaultValue) {
    return configuration
        .get(key)
        .or(() -> Optional.ofNullable(defaultValue))
        .orElseThrow(() -> new IllegalArgumentException("Missing property: " + key));
  }

  public static boolean getBoolean(Configuration configuration, String key, boolean defaultValue) {
    return configuration.getBoolean(key).orElse(defaultValue);
  }
}
