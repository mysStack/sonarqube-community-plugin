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

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.instrument.Instrumentation;
import java.lang.instrument.UnmodifiableClassException;
import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public class CommunityClusterAgent {
  private static final Logger LOGGER = LoggerFactory.getLogger(CommunityClusterAgent.class);

  public static void premain(String args, Instrumentation instrumentation)
      throws UnmodifiableClassException, ClassNotFoundException {
    Component component =
        Component.fromString(args)
            .orElseThrow(() -> new IllegalArgumentException("Invalid/missing agent argument"));
    LOGGER.info("Loading agent {}", component);
  }

  private enum Component {
    CE,
    WEB;

    private static Optional<Component> fromString(String input) {
      return Arrays.stream(values())
          .filter(v -> v.name().toLowerCase(Locale.ENGLISH).equals(input))
          .findFirst();
    }
  }
}
