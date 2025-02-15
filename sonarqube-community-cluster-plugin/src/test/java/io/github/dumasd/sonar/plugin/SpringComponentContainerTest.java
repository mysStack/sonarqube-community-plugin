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


import io.github.dumasd.sonar.plugin.bean.BeansConfiguration;
import io.github.dumasd.sonar.plugin.bean.Person;
import org.junit.jupiter.api.Test;
import org.sonar.core.platform.SpringComponentContainer;

import java.util.logging.Level;
import java.util.logging.Logger;


class SpringComponentContainerTest {

    private static final Logger LOG = Logger.getLogger(SpringComponentContainerTest.class.getName());

    @Test
    void test() {
        SpringComponentContainer container = new SpringComponentContainer();
        container.startComponents();
        SpringComponentContainer childContainer = container.createChild();
        childContainer.add(new BeansConfiguration());

        childContainer.startComponents();

        Person person = childContainer.getComponentByType(Person.class);
        LOG.log(Level.INFO, "person: {0}", person);
    }

}
