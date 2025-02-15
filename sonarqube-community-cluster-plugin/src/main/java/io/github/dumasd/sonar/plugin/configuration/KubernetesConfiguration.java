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
package io.github.dumasd.sonar.plugin.configuration;

import org.sonar.api.config.Configuration;
import org.sonar.api.config.PropertyDefinition;
import org.sonar.api.server.ServerSide;

import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.sonar.api.PropertyType.BOOLEAN;
import static org.sonar.api.PropertyType.STRING;
import static org.sonar.api.CoreProperties.CATEGORY_GENERAL;
import static org.sonar.api.PropertyType.TEXT;

@ServerSide
public class KubernetesConfiguration {

  private static final String PREFIX = "sonar.kubernetes";
  private static final String CATEGORY = CATEGORY_GENERAL;
  private static final String SUBCATEGORY = "Kubernetes";
  static final String ENABLED = PREFIX + ".enabled";
  static final String KUBERNETES_URL = PREFIX + ".url";
  static final String KUBERNETES_TOKEN = PREFIX + ".token";
  static final String KUBERNETES_NAMESPACE = PREFIX + ".namespace";
  static final String KUBERNETES_TEMPLATE = PREFIX + ".template";

  private final Configuration config;

  public KubernetesConfiguration(Configuration config) {
    this.config = config;
  }

  public boolean isEnabled() {
    return config.getBoolean(ENABLED).orElse(false) && getUrl() != null;
  }

  public String getUrl() {
    return config.get(KUBERNETES_URL).orElse(null);
  }

  public String getToken() {
    return config.get(KUBERNETES_TOKEN).orElse(null);
  }

  public String getNamespace() {
    return config.get(KUBERNETES_NAMESPACE).orElse(null);
  }

  public String getTemplate() {
    return config.get(KUBERNETES_TEMPLATE).orElse(null);
  }

  public static List<PropertyDefinition> definitions() {
    AtomicInteger index = new AtomicInteger(1);
    return Arrays.asList(
        PropertyDefinition.builder(ENABLED)
            .name("Enabled")
            .description(
                "Enable Kubernetes. Value is ignored if kubernetes URL and Token are not defined.")
            .category(CATEGORY)
            .subCategory(SUBCATEGORY)
            .type(BOOLEAN)
            .defaultValue(String.valueOf(false))
            .index(index.getAndIncrement())
            .build(),
        PropertyDefinition.builder(KUBERNETES_URL)
            .name("Enabled")
            .description("Kubernetes api url.")
            .category(CATEGORY)
            .subCategory(SUBCATEGORY)
            .type(STRING)
            .index(index.getAndIncrement())
            .build(),
        PropertyDefinition.builder(KUBERNETES_TOKEN)
            .name("Kubernetes Token")
            .description("Kubernetes api token.")
            .category(CATEGORY)
            .subCategory(SUBCATEGORY)
            .type(STRING)
            .index(index.getAndIncrement())
            .build(),
        PropertyDefinition.builder(KUBERNETES_NAMESPACE)
            .name("Kubernetes Namespace")
            .description("Kubernetes namespace.")
            .category(CATEGORY)
            .subCategory(SUBCATEGORY)
            .type(STRING)
            .index(index.getAndIncrement())
            .build(),
        PropertyDefinition.builder(KUBERNETES_TEMPLATE)
            .name("Kubernetes Template")
            .description("Kubernetes pod template.")
            .category(CATEGORY)
            .subCategory(SUBCATEGORY)
            .type(TEXT)
            .index(index.getAndIncrement())
            .build());
  }
}
